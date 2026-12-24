package com.example.hijricalendarwidget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/** Minimal compass that rotates the rose with the phone and points a gold arrow toward the Qibla. */
public class QiblaCompassView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrowHead = new Path();
    private float azimuth;
    private float qiblaBearing;
    private boolean showQibla;

    public QiblaCompassView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setAzimuth(float azimuth) {
        this.azimuth = ((azimuth % 360f) + 360f) % 360f;
        invalidate();
    }

    public void setQiblaBearing(float qiblaBearing) {
        this.qiblaBearing = ((qiblaBearing % 360f) + 360f) % 360f;
        this.showQibla = true;
        invalidate();
    }

    public void clearQibla() {
        this.showQibla = false;
        invalidate();
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        float cx = width / 2f;
        float cy = height / 2f;
        float radius = Math.min(width, height) / 2f - dp(10f);
        if (radius <= 0f) {
            return;
        }

        // Card and outer ring
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF141A23);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(2f));
        paint.setColor(0xFF3A4350);
        canvas.drawCircle(cx, cy, radius, paint);

        // Ticks and cardinal letters, rotated opposite to the phone heading
        for (int i = 0; i < 72; i++) {
            float angle = (float) Math.toRadians(i * 5f - azimuth);
            float outerRadius = radius - dp(3f);
            float tickLength = i % 18 == 0 ? dp(15f) : (i % 6 == 0 ? dp(9f) : dp(5f));
            float innerRadius = outerRadius - tickLength;
            float sin = (float) Math.sin(angle);
            float cos = (float) Math.cos(angle);
            paint.setColor(i % 18 == 0 ? 0xFFE2E8F0 : 0xFF64748B);
            paint.setStrokeWidth(i % 18 == 0 ? dp(2f) : dp(1.2f));
            canvas.drawLine(
                    cx + sin * outerRadius, cy - cos * outerRadius,
                    cx + sin * innerRadius, cy - cos * innerRadius, paint);
        }

        String[] cardinals = { "N", "E", "S", "W" };
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp(15f));
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        float labelRadius = radius - dp(34f);
        for (int i = 0; i < cardinals.length; i++) {
            float angle = (float) Math.toRadians(i * 90f - azimuth);
            paint.setColor(i == 0 ? 0xFF8ACCC9 : 0xFFE2E8F0);
            canvas.drawText(
                    cardinals[i],
                    cx + (float) Math.sin(angle) * labelRadius,
                    cy - (float) Math.cos(angle) * labelRadius + dp(5f),
                    paint);
        }

        // Fixed marker for the direction the phone is pointing
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF8ACCC9);
        Path marker = new Path();
        marker.moveTo(cx, cy - radius + dp(18f));
        marker.lineTo(cx - dp(7f), cy - radius + dp(4f));
        marker.lineTo(cx + dp(7f), cy - radius + dp(4f));
        marker.close();
        canvas.drawPath(marker, paint);

        // Qibla arrow
        if (showQibla) {
            canvas.save();
            canvas.rotate(qiblaBearing - azimuth, cx, cy);
            paint.setColor(0xFFFBCD34);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(5f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(cx, cy, cx, cy - radius + dp(46f), paint);

            arrowHead.reset();
            arrowHead.moveTo(cx, cy - radius + dp(18f));
            arrowHead.lineTo(cx - dp(12f), cy - radius + dp(43f));
            arrowHead.lineTo(cx + dp(12f), cy - radius + dp(43f));
            arrowHead.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.BUTT);
            canvas.drawPath(arrowHead, paint);
            canvas.restore();
        }

        // Centre hub
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF8ACCC9);
        canvas.drawCircle(cx, cy, dp(5f), paint);
    }
}
