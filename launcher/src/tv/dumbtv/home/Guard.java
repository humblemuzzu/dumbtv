package tv.dumbtv.home;

import android.accessibilityservice.AccessibilityService;
import android.app.ActivityOptions;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Fire OS keeps HOME bound to Amazon's protected launcher and handles the HOME key before any
 * accessibility filter sees it, so this service waits for Amazon's home window and replaces it.
 *
 * A plain startActivity right after a HOME press is held back by Android's five-second
 * app-switch delay. An alarm-fired PendingIntent is sent by system_server, which is exempt,
 * so {@link #home} launches through an alarm. That alarm only fires at once with
 * {@code min_futurity=0}, which install.sh sets: in the global {@code alarm_manager_constants}
 * up to Android 11, in DeviceConfig {@code alarm_manager} from Android 12.
 *
 * Amazon's home is covered with a plain overlay until ours has drawn, so it never shows.
 *
 * Android 11 refuses an activity start from an app with no visible window, even one sent
 * through system_server by an alarm ("Background activity start ... callingUidHasAnyVisibleWindow:
 * false"). The cover is such a window, so the launch waits until the cover has reached the
 * window manager: {@link #launchWhenCovered} fires it from the cover's first draw pass.
 * Android 14 counts the cover only once the window manager has shown its surface, a frame or
 * more after that draw, so there the alarm is set {@link #SHOWN_DELAY_MS} later (issue #57).
 *
 * Going to standby, Fire OS 7 brings Amazon's home to the front with the screen already off.
 * The launch alarm is a wakeup alarm because Android holds back other alarms for minutes while
 * the screen is off, so ours came back up to three minutes into standby, or not before the wake.
 * Waking resumes whatever was on screen without a new window event. If the last window was
 * Amazon's home screen, ours is brought up at once. Amazon's other launcher screens, such as
 * its settings grid, are left alone, as is a wake before any window was seen.
 *
 * After a long idle standby Fire OS 7 can raise its home behind the dark panel with no window
 * event at all (#251): the last window Guard saw is then ours, yet ours is not in front at the
 * wake. Ours is brought up if it has still not resumed {@link #UNSEEN_WAKE_MS} later. A wake into
 * an app is left alone: its window was the last one seen.
 */
public final class Guard extends AccessibilityService {
    static final String AMAZON = "com.amazon.tv.launcher";
    private static final String AMAZON_HOME = "com.amazon.tv.launcher.ui.HomeActivity_vNext";
    private static final String AMAZON_MENU = "com.amazon.tv.launcher.util.MenuNavigationHelperActivity";
    private static final String AMAZON_SETTINGS = "com.amazon.tv.settings.v2";
    private static final String AMAZON_AMBIENT = "com.amazon.tv.ftvambient";
    private static final long COVER_MAX_MS = 1500;
    private static final long LAUNCH_FALLBACK_MS = 150;
    private static final long SHOWN_DELAY_MS = Build.VERSION.SDK_INT >= 34 ? 300 : 0;
    /** Ours normally resumes before the screen-on broadcast; this only waits for a late resume. */
    private static final long UNSEEN_WAKE_MS = 1000;
    private static final int TRACE_SIZE = 40;

    private static volatile boolean paused;
    private static Guard running;
    /**
     * elapsedRealtime of the last screen-on, 0 once {@link Home} has acted on it. Set here, and by
     * {@link Keeper} on Fire OS 6, where this service cannot run. Home reads it to
     * go on to the {@code wake_input} from home.conf; the resume and the broadcast arrive in either
     * order, so both sides check.
     */
    static volatile long wokeAt;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable uncover = this::uncover;
    private final Runnable launch = () -> {
        clearPreDraw();
        home(this);
    };
    private final HomeRetry homeRetry = new HomeRetry();
    private final Runnable retry = this::retryHome;
    private final Runnable unseenWake = this::unseenWake;
    private final String[] trace = new String[TRACE_SIZE];
    private final SimpleDateFormat traceDate = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
    private final Date traceNow = new Date();
    private int traceNext;
    private View cover;
    private ViewTreeObserver.OnPreDrawListener pendingDraw;
    private boolean onAmazonHome;
    /** The last window seen was our home screen; false until one is seen. */
    private boolean lastSawHome;
    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            wokeAt = SystemClock.elapsedRealtime();
            handler.removeCallbacks(unseenWake);
            Home.stayHome = false;
            log("screen on");
            if (Home.inFront) Home.woke();
            else if (!paused && onAmazonHome) launchWhenCovered();
            else if (!paused && lastSawHome) handler.postDelayed(unseenWake, UNSEEN_WAKE_MS);
        }
    };

    /** Lets Amazon's home stay on screen until the user leaves it. */
    static void pause() {
        paused = true;
        if (running != null) running.cancelRetry();
        Keeper.pause();
    }

    static void home(Context c) {
        home(c, 0);
    }

    private static void home(Context c, long delayMs) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + delayMs,
                launch(c));
    }

    /** Drops a queued launch, so it cannot pull the user back after they opened an app. */
    static void arrived(Context c) {
        AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        alarms.cancel(launch(c));
        if (running != null) running.handler.removeCallbacks(running.unseenWake);
    }

    /** Called once our home window is on screen. */
    static void shown() {
        if (running != null) {
            running.handler.removeCallbacks(running.unseenWake);
            running.uncover();
        }
    }

    static boolean powerMenu() {
        Guard g = running;
        return g != null && g.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG);
    }

    private static PendingIntent launch(Context c) {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setClass(c, Home.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT,
                ActivityOptions.makeCustomAnimation(c, 0, 0).toBundle());
    }

    static void amazon(Context c) {
        pause();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setPackage(AMAZON).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (ActivityNotFoundException e) {
            paused = false;
        }
    }

    @Override
    protected void onServiceConnected() {
        running = this;
        View view = new View(this);
        view.setVisibility(View.GONE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE);
        lp.windowAnimations = 0;
        ((WindowManager) getSystemService(WINDOW_SERVICE)).addView(view, lp);
        cover = view;
        registerReceiver(screenOn, new IntentFilter(Intent.ACTION_SCREEN_ON));
        Filter.watch(this);
    }

    @Override
    public void onDestroy() {
        cancelRetry();
        clearPreDraw();
        handler.removeCallbacks(uncover);
        handler.removeCallbacks(launch);
        try {
            unregisterReceiver(screenOn);
        } catch (IllegalArgumentException ignored) {
        }
        if (cover != null) ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(cover);
        if (running == this) running = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence pkg = e.getPackageName(), cls = e.getClassName();
        if (pkg == null) return;
        log("window " + pkg + "/" + cls);
        if (!AMAZON.contentEquals(pkg)) {
            if ("com.android.systemui".contentEquals(pkg) || "android".contentEquals(pkg)) return;
            boolean own = getPackageName().contentEquals(pkg);
            if (own && !OwnWindow.showsWhatIsInFront(cls, View.class.getName(),
                    Home.class.getName(), Home.inFront)) return;
            cancelRetry();
            onAmazonHome = false;
            if (!AMAZON_SETTINGS.contentEquals(pkg) && !AMAZON_AMBIENT.contentEquals(pkg)) paused = false;
            lastSawHome = own && Home.class.getName().contentEquals(cls);
            if (!own) arrived(this);
            return;
        }
        lastSawHome = false;
        // Ambient Experience opens its picker through MenuNavigationHelperActivity (#262).
        if (cls != null && AMAZON_MENU.contentEquals(cls)) {
            paused = true;
            onAmazonHome = false;
            cancelRetry();
            return;
        }
        onAmazonHome = cls != null && AMAZON_HOME.contentEquals(cls);
        if (paused || !onAmazonHome) {
            cancelRetry();
            return;
        }
        homeRetry.request();
        retryHome();
    }

    /** Retain a throttled HOME event: Fire OS may leave Amazon Home on top after a burst. */
    private void retryHome() {
        handler.removeCallbacks(retry);
        if (running != this || paused || !onAmazonHome || Home.inFront) {
            homeRetry.cancel();
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (homeRetry.take(now)) launchWhenCovered();
        long delay = homeRetry.delay(now);
        if (delay >= 0) handler.postAtTime(retry, now + delay);
    }

    /** Ours lost the front to a window Guard never saw (#251); bring it back if still not up. */
    private void unseenWake() {
        if (running != this || paused || !lastSawHome || onAmazonHome || Home.inFront) return;
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null && !pm.isInteractive()) return;
        log("woke behind a window never seen");
        launchWhenCovered();
    }

    private void cancelRetry() {
        handler.removeCallbacks(retry);
        handler.removeCallbacks(unseenWake);
        homeRetry.cancel();
    }

    private void clearPreDraw() {
        if (pendingDraw != null && cover != null) {
            cover.getViewTreeObserver().removeOnPreDrawListener(pendingDraw);
        }
        pendingDraw = null;
    }

    /**
     * Shows the cover, then starts the launch once that window is visible to the window manager.
     * A cover that is already on screen (a repeat within {@link #COVER_MAX_MS}) gets no new draw
     * pass, so the launch goes out at once; otherwise it waits for the first pre-draw, which runs
     * after the window's relayout. A short fallback covers a window that never draws.
     */
    private void launchWhenCovered() {
        log("bringing dumbtv home up");
        clearPreDraw();
        handler.removeCallbacks(launch);
        if (cover == null) {
            home(this);
            return;
        }
        boolean shown = cover.getVisibility() == View.VISIBLE;
        cover();
        if (shown) {
            home(this);
            return;
        }
        final ViewTreeObserver observer = cover.getViewTreeObserver();
        pendingDraw = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                clearPreDraw();
                handler.removeCallbacks(launch);
                home(Guard.this, SHOWN_DELAY_MS);
                return true;
            }
        };
        observer.addOnPreDrawListener(pendingDraw);
        handler.postDelayed(launch, LAUNCH_FALLBACK_MS);
    }

    /** The overlay window exists from service start; a GONE root keeps its surface hidden. */
    private void cover() {
        if (cover == null) return;
        cover.setBackgroundColor(Config.get(this).background());
        cover.setVisibility(View.VISIBLE);
        handler.removeCallbacks(uncover);
        handler.postDelayed(uncover, COVER_MAX_MS);
    }

    private void uncover() {
        clearPreDraw();
        handler.removeCallbacks(uncover);
        if (cover != null) cover.setVisibility(View.GONE);
    }

    /**
     * What Guard knew at each step, for `adb logcat -s dumbtv` and `dumpsys activity service
     * tv.dumbtv.home/.Guard` (which keeps the last {@link #TRACE_SIZE} lines after logcat wraps).
     */
    private void log(String what) {
        String msg = "guard: " + what + " (amazonHome=" + onAmazonHome + " paused=" + paused
                + " homeInFront=" + Home.inFront + " lastSawHome=" + lastSawHome + ")";
        Log.i("dumbtv", msg);
        synchronized (trace) {
            traceNow.setTime(System.currentTimeMillis());
            trace[traceNext++ % TRACE_SIZE] = traceDate.format(traceNow) + " " + msg;
        }
    }

    @Override
    protected void dump(FileDescriptor fd, PrintWriter writer, String[] args) {
        synchronized (trace) {
            int count = Math.min(traceNext, TRACE_SIZE);
            int start = traceNext - count;
            for (int i = 0; i < count; i++) {
                writer.println(trace[(start + i) % TRACE_SIZE]);
            }
        }
    }

    @Override
    public void onInterrupt() {}
}
