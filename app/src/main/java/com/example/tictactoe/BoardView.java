package com.example.tictactoe;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class BoardView extends View {

    public interface OnCellClickedListener {
        void onCellClicked(int cell);
    }

    public GameState gameState;
    public PieceSize selectedSize;
    public OnCellClickedListener onCellClicked;

    private float cellSize;

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint redFill   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blueFill  = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint= new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint winPaint  = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        linePaint.setColor(Color.parseColor("#FFD700"));
        linePaint.setStrokeWidth(10f);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);

        redFill.setColor(Color.parseColor("#EF5350"));
        redFill.setStyle(Paint.Style.FILL);

        blueFill.setColor(Color.parseColor("#42A5F5"));
        blueFill.setStyle(Paint.Style.FILL);

        hintPaint.setColor(Color.parseColor("#33FFFFFF"));
        hintPaint.setStyle(Paint.Style.FILL);

        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.DEFAULT_BOLD);

        winPaint.setStrokeWidth(16f);
        winPaint.setStyle(Paint.Style.STROKE);
        winPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int s = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        cellSize = w / 3f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (gameState == null) return;
        drawHints(canvas);
        drawGrid(canvas);
        drawPieces(canvas);
        drawWinLine(canvas);
    }

    private void drawHints(Canvas canvas) {
        if (selectedSize == null) return;
        for (int i = 0; i < 9; i++) {
            if (gameState.canPlace(i, selectedSize)) {
                canvas.drawRect(
                        (i % 3) * cellSize,
                        (i / 3) * cellSize,
                        (i % 3) * cellSize + cellSize,
                        (i / 3) * cellSize + cellSize,
                        hintPaint
                );
            }
        }
    }

    private void drawGrid(Canvas canvas) {
        for (int i = 1; i <= 2; i++) {
            canvas.drawLine(i * cellSize, 0, i * cellSize, getHeight(), linePaint);
            canvas.drawLine(0, i * cellSize, getWidth(), i * cellSize, linePaint);
        }
    }

    private void drawPieces(Canvas canvas) {
        for (int i = 0; i < 9; i++) {
            Piece piece = gameState.getTopPiece(i);
            if (piece == null) continue;
            float cx = (i % 3) * cellSize + cellSize / 2f;
            float cy = (i / 3) * cellSize + cellSize / 2f;
            float r;
            switch (piece.size) {
                case SMALL:  r = cellSize * 0.20f; break;
                case MEDIUM: r = cellSize * 0.31f; break;
                default:     r = cellSize * 0.42f; break;
            }
            canvas.drawCircle(cx, cy, r, piece.player == Player.RED ? redFill : blueFill);
            labelPaint.setTextSize(r * 0.85f);
            canvas.drawText(piece.size.label, cx, cy + labelPaint.getTextSize() * 0.38f, labelPaint);
        }
    }

    private void drawWinLine(Canvas canvas) {
        if (gameState.winner == null) return;
        winPaint.setColor(gameState.winner == Player.RED
                ? Color.parseColor("#EF5350") : Color.parseColor("#42A5F5"));
        int[][] lines = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for (int[] line : lines) {
            boolean win = true;
            for (int idx : line) {
                Piece p = gameState.getTopPiece(idx);
                if (p == null || p.player != gameState.winner) { win = false; break; }
            }
            if (win) {
                canvas.drawLine(
                        (line[0] % 3) * cellSize + cellSize / 2f,
                        (line[0] / 3) * cellSize + cellSize / 2f,
                        (line[2] % 3) * cellSize + cellSize / 2f,
                        (line[2] / 3) * cellSize + cellSize / 2f,
                        winPaint
                );
                break;
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP && onCellClicked != null) {
            int col = Math.min((int)(e.getX() / cellSize), 2);
            int row = Math.min((int)(e.getY() / cellSize), 2);
            onCellClicked.onCellClicked(row * 3 + col);
        }
        return true;
    }
}