package com.example.check_network_connection;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.check_network_connection.R;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    // Stroke widths in dp
    private static final float STROKE_SMALL_DP  = 5f;
    private static final float STROKE_MEDIUM_DP = 14f;
    private static final float STROKE_LARGE_DP  = 28f;

    // Available drawing colors
    private static final int[] PALETTE = {
            Color.BLACK,
            Color.parseColor("#E53935"), // đỏ
            Color.parseColor("#1E88E5"), // xanh dương
            Color.parseColor("#43A047"), // xanh lá
            Color.parseColor("#FDD835"), // vàng
            Color.parseColor("#FB8C00"), // cam
            Color.parseColor("#8E24AA"), // tím
            Color.WHITE,                 // trắng (xóa vùng)
    };

    private DrawingCanvasView drawingCanvas;
    private final List<View> colorSwatches = new ArrayList<>();
    private final List<View> sizeButtons   = new ArrayList<>();

    private int   selectedColor       = Color.BLACK;
    private float selectedStrokePx;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom);
            return insets;
        });

        selectedStrokePx = dp(STROKE_MEDIUM_DP);

        drawingCanvas = findViewById(R.id.drawingCanvas);

        MaterialButton btnClear = findViewById(R.id.btnClear);
        btnClear.setOnClickListener(v -> drawingCanvas.clear());

        setupColorPalette(findViewById(R.id.colorPalette));
        setupStrokeSizes(findViewById(R.id.strokeSizeContainer));

        // defaults
        drawingCanvas.setDrawColor(selectedColor);
        drawingCanvas.setStrokeWidth(selectedStrokePx);
    }

    // ─── colour palette ──────────────────────────────────────────────────────

    private void setupColorPalette(LinearLayout container) {
        int swatchSize = (int) dp(40);
        int swatchMargin = (int) dp(5);

        for (int color : PALETTE) {
            View swatch = new View(this);
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(swatchSize, swatchSize);
            lp.setMargins(swatchMargin, swatchMargin, swatchMargin, swatchMargin);
            swatch.setLayoutParams(lp);
            swatch.setTag(color);
            applySwatchBackground(swatch, color, false);

            swatch.setOnClickListener(v -> {
                selectedColor = color;
                drawingCanvas.setDrawColor(color);
                selectSwatch(v);
            });

            container.addView(swatch);
            colorSwatches.add(swatch);
        }

        // select black by default
        selectSwatch(colorSwatches.get(0));
    }

    private void applySwatchBackground(View view, int color, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);

        if (selected) {
            bg.setStroke((int) dp(3.5f), Color.parseColor("#424242"));
        } else if (color == Color.WHITE) {
            // white swatch always gets a subtle border so it's visible
            bg.setStroke((int) dp(1.5f), Color.parseColor("#BDBDBD"));
        }
        view.setBackground(bg);
    }

    private void selectSwatch(View selected) {
        for (View v : colorSwatches) {
            int color = (int) v.getTag();
            applySwatchBackground(v, color, v == selected);
        }
    }

    // ─── stroke-size buttons ─────────────────────────────────────────────────

    private void setupStrokeSizes(LinearLayout container) {
        float[] widthsDp  = { STROKE_SMALL_DP, STROKE_MEDIUM_DP, STROKE_LARGE_DP };
        // the visible dot drawn inside the button, smaller than the actual stroke
        float[] dotsDp    = { 5f, 11f, 20f };
        int wrapSize = (int) dp(42);
        int margin   = (int) dp(3);

        for (int i = 0; i < widthsDp.length; i++) {
            float strokePx = dp(widthsDp[i]);
            float dotPx    = dp(dotsDp[i]);

            View btn = makeDotButton((int) dotPx);
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(wrapSize, wrapSize);
            lp.setMargins(margin, margin, margin, margin);
            btn.setLayoutParams(lp);

            btn.setOnClickListener(v -> {
                selectedStrokePx = strokePx;
                drawingCanvas.setStrokeWidth(strokePx);
                selectSizeButton(v);
            });

            container.addView(btn);
            sizeButtons.add(btn);
        }

        // select medium by default
        selectSizeButton(sizeButtons.get(1));
    }

    /**
     * Creates a square View whose background is a centred filled circle of
     * diameter {@code dotDiameterPx}, drawn as a GradientDrawable.
     * The View itself is a fixed square; the circle size conveys stroke width.
     */
    private View makeDotButton(int dotDiameterPx) {
        View v = new View(this);
        v.setTag(dotDiameterPx);
        applyDotBackground(v, dotDiameterPx, false);
        return v;
    }

    private void applyDotBackground(View v, int dotDiameterPx, boolean selected) {
        int totalSize = (int) dp(42);
        int padding = (totalSize - dotDiameterPx) / 2;
        if (padding < 0) padding = 0;

        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.parseColor("#424242"));

        if (selected) {
            // wrap circle in a ring drawable that shows selection
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setColor(Color.TRANSPARENT);
            ring.setStroke((int) dp(2), Color.parseColor("#1E88E5"));
            v.setBackground(ring);
            v.setPadding(padding, padding, padding, padding);
            // Re-draw the inner circle using foreground is not straightforward;
            // instead just use a blue-tinted background behind the circle
            GradientDrawable selected_bg = new GradientDrawable();
            selected_bg.setShape(GradientDrawable.OVAL);
            selected_bg.setColor(Color.parseColor("#424242"));
            selected_bg.setStroke((int) dp(2.5f), Color.parseColor("#1E88E5"));
            v.setBackground(selected_bg);
        } else {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(Color.parseColor("#424242"));
            v.setBackground(bg);
        }
        v.setPadding(padding, padding, padding, padding);
    }

    private void selectSizeButton(View selected) {
        for (View v : sizeButtons) {
            int dotPx = (int) v.getTag();
            applyDotBackground(v, dotPx, v == selected);
        }
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private float dp(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }
}
