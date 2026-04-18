package com.neongobblers;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.neongobblers.game.AIPlayer;
import com.neongobblers.game.BoardView;
import com.neongobblers.game.GameEngine;
import com.neongobblers.game.Piece;
import com.neongobblers.game.Piece.PieceColor;

import java.util.List;

public class GameActivity extends AppCompatActivity implements BoardView.BoardListener {

    public enum GameMode {
        VS_COMPUTER, LOCAL_1V1
    }

    private GameEngine engine;
    private BoardView boardView;
    private AIPlayer aiPlayer;
    private GameMode currentMode = GameMode.LOCAL_1V1;
    private AIPlayer.Difficulty currentDifficulty = AIPlayer.Difficulty.EASY;

    private SharedPreferences prefs;
    private int redScore;
    private int blueScore;

    private TextView turnIndicatorText;
    private LinearLayout blueHandContainer;
    private LinearLayout redHandContainer;
    private TextView redScoreText;
    private TextView blueScoreText;
    private View winOverlay;
    private TextView winMessageText;
    
    private boolean isAiThinking = false;

    private static final String TAG = "GameActivity";
    private static final String PREFS_NAME = "NeonGobblersPrefs";
    private static final String KEY_RED_SCORE  = "red_score";
    private static final String KEY_BLUE_SCORE = "blue_score";
    private static final String KEY_SOUND_ON   = "sound_on";
    private static final String KEY_HAPTIC_ON  = "haptic_on";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        // Always read the latest scores from prefs so that returning from a
        // previous game session correctly reflects accumulated score totals.
        redScore  = prefs.getInt(KEY_RED_SCORE,  0);
        blueScore = prefs.getInt(KEY_BLUE_SCORE, 0);
        Log.d(TAG, "onCreate() scores restored — RED=" + redScore + " BLUE=" + blueScore);

        // Apply persisted sound/haptic toggle prefs
        boolean soundOn  = prefs.getBoolean(KEY_SOUND_ON,  true);
        boolean hapticOn = prefs.getBoolean(KEY_HAPTIC_ON, true);
        com.neongobblers.utils.SoundManager.getInstance(this).setMuted(!soundOn);
        // HapticManager does not have a mute field yet — see TODO below
        // TODO: add HapticManager.setEnabled(boolean) and wire it here

        Intent intent = getIntent();
        if (intent != null) {
            String modeStr = intent.getStringExtra("GAME_MODE");
            if ("vs_computer".equals(modeStr)) currentMode = GameMode.VS_COMPUTER;
            else if ("local_1v1".equals(modeStr)) currentMode = GameMode.LOCAL_1V1;

            String diffStr = intent.getStringExtra("DIFFICULTY");
            if ("medium".equals(diffStr)) currentDifficulty = AIPlayer.Difficulty.MEDIUM;
            else if ("hard".equals(diffStr)) currentDifficulty = AIPlayer.Difficulty.HARD;
            else currentDifficulty = AIPlayer.Difficulty.EASY;
        }

        aiPlayer = new AIPlayer();
        if (savedInstanceState != null) {
            engine = savedInstanceState.getParcelable("game_engine");
        } else {
            engine = new GameEngine();
            engine.initGame();
        }
        
        // SoundManager is lazily initialised on first getInstance() call; nothing to do here.

        boardView = findViewById(R.id.board_view);
        boardView.setEngine(engine);
        boardView.setBoardListener(this);

        turnIndicatorText = findViewById(R.id.turn_indicator_text);
        blueHandContainer = findViewById(R.id.blue_hand_container);
        redHandContainer = findViewById(R.id.red_hand_container);
        winOverlay = findViewById(R.id.win_overlay);
        winMessageText = findViewById(R.id.win_message_text);
        
        redScoreText = findViewById(R.id.red_score_text);
        blueScoreText = findViewById(R.id.blue_score_text);
        redScoreText.setVisibility(View.VISIBLE);
        blueScoreText.setVisibility(View.VISIBLE);
        updateScoreDisplays();

        Button btnPlayAgain = findViewById(R.id.btn_play_again);
        btnPlayAgain.setOnClickListener(v -> resetGame());

        Button btnMainMenu = findViewById(R.id.btn_main_menu);
        btnMainMenu.setOnClickListener(v -> finish());

        buildDeckUI(PieceColor.BLUE, blueHandContainer);
        buildDeckUI(PieceColor.RED, redHandContainer);
        updateTurnIndicator();

        // If blue goes first (e.g. customized rules in future) and vs AI
        if (currentMode == GameMode.VS_COMPUTER && engine.getCurrentPlayer() == PieceColor.BLUE) {
            Log.d(TAG, "onCreate() — AI goes first, triggering move");
            triggerAiMove();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Back press — show quit confirmation instead of immediately finishing
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void onBackPressed() {
        // If the win overlay is showing, back just goes to main menu naturally
        if (winOverlay.getVisibility() == View.VISIBLE) {
            finish();
            return;
        }
        new AlertDialog.Builder(this, R.style.NeonDialog)
                .setTitle("Quit Game?")
                .setMessage("Your current match progress will be lost.")
                .setPositiveButton("Quit", (dialog, which) -> {
                    Log.d(TAG, "onBackPressed() — user confirmed quit");
                    finish();
                })
                .setNegativeButton("Keep Playing", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        com.neongobblers.utils.SoundManager.getInstance(this).release();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelable("game_engine", engine);
    }

    private void updateScoreDisplays() {
        redScoreText.setText("Score: " + redScore);
        blueScoreText.setText("Score: " + blueScore);
    }

    private void buildDeckUI(PieceColor color, LinearLayout container) {
        container.removeAllViews();
        List<Piece> hand = engine.getHandForPlayer(color);
        for (int i = 0; i < hand.size(); i++) {
            final int index = i;
            Piece piece = hand.get(i);
            PieceSlotView slotView = new PieceSlotView(this, piece);
            slotView.setOnClickListener(v -> {
                com.neongobblers.utils.HapticManager.getInstance(GameActivity.this).vibrateOnPlace();
                com.neongobblers.utils.SoundManager.getInstance(GameActivity.this).playSelect();
                
                if (engine.getCurrentPlayer() != color) return;
                if (currentMode == GameMode.VS_COMPUTER && color == PieceColor.BLUE) return; // Disallow human tapping AI pieces
                if (isAiThinking) return;

                boolean wasSelected = slotView.isPieceSelected;

                // Deselect all other pieces
                for (int j = 0; j < container.getChildCount(); j++) {
                    View child = container.getChildAt(j);
                    if (child instanceof PieceSlotView) {
                        ((PieceSlotView) child).setSelected(false);
                    }
                }
                
                // Also clear selection from the other deck just in case
                LinearLayout otherContainer = color == PieceColor.RED ? blueHandContainer : redHandContainer;
                for (int j = 0; j < otherContainer.getChildCount(); j++) {
                    View child = otherContainer.getChildAt(j);
                    if (child instanceof PieceSlotView) ((PieceSlotView) child).setSelected(false);
                }

                if (wasSelected) {
                    // It was already selected, so deselect it to allow board moves
                    boardView.setSelectedPieceFromHand(null, -1);
                } else {
                    slotView.setSelected(true);
                    boardView.setSelectedPieceFromHand(piece, index);
                }
            });
            container.addView(slotView);
        }
    }

    @Override
    public void onMoveMade() {
        // Refresh both decks to remove played pieces
        buildDeckUI(PieceColor.BLUE, blueHandContainer);
        buildDeckUI(PieceColor.RED, redHandContainer);
        
        updateTurnIndicator();

        if (currentMode == GameMode.VS_COMPUTER 
                && engine.getCurrentPlayer() == PieceColor.BLUE 
                && engine.getGameState() == GameEngine.GameState.IN_PROGRESS) {
            triggerAiMove();
        }
    }

    private void triggerAiMove() {
        isAiThinking = true;
        boardView.setEnabled(false); // disable BoardView touches

        GameEngine engineSnapshot = engine.deepCopy();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            aiPlayer.calculateMoveAsync(engineSnapshot, currentDifficulty, move -> {
                if (move != null) {
                    if (move.type == 0) {
                        // AI places from hand — find matching piece in live engine hand
                        Piece matchingPiece = null;
                        for (Piece p : engine.getHandForPlayer(PieceColor.BLUE)) {
                            if (p.getSize() == move.piece.getSize()) {
                                matchingPiece = p;
                                break;
                            }
                        }
                        if (matchingPiece != null) {
                            if (engine.tryPlaceFromHand(matchingPiece, move.toRow, move.toCol)) {
                                boardView.animatePiecePlacement(move.toRow, move.toCol);
                            }
                        }
                    } else {
                        // AI moves on board
                        Piece topDest = engine.getTopPiece(move.toRow, move.toCol);
                        boolean isCapture = (topDest != null);
                        if (engine.tryMoveOnBoard(move.fromRow, move.fromCol, move.toRow, move.toCol)) {
                            if (isCapture) boardView.showCaptureBurst(move.toRow, move.toCol);
                            boardView.animatePiecePlacement(move.toRow, move.toCol);
                        }
                    }
                }

                // Check game state BEFORE re-enabling anything
                GameEngine.GameState state = engine.getGameState();

                if (state == GameEngine.GameState.IN_PROGRESS) {
                    // Game continues — hand back control to the human
                    boardView.setEnabled(true);
                    isAiThinking = false;
                    // Refresh HUD (deck strips + turn indicator)
                    onMoveMade();
                } else {
                    // Game is over — board stays locked; isAiThinking stays true
                    // to prevent any further human interaction.
                    isAiThinking = false; // allow onBackPressed quit dialog to work
                    onMoveMade();         // refresh HUD (decks / turn indicator)
                    if (state == GameEngine.GameState.BLUE_WINS
                            || state == GameEngine.GameState.RED_WINS) {
                        boardView.startWinAnimation(); // fires onWinDetected → overlay
                    } else if (state == GameEngine.GameState.DRAW) {
                        onDrawDetected();
                    }
                }

            });
        }, 600); // 600ms delay to feel natural
    }

    @Override
    public void onWinDetected(@NonNull PieceColor winner, @NonNull int[] winCells) {
        // Lock board — no more touch input after win
        boardView.setEnabled(false);
        Log.d(TAG, "onWinDetected() — winner=" + winner);

        if (winner == PieceColor.RED) {
            redScore++;
            winMessageText.setText("RED Wins!");
            winMessageText.setTextColor(Color.parseColor("#ff6b6b"));
            prefs.edit().putInt(KEY_RED_SCORE, redScore).apply();
        } else {
            blueScore++;
            winMessageText.setText("BLUE Wins!");
            winMessageText.setTextColor(Color.parseColor("#66e0ff"));
            prefs.edit().putInt(KEY_BLUE_SCORE, blueScore).apply();
        }
        updateScoreDisplays();
        showWinOverlay();
    }

    @Override
    public void onDrawDetected() {
        // Lock board on draw too
        boardView.setEnabled(false);
        Log.d(TAG, "onDrawDetected()");
        winMessageText.setText("Draw!");
        winMessageText.setTextColor(Color.parseColor("#e8d5ff"));
        showWinOverlay();
    }

    private void showWinOverlay() {
        winOverlay.setAlpha(0f);
        winOverlay.setVisibility(View.VISIBLE);
        winOverlay.animate().alpha(1f).setDuration(400).start();
    }

    private void resetGame() {
        winOverlay.setVisibility(View.GONE);
        boardView.setEnabled(true); // Re-enable after win overlay dismissed
        engine.initGame();
        boardView.setEngine(engine);
        buildDeckUI(PieceColor.BLUE, blueHandContainer);
        buildDeckUI(PieceColor.RED, redHandContainer);
        updateTurnIndicator();
        Log.d(TAG, "resetGame() — new match started");

        if (currentMode == GameMode.VS_COMPUTER && engine.getCurrentPlayer() == PieceColor.BLUE) {
            triggerAiMove();
        }
    }

    private void updateTurnIndicator() {
        ValueAnimator fadeOut = ValueAnimator.ofFloat(1f, 0.3f);
        fadeOut.setDuration(100);
        fadeOut.addUpdateListener(anim -> turnIndicatorText.setAlpha((float) anim.getAnimatedValue()));
        
        fadeOut.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (engine.getCurrentPlayer() == PieceColor.RED) {
                    turnIndicatorText.setText("RED'S TURN");
                    turnIndicatorText.setTextColor(Color.parseColor("#ff6b6b"));
                } else {
                    turnIndicatorText.setText("BLUE'S TURN");
                    turnIndicatorText.setTextColor(Color.parseColor("#66e0ff"));
                }
                ValueAnimator fadeIn = ValueAnimator.ofFloat(0.3f, 1f);
                fadeIn.setDuration(100);
                fadeIn.addUpdateListener(anim -> turnIndicatorText.setAlpha((float) anim.getAnimatedValue()));
                fadeIn.start();
            }
        });
        fadeOut.start();
    }

    private float dp(float val) {
        return val * getResources().getDisplayMetrics().density;
    }

    private class PieceSlotView extends View {
        private Piece piece;
        private boolean isPieceSelected = false;

        private Paint piecePaint;
        private Paint glowPaint;
        private Paint strokePaint;

        public PieceSlotView(Context context, Piece piece) {
            super(context);
            this.piece = piece;
            init();
            
            int sizePx = (int) dp(90); 
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(sizePx, sizePx);
            setLayoutParams(params);
        }

        private void init() {
            piecePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            piecePaint.setStyle(Paint.Style.FILL);

            glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            glowPaint.setStyle(Paint.Style.STROKE);

            strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            strokePaint.setStyle(Paint.Style.STROKE);
            
            setLayerType(LAYER_TYPE_SOFTWARE, null);
        }

        public void setSelected(boolean selected) {
            this.isPieceSelected = selected;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            
            float centerX = getWidth() / 2f;
            float centerY = getHeight() / 2f;
            
            float scale = isPieceSelected ? 1.15f : 1.0f;
            float radiusPx = dp(piece.getRadiusDp()) * scale;
            
            int[] colors;
            int strokeColor;
            if (piece.getColor() == PieceColor.RED) {
                colors = new int[]{Color.parseColor("#ff6b6b"), Color.parseColor("#cc1a1a"), Color.parseColor("#7a0000")};
                strokeColor = Color.parseColor("#ff4444");
            } else {
                colors = new int[]{Color.parseColor("#66e0ff"), Color.parseColor("#0099cc"), Color.parseColor("#003c5c")};
                strokeColor = Color.parseColor("#00d4ff");
            }

            if (isPieceSelected) {
                strokeColor = Color.WHITE;
            }

            RadialGradient gradient = new RadialGradient(
                    centerX, centerY, radiusPx,
                    colors, null, Shader.TileMode.CLAMP
            );
            piecePaint.setShader(gradient);
            canvas.drawCircle(centerX, centerY, radiusPx, piecePaint);

            glowPaint.setColor(strokeColor);
            glowPaint.setAlpha(isPieceSelected ? 60 : 25);
            glowPaint.setStrokeWidth(dp(4));
            glowPaint.setMaskFilter(new BlurMaskFilter(radiusPx * 0.4f, BlurMaskFilter.Blur.SOLID));
            canvas.drawCircle(centerX, centerY, radiusPx + dp(16) * scale, glowPaint);

            glowPaint.setAlpha(isPieceSelected ? 100 : 60);
            canvas.drawCircle(centerX, centerY, radiusPx + dp(8) * scale, glowPaint);

            strokePaint.setColor(strokeColor);
            strokePaint.setAlpha(isPieceSelected ? 255 : 180);
            strokePaint.setStrokeWidth(isPieceSelected ? dp(4) : dp(2));
            strokePaint.setMaskFilter(new BlurMaskFilter(radiusPx * 0.4f, BlurMaskFilter.Blur.SOLID));
            canvas.drawCircle(centerX, centerY, radiusPx, strokePaint);
            
            strokePaint.setMaskFilter(null);
            glowPaint.setMaskFilter(null);

            Paint glassHighlight = new Paint(Paint.ANTI_ALIAS_FLAG);
            glassHighlight.setColor(Color.WHITE);
            glassHighlight.setAlpha((int) (255 * (isPieceSelected ? 0.3f : 0.18f)));
            glassHighlight.setStyle(Paint.Style.FILL);
            
            RectF highlightRect = new RectF(
                    centerX - radiusPx * 0.4f,
                    centerY - radiusPx * 0.7f,
                    centerX + radiusPx * 0.4f,
                    centerY - radiusPx * 0.1f
            );
            canvas.drawOval(highlightRect, glassHighlight);
        }
    }
}
