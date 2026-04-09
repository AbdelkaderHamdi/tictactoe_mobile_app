package com.example.tictactoe;

public class Piece {
    public final Player player;
    public final PieceSize size;

    public Piece(Player player, PieceSize size) {
        this.player = player;
        this.size = size;
    }
}