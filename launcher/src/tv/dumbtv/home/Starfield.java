package tv.dumbtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

final class Starfield extends View {
    private static final int COUNT = 140;
    private static final float SPEED = 0.07f;
    private static final long FRAME_MS = 33;

    private final float[] x = new float[COUNT], y = new float[COUNT], z = new float[COUNT];
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trail = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final float unit;
    private boolean running;
    private long last;

    Starfield(Context c) {
        super(c);
        unit = Ui.dp(c, 1);
        dot.setColor(0xFFFFFFFF);
        trail.setColor(0xFFFFFFFF);
        trail.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < COUNT; i++) spawn(i, random.nextFloat());
    }

    private void spawn(int i, float depth) {
        x[i] = random.nextFloat() * 2f - 1f;
        y[i] = random.nextFloat() * 2f - 1f;
        z[i] = 0.05f + depth * 0.95f;
    }

    void start() {
        if (running) return;
        running = true;
        last = SystemClock.uptimeMillis();
        invalidate();
    }

    void stop() {
        running = false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        float w = getWidth(), h = getHeight();
        float cx = w * 0.58f, cy = h * 0.55f, scale = Math.max(w, h) * 0.5f;
        for (int i = 0; i < COUNT; i++) {
            float before = z[i];
            if (running) z[i] -= SPEED * dt;
            if (z[i] <= 0.05f) {
                spawn(i, 1f);
                continue;
            }
            float sx = cx + x[i] / z[i] * scale * 0.35f, sy = cy + y[i] / z[i] * scale * 0.35f;
            if (sx < 0 || sx > w || sy < 0 || sy > h) {
                spawn(i, 1f);
                continue;
            }
            float near = 1f - z[i];
            int alpha = (int) (40 + 215 * near * near);
            dot.setAlpha(alpha);
            canvas.drawCircle(sx, sy, unit * (0.5f + 1.6f * near * near), dot);
            if (running && near > 0.55f) {
                float px = cx + x[i] / before * scale * 0.35f, py = cy + y[i] / before * scale * 0.35f;
                trail.setAlpha(alpha / 3);
                trail.setStrokeWidth(unit * (0.5f + 1.2f * near));
                canvas.drawLine(px, py, sx, sy, trail);
            }
        }
        if (running) postInvalidateDelayed(FRAME_MS);
    }
}
