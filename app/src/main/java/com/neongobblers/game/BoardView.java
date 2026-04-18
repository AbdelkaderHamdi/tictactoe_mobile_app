package com.neongobblers.game;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.neongobblers.game.GameEngine.GameState;
import com.neongobblers.game.Piece.PieceColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class BoardView extends View {

    private static final String TAG = "BoardView";

    private Paint gridPaint;
    private Paint glowPaint;
    private Paint piecePaint;
    private Paint strokePaint;
    private Paint winLinePaint;
    private Paint highlightPaint;

    private Paint flashPaint;
    private Paint burstPaint;
    private Paint winLineGlowPaint;

    private GameEngine engine;
    private float cellSize;
    
    private int selectedHandIndex = -1;
    private int selectedBoardRow = -1;
    private int selectedBoardCol = -1;
    private Piece selectedPieceFromHand;

    private boolean isAnimatingWin = false;
    private float winLineProgress = 0f;
    private int[] winCells;

    private int animatingPlaceRow = -1;
    private int animatingPlaceCol = -1;
    private float placeScale = 1f;

    private int flashRow = -1;
    private int flashCol = -1;
    private float flashAlpha = 0f;

    private List<Particle> burstParticles = new ArrayList<>();
    private BoardListener listener;

    public interface BoardListener {
        void onMoveMade();
        void onWinDetected(PieceColor winner, int[] winCells);
        void onDrawDetected();
    }

    private static class Particle {
        float startX, startY;
        float currentX, currentY;
        float angle;
        float distance;
        float alpha;
        float radius;
    }

    public BoardView(Context context) {
        super(context);
        init();
    }

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridPaint.setColor(Color.parseColor("#a78bfa"));
        gridPaint.setAlpha((int) (255 * 0.15f));
        gridPaint.setStrokeWidth(dp(1.5f));
        gridPaint.setStyle(Paint.Style.STROKE);

        glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glowPaint.setStyle(Paint.Style.STROKE);

        piecePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        piecePaint.setStyle(Paint.Style.FILL);

        strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);

        winLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        winLinePaint.setColor(Color.parseColor("#ffffff"));
        winLinePaint.setStrokeWidth(dp(6));
        winLinePaint.setStyle(Paint.Style.STROKE);
        winLinePaint.setShadowLayer(dp(8), 0, 0, Color.parseColor("#ffffff"));

        highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        highlightPaint.setColor(Color.YELLOW);
        highlightPaint.setStyle(Paint.Style.STROKE);
        highlightPaint.setStrokeWidth(dp(3));
        highlightPaint.setShadowLayer(dp(5), 0, 0, Color.YELLOW);

        flashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        flashPaint.setColor(Color.RED);
        flashPaint.setStyle(Paint.Style.FILL);

        burstPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        burstPaint.setColor(Color.WHITE);
        burstPaint.setStyle(Paint.Style.FILL);

        winLineGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        winLineGlowPaint.setColor(Color.parseColor("#a78bfa"));
        winLineGlowPaint.setStrokeWidth(dp(14));
        winLineGlowPaint.setStyle(Paint.Style.STROKE);
        winLineGlowPaint.setAlpha(80);
        winLineGlowPaint.setShadowLayer(dp(10), 0, 0, Color.parseColor("#a78bfa"));
        
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cellSize = w / 3f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawBackground(canvas);
        drawGrid(canvas);
        if (engine == null) {
            // Engine not yet bound — draw a faint placeholder message
            Paint placeholderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            placeholderPaint.setColor(Color.parseColor("#a78bfa"));
            placeholderPaint.setAlpha(80);
            placeholderPaint.setTextSize(dp(14));
            placeholderPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Loading…", getWidth() / 2f, getHeight() / 2f, placeholderPaint);
            return;
        }
        drawFlash(canvas);
        drawSelectionHighlight(canvas);
        drawPieces(canvas);
        drawBurst(canvas);
        drawWinLine(canvas);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            if (engine == null || isAnimatingWin) return true;
            if (engine.getGameState() != GameState.IN_PROGRESS) return true;

            int col = (int) (event.getX() / cellSize);
            int row = (int) (event.getY() / cellSize);
            
            if (col < 0 || col > 2 || row < 0 || row > 2) return true;

            // Attempting placement from hand
            if (selectedPieceFromHand != null) {
                if (engine.tryPlaceFromHand(selectedPieceFromHand, row, col)) {
                    com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnPlace();
                    com.neongobblers.utils.SoundManager.getInstance(getContext()).playPlace();
                    animatePiecePlacement(row, col);
                    selectedPieceFromHand = null;
                    selectedHandIndex = -1;
                    notifyMoveResult();
                } else {
                    com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnInvalid();
                    com.neongobblers.utils.SoundManager.getInstance(getContext()).playSelect();
                    showFlash(row, col);
                }
                return true;
            }

            // Attempting a move on the board
            if (selectedBoardRow != -1 && selectedBoardCol != -1) {
                if (selectedBoardRow == row && selectedBoardCol == col) {
                    // Tap again to deselect
                    com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnPlace();
                    com.neongobblers.utils.SoundManager.getInstance(getContext()).playSelect();
                    clearSelections();
                } else {
                    Piece topDest = engine.getTopPiece(row, col);
                    boolean isCapture = topDest != null;

                    if (engine.tryMoveOnBoard(selectedBoardRow, selectedBoardCol, row, col)) {
                        if (isCapture) {
                            com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnGobble();
                            com.neongobblers.utils.SoundManager.getInstance(getContext()).playGobble();
                            showCaptureBurst(row, col);
                        } else {
                            com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnPlace();
                            com.neongobblers.utils.SoundManager.getInstance(getContext()).playPlace();
                        }
                        animatePiecePlacement(row, col);
                        selectedBoardRow = -1;
                        selectedBoardCol = -1;
                        notifyMoveResult();
                    } else {
                        // Reselect another piece of ours, OR flash invalid destination
                        Piece top = engine.getTopPiece(row, col);
                        if (top != null && top.getColor() == engine.getCurrentPlayer()) {
                            com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnPlace();
                            com.neongobblers.utils.SoundManager.getInstance(getContext()).playSelect();
                            selectedBoardRow = row;
                            selectedBoardCol = col;
                            invalidate();
                        } else {
                            com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnInvalid();
                            com.neongobblers.utils.SoundManager.getInstance(getContext()).playSelect();
                            showFlash(row, col);
                            clearSelections();
                        }
                    }
                }
                return true;
            }

            // Touching an empty cell / selecting a friendly piece on the board
            Piece top = engine.getTopPiece(row, col);
            if (top != null && top.getColor() == engine.getCurrentPlayer()) {
                com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnPlace();
                com.neongobblers.utils.SoundManager.getInstance(getContext()).playSelect();
                selectedBoardRow = row;
                selectedBoardCol = col;
                invalidate();
            } else {
                clearSelections();
            }
            return true;
        }
        return true;
    }

    private void notifyMoveResult() {
        if (listener != null) {
            listener.onMoveMade();
            GameState state = engine.getGameState();
            if (state == GameState.RED_WINS || state == GameState.BLUE_WINS) {
                winCells = engine.getWinningCells();
                startWinAnimation();
            } else if (state == GameState.DRAW) {
                listener.onDrawDetected();
            }
        }
    }

    public void animatePiecePlacement(int row, int col) {
        animatingPlaceRow = row;
        animatingPlaceCol = col;

        ValueAnimator anim = ValueAnimator.ofFloat(0.3f, 1f);
        anim.setDuration(350);
        anim.setInterpolator(new OvershootInterpolator(2.5f));
        anim.addUpdateListener(a -> {
            placeScale = (float) a.getAnimatedValue();
            // Always invalidate on the UI thread
            post(this::invalidate);
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                animatingPlaceRow = -1;
                animatingPlaceCol = -1;
                post(BoardView.this::invalidate);
            }
        });
        anim.start();
    }

    public void showCaptureBurst(int row, int col) {
        burstParticles.clear();
        Random rnd = new Random();
        float startX = col * cellSize + cellSize / 2f;
        float startY = row * cellSize + cellSize / 2f;
        float maxDist = cellSize * 0.6f;

        for (int i = 0; i < 12; i++) {
            Particle p = new Particle();
            p.startX = startX;
            p.startY = startY;
            p.currentX = startX;
            p.currentY = startY;
            p.angle = (float) (rnd.nextDouble() * 2 * Math.PI);
            p.distance = maxDist * (0.5f + 0.5f * rnd.nextFloat());
            p.radius = dp(3 + rnd.nextFloat() * 4);
            p.alpha = 255;
            burstParticles.add(p);
        }

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(400);
        anim.addUpdateListener(a -> {
            float v = (float) a.getAnimatedValue();
            for (Particle p : burstParticles) {
                p.currentX = p.startX + (float) Math.cos(p.angle) * p.distance * v;
                p.currentY = p.startY + (float) Math.sin(p.angle) * p.distance * v;
                p.alpha = 255 * (1f - v);
            }
            post(this::invalidate);
        });
        anim.start();
    }

    public void startWinAnimation() {
        if (isAnimatingWin) return;
        isAnimatingWin = true;
        winCells = engine.getWinningCells();
        if (winCells == null) {
            Log.w(TAG, "startWinAnimation() called but winCells is null — aborting");
            isAnimatingWin = false;
            return;
        }
        Log.d(TAG, "startWinAnimation() cells=" + winCells[0] + "," + winCells[1] + "," + winCells[2]);

        com.neongobblers.utils.HapticManager.getInstance(getContext()).vibrateOnWin();
        com.neongobblers.utils.SoundManager.getInstance(getContext()).playWin();

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(600);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            winLineProgress = (float) a.getAnimatedValue();
            post(this::invalidate);
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (listener != null && isAnimatingWin && winCells != null) {
                    PieceColor winner = engine.getGameState() == GameState.RED_WINS
                            ? PieceColor.RED : PieceColor.BLUE;
                    listener.onWinDetected(winner, winCells);
                }
            }
        });
        anim.start();
    }

    private void showFlash(int row, int col) {
        flashRow = row;
        flashCol = col;
        ValueAnimator anim = ValueAnimator.ofFloat(60f, 0f);
        anim.setDuration(300);
        anim.addUpdateListener(a -> {
            flashAlpha = (float) a.getAnimatedValue();
            post(this::invalidate);
        });
        anim.start();
    }

    private void drawBackground(Canvas canvas) {
        float centerX = getWidth() / 2f;
        float centerY = getHeight() / 2f;
        float radius = Math.max(getWidth(), getHeight()) / 1.5f;

        RadialGradient bgGradient = new RadialGradient(
                centerX, centerY, radius,
                Color.parseColor("#1a1040"),
                Color.parseColor("#06030f"),
                Shader.TileMode.CLAMP
        );
        Paint bgPaint = new Paint();
        bgPaint.setShader(bgGradient);
        canvas.drawRect(0, 0, getWidth(), getHeight(), bgPaint);
    }

    private void drawGrid(Canvas canvas) {
        for (int i = 0; i <= 3; i++) {
            float pos = i * cellSize;
            canvas.drawLine(0, pos, getWidth(), pos, gridPaint);
            canvas.drawLine(pos, 0, pos, getHeight(), gridPaint);
        }
        
        Paint intersectionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        intersectionPaint.setColor(Color.parseColor("#a78bfa"));
        intersectionPaint.setAlpha(100);
        
        for(int i = 0; i <= 3; i++) {
            for(int j = 0; j <= 3; j++) {
                canvas.drawCircle(j * cellSize, i * cellSize, dp(3), intersectionPaint);
            }
        }
    }

    private void drawPieces(Canvas canvas) {
        if (engine == null) return;
        
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                Piece piece = engine.getTopPiece(row, col);
                if (piece != null) {
                    float cx = col * cellSize + cellSize / 2f;
                    float cy = row * cellSize + cellSize / 2f;
                    
                    if (row == animatingPlaceRow && col == animatingPlaceCol) {
                        canvas.save();
                        canvas.scale(placeScale, placeScale, cx, cy);
                        drawPiece(canvas, piece, cx, cy);
                        canvas.restore();
                    } else {
                        drawPiece(canvas, piece, cx, cy);
                    }
                }
            }
        }
    }

    private void drawPiece(Canvas canvas, Piece piece, float centerX, float centerY) {
        float radiusPx = dp(piece.getRadiusDp());
        
        int[] colors;
        int strokeColor;
        if (piece.getColor() == Piece.PieceColor.RED) {
            colors = new int[]{Color.parseColor("#ff6b6b"), Color.parseColor("#cc1a1a"), Color.parseColor("#7a0000")};
            strokeColor = Color.parseColor("#ff4444");
        } else {
            colors = new int[]{Color.parseColor("#66e0ff"), Color.parseColor("#0099cc"), Color.parseColor("#003c5c")};
            strokeColor = Color.parseColor("#00d4ff");
        }

        RadialGradient gradient = new RadialGradient(
                centerX, centerY, radiusPx,
                colors, null, Shader.TileMode.CLAMP
        );
        piecePaint.setShader(gradient);
        canvas.drawCircle(centerX, centerY, radiusPx, piecePaint);

        glowPaint.setColor(strokeColor);
        glowPaint.setAlpha(25);
        glowPaint.setStrokeWidth(dp(4));
        glowPaint.setMaskFilter(new BlurMaskFilter(radiusPx * 0.4f, BlurMaskFilter.Blur.SOLID));
        canvas.drawCircle(centerX, centerY, radiusPx + dp(16), glowPaint);

        glowPaint.setAlpha(60);
        canvas.drawCircle(centerX, centerY, radiusPx + dp(8), glowPaint);

        strokePaint.setColor(strokeColor);
        strokePaint.setAlpha(180);
        strokePaint.setStrokeWidth(dp(2));
        strokePaint.setMaskFilter(new BlurMaskFilter(radiusPx * 0.4f, BlurMaskFilter.Blur.SOLID));
        canvas.drawCircle(centerX, centerY, radiusPx, strokePaint);
        
        strokePaint.setMaskFilter(null);
        glowPaint.setMaskFilter(null);

        Paint glassHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
        glassHighlight.setColor(Color.WHITE);
        glassHighlight.setAlpha((int) (255 * 0.18f));
        glassHighlight.setStyle(Paint.Style.FILL);
        
        RectF highlightRect = new RectF(
                centerX - radiusPx * 0.4f,
                centerY - radiusPx * 0.7f,
                centerX + radiusPx * 0.4f,
                centerY - radiusPx * 0.1f
        );
        canvas.drawOval(highlightRect, glassHighlight);
    }
    
    private void drawWinLine(Canvas canvas) {
        if (!isAnimatingWin || winCells == null || winCells.length < 3) return;
        
        int r1 = winCells[0] / 3;
        int c1 = winCells[0] % 3;
        int r2 = winCells[2] / 3;
        int c2 = winCells[2] % 3;
        
        float startX = c1 * cellSize + cellSize / 2f;
        float startY = r1 * cellSize + cellSize / 2f;
        float endX = c2 * cellSize + cellSize / 2f;
        float endY = r2 * cellSize + cellSize / 2f;
        
        float currentX = startX + (endX - startX) * winLineProgress;
        float currentY = startY + (endY - startY) * winLineProgress;
        
        canvas.drawLine(startX, startY, currentX, currentY, winLineGlowPaint);
        canvas.drawLine(startX, startY, currentX, currentY, winLinePaint);
    }
    
    private void drawBurst(Canvas canvas) {
        for (Particle p : burstParticles) {
            if (p.alpha > 0) {
                burstPaint.setAlpha((int) p.alpha);
                canvas.drawCircle(p.currentX, p.currentY, p.radius, burstPaint);
            }
        }
    }

    private void drawFlash(Canvas canvas) {
        if (flashRow != -1 && flashCol != -1 && flashAlpha > 0) {
            flashPaint.setAlpha((int) flashAlpha);
            float left = flashCol * cellSize;
            float top = flashRow * cellSize;
            canvas.drawRect(left, top, left + cellSize, top + cellSize, flashPaint);
        }
    }

    private void drawSelectionHighlight(Canvas canvas) {
        if (selectedBoardRow != -1 && selectedBoardCol != -1) {
            float left = selectedBoardCol * cellSize;
            float top = selectedBoardRow * cellSize;
            canvas.drawRect(left, top, left + cellSize, top + cellSize, highlightPaint);
        }
    }

    private float dp(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }

    public void setEngine(@NonNull GameEngine engine) {
        this.engine = engine;
        clearSelections();
        isAnimatingWin = false;
        winCells = null;
        winLineProgress = 0f;
        Log.d(TAG, "setEngine() — engine bound");
        post(this::invalidate);
    }

    public void setSelectedPieceFromHand(@NonNull Piece piece, int handIndex) {
        this.selectedPieceFromHand = piece;
        this.selectedHandIndex = handIndex;
        this.selectedBoardRow = -1;
        this.selectedBoardCol = -1;
        post(this::invalidate);
    }

    public void clearSelections() {
        this.selectedPieceFromHand = null;
        this.selectedHandIndex = -1;
        this.selectedBoardRow = -1;
        this.selectedBoardCol = -1;
        post(this::invalidate);
    }

    public void setBoardListener(@NonNull BoardListener listener) {
        this.listener = listener;
    }
}
