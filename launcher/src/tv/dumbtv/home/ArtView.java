package tv.dumbtv.home;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Region;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Display;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Art mode, as on a picture-frame TV: one painting filling the screen, a new one every few
 * minutes (three as the screensaver, five from the Art button) or on left/right through a fade
 * to black, and its title for a few seconds after each change. Paintings and art.txt (file,
 * title, artist, date; tab separated) live in the media folder's art/. With Options › Art mode
 * clock on, the time (and the date) sits in the top left corner, away from the caption.
 * Shared by the screensaver ({@link ArtDream}) and the Art button ({@link ArtScreen}).
 *
 * Fire OS draws apps at 1920x1080 and scales them up to a 4K panel. The painting goes to a
 * SurfaceView whose buffer has the panel's own size, which the compositor shows pixel for pixel,
 * as it does video; the fade and the caption are drawn above it at the interface's size.
 */
final class ArtView extends FrameLayout implements SurfaceHolder.Callback {
    private static final long CAPTION = 6_000L;
    private final long every;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<String[]> works = new ArrayList<>();
    private final File dir;
    private final SurfaceView surface;
    private final int panelW, panelH;
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint black = new Paint();
    private final TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint byline = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap shown;
    private boolean ready;
    private float cover = 1f, caption;
    private int index = -1, pending = 1;
    private ValueAnimator fade, captionFade;

    /** Options › Art mode clock: shown at all, and with the date under the time. */
    private final boolean clock, withDate, hours24;
    private final TextPaint time = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint half = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint day = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint();
    private float shadeR;
    private String clockTime = "", clockHalf = "", clockDay = "";
    private boolean ticking;

    /** The system's own minute tick: no timer of its own, and nothing but the clock redrawn. */
    private final BroadcastReceiver minute = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            clockText();
        }
    };

    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            change(1);
            ui.postDelayed(this, every);
        }
    };

    private final Runnable hideCaption = () -> captionFade = animate(caption, 0f, 1200, v -> caption = v);

    /** Left/right on the remote: the painting before or after, and the wait starts over. */
    void step(int by) {
        if (fade != null && fade.isRunning()) return;
        ui.removeCallbacks(next);
        change(by);
        ui.postDelayed(next, every);
    }

    /** Keys that keep the paintings up and reach the system: music can play over Art mode. */
    static boolean passesThrough(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
                || keyCode == KeyEvent.KEYCODE_VOLUME_MUTE;
    }

    /** {@code everyMs}: how long each painting stays before the next one. */
    ArtView(Context c, long everyMs) {
        super(c);
        every = everyMs;
        setWillNotDraw(false);
        File[] media = c.getExternalMediaDirs();
        dir = new File(media.length > 0 && media[0] != null ? media[0] : c.getFilesDir(), "art");
        Display.Mode mode = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE))
                .getDefaultDisplay().getMode();
        panelW = mode.getPhysicalWidth();
        panelH = mode.getPhysicalHeight();
        surface = new SurfaceView(c);
        surface.getHolder().setFixedSize(panelW, panelH);
        // A SurfaceView's buffer is RGB_565 unless asked otherwise, and 16-bit colour bands a
        // painting's skies and shadows.
        surface.getHolder().setFormat(PixelFormat.RGBX_8888);
        surface.getHolder().addCallback(this);
        addView(surface, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        black.setColor(0xFF000000);
        // white on the painting itself, with a soft shadow to stay readable on light areas
        title.setTypeface(Ui.LIGHT);
        title.setColor(0xFFFFFFFF);
        title.setTextSize(Ui.dp(c, 22));
        title.setTextAlign(Paint.Align.RIGHT);
        title.setShadowLayer(Ui.dp(c, 6), 0, Ui.dp(c, 1), 0xB3000000);
        byline.setTypeface(Ui.MEDIUM);
        byline.setColor(0xFFFFFFFF);
        byline.setTextSize(Ui.dp(c, 13));
        byline.setTextAlign(Paint.Align.RIGHT);
        byline.setShadowLayer(Ui.dp(c, 6), 0, Ui.dp(c, 1), 0xB3000000);
        Config cfg = Config.get(c);
        cfg.refresh();
        String shows = cfg.get(Config.ART_CLOCK);
        clock = !"off".equals(shows);
        withDate = "date".equals(shows);
        hours24 = Config.hours24(cfg.get(Config.CLOCK), DateFormat.is24HourFormat(c));
        time.setTypeface(Ui.LIGHT);
        time.setColor(0xFFFFFFFF);
        time.setTextSize(Ui.dp(c, 36));
        time.setShadowLayer(Ui.dp(c, 8), 0, Ui.dp(c, 1), 0xCC000000);
        half.set(time);
        half.setTextSize(Ui.dp(c, 13));
        day.set(time);
        day.setTypeface(Ui.MEDIUM);
        day.setTextSize(Ui.dp(c, 14));
        day.setAlpha(230);
        read();
    }

    /**
     * The entries of art.txt: file, then optional title, artist and date, tab separated. Comment
     * and blank lines are skipped, and so is any file name that is not a plain name in art/.
     */
    static List<String[]> parse(List<String> lines) {
        List<String[]> out = new ArrayList<>();
        for (String line : lines) {
            if (line.startsWith("#") || line.trim().isEmpty()) continue;
            String[] f = line.split("\t", -1);
            String name = f[0].trim();
            if (name.isEmpty() || name.contains("/") || name.contains("\\") || name.startsWith(".")) continue;
            f[0] = name;
            out.add(f);
        }
        return out;
    }

    private void read() {
        File list = new File(dir, "art.txt");
        if (list.isFile()) {
            List<String> lines = new ArrayList<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(list),
                    StandardCharsets.UTF_8))) {
                for (String line; (line = r.readLine()) != null; ) lines.add(line);
            } catch (IOException ignored) {
                // an unreadable list falls back to the pictures alone
            }
            for (String[] f : parse(lines)) if (new File(dir, f[0]).isFile()) works.add(f);
        }
        if (works.isEmpty()) {
            File[] files = dir.listFiles((d, n) -> n.matches("(?i).+\\.(jpe?g|png|webp)"));
            if (files != null) for (File f : files) works.add(new String[] {f.getName()});
        }
        Collections.shuffle(works);
    }

    /**
     * No hole in the window over the painting: the compositor would skip that part of the window,
     * caption and fade included. The window is translucent instead (see {@link #translucent}), and
     * the SurfaceView clears its pixels, so the painting shows through with the caption above it.
     */
    @Override
    public boolean gatherTransparentRegion(Region region) {
        boolean opaque = super.gatherTransparentRegion(region);
        if (region != null) {
            int[] at = new int[2];
            getLocationInWindow(at);
            region.op(at[0], at[1], at[0] + getWidth(), at[1] + getHeight(), Region.Op.DIFFERENCE);
        }
        return opaque;
    }

    /** For the window that holds this view, before it is shown. */
    static void translucent(Window w) {
        w.setFormat(PixelFormat.TRANSLUCENT);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        ready = true;
        ui.removeCallbacks(next);
        if (shown == null) ui.post(next);
        else paint();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
        paint();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        ready = false;
        ui.removeCallbacks(next);
    }

    /** The clock ticks only while the window shows: a paused Art button costs nothing. */
    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        tick(clock && visibility == VISIBLE);
    }

    private void tick(boolean on) {
        if (on == ticking) return;
        ticking = on;
        if (!on) {
            getContext().unregisterReceiver(minute);
            return;
        }
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        getContext().registerReceiver(minute, f);
        clockText();
    }

    /** Formats the time once a minute, so a fade's sixty frames a second only draw it. */
    private void clockText() {
        Date now = new Date();
        clockTime = DateFormat.format(hours24 ? "HH:mm" : "h:mm", now).toString();
        clockHalf = hours24 ? "" : " " + DateFormat.format("a", now);
        clockDay = withDate ? DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(),
                "EEEEdMMMM"), now).toString() : "";
        Context c = getContext();
        float x = Ui.dp(c, 48), top = Ui.dp(c, 40);
        float w = Math.max(time.measureText(clockTime) + half.measureText(clockHalf),
                day.measureText(clockDay));
        float bottom = top - time.ascent() + (withDate ? Ui.dp(c, 26) : 0);
        // a soft shade from the corner, like a vignette: darkest behind the text, gone well
        // before the middle of the picture
        shadeR = 1.8f * (float) Math.hypot(x + w, bottom);
        shade.setShader(new RadialGradient(0, 0, shadeR,
                new int[] {0x80000000, 0x66000000, 0x40000000, 0x14000000, 0x00000000},
                new float[] {0f, 0.3f, 0.5f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        tick(false);
        ui.removeCallbacksAndMessages(null);
        if (fade != null) fade.cancel();
        if (captionFade != null) captionFade.cancel();
        if (shown != null) shown.recycle();
        shown = null;
        super.onDetachedFromWindow();
    }

    /** Fades to black, swaps the painting while the screen is dark, fades back in. */
    private void change(int by) {
        if (works.isEmpty()) {
            invalidate();
            return;
        }
        pending = by;
        if (shown == null) {
            swap();
            return;
        }
        fade = animate(cover, 1f, 700, v -> cover = v);
        fade.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (cover >= 1f) swap();
            }
        });
    }

    private void swap() {
        if (!ready) return;
        int n = works.size();
        index = index < 0 ? 0 : ((index + pending) % n + n) % n;
        // one 4K bitmap at a time: the old one goes before the next is decoded
        if (shown != null) shown.recycle();
        shown = decode(new File(dir, works.get(index)[0]));
        paint();
        fade = animate(1f, 0f, 1200, v -> cover = v);
        // a change within six seconds of the last must not inherit that one's fade-out
        ui.removeCallbacks(hideCaption);
        if (captionFade != null) captionFade.cancel();
        captionFade = animate(0f, 1f, 600, v -> caption = v);
        ui.postDelayed(hideCaption, CAPTION);
    }

    private void paint() {
        if (!ready || shown == null) return;
        Canvas c = surface.getHolder().lockCanvas();
        if (c == null) return;
        try {
            c.drawColor(0xFF000000);
            c.drawBitmap(shown, crop(shown), new Rect(0, 0, c.getWidth(), c.getHeight()), image);
        } finally {
            surface.getHolder().unlockCanvasAndPost(c);
        }
    }

    private interface Step {
        void at(float v);
    }

    private ValueAnimator animate(float from, float to, long ms, Step step) {
        ValueAnimator a = ValueAnimator.ofFloat(from, to);
        a.setDuration(ms);
        a.addUpdateListener(x -> {
            step.at((Float) x.getAnimatedValue());
            invalidate();
        });
        a.start();
        return a;
    }

    /** Decoded at no more than the panel needs: a 4K picture whole on a 4K panel. */
    private Bitmap decode(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int sample = 1;
        while (o.outWidth / (sample * 2) >= panelW && o.outHeight / (sample * 2) >= panelH) sample *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = sample;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    /** The middle of the painting at the panel's proportions: 16:9 pictures are used whole. */
    private Rect crop(Bitmap b) {
        float screen = (float) panelW / panelH, art = (float) b.getWidth() / b.getHeight();
        if (art > screen) {
            int w = Math.round(b.getHeight() * screen);
            return new Rect((b.getWidth() - w) / 2, 0, (b.getWidth() + w) / 2, b.getHeight());
        }
        int h = Math.round(b.getWidth() / screen);
        return new Rect(0, (b.getHeight() - h) / 2, b.getWidth(), (b.getHeight() + h) / 2);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (works.isEmpty()) {
            title.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Put paintings and art.txt in " + dir, getWidth() / 2f, getHeight() / 2f, title);
            title.setTextAlign(Paint.Align.RIGHT);
            drawClock(canvas);
            return;
        }
        if (cover > 0) {
            black.setAlpha(Math.round(255 * cover));
            canvas.drawRect(0, 0, getWidth(), getHeight(), black);
        }
        // above the fade, so the time stays put while the paintings change
        drawClock(canvas);
        if (caption > 0 && index >= 0 && works.get(index).length > 1) {
            String[] w = works.get(index);
            title.setAlpha(Math.round(255 * caption));
            byline.setAlpha(Math.round(220 * caption));
            float x = getWidth() - Ui.dp(getContext(), 48), y = getHeight() - Ui.dp(getContext(), 64);
            // a long title is cut short rather than run off the left edge
            float room = getWidth() * 0.8f;
            CharSequence name = TextUtils.ellipsize(w[1], title, room, TextUtils.TruncateAt.END);
            canvas.drawText(name, 0, name.length(), x, y, title);
            String by = w.length > 3 && !w[3].isEmpty() ? w[2] + ", " + w[3] : w.length > 2 ? w[2] : "";
            CharSequence who = TextUtils.ellipsize(by, byline, room, TextUtils.TruncateAt.END);
            canvas.drawText(who, 0, who.length(), x, y + Ui.dp(getContext(), 22), byline);
        }
    }

    private void drawClock(Canvas canvas) {
        if (!ticking || clockTime.isEmpty()) return;
        Context c = getContext();
        float x = Ui.dp(c, 48), base = Ui.dp(c, 40) - time.ascent();
        canvas.drawCircle(0, 0, shadeR, shade);
        canvas.drawText(clockTime, x, base, time);
        if (!clockHalf.isEmpty()) canvas.drawText(clockHalf, x + time.measureText(clockTime), base, half);
        if (withDate) canvas.drawText(clockDay, x, base + Ui.dp(c, 26), day);
    }
}
