package com.neongobblers;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

public class WelcomeOrbView extends View {

    private Paint orbPaint;
    private Paint glowPaint;
    private boolean isRed;

    public WelcomeOrbView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(attrs);
    }

    private void init(AttributeSet attrs) {
        orbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        orbPaint.setStyle(Paint.Style.FILL);

        glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowPaint.setStyle(Paint.Style.STROKE);
        
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        
        // Determine color from tag set in XML
        Object tagObj = getTag();
        isRed = "red".equals(tagObj);

        float centerX = w / 2f;
        float centerY = h / 2f;
        float radius = Math.min(w, h) / 3f; // Leave room for glow

        int[] colors;
        if (isRed) {
            colors = new int[]{Color.parseColor("#ff6b6b"), Color.parseColor("#cc1a1a"), Color.parseColor("#7a0000")};
        } else {
            colors = new int[]{Color.parseColor("#66e0ff"), Color.parseColor("#0099cc"), Color.parseColor("#003c5c")};
        }

        RadialGradient gradient = new RadialGradient(
                centerX, centerY, radius,
                colors, null, Shader.TileMode.CLAMP
        );
        orbPaint.setShader(gradient);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        
        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;
        float radius = Math.min(getWidth(), getHeight()) / 3f;

        int strokeColor = isRed ? Color.parseColor("#ff4444") : Color.parseColor("#00d4ff");

        // Outer glow
        glowPaint.setColor(strokeColor);
        glowPaint.setAlpha(40);
        glowPaint.setStrokeWidth(dp(4));
        glowPaint.setMaskFilter(new BlurMaskFilter(radius * 0.4f, BlurMaskFilter.Blur.SOLID));
        canvas.drawCircle(centerX, centerY, radius + dp(8), glowPaint);

        // Core fill
        canvas.drawCircle(centerX, centerY, radius, orbPaint);
    }

    private float dp(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }
}
