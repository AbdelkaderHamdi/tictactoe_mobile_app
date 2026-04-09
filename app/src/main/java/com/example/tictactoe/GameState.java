package com.example.tictactoe;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

public class GameState {

    @SuppressWarnings("unchecked")
    public final Deque<Piece>[] board = new ArrayDeque[9];

    private final Map<Player, Map<PieceSize, Integer>> hands = new HashMap<>();

    public Player currentPlayer = Player.RED;
    public Player winner = null;
    public boolean gameOver = false;
    public int totalMoves = 0;

    private static final int[][] WIN_LINES = {
            {0,1,2},{3,4,5},{6,7,8},
            {0,3,6},{1,4,7},{2,5,8},
            {0,4,8},{2,4,6}
    };

    public GameState() {
        for (int i = 0; i < 9; i++) board[i] = new ArrayDeque<>();
        initHands();
    }

    private void initHands() {
        for (Player p : Player.values()) {
            Map<PieceSize, Integer> m = new HashMap<>();
            m.put(PieceSize.SMALL,  3);
            m.put(PieceSize.MEDIUM, 3);
            m.put(PieceSize.LARGE,  3);
            hands.put(p, m);
        }
    }

    public Piece getTopPiece(int cell) {
        return board[cell].isEmpty() ? null : board[cell].peekLast();
    }

    public int getCount(Player player, PieceSize size) {
        return hands.get(player).get(size);
    }

    public boolean canSelect(PieceSize size) {
        if (gameOver) return false;
        if (size == PieceSize.LARGE && totalMoves < 2) return false;
        return getCount(currentPlayer, size) > 0;
    }

    public boolean canPlace(int cell, PieceSize size) {
        if (!canSelect(size)) return false;
        Piece top = getTopPiece(cell);
        return top == null || size.rank > top.size.rank;
    }

    public boolean place(int cell, PieceSize size) {
        if (!canPlace(cell, size)) return false;

        board[cell].addLast(new Piece(currentPlayer, size));
        hands.get(currentPlayer).put(size, getCount(currentPlayer, size) - 1);
        totalMoves++;

        winner = checkWinner();
        Player next = (currentPlayer == Player.RED) ? Player.BLUE : Player.RED;
        gameOver = winner != null || !hasMoves(next);

        if (!gameOver) currentPlayer = next;
        return true;
    }

    private Player checkWinner() {
        for (int[] line : WIN_LINES) {
            Piece a = getTopPiece(line[0]);
            Piece b = getTopPiece(line[1]);
            Piece c = getTopPiece(line[2]);
            if (a != null && b != null && c != null) {
                if (a.player == b.player && b.player == c.player) return a.player;
            }
        }
        return null;
    }

    private boolean hasMoves(Player player) {
        for (PieceSize size : PieceSize.values()) {
            if (getCount(player, size) == 0) continue;
            if (size == PieceSize.LARGE && totalMoves < 2) continue;
            for (int i = 0; i < 9; i++) {
                Piece top = getTopPiece(i);
                if (top == null || size.rank > top.size.rank) return true;
            }
        }
        return false;
    }

    public void reset() {
        for (int i = 0; i < 9; i++) board[i].clear();
        initHands();
        currentPlayer = Player.RED;
        winner   = null;
        gameOver = false;
        totalMoves = 0;
    }
}