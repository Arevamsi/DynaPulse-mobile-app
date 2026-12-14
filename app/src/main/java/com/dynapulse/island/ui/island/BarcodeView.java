package com.dynapulse.island.ui.island;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Lightweight, zero-dependency rounded white card rendering clean high-contrast 1D barcode bars
 * derived deterministically from a user pass/card string inside the Dynamic Island capsule.
 */
public class BarcodeView extends View {

    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();
    private String codeValue = "DYNAPULSE-2026";
    private int[] pattern = buildPattern(codeValue);

    public BarcodeView(Context context) {
        this(context, null);
    }

    public BarcodeView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BarcodeView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        cardPaint.setColor(Color.WHITE);
        cardPaint.setStyle(Paint.Style.FILL);
        barPaint.setColor(Color.BLACK);
        barPaint.setStyle(Paint.Style.FILL);
    }

    public void setCodeValue(String value) {
        String clean = TextUtils.isEmpty(value) ? "DYNAPULSE-2026" : value.trim();
        if (!clean.equals(this.codeValue)) {
            this.codeValue = clean;
            this.pattern = buildPattern(clean);
            invalidate();
        }
    }

    private static int[] buildPattern(String value) {
        int len = Math.max(8, Math.min(20, value.length()));
        int[] widths = new int[len * 4 + 6];
        // Start guard
        widths[0] = 2;
        widths[1] = 1;
        widths[2] = 2;
        int idx = 3;
        for (int i = 0; i < len; i++) {
            char c = value.charAt(i % value.length());
            int v = (c * 31 + i * 7) & 0xFF;
            widths[idx++] = 1 + (v & 1);
            widths[idx++] = 1 + ((v >> 1) & 1);
            widths[idx++] = 1 + ((v >> 2) & 2);
            widths[idx++] = 1 + ((v >> 4) & 1);
        }
        // End guard
        widths[idx++] = 2;
        widths[idx++] = 1;
        widths[idx] = 2;
        return widths;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float dp = getResources().getDisplayMetrics().density;
        cardRect.set(0f, 0f, w, h);
        float radius = Math.min(18f * dp, h * 0.48f);
        canvas.drawRoundRect(cardRect, radius, radius, cardPaint);

        int totalUnits = 0;
        for (int u : pattern) totalUnits += Math.max(1, u);

        float padX = 18f * dp;
        float padY = 8f * dp;
        float drawW = Math.max(1f, w - padX * 2f);
        float unitW = drawW / totalUnits;
        float x = padX;

        for (int i = 0; i < pattern.length; i++) {
            float barW = pattern[i] * unitW;
            if (i % 2 == 0) {
                canvas.drawRect(x, padY, x + barW, h - padY, barPaint);
            }
            x += barW;
        }
    }
}
