package com.example.check_network_connection;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;

/**
 * Bài tập 1: vẽ tự do bằng ngón tay sử dụng Canvas và Paint.
 *
 * Cách hoạt động:
 *  - Bitmap (drawingBitmap) đóng vai trò "vải vẽ" lưu mọi nét đã hoàn thành.
 *  - currentPath giữ nét đang vẽ (từ ACTION_DOWN đến ACTION_UP) để hiển thị
 *    ngay khi ngón tay di chuyển mà chưa cần ghi vào Bitmap.
 *  - Khi ACTION_UP, nét được "đổ" vào Bitmap rồi currentPath được reset.
 */
public class DrawingCanvasView extends View {

    private static final float DEFAULT_STROKE_WIDTH = 12f;

    private final Paint drawPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path currentPath = new Path();

    private Bitmap drawingBitmap;
    private Canvas drawingCanvas;

    public DrawingCanvasView(Context context) {
        super(context);
        init();
    }

    public DrawingCanvasView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DrawingCanvasView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        drawPaint.setColor(Color.BLACK);
        drawPaint.setStyle(Paint.Style.STROKE);
        drawPaint.setStrokeWidth(DEFAULT_STROKE_WIDTH);
        drawPaint.setStrokeCap(Paint.Cap.ROUND);
        drawPaint.setStrokeJoin(Paint.Join.ROUND);
        setBackground(null);
    }

    // ─── size / lifecycle ────────────────────────────────────────────────────

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        Bitmap newBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas newCanvas = new Canvas(newBitmap);
        newCanvas.drawColor(Color.WHITE);

        if (drawingBitmap != null) {
            newCanvas.drawBitmap(drawingBitmap, 0, 0, null);
            drawingBitmap.recycle();
        }
        drawingBitmap = newBitmap;
        drawingCanvas = newCanvas;
    }

    // ─── drawing ──────────────────────────────────────────────────────────────

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (drawingBitmap != null) {
            canvas.drawBitmap(drawingBitmap, 0, 0, null);
        }
        // show the in-progress stroke immediately while finger is still moving
        canvas.drawPath(currentPath, drawPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                currentPath.moveTo(x, y);
                invalidate();
                break;

            case MotionEvent.ACTION_MOVE:
                currentPath.lineTo(x, y);
                invalidate();
                break;

            case MotionEvent.ACTION_UP:
                currentPath.lineTo(x, y);
                if (drawingCanvas != null) {
                    drawingCanvas.drawPath(currentPath, drawPaint);
                }
                currentPath.reset();
                invalidate();
                break;
        }
        return true;
    }

    // ─── public API ──────────────────────────────────────────────────────────

    /** Xoá toàn bộ canvas về trắng. */
    public void clear() {
        if (drawingCanvas != null) {
            drawingCanvas.drawColor(Color.WHITE);
        }
        currentPath.reset();
        invalidate();
    }

    /** Đặt màu nét vẽ. */
    public void setDrawColor(int color) {
        drawPaint.setColor(color);
    }

    /** Đặt độ dày nét vẽ (px). */
    public void setStrokeWidth(float widthPx) {
        drawPaint.setStrokeWidth(widthPx);
    }
}
