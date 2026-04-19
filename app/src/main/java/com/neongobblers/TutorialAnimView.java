package com.neongobblers;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

public class TutorialAnimView extends View {

    private int slideIndex = -1;
    
    private Paint gridPaint;
    private Paint piecePaint;
    private Paint glowPaint;
    private Paint winLinePaint;
    
    // Animation states
    private int piecesPlaced = 0;
    private float gobbleProgress = 0f;
    private float laserProgress = 0f;
    
    private ValueAnimator continuousAnimator;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable placeRunnable;

    public TutorialAnimView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridPaint.setColor(Color.parseColor("#a78bfa"));
        gridPaint.setAlpha(40);
        gridPaint.setStrokeWidth(dp(1.5f));
        gridPaint.setStyle(Paint.Style.STROKE);

        piecePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        piecePaint.setStyle(Paint.Style.FILL);

        glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowPaint.setStyle(Paint.Style.STROKE);

        winLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        winLinePaint.setColor(Color.parseColor("#ffffff"));
        winLinePaint.setStrokeWidth(dp(4));
        winLinePaint.setStyle(Paint.Style.STROKE);
        winLinePaint.setShadowLayer(dp(6), 0, 0, Color.WHITE);
        
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setSlideAndStart(int slide) {
        this.slideIndex = slide;
        resetAnimations();
        
        if (slide == 1) {
            startSlide1Animation();
        } else if (slide == 2) {
            startSlide2Animation();
        } else if (slide == 3) {
            startSlide3Animation();
        }
        
        invalidate();
    }

    private void resetAnimations() {
        if (continuousAnimator != null) {
            continuousAnimator.cancel();
        }
        handler.removeCallbacksAndMessages(null);
        piecesPlaced = 0;
        gobbleProgress = 0f;
        laserProgress = 0f;
    }

    private void startSlide1Animation() {
        placeRunnable = new Runnable() {
            @Override
            public void run() {
                piecesPlaced++;
                if (piecesPlaced > 3) {
                    piecesPlaced = 0;
                    handler.postDelayed(this, 1200);
                } else {
                    invalidate();
                    handler.postDelayed(this, 800);
                }
            }
        };
        handler.postDelayed(placeRunnable, 800);
    }

    private void startSlide2Animation() {
        continuousAnimator = ValueAnimator.ofFloat(0f, 1f);
        continuousAnimator.setDuration(1500);
        continuousAnimator.setRepeatMode(ValueAnimator.REVERSE);
        continuousAnimator.setRepeatCount(ValueAnimator.INFINITE);
        continuousAnimator.addUpdateListener(a -> {
            gobbleProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        continuousAnimator.start();
    }

    private void startSlide3Animation() {
        continuousAnimator = ValueAnimator.ofFloat(0f, 1f);
        continuousAnimator.setDuration(1200);
        continuousAnimator.setInterpolator(new LinearInterpolator());
        continuousAnimator.setRepeatCount(ValueAnimator.INFINITE);
        continuousAnimator.addUpdateListener(a -> {
            laserProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        continuousAnimator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (slideIndex == -1) return;

        float w = getWidth();
        float h = getHeight();
        float cy = h / 2f;

        if (slideIndex == 0) {
            // Slide 0: The 3 sizes
            drawGenericPiece(canvas, w * 0.2f, cy, dp(18), true);
            drawGenericPiece(canvas, w * 0.5f, cy, dp(28), true);
            drawGenericPiece(canvas, w * 0.8f, cy, dp(40), true);
        } 
        else if (slideIndex == 1) {
            // Slide 1: Animated Mini Board
            float size = Math.min(w, h) * 0.8f;
            drawGrid(canvas, w/2f, cy, size);
            float cs = size / 3f; // cell size
            float startX = (w - size)/2f;
            float startY = (h - size)/2f;
            
            if (piecesPlaced >= 1) drawGenericPiece(canvas, startX + cs*0.5f, startY + cs*2.5f, dp(18), true);
            if (piecesPlaced >= 2) drawGenericPiece(canvas, startX + cs*1.5f, startY + cs*1.5f, dp(28), false);
            if (piecesPlaced >= 3) drawGenericPiece(canvas, startX + cs*2.5f, startY + cs*0.5f, dp(40), true);
        }
        else if (slideIndex == 2) {
            // Slide 2: The Gobble
            float startLeftX = w * 0.3f;
            float startRightX = w * 0.7f;
            
            float currentRightX = startRightX - ((startRightX - startLeftX) * gobbleProgress);
            
            // Draw small piece (Target)
            drawGenericPiece(canvas, startLeftX, cy, dp(18), false);
            // Draw big piece (Gobbler)
            drawGenericPiece(canvas, currentRightX, cy, dp(40), true);
        }
        else if (slideIndex == 3) {
            // Slide 3: Win Condition Laser
            float size = Math.min(w, h) * 0.8f;
            float cs = size/3f;
            float startX = (w - size)/2f;
            float startY = (h - size)/2f;
            
            drawGrid(canvas, w/2f, cy, size);
            
            // Draw top row completely filled
            drawGenericPiece(canvas, startX + cs*0.5f, startY + cs*0.5f, dp(28), true);
            drawGenericPiece(canvas, startX + cs*1.5f, startY + cs*0.5f, dp(18), true);
            drawGenericPiece(canvas, startX + cs*2.5f, startY + cs*0.5f, dp(40), true);
            
            // Laser animation line across top row
            float lineY = startY + cs*0.5f;
            float laserLength = size * laserProgress;
            canvas.drawLine(startX, lineY, startX + laserLength, lineY, winLinePaint);
            
            // Outer glow for laser
            Paint glowLaser = new Paint(winLinePaint);
            glowLaser.setColor(Color.parseColor("#a78bfa"));
            glowLaser.setStrokeWidth(dp(10));
            glowLaser.setAlpha(60);
            glowLaser.setShadowLayer(dp(8), 0,0, Color.parseColor("#a78bfa"));
            canvas.drawLine(startX, lineY, startX + laserLength, lineY, glowLaser);
        }
    }

    private void drawGrid(Canvas canvas, float cx, float cy, float size) {
        float left = cx - size/2f;
        float top = cy - size/2f;
        float step = size/3f;
        
        for (int i = 0; i <= 3; i++) {
            float pos = i * step;
            canvas.drawLine(left, top + pos, left + size, top + pos, gridPaint); // hz
            canvas.drawLine(left + pos, top, left + pos, top + size, gridPaint); // vt
        }
    }

    private void drawGenericPiece(Canvas canvas, float cx, float cy, float radiusPx, boolean isBlue) {
        int[] colors;
        int strokeColor;
        if (isBlue) {
            colors = new int[]{Color.parseColor("#66e0ff"), Color.parseColor("#0099cc"), Color.parseColor("#003c5c")};
            strokeColor = Color.parseColor("#00d4ff");
        } else {
            colors = new int[]{Color.parseColor("#ff6b6b"), Color.parseColor("#cc1a1a"), Color.parseColor("#7a0000")};
            strokeColor = Color.parseColor("#ff4444");
        }

        RadialGradient gradient = new RadialGradient(cx, cy, radiusPx, colors, null, Shader.TileMode.CLAMP);
        piecePaint.setShader(gradient);
        canvas.drawCircle(cx, cy, radiusPx, piecePaint);

        glowPaint.setColor(strokeColor);
        glowPaint.setAlpha(80);
        glowPaint.setStrokeWidth(dp(3));
        glowPaint.setMaskFilter(new BlurMaskFilter(radiusPx * 0.4f, BlurMaskFilter.Blur.SOLID));
        canvas.drawCircle(cx, cy, radiusPx + dp(6), glowPaint);
        glowPaint.setMaskFilter(null);
    }

    private float dp(float val) {
        return val * getResources().getDisplayMetrics().density;
    }
}
