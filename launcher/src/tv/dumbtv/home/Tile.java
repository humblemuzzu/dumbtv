package tv.dumbtv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.media.tv.TvInputManager;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** A card drawn in one pass: banner, or icon, or an input name; focus ring on top. */
final class Tile extends View {
    private static final float FOCUS_SCALE = 1.08f;

    final Item item;
    final String kind;
    private final CharSequence title;
    private final int cardW, cardH, labelH;
    private final boolean labelAlways, labelOnFocus;
    private final float radius, stroke;
    private final RectF card = new RectF();
    private final Path clip = new Path();
    private final Path arrow = new Path();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint inner = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint under = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    /** With Tile fill › See-through, inputs wear the corner chips' look: a faint fill, the accent on focus. */
    private final boolean chip;
    private final int accent;
    private boolean moving;
    private final AfterglowTile afterglow;
    private final Path shape = new Path();
    private final int pill;

    Tile(Context c, Item item, String kind, CharSequence title, int cardW, int cardH,
            String labels, int accent) {
        this(c, item, kind, title, cardW, cardH, labels, accent, 0);
    }

    Tile(Context c, Item item, String kind, CharSequence title, int cardW, int cardH,
            String labels, int accent, int pill) {
        super(c);
        this.item = item;
        this.kind = kind;
        this.title = pill != 0 ? title.toString().toUpperCase(java.util.Locale.getDefault()) : title;
        this.cardW = cardW;
        this.cardH = cardH;
        this.pill = pill;
        boolean console = pill != 0;
        boolean app = Catalog.isApp(kind);
        afterglow = app && !console && "afterglow".equals(Config.get(c).get(Config.TILE_STYLE))
                ? new AfterglowTile(c, item.id, title, accent) : null;
        labelH = app && !console && afterglow == null ? Ui.dp(c, 26) : 0;
        labelAlways = "always".equals(labels);
        labelOnFocus = "focus".equals(labels);
        radius = console ? cardH / 2f : Ui.dp(c, 10);
        stroke = Ui.dp(c, afterglow == null ? 2.5f : 1f);

        boolean clear = !console && "clear".equals(Config.get(c).get(Config.TILE_FILL));
        chip = !app && clear;
        this.accent = accent;
        fill.setColor(console ? pill : clear ? Ui.CHIP_IDLE : app ? Ui.SURFACE : 0xFF17181B);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(stroke);
        ring.setColor(accent);
        dot.setColor(0xFF34C759);
        inner.setColor(Ui.TEXT);
        inner.setTypeface(Ui.MEDIUM);
        inner.setTextAlign(Paint.Align.CENTER);
        inner.setTextSize(Ui.dp(c, app ? 14 : 17));
        under.setColor(Ui.TEXT);
        under.setTypeface(Ui.MEDIUM);
        under.setTextAlign(Paint.Align.CENTER);
        under.setTextSize(Ui.dp(c, 13));
        if (console) {
            inner.setColor(0xFF000000);
            inner.setTypeface(Console.FACE);
            inner.setTextScaleX(Console.NARROW);
            inner.setTextAlign(Paint.Align.RIGHT);
            inner.setTextSize(Ui.dp(c, 16));
        }

        setFocusable(true);
        setClickable(true);
        setLongClickable(true);
        setContentDescription(title);
    }

    void setMoving(boolean on) {
        moving = on;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(cardW, cardH + labelH);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        card.set(0, 0, cardW, cardH);
        clip.reset();
        clip.addRoundRect(card, radius, radius, Path.Direction.CW);
        shape.reset();
        if (afterglow != null) afterglow.resize(cardW, cardH);
        setPivotX(cardW / 2f);
        setPivotY(cardH / 2f);
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previous) {
        super.onFocusChanged(focused, direction, previous);
        animate().cancel();
        if (focused && pill == 0) {
            animate().scaleX(FOCUS_SCALE).scaleY(FOCUS_SCALE).setDuration(110).start();
        } else {
            setScaleX(1f);
            setScaleY(1f);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (pill != 0) {
            drawPill(canvas);
            return;
        }
        Drawable banner = item.banner, icon = item.icon;
        if (chip) {
            boolean on = isFocused() && !moving;
            fill.setColor(on ? accent : Ui.CHIP_IDLE);
            inner.setColor(on ? Ui.ink(accent) : Ui.CHIP_TEXT);
        }
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawRect(card, fill);
        if (afterglow != null) {
            afterglow.draw(canvas, icon, cardW, cardH);
        } else if (banner != null) {
            banner.setBounds(0, 0, cardW, cardH);
            banner.draw(canvas);
        } else if (icon != null) {
            int size = cardH * 54 / 100;
            int left = (cardW - size) / 2, top = (cardH - size) / 2;
            icon.setBounds(left, top, left + size, top + size);
            icon.draw(canvas);
        } else if (!Catalog.isApp(kind)) {
            drawLine(canvas, inner, cardW / 2f, cardH / 2f - (inner.ascent() + inner.descent()) / 2);
        }
        if (moving) canvas.drawColor(0x99000000);
        canvas.restore();

        if (afterglow != null) afterglow.edge(canvas, cardW, cardH, radius);

        if (item.state == TvInputManager.INPUT_STATE_CONNECTED) {
            float r = Ui.dp(getContext(), 3.5f);
            canvas.drawCircle(cardW - r * 3, r * 3, r, dot);
        }
        if (moving || isFocused() && !chip) {
            float half = stroke / 2;
            ring.setPathEffect(moving ? new DashPathEffect(new float[] {stroke * 3, stroke * 2}, 0) : null);
            canvas.drawRoundRect(half, half, cardW - half, cardH - half, radius - half, radius - half, ring);
        }
        if (moving) drawArrows(canvas);
        boolean label = labelAlways || labelOnFocus && isFocused();
        if (labelH > 0 && label) {
            drawLine(canvas, under, cardW / 2f, cardH + labelH - Ui.dp(getContext(), 6));
        }
    }

    private void drawPill(Canvas canvas) {
        if (shape.isEmpty()) Console.endRounded(shape, cardW, cardH, cardH * 0.5f);
        fill.setColor(moving ? 0xFF6B6B6B : isFocused() ? 0xFFF4F4F6 : pill);
        canvas.drawPath(shape, fill);
        Context c = getContext();
        Drawable icon = item.icon;
        float edge = Ui.dp(c, 8);
        if (icon != null) {
            int size = Math.round(cardH * 0.55f);
            int left = Math.round(edge), top = (cardH - size) / 2;
            icon.setBounds(left, top, left + size, top + size);
            icon.draw(canvas);
        }
        if (item.state == TvInputManager.INPUT_STATE_CONNECTED) {
            float r = Ui.dp(c, 3.5f);
            canvas.drawCircle(cardW - r * 3, r * 3, r, dot);
        }
        float right = cardW - Ui.dp(c, 16);
        float iconRight = icon == null ? edge : edge + cardH * 0.55f + Ui.dp(c, 6);
        CharSequence s = TextUtils.ellipsize(title, inner, right - iconRight, TextUtils.TruncateAt.END);
        canvas.drawText(s, 0, s.length(), right, cardH - Ui.dp(c, 6), inner);
        if (moving) drawArrows(canvas);
    }

    private void drawLine(Canvas canvas, TextPaint paint, float x, float baseline) {
        float room = cardW - Ui.dp(getContext(), 16);
        CharSequence s = TextUtils.ellipsize(title, paint, room, TextUtils.TruncateAt.END);
        canvas.drawText(s, 0, s.length(), x, baseline, paint);
    }

    private void drawArrows(Canvas canvas) {
        float h = cardH / 6f, w = h * 0.7f, mid = cardH / 2f, pad = h * 0.8f;
        inner.setStyle(Paint.Style.FILL);
        arrow.reset();
        arrow.moveTo(pad, mid);
        arrow.lineTo(pad + w, mid - h / 2);
        arrow.lineTo(pad + w, mid + h / 2);
        arrow.close();
        arrow.moveTo(cardW - pad, mid);
        arrow.lineTo(cardW - pad - w, mid - h / 2);
        arrow.lineTo(cardW - pad - w, mid + h / 2);
        arrow.close();
        canvas.drawPath(arrow, inner);
    }
}
