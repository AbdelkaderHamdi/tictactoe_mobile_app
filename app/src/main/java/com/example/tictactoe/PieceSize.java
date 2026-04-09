package com.example.tictactoe;

public enum PieceSize {
    SMALL(1, "S"),
    MEDIUM(2, "M"),
    LARGE(3, "L");

    public final int rank;
    public final String label;

    PieceSize(int rank, String label) {
        this.rank = rank;
        this.label = label;
    }
}