package com.example.check_network_connection;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.Choreographer;
import android.view.View;

/**
 * Bài tập 1: vẽ hình trên Canvas bằng Paint và cập nhật vị trí theo thời gian (animation).
 */
public class AnimatedCanvasView extends View {

    private static final float PERIOD_MS = 2800f;

    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float cx;
    private float cy;
    private float radius;
    private long startUptimeMs;
    private boolean running;

    private final Choreographer.FrameCallback frameCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running || !isAttachedToWindow()) {
                return;
            }
            updatePosition();
            invalidate();
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    public AnimatedCanvasView(Context context) {
        super(context);
        init();
    }

    public AnimatedCanvasView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public AnimatedCanvasView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        circlePaint.setStyle(Paint.Style.FILL);
        circlePaint.setColor(Color.parseColor("#E91E63"));

        trailPaint.setStyle(Paint.Style.STROKE);
        trailPaint.setStrokeWidth(6f);
        trailPaint.setColor(Color.parseColor("#9C27B0"));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        radius = Math.min(w, h) * 0.06f;
        if (radius < 24f) {
            radius = 24f;
        }
        cy = h / 2f;
        cx = w / 2f;
    }

    private void updatePosition() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (startUptimeMs == 0L) {
            startUptimeMs = SystemClock.uptimeMillis();
        }
        long elapsed = SystemClock.uptimeMillis() - startUptimeMs;
        float margin = radius + 16f;
        float travelX = Math.max(0f, w - 2f * margin);
        float travelY = Math.max(0f, h - 2f * margin - 120f);

        double t = (elapsed % PERIOD_MS) / PERIOD_MS * 2.0 * Math.PI;
        cx = margin + travelX * (float) (0.5 + 0.5 * Math.sin(t));
        cy = margin + 80f + travelY * (float) (0.5 + 0.5 * Math.cos(t * 0.7));

        trailPaint.setAlpha(180);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        canvas.drawColor(Color.parseColor("#FFF3E0"));

        float ox = w / 2f;
        float oy = h / 2f;
        canvas.drawCircle(ox, oy, Math.min(w, h) * 0.35f, trailPaint);

        canvas.drawCircle(cx, cy, radius, circlePaint);
        canvas.drawCircle(cx, cy, radius * 0.35f, circlePaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        running = true;
        startUptimeMs = 0L;
        Choreographer.getInstance().postFrameCallback(frameCallback);
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(frameCallback);
        super.onDetachedFromWindow();
    }
}
