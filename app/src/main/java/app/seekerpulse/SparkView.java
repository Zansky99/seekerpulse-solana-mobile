package app.seekerpulse;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Tiny 7-day sparkline drawn from CoinGecko sparkline_in_7d data. */
public class SparkView extends View {
    private double[] points = new double[0];
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SparkView(Context ctx) {
        super(ctx);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(4f);
        line.setStrokeJoin(Paint.Join.ROUND);
        fill.setStyle(Paint.Style.FILL);
    }

    public void setPoints(double[] pts, boolean up) {
        points = pts == null ? new double[0] : pts;
        int color = up ? Color.rgb(20, 241, 149) : Color.rgb(255, 92, 92);
        line.setColor(color);
        fill.setColor(Color.argb(38, Color.red(color), Color.green(color), Color.blue(color)));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (points.length < 2) return;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (double p : points) { min = Math.min(min, p); max = Math.max(max, p); }
        if (max == min) max = min + 1;
        float w = getWidth(), h = getHeight(), pad = 6f;
        Path path = new Path();
        for (int i = 0; i < points.length; i++) {
            float x = pad + (w - 2 * pad) * i / (points.length - 1);
            float y = pad + (float) ((max - points[i]) / (max - min)) * (h - 2 * pad);
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        Path area = new Path(path);
        area.lineTo(w - pad, h);
        area.lineTo(pad, h);
        area.close();
        canvas.drawPath(area, fill);
        canvas.drawPath(path, line);
    }
}
