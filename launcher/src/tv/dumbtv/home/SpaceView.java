package tv.dumbtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.view.Surface;
import android.view.TextureView;
import android.widget.FrameLayout;

import java.io.File;
import java.util.Locale;
import java.util.Random;

final class SpaceView extends FrameLayout implements TextureView.SurfaceTextureListener {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final TextureView video;
    private final TextPaint head = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint sub = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint clock = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final File dir, file;
    private final String name;
    private MediaPlayer player, ambient;
    private Surface surface;
    private int videoW = 1920, videoH = 1080;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            invalidate();
            ui.postDelayed(this, 1_000L);
        }
    };

    SpaceView(Context c) {
        super(c);
        setWillNotDraw(false);
        setBackgroundColor(0xFF000000);
        dir = Console.media(c, "space");
        File[] found = dir.listFiles((d, n) -> n.matches("(?i).+\\.(mp4|mkv|webm)"));
        file = found != null && found.length > 0 ? found[new Random().nextInt(found.length)] : null;
        name = file == null ? "" : file.getName().replaceFirst("\\.[^.]+$", "").replace('-', ' ').replace('_', ' ')
                .toUpperCase(Locale.getDefault());
        video = new TextureView(c);
        video.setSurfaceTextureListener(this);
        addView(video, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(new Console.Frame(c), new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        head.setTypeface(Console.FACE);
        head.setTextScaleX(Console.NARROW);
        head.setColor(Console.ORANGE);
        head.setTextSize(Ui.dp(c, 44));
        head.setLetterSpacing(0.04f);
        head.setShadowLayer(Ui.dp(c, 8), 0, Ui.dp(c, 2), 0xE6000000);
        sub.setTypeface(Console.FACE);
        sub.setTextScaleX(Console.NARROW);
        sub.setColor(Console.LAVENDER);
        sub.setTextSize(Ui.dp(c, 20));
        sub.setLetterSpacing(0.08f);
        sub.setShadowLayer(Ui.dp(c, 6), 0, Ui.dp(c, 1), 0xE6000000);
        clock.set(sub);
        clock.setColor(Console.GOLD);
        clock.setTextAlign(Paint.Align.RIGHT);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ui.post(tick);
        ambient = Console.loop(Console.sound(getContext(), "ambient"), 0.25f);
    }

    @Override
    protected void onDetachedFromWindow() {
        ui.removeCallbacksAndMessages(null);
        if (ambient != null) {
            ambient.release();
            ambient = null;
        }
        release();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        place();
    }

    private void place() {
        if (getWidth() == 0) return;
        float k = Math.max((float) getWidth() / videoW, (float) getHeight() / videoH);
        float w = videoW * k, h = videoH * k;
        Matrix m = new Matrix();
        m.setScale(w / getWidth(), h / getHeight());
        m.postTranslate((getWidth() - w) / 2, (getHeight() - h) / 2);
        video.setTransform(m);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        if (file == null) return;
        surface = new Surface(st);
        player = new MediaPlayer();
        try {
            player.setDataSource(file.getPath());
            player.setSurface(surface);
            player.setLooping(true);
            player.setVolume(0f, 0f);
            player.setOnVideoSizeChangedListener((mp, vw, vh) -> {
                if (vw > 0 && vh > 0) {
                    videoW = vw;
                    videoH = vh;
                    place();
                }
            });
            player.setOnPreparedListener(mp -> {
                int d = mp.getDuration();
                if (d > 120_000) mp.seekTo(new Random().nextInt(d - 60_000));
                mp.start();
            });
            player.setOnErrorListener((mp, what, extra) -> {
                release();
                return true;
            });
            player.prepareAsync();
        } catch (Exception e) {
            release();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
        place();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        release();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
    }

    private void release() {
        if (player != null) {
            player.release();
            player = null;
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        Context c = getContext();
        float x = Ui.dp(c, Console.inset()), right = getWidth() - Ui.dp(c, 24);
        float top = Ui.dp(c, Console.TOP), headBar = top + Ui.dp(c, Console.HEAD);
        canvas.drawText(Console.now(c), right, top + Ui.dp(c, 24), clock);
        if (file == null) {
            canvas.drawText("NO VIDEO", x, headBar - Ui.dp(c, 44), head);
            canvas.drawText("PUT A VIDEO IN " + dir.getPath(), x, headBar - Ui.dp(c, 14), sub);
            return;
        }
        canvas.drawText(name, x, headBar - Ui.dp(c, 44), head);
        int at = player != null ? player.getCurrentPosition() / 1000 : 0;
        canvas.drawText(String.format(Locale.ROOT, "%02d:%02d:%02d", at / 3600, at / 60 % 60, at % 60),
                x, headBar - Ui.dp(c, 14), sub);
    }
}
