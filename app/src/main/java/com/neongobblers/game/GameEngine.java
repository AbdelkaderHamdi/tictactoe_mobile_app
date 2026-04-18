package com.neongobblers.game;

import android.os.Parcel;
import android.os.Parcelable;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.neongobblers.game.Piece.PieceColor;
import com.neongobblers.game.Piece.PieceSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

/**
 * GameEngine — source-of-truth for all Neon Gobblers game state.
 *
 * Implements {@link Parcelable} so the activity can survive configuration
 * changes (screen rotation etc.) via {@code onSaveInstanceState}.
 *
 * TODO: implement full undo by popping from {@link #moveHistory}.
 * TODO: surface {@link #getMoveHistory()} in a future replay / replay-sharing UI.
 */
public class GameEngine implements Parcelable {

    private static final String TAG = "GameEngine";

    // ─────────────────────────────────────────────────────────────────────────
    // Types
    // ─────────────────────────────────────────────────────────────────────────

    public enum GameState {
        IN_PROGRESS,
        RED_WINS,
        BLUE_WINS,
        DRAW
    }

    /**
     * Lightweight record of a completed move for history / undo support.
     *
     * TODO: wire up to an UndoButton in GameActivity once the UI is ready.
     */
    public static class MoveRecord {
        /** 0 = from hand, 1 = on-board move */
        public final int type;
        @Nullable public final Piece piece;   // only for type==0
        public final int fromRow, fromCol;    // only for type==1
        public final int toRow, toCol;
        public final PieceColor player;

        public MoveRecord(int type, @Nullable Piece piece,
                          int fromRow, int fromCol, int toRow, int toCol,
                          @NonNull PieceColor player) {
            this.type = type;
            this.piece = piece;
            this.fromRow = fromRow;
            this.fromCol = fromCol;
            this.toRow = toRow;
            this.toCol = toCol;
            this.player = player;
        }

        @NonNull
        @Override
        public String toString() {
            if (type == 0) {
                return player + " placed " + piece + " → (" + toRow + "," + toCol + ")";
            }
            return player + " moved (" + fromRow + "," + fromCol + ") → (" + toRow + "," + toCol + ")";
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // State
    // ─────────────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private Stack<Piece>[][] board = new Stack[3][3];
    private List<Piece> redHand;
    private List<Piece> blueHand;
    private PieceColor currentPlayer;
    private GameState currentGameState;
    @Nullable private int[] winningCells;

    /** Ordered log of every move made this game. Never null, may be empty. */
    private final List<MoveRecord> moveHistory = new ArrayList<>();

    // ─────────────────────────────────────────────────────────────────────────
    // Construction
    // ─────────────────────────────────────────────────────────────────────────

    public GameEngine() {
        initGame();
    }

    /**
     * Resets the full game state — board, hands, current player, and history.
     */
    @SuppressWarnings("unchecked")
    public void initGame() {
        board = new Stack[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                board[i][j] = new Stack<>();
            }
        }
        redHand = createStartingHand(PieceColor.RED);
        blueHand = createStartingHand(PieceColor.BLUE);
        currentPlayer = PieceColor.RED;
        currentGameState = GameState.IN_PROGRESS;
        winningCells = null;
        moveHistory.clear();
        Log.d(TAG, "initGame() — game reset, RED goes first");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Moves
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Attempts to place a piece from the current player's hand onto the board.
     *
     * @param piece the piece to place (must be in the player's hand)
     * @param row   destination row [0-2]
     * @param col   destination column [0-2]
     * @return {@code true} if the placement was accepted
     */
    public boolean tryPlaceFromHand(@NonNull Piece piece, int row, int col) {
        if (currentGameState != GameState.IN_PROGRESS) {
            Log.d(TAG, "tryPlaceFromHand() rejected — game not in progress");
            return false;
        }

        List<Piece> currentHand = getHandForPlayer(currentPlayer);
        if (!currentHand.contains(piece)) {
            Log.d(TAG, "tryPlaceFromHand() rejected — piece not in hand: " + piece);
            return false;
        }

        Stack<Piece> targetCell = board[row][col];
        Piece topPiece = targetCell.isEmpty() ? null : targetCell.peek();

        if (piece.canGobble(topPiece)) {
            currentHand.remove(piece);
            targetCell.push(piece);
            moveHistory.add(new MoveRecord(0, piece, -1, -1, row, col, currentPlayer));
            Log.d(TAG, "tryPlaceFromHand() success: " + piece + " → (" + row + "," + col + ") by " + currentPlayer);

            currentGameState = checkWinner();
            if (currentGameState == GameState.IN_PROGRESS) {
                switchPlayer();
            } else {
                Log.d(TAG, "Game over after placement: " + currentGameState);
            }
            return true;
        }

        Log.d(TAG, "tryPlaceFromHand() rejected — cannot gobble top piece: " + topPiece);
        return false;
    }

    /**
     * Attempts to move the top piece from one board cell to another.
     *
     * @param fromRow source row
     * @param fromCol source column
     * @param toRow   destination row
     * @param toCol   destination column
     * @return {@code true} if the move was accepted
     */
    public boolean tryMoveOnBoard(int fromRow, int fromCol, int toRow, int toCol) {
        if (currentGameState != GameState.IN_PROGRESS) return false;
        if (fromRow == toRow && fromCol == toCol) return false;

        Stack<Piece> sourceCell = board[fromRow][fromCol];
        if (sourceCell.isEmpty()) return false;

        Piece pieceToMove = sourceCell.peek();
        if (pieceToMove.getColor() != currentPlayer) {
            Log.d(TAG, "tryMoveOnBoard() rejected — piece belongs to opponent");
            return false;
        }

        Stack<Piece> targetCell = board[toRow][toCol];
        Piece targetTop = targetCell.isEmpty() ? null : targetCell.peek();

        if (pieceToMove.canGobble(targetTop)) {
            // Safety check: would lifting this piece instantly expose an opponent win?
            // We temporarily remove the piece to test, then restore if dangerous.
            sourceCell.pop();
            GameState exposedState = checkWinner();
            boolean exposesOpponentWin =
                    (currentPlayer == PieceColor.RED  && exposedState == GameState.BLUE_WINS) ||
                    (currentPlayer == PieceColor.BLUE && exposedState == GameState.RED_WINS);
            if (exposesOpponentWin) {
                // Restore piece — move is illegal
                sourceCell.push(pieceToMove);
                checkWinner(); // restore winningCells to correct value
                Log.d(TAG, "tryMoveOnBoard() rejected — would expose opponent win");
                return false;
            }
            // Commit the move
            targetCell.push(pieceToMove);
            moveHistory.add(new MoveRecord(1, null, fromRow, fromCol, toRow, toCol, currentPlayer));
            Log.d(TAG, "tryMoveOnBoard() success: (" + fromRow + "," + fromCol + ") → ("
                    + toRow + "," + toCol + ") by " + currentPlayer);

            currentGameState = checkWinner();
            if (currentGameState == GameState.IN_PROGRESS) {
                switchPlayer();
            } else {
                Log.d(TAG, "Game over after board move: " + currentGameState);
            }
            return true;
        }

        Log.d(TAG, "tryMoveOnBoard() rejected — cannot gobble destination top: " + targetTop);
        return false;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Win check
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Checks all 8 possible lines for a winner.
     *
     * If both colours complete a line simultaneously (piece move exposes a hidden
     * piece), returns {@link GameState#DRAW}.
     *
     * Side-effect: sets {@link #winningCells} to the first winning line found.
     */
    @NonNull
    public GameState checkWinner() {
        boolean redWins = false;
        boolean blueWins = false;
        winningCells = null;

        int[][] lines = {
            {0, 0, 0, 1, 0, 2}, {1, 0, 1, 1, 1, 2}, {2, 0, 2, 1, 2, 2},
            {0, 0, 1, 0, 2, 0}, {0, 1, 1, 1, 2, 1}, {0, 2, 1, 2, 2, 2},
            {0, 0, 1, 1, 2, 2}, {0, 2, 1, 1, 2, 0}
        };

        for (int[] line : lines) {
            Piece p1 = getTopPiece(line[0], line[1]);
            Piece p2 = getTopPiece(line[2], line[3]);
            Piece p3 = getTopPiece(line[4], line[5]);

            if (p1 != null && p2 != null && p3 != null
                    && p1.getColor() == p2.getColor()
                    && p2.getColor() == p3.getColor()) {

                if (p1.getColor() == PieceColor.RED) redWins = true;
                else blueWins = true;

                if (winningCells == null) {
                    winningCells = new int[]{
                        line[0] * 3 + line[1],
                        line[2] * 3 + line[3],
                        line[4] * 3 + line[5]
                    };
                }
            }
        }

        if (redWins && blueWins) return GameState.DRAW;
        if (redWins)  return GameState.RED_WINS;
        if (blueWins) return GameState.BLUE_WINS;

        // If no line is complete but all 9 cells are occupied, the game is a draw.
        // (A cell is "occupied" when its stack is non-empty — hidden pieces still count.)
        boolean boardFull = true;
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (board[i][j].isEmpty()) {
                    boardFull = false;
                    break;
                }
            }
            if (!boardFull) break;
        }
        if (boardFull) {
            Log.d(TAG, "checkWinner() — board full with no winner: DRAW");
            return GameState.DRAW;
        }

        return GameState.IN_PROGRESS;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Deep copy (for minimax simulation in AIPlayer)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns a structurally independent copy of this engine.
     *
     * Used by {@link AIPlayer} to simulate future board states during minimax
     * without mutating the live engine.  Move history is intentionally NOT
     * copied — it belongs to the real game only.
     */
    @NonNull
    @SuppressWarnings("unchecked")
    public GameEngine deepCopy() {
        GameEngine copy = new GameEngine();

        // Board
        copy.board = new Stack[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                copy.board[i][j] = new Stack<>();
                // Iterate bottom→top to preserve stack order
                for (Piece p : board[i][j]) {
                    copy.board[i][j].push(new Piece(p.getSize(), p.getColor()));
                }
            }
        }

        // Hands
        copy.redHand = new ArrayList<>();
        for (Piece p : redHand)  copy.redHand.add(new Piece(p.getSize(), p.getColor()));

        copy.blueHand = new ArrayList<>();
        for (Piece p : blueHand) copy.blueHand.add(new Piece(p.getSize(), p.getColor()));

        copy.currentPlayer  = this.currentPlayer;
        copy.currentGameState = this.currentGameState;
        copy.winningCells   = this.winningCells == null ? null : this.winningCells.clone();

        Log.d(TAG, "deepCopy() produced simulation engine for " + currentPlayer);
        return copy;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Queries
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Returns whether moving from the given cell would expose an opponent win.
     * Used by AI for defensive pruning.
     */
    public boolean wouldExposeOpponentWin(int fromRow, int fromCol) {
        Stack<Piece> cell = board[fromRow][fromCol];
        if (cell.isEmpty()) return false;

        Piece popped = cell.pop();
        GameState testState = checkWinner();
        boolean exposed = (currentPlayer == PieceColor.RED && testState == GameState.BLUE_WINS)
                       || (currentPlayer == PieceColor.BLUE && testState == GameState.RED_WINS);
        cell.push(popped);
        checkWinner(); // restore winningCells
        return exposed;
    }

    @Nullable
    public Piece getTopPiece(int row, int col) {
        if (board[row][col].isEmpty()) return null;
        return board[row][col].peek();
    }

    @NonNull
    public List<Piece> getHandForPlayer(@NonNull PieceColor color) {
        return color == PieceColor.RED ? redHand : blueHand;
    }

    @NonNull
    public PieceColor getCurrentPlayer() {
        return currentPlayer;
    }

    public void switchPlayer() {
        currentPlayer = (currentPlayer == PieceColor.RED) ? PieceColor.BLUE : PieceColor.RED;
        Log.d(TAG, "switchPlayer() — now " + currentPlayer + "'s turn");
    }

    /**
     * Forces the current player without toggling. Used ONLY by AIPlayer simulation.
     * Do not call this from game logic — use {@link #switchPlayer()} instead.
     *
     * @param color the player whose turn it should be in the simulation copy
     */
    public void setCurrentPlayerForSimulation(@NonNull PieceColor color) {
        this.currentPlayer = color;
    }

    @Nullable
    public int[] getWinningCells() {
        return winningCells;
    }

    @NonNull
    public GameState getGameState() {
        return currentGameState;
    }

    /**
     * Returns an unmodifiable view of the move history for this game session.
     * Useful for replays and implementing undo.
     *
     * TODO: create undo() method that reverses the last {@link MoveRecord}.
     */
    @NonNull
    public List<MoveRecord> getMoveHistory() {
        return java.util.Collections.unmodifiableList(moveHistory);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    @NonNull
    private List<Piece> createStartingHand(@NonNull PieceColor color) {
        List<Piece> hand = new ArrayList<>();
        for (int i = 0; i < 3; i++) hand.add(new Piece(PieceSize.SMALL,  color));
        for (int i = 0; i < 2; i++) hand.add(new Piece(PieceSize.MEDIUM, color));
        hand.add(new Piece(PieceSize.LARGE, color));
        return hand;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Parcelable
    // ─────────────────────────────────────────────────────────────────────────

    protected GameEngine(@NonNull Parcel in) {
        board = new Stack[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                board[i][j] = new Stack<>();
                int size = in.readInt();
                for (int k = 0; k < size; k++) {
                    board[i][j].push(in.readParcelable(Piece.class.getClassLoader()));
                }
            }
        }
        redHand = in.createTypedArrayList(Piece.CREATOR);
        blueHand = in.createTypedArrayList(Piece.CREATOR);
        currentPlayer = PieceColor.valueOf(in.readString());
        currentGameState = GameState.valueOf(in.readString());
        winningCells = in.createIntArray();
        // moveHistory is transient — not persisted across process boundary
    }

    @Override
    public void writeToParcel(@NonNull Parcel dest, int flags) {
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                dest.writeInt(board[i][j].size());
                for (Piece p : board[i][j]) dest.writeParcelable(p, flags);
            }
        }
        dest.writeTypedList(redHand);
        dest.writeTypedList(blueHand);
        dest.writeString(currentPlayer.name());
        dest.writeString(currentGameState.name());
        dest.writeIntArray(winningCells);
    }

    @Override
    public int describeContents() { return 0; }

    public static final Creator<GameEngine> CREATOR = new Creator<GameEngine>() {
        @Override
        public GameEngine createFromParcel(@NonNull Parcel in) { return new GameEngine(in); }

        @Override
        public GameEngine[] newArray(int size) { return new GameEngine[size]; }
    };
}
