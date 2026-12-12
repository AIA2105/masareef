package com.instinct.masareef;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Tiny line icons drawn with the canvas, so the app needs no image assets and every icon
 * takes the colour of its state (blue when active, slate when not).
 */
public class IconView extends View {

    public static final int HOME = 1, LIST = 2, CARD = 3, DEBT = 4, BILL = 5, WALLET = 6,
            CHART = 7, SET = 8, SEARCH = 9, PLUS = 10, BACK = 11, SHARE = 12, TRANSFER = 13,
            BUDGET = 14, TAG = 15, LOCK = 16, DOWNLOAD = 17, UPLOAD = 18, FOOD = 19, CAR = 20,
            SHOP = 21, HEALTH = 22, PLAY = 23, BOOK = 24, GIFT = 25, TRASH = 26, PENCIL = 27,
            CALENDAR = 28;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int glyph;

    public IconView(Context c, int glyph, int color, float sizeDp) {
        super(c);
        this.glyph = glyph;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(c, sizeDp / 11f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    public void setGlyph(int glyph) {
        this.glyph = glyph;
        invalidate();
    }

    public void setTint(int color) {
        paint.setColor(color);
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int s = (int) (getLayoutParams() != null && getLayoutParams().width > 0
                ? getLayoutParams().width : Ui.dp(getContext(), 22));
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h) / 24f;
        canvas.save();
        canvas.scale(s, s);
        path.reset();
        // every glyph starts as an outline: a glyph that fills a shape for one of its parts puts
        // the style back before it returns, and this line makes sure of it for the next draw too
        paint.setStyle(Paint.Style.STROKE);
        switch (glyph) {
            case HOME:
                path.moveTo(3, 10.5f);
                path.lineTo(12, 3);
                path.lineTo(21, 10.5f);
                path.lineTo(21, 20);
                path.lineTo(14.5f, 20);
                path.lineTo(14.5f, 14);
                path.lineTo(9.5f, 14);
                path.lineTo(9.5f, 20);
                path.lineTo(3, 20);
                path.close();
                break;
            case LIST:
                path.moveTo(8, 6); path.lineTo(21, 6);
                path.moveTo(8, 12); path.lineTo(21, 12);
                path.moveTo(8, 18); path.lineTo(21, 18);
                canvas.drawCircle(4, 6, 1.4f, paint);
                canvas.drawCircle(4, 12, 1.4f, paint);
                canvas.drawCircle(4, 18, 1.4f, paint);
                break;
            case CARD:
                // a card has to read as a card at 21dp. A box with a line through the middle read
                // as a dash, so the stripe is filled and sits near the top, where a card's is.
                canvas.drawRoundRect(new RectF(2.5f, 5.5f, 21.5f, 18.5f), 2.5f, 2.5f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRect(3.6f, 8.3f, 20.4f, 10.7f, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case DEBT:
                path.moveTo(4, 7); path.lineTo(17, 7); path.lineTo(14, 4);
                path.moveTo(20, 17); path.lineTo(7, 17); path.lineTo(10, 20);
                break;
            case BILL:
                path.moveTo(6, 3); path.lineTo(18, 3); path.lineTo(18, 21);
                path.lineTo(15, 19); path.lineTo(12, 21); path.lineTo(9, 19);
                path.lineTo(6, 21); path.close();
                path.moveTo(9, 8); path.lineTo(15, 8);
                path.moveTo(9, 12); path.lineTo(15, 12);
                break;
            case WALLET:
                canvas.drawRoundRect(new RectF(2, 6, 22, 19), 3, 3, paint);
                path.moveTo(16, 12.5f); path.lineTo(20, 12.5f);
                break;
            case CHART:
                path.moveTo(4, 20); path.lineTo(4, 11);
                path.moveTo(10, 20); path.lineTo(10, 4);
                path.moveTo(16, 20); path.lineTo(16, 8);
                path.moveTo(2, 20); path.lineTo(22, 20);
                break;
            case SET:
                path.moveTo(3.5f, 8); path.lineTo(21, 8);
                path.moveTo(3.5f, 16); path.lineTo(21, 16);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(9, 8, 2.6f, paint);
                canvas.drawCircle(15.5f, 16, 2.6f, paint);
                paint.setStyle(Paint.Style.STROKE);
                break;
            case SEARCH:
                canvas.drawCircle(11, 11, 6.5f, paint);
                path.moveTo(16, 16); path.lineTo(20, 20);
                break;
            case PLUS:
                path.moveTo(12, 5); path.lineTo(12, 19);
                path.moveTo(5, 12); path.lineTo(19, 12);
                break;
            case BACK:
                path.moveTo(10, 6); path.lineTo(16, 12); path.lineTo(10, 18);
                break;
            case SHARE:
                path.moveTo(12, 15); path.lineTo(12, 3);
                path.moveTo(8, 7); path.lineTo(12, 3); path.lineTo(16, 7);
                path.moveTo(5, 14); path.lineTo(5, 20); path.lineTo(19, 20); path.lineTo(19, 14);
                break;
            case TRANSFER:
                path.moveTo(4, 9); path.lineTo(18, 9); path.lineTo(15, 6);
                path.moveTo(20, 15); path.lineTo(6, 15); path.lineTo(9, 18);
                break;
            case BUDGET:
                canvas.drawCircle(12, 12, 8.5f, paint);
                canvas.drawCircle(12, 12, 4.5f, paint);
                path.moveTo(12, 12); path.lineTo(12, 3.5f);
                break;
            case TAG:
                path.moveTo(4, 4); path.lineTo(11, 4); path.lineTo(20, 13);
                path.lineTo(13, 20); path.lineTo(4, 11); path.close();
                canvas.drawCircle(8, 8, 1.2f, paint);
                break;
            case LOCK:
                canvas.drawRoundRect(new RectF(4, 10, 20, 21), 3, 3, paint);
                path.moveTo(8, 10); path.lineTo(8, 7);
                path.moveTo(16, 10); path.lineTo(16, 7);
                path.moveTo(8, 7); path.lineTo(8, 7);
                break;
            case DOWNLOAD:
                path.moveTo(12, 3); path.lineTo(12, 15);
                path.moveTo(8, 11); path.lineTo(12, 15); path.lineTo(16, 11);
                path.moveTo(5, 19); path.lineTo(19, 19);
                break;
            case UPLOAD:
                path.moveTo(12, 15); path.lineTo(12, 3);
                path.moveTo(8, 7); path.lineTo(12, 3); path.lineTo(16, 7);
                path.moveTo(5, 19); path.lineTo(19, 19);
                break;
            case FOOD:
                path.moveTo(7, 3); path.lineTo(7, 11);
                path.moveTo(11, 3); path.lineTo(11, 11);
                path.moveTo(7, 11); path.lineTo(11, 11);
                path.moveTo(9, 11); path.lineTo(9, 21);
                path.moveTo(17, 3); path.lineTo(17, 21);
                path.moveTo(17, 3); path.lineTo(19, 8); path.lineTo(15, 8); path.close();
                break;
            case CAR:
                path.moveTo(3, 16); path.lineTo(3, 12); path.lineTo(6, 7);
                path.lineTo(18, 7); path.lineTo(21, 12); path.lineTo(21, 16);
                path.lineTo(3, 16); path.close();
                path.moveTo(3, 12); path.lineTo(21, 12);
                canvas.drawCircle(7, 18, 1.6f, paint);
                canvas.drawCircle(17, 18, 1.6f, paint);
                break;
            case SHOP:
                path.moveTo(5, 7); path.lineTo(19, 7); path.lineTo(18, 21);
                path.lineTo(6, 21); path.close();
                path.moveTo(9, 7); path.lineTo(9, 6);
                path.addArc(new RectF(9, 3, 15, 9), 180, -180);
                break;
            case HEALTH:
                path.moveTo(12, 20);
                path.lineTo(4.5f, 12.5f);
                path.addArc(new RectF(4.5f, 5, 12, 12.5f), 180, -180);
                path.addArc(new RectF(12, 5, 19.5f, 12.5f), 180, -180);
                path.close();
                break;
            case PLAY:
                canvas.drawRoundRect(new RectF(2, 5, 22, 19), 4, 4, paint);
                path.moveTo(10, 9); path.lineTo(15, 12); path.lineTo(10, 15); path.close();
                break;
            case BOOK:
                path.moveTo(4, 5); path.lineTo(12, 7); path.lineTo(20, 5);
                path.lineTo(20, 18); path.lineTo(12, 20); path.lineTo(4, 18); path.close();
                path.moveTo(12, 7); path.lineTo(12, 20);
                break;
            case GIFT:
                path.moveTo(3, 9); path.lineTo(21, 9); path.lineTo(21, 13); path.lineTo(3, 13); path.close();
                path.moveTo(5, 13); path.lineTo(5, 21); path.lineTo(19, 21); path.lineTo(19, 13);
                path.moveTo(12, 9); path.lineTo(12, 21);
                break;
            case CALENDAR:
                canvas.drawRoundRect(new RectF(3, 5.5f, 21, 20.5f), 2.5f, 2.5f, paint);
                path.moveTo(3, 9.5f); path.lineTo(21, 9.5f);
                path.moveTo(7.5f, 3.5f); path.lineTo(7.5f, 6.5f);
                path.moveTo(16.5f, 3.5f); path.lineTo(16.5f, 6.5f);
                break;
            case PENCIL:
                path.moveTo(4, 20); path.lineTo(8.6f, 19.1f);
                path.lineTo(19.2f, 8.5f); path.lineTo(15.5f, 4.8f);
                path.lineTo(4.9f, 15.4f); path.close();
                path.moveTo(15.5f, 4.8f); path.lineTo(19.2f, 8.5f);
                break;
            case TRASH:
                path.moveTo(4, 6); path.lineTo(20, 6);
                path.moveTo(9, 6); path.lineTo(9, 3); path.lineTo(15, 3); path.lineTo(15, 6);
                path.moveTo(6, 6); path.lineTo(7, 21); path.lineTo(17, 21); path.lineTo(18, 6);
                break;
            default:
                canvas.drawCircle(12, 12, 8, paint);
                break;
        }
        if (glyph != LIST && glyph != SET && glyph != SEARCH && glyph != BUDGET
                && glyph != TAG && glyph != LOCK && glyph != CAR && glyph != PLAY
                && glyph != SHOP && glyph != HEALTH && glyph != CARD && glyph != WALLET) {
            canvas.drawPath(path, paint);
        } else {
            canvas.drawPath(path, paint);
        }
        canvas.restore();
    }

    public static IconView of(Context c, int glyph, int color) {
        return new IconView(c, glyph, color, 22);
    }

    public static int slate() {
        return 0xFF64748B;
    }

    public static int blue() {
        return Color.parseColor("#4F46E5");
    }
}
