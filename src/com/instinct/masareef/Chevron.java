package com.instinct.masareef;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * The drill-in mark: a chevron pointing left, which in an Arabic screen is the direction of
 * travel into a page. Drawn with the canvas and never typed: a text chevron such as U+2039 is
 * bidi-mirrored on an RTL line and comes out pointing the other way, which is exactly how the
 * first build of this section shipped a chevron that pointed at the wrong side.
 */
public class Chevron extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public Chevron(Context c, int color) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(c, 1.7f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Ui.dp(getContext(), 8), Ui.dp(getContext(), 13));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth();
        float h = getHeight();
        float pad = paint.getStrokeWidth();
        path.reset();
        path.moveTo(w - pad, pad);
        path.lineTo(pad, h / 2f);
        path.lineTo(w - pad, h - pad);
        cv.drawPath(path, paint);
    }
}
