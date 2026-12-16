package tv.dumbtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.text.TextPaint;
import android.text.format.DateFormat;
import android.view.View;

import java.io.File;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

final class Console {
    static final int ORANGE = 0xFFFF9C3B;
    static final int GOLD = 0xFFFFCC66;
    static final int PEACH = 0xFFFFB98A;
    static final int LAVENDER = 0xFFC9A3F5;
    static final int PERIWINKLE = 0xFF9AA6FF;
    static final int SKY = 0xFF8FCBFF;
    static final int ROSE = 0xFFE0727A;
    static final int[] PILLS = {ORANGE, LAVENDER, GOLD, PERIWINKLE, PEACH, SKY, ROSE};
    static final Typeface FACE = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    static final float NARROW = 0.86f;

    static final float COLUMN = 112, BAR = 20, OUTER = 46, INNER = 20, GAP = 6, TOP = 18, BOTTOM = 30;
    static final float HEAD = 112;

    private Console() {}

    static int pill(int index) {
        return PILLS[Math.floorMod(index, PILLS.length)];
    }

    static float inset() {
        return COLUMN + 28;
    }

    static float contentTop() {
        return TOP + HEAD + BAR + GAP + BAR + 14;
    }

    static File media(Context c, String name) {
        File[] media = c.getExternalMediaDirs();
        return new File(media.length > 0 && media[0] != null ? media[0] : c.getFilesDir(), name);
    }

    static File sound(Context c, String name) {
        for (String ext : new String[] {".ogg", ".mp3", ".wav"}) {
            File f = new File(media(c, "sounds"), name + ext);
            if (f.isFile()) return f;
        }
        return null;
    }

    static MediaPlayer loop(File f, float volume) {
        if (f == null) return null;
        MediaPlayer p = new MediaPlayer();
        try {
            p.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setDataSource(f.getPath());
            p.setLooping(true);
            p.setVolume(volume, volume);
            p.setOnPreparedListener(MediaPlayer::start);
            p.setOnErrorListener((mp, what, extra) -> true);
            p.prepareAsync();
            return p;
        } catch (Exception e) {
            p.release();
            return null;
        }
    }

    static String now(Context c) {
        Date d = new Date();
        CharSequence time = DateFormat.format(DateFormat.is24HourFormat(c) ? "HH:mm" : "h:mm a", d);
        CharSequence day = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM"), d);
        return (day + "   " + time).toUpperCase(Locale.getDefault());
    }

    static void endRounded(Path p, float w, float h, float r) {
        p.reset();
        p.addRoundRect(new RectF(0, 0, w, h), new float[] {0, 0, r, r, r, r, 0, 0}, Path.Direction.CW);
    }

    static android.graphics.drawable.StateListDrawable endCap(int color, float r) {
        android.graphics.drawable.StateListDrawable bg = new android.graphics.drawable.StateListDrawable();
        bg.addState(new int[] {android.R.attr.state_focused}, endCapShape(0xFFF4F4F6, r));
        bg.addState(new int[0], endCapShape(color, r));
        return bg;
    }

    private static android.graphics.drawable.GradientDrawable endCapShape(int color, float r) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadii(new float[] {0, 0, r, r, r, r, 0, 0});
        return g;
    }

    static final class Panel extends android.widget.LinearLayout {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint black = new Paint();
        private final Path frame = new Path(), hole = new Path();
        private final String title;
        private final float left, top, bottom, lift;

        Panel(Context c, String title) {
            super(c);
            this.title = title.toUpperCase(Locale.ROOT);
            setOrientation(VERTICAL);
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);
            left = Ui.dp(c, 16);
            top = Ui.dp(c, 14);
            bottom = Ui.dp(c, 8);
            lift = Ui.dp(c, 4);
            fill.setColor(ORANGE);
            black.setColor(0xFF000000);
            label.setTypeface(FACE);
            label.setTextScaleX(NARROW);
            label.setColor(ORANGE);
            label.setTextSize(Ui.dp(c, 17));
            label.setLetterSpacing(0.08f);
            label.setTextAlign(Paint.Align.RIGHT);
            setPadding(Math.round(left + Ui.dp(c, 8)), Math.round(lift + top + Ui.dp(c, 10)), 0, Math.round(bottom + Ui.dp(c, 10)));
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            float outerTop = Ui.dp(getContext(), 26), outerBottom = Ui.dp(getContext(), 22);
            frame.reset();
            frame.addRoundRect(new RectF(0, lift, w, h), new float[] {outerTop, outerTop, 0, 0, 0, 0, outerBottom, outerBottom}, Path.Direction.CW);
            hole.reset();
            float it = outerTop - top, ib = outerBottom - bottom;
            hole.addRoundRect(new RectF(left, lift + top, w, h - bottom), new float[] {it, it, 0, 0, 0, 0, ib, ib}, Path.Direction.CW);
            frame.op(hole, Path.Op.DIFFERENCE);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawPath(frame, fill);
            float w = getWidth(), pad = Ui.dp(getContext(), 6);
            float tw = label.measureText(title) + pad;
            canvas.drawRect(w - tw, 0, w, lift + top + Ui.dp(getContext(), 3), black);
            canvas.drawText(title, w, lift + top - Ui.dp(getContext(), 1), label);
        }
    }

    static final class Frame extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint tag = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF oval = new RectF();

        Frame(Context c) {
            super(c);
            tag.setTypeface(FACE);
            tag.setTextScaleX(NARROW);
            tag.setColor(0xFF000000);
            tag.setTextSize(Ui.dp(c, 11));
            tag.setTextAlign(Paint.Align.RIGHT);
        }

        private float dp(float v) {
            return Ui.dp(getContext(), v);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float col = dp(COLUMN), bar = dp(BAR), outer = dp(OUTER), inner = dp(INNER), gap = dp(GAP);
            float top = dp(TOP), headBar = top + dp(HEAD), mainTop = headBar + bar + gap, bottom = h - dp(BOTTOM);

            elbowDown(canvas, top, headBar, w * 0.55f, col, bar, outer, inner, ORANGE);
            segments(canvas, w * 0.55f + gap, headBar, w - dp(24), bar,
                    new int[] {LAVENDER, GOLD, PERIWINKLE}, new float[] {0.5f, 0.2f, 0.3f});
            cap(canvas, w - dp(24), headBar, bar, PERIWINKLE);

            elbowUp(canvas, mainTop, bottom, w * 0.42f, col, bar, outer, inner, LAVENDER);
            segments(canvas, w * 0.42f + gap, mainTop, w - dp(24), bar,
                    new int[] {ORANGE, PEACH, GOLD}, new float[] {0.25f, 0.55f, 0.2f});
            cap(canvas, w - dp(24), mainTop, bar, GOLD);

            float y = mainTop + bar + outer;
            int[] colors = {PERIWINKLE, PEACH, ORANGE, SKY};
            float[] heights = {0.30f, 0.18f, 0.34f, 0.18f};
            float room = bottom - y;
            for (int i = 0; i < colors.length; i++) {
                float seg = room * heights[i] - gap;
                fill.setColor(colors[i]);
                canvas.drawRect(0, y, col, y + seg, fill);
                canvas.drawText(code(i), col - dp(8), y + seg - dp(6), tag);
                y += seg + gap;
            }
        }

        private String code(int i) {
            Calendar now = Calendar.getInstance();
            int n = now.get(Calendar.DAY_OF_YEAR) * 97 + i * 1311 + now.get(Calendar.YEAR);
            return String.format(Locale.ROOT, "%02d-%04d", (i + 1) * 11 % 100, n % 10000);
        }

        private void elbowDown(Canvas c, float y0, float y1, float right, float col, float bar,
                float outer, float inner, int color) {
            path.reset();
            path.moveTo(0, y0);
            path.lineTo(col, y0);
            path.lineTo(col, y1 - inner);
            oval.set(col, y1 - 2 * inner, col + 2 * inner, y1);
            path.arcTo(oval, 180, -90);
            path.lineTo(right, y1);
            path.lineTo(right, y1 + bar);
            path.lineTo(outer, y1 + bar);
            oval.set(0, y1 + bar - 2 * outer, 2 * outer, y1 + bar);
            path.arcTo(oval, 90, 90);
            path.close();
            fill.setColor(color);
            c.drawPath(path, fill);
        }

        private void elbowUp(Canvas c, float y0, float y1, float right, float col, float bar,
                float outer, float inner, int color) {
            path.reset();
            path.moveTo(0, y0 + outer);
            oval.set(0, y0, 2 * outer, y0 + 2 * outer);
            path.arcTo(oval, 180, 90);
            path.lineTo(right, y0);
            path.lineTo(right, y0 + bar);
            path.lineTo(col + inner, y0 + bar);
            oval.set(col, y0 + bar, col + 2 * inner, y0 + bar + 2 * inner);
            path.arcTo(oval, 270, -90);
            path.lineTo(col, y0 + bar + outer);
            path.lineTo(0, y0 + bar + outer);
            path.close();
            fill.setColor(color);
            c.drawPath(path, fill);
        }

        private void segments(Canvas c, float x0, float y, float x1, float bar, int[] colors, float[] parts) {
            float gap = dp(GAP), room = x1 - x0 - bar / 2, x = x0;
            for (int i = 0; i < colors.length; i++) {
                float seg = room * parts[i] - gap;
                fill.setColor(colors[i]);
                c.drawRect(x, y, x + seg, y + bar, fill);
                x += seg + gap;
            }
        }

        private void cap(Canvas c, float x, float y, float bar, int color) {
            fill.setColor(color);
            oval.set(x - bar, y, x, y + bar);
            c.drawArc(oval, 270, 180, true, fill);
            c.drawRect(x - bar / 2 - dp(GAP), y, x - bar / 2, y + bar, fill);
        }
    }
}
