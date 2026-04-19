package com.neongobblers.game;

import android.os.Handler;
import android.os.Looper;

import com.neongobblers.game.GameEngine.GameState;
import com.neongobblers.game.Piece.PieceColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AIPlayer {

    public enum Difficulty {
        EASY,
        MEDIUM,
        HARD
    }

    public static class Move {
        public int type; // 0 = from hand, 1 = on-board move
        public Piece piece; // for hand
        public int fromRow;
        public int fromCol;
        public int toRow;
        public int toCol;

        public Move(Piece piece, int toRow, int toCol) {
            this.type = 0;
            this.piece = piece;
            this.toRow = toRow;
            this.toCol = toCol;
            this.fromRow = -1;
            this.fromCol = -1;
        }

        public Move(int fromRow, int fromCol, int toRow, int toCol) {
            this.type = 1;
            this.fromRow = fromRow;
            this.fromCol = fromCol;
            this.toRow = toRow;
            this.toCol = toCol;
            this.piece = null;
        }
    }

    public interface OnMoveReady {
        void onMoveCalculated(Move move);
    }

    /**
     * Spawns a background thread to calculate the best move, returning the result
     * to the main UI thread via standard Android Handlers.
     */
    public void calculateMoveAsync(final GameEngine engine, final Difficulty difficulty, final OnMoveReady callback) {
        new Thread(() -> {
            Move bestMove = getBestMove(engine, difficulty);
            new Handler(Looper.getMainLooper()).post(() -> callback.onMoveCalculated(bestMove));
        }).start();
    }

    public Move getBestMove(GameEngine engine, Difficulty difficulty) {
        if (engine.getGameState() != GameState.IN_PROGRESS) return null;

        PieceColor aiColor = PieceColor.BLUE;
        List<Move> validMoves = getAllValidMoves(engine, aiColor);
        if (validMoves.isEmpty()) return null;

        if (difficulty == Difficulty.EASY) {
            // Pick a totally random valid move
            Collections.shuffle(validMoves);
            return validMoves.get(0);

        } else if (difficulty == Difficulty.MEDIUM) {
            // 1) Take an immediate win if we have one
            for (Move move : validMoves) {
                GameEngine sim = cloneEngine(engine);
                if (!applyMove(sim, move)) continue;
                if (sim.getGameState() == GameState.BLUE_WINS) {
                    return move;
                }
            }

            // 2) Block the opponent if they have an immediate win
            PieceColor humanColor = PieceColor.RED;
            List<Move> humanMoves = getAllValidMoves(engine, humanColor);
            boolean opponentHasWinningMove = false;

            for (Move oppMove : humanMoves) {
                GameEngine sim = cloneEngine(engine);
                // Set the clone's turn to RED so tryPlaceFromHand/tryMoveOnBoard
                // correctly validates and applies the human move
                sim.setCurrentPlayerForSimulation(humanColor);
                if (!applyMove(sim, oppMove)) continue;
                if (sim.getGameState() == GameState.RED_WINS) {
                    opponentHasWinningMove = true;
                    break;
                }
            }

            if (opponentHasWinningMove) {
                Collections.shuffle(validMoves);
                for (Move move : validMoves) {
                    GameEngine sim = cloneEngine(engine);
                    if (!applyMove(sim, move)) continue; // This makes it Human's turn next in the sim
                    
                    boolean stillCanWin = false;
                    List<Move> nextHumanMoves = getAllValidMoves(sim, humanColor);
                    for (Move nextOppMove : nextHumanMoves) {
                        GameEngine sim2 = cloneEngine(sim);
                        if (!applyMove(sim2, nextOppMove)) continue;
                        if (sim2.getGameState() == GameState.RED_WINS) {
                            stillCanWin = true;
                            break;
                        }
                    }
                    if (!stillCanWin) {
                        return move;
                    }
                }
            }

            // 3) Random valid move
            Collections.shuffle(validMoves);
            return validMoves.get(0);

        } else {
            // HARD: Minimax with alpha-beta pruning
            int bestScore = Integer.MIN_VALUE;
            Move bestMove = null;
            
            Collections.shuffle(validMoves);

            for (Move move : validMoves) {
                GameEngine sim = cloneEngine(engine);
                if (!applyMove(sim, move)) continue;

                int score = minimax(sim, 0, Integer.MIN_VALUE, Integer.MAX_VALUE, false);
                if (score > bestScore || bestMove == null) {
                    bestScore = score;
                    bestMove = move;
                }
            }

            return bestMove != null ? bestMove : validMoves.get(0);
        }
    }

    public List<Move> getAllValidMoves(GameEngine engine, PieceColor color) {
        List<Move> moves = new ArrayList<>();
        List<Piece> hand = engine.getHandForPlayer(color);
        
        // Minor optimization: prevent repeating exact same moves from the hand
        boolean triedSmall = false, triedMed = false, triedLarge = false;

        for (Piece p : hand) {
            if (p.getSize() == Piece.PieceSize.SMALL && triedSmall) continue;
            if (p.getSize() == Piece.PieceSize.MEDIUM && triedMed) continue;
            if (p.getSize() == Piece.PieceSize.LARGE && triedLarge) continue;

            if (p.getSize() == Piece.PieceSize.SMALL) triedSmall = true;
            if (p.getSize() == Piece.PieceSize.MEDIUM) triedMed = true;
            if (p.getSize() == Piece.PieceSize.LARGE) triedLarge = true;

            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    Piece top = engine.getTopPiece(r, c);
                    if (p.canGobble(top)) {
                        moves.add(new Move(p, r, c));
                    }
                }
            }
        }

        // On-board moves
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                Piece top = engine.getTopPiece(r, c);
                if (top != null && top.getColor() == color) {
                    for (int tr = 0; tr < 3; tr++) {
                        for (int tc = 0; tc < 3; tc++) {
                            if (r == tr && c == tc) continue;

                            Piece targetTop = engine.getTopPiece(tr, tc);
                            if (top.canGobble(targetTop)) {
                                moves.add(new Move(r, c, tr, tc));
                            }
                        }
                    }
                }
            }
        }

        return moves;
    }

    public int minimax(GameEngine engine, int depth, int alpha, int beta, boolean isMaximizing) {
        GameState state = engine.getGameState();

        // 2) Evaluate positions with depth penalty to encourage faster wins
        if (state == GameState.BLUE_WINS) return 10 - depth;
        if (state == GameState.RED_WINS) return -10 + depth;
        if (state == GameState.DRAW) return 0;

        // Depth limit constraints memory and computation time on mobile devices
        if (depth >= 2) {
            return 0; // Evaluate as neutral
        }

        PieceColor currColor = engine.getCurrentPlayer();
        List<Move> validMoves = getAllValidMoves(engine, currColor);

        if (isMaximizing) { // AI's turn
            int maxEval = Integer.MIN_VALUE;
            for (Move move : validMoves) {
                GameEngine sim = cloneEngine(engine);
                if (!applyMove(sim, move)) continue;

                int eval = minimax(sim, depth + 1, alpha, beta, false);
                maxEval = Math.max(maxEval, eval);
                alpha = Math.max(alpha, eval);
                if (beta <= alpha) break; // Pruning
            }
            return maxEval == Integer.MIN_VALUE ? 0 : maxEval;
            
        } else { // Human's turn
            int minEval = Integer.MAX_VALUE;
            for (Move move : validMoves) {
                GameEngine sim = cloneEngine(engine);
                if (!applyMove(sim, move)) continue;

                int eval = minimax(sim, depth + 1, alpha, beta, true);
                minEval = Math.min(minEval, eval);
                beta = Math.min(beta, eval);
                if (beta <= alpha) break; // Pruning
            }
            return minEval == Integer.MAX_VALUE ? 0 : minEval;
        }
    }

    private boolean applyMove(GameEngine engine, Move move) {
        if (move.type == 0) {
            Piece matchingPiece = null;
            // Sniff out matching piece reference in engine clone's hand
            for (Piece p : engine.getHandForPlayer(engine.getCurrentPlayer())) {
                if (p.getSize() == move.piece.getSize() && p.getColor() == move.piece.getColor()) {
                    matchingPiece = p;
                    break;
                }
            }
            if (matchingPiece != null) {
                return engine.tryPlaceFromHand(matchingPiece, move.toRow, move.toCol);
            }
            return false;
        } else {
            return engine.tryMoveOnBoard(move.fromRow, move.fromCol, move.toRow, move.toCol);
        }
    }

    /**
     * Delegates to {@link GameEngine#deepCopy()} instead of using brittle reflection.
     * Kept for backward compatibility with existing call-sites in this class.
     */
    public GameEngine cloneEngine(GameEngine engine) {
        return engine.deepCopy();
    }
}
