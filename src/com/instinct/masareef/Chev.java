package com.instinct.masareef;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * The one control the home card carries: a chevron pointing down when the second block is
 * closed and up when it is open. Drawn with the canvas like the other icons, so it takes any
 * colour and needs no asset.
 */
public class Chev extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean up;

    public Chev(Context c, boolean up, int color) {
        super(c);
        this.up = up;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(c, 1.6f));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(Ui.dp(getContext(), 11), Ui.dp(getContext(), 7));
    }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth();
        float h = getHeight();
        float pad = paint.getStrokeWidth();
        path.reset();
        if (up) {
            path.moveTo(pad, h - pad);
            path.lineTo(w / 2f, pad);
            path.lineTo(w - pad, h - pad);
        } else {
            path.moveTo(pad, pad);
            path.lineTo(w / 2f, h - pad);
            path.lineTo(w - pad, pad);
        }
        cv.drawPath(path, paint);
    }
}
