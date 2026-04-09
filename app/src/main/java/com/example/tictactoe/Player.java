package com.example.tictactoe;

public enum Player {
    RED("Red"),
    BLUE("Blue");

    public final String label;

    Player(String label) {
        this.label = label;
    }
}