package com.example.tictactoe;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.tictactoe.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private final GameState game = new GameState();
    private PieceSize selectedSize = null;

    // [player][size] button grid
    private Button[][] buttons; // [0=RED,1=BLUE][0=S,1=M,2=L]

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        buttons = new Button[][] {
                { binding.btnRedSmall,  binding.btnRedMedium,  binding.btnRedLarge  },
                { binding.btnBlueSmall, binding.btnBlueMedium, binding.btnBlueLarge }
        };

        binding.boardView.gameState = game;
        binding.boardView.onCellClicked = this::onCellClicked;

        Player[] players = Player.values();
        PieceSize[] sizes = PieceSize.values();
        for (int pi = 0; pi < players.length; pi++) {
            for (int si = 0; si < sizes.length; si++) {
                final Player p = players[pi];
                final PieceSize s = sizes[si];
                buttons[pi][si].setOnClickListener(v -> onPieceSelected(p, s));
            }
        }

        binding.btnRestart.setOnClickListener(v -> restart());
        updateUI();
    }

    private void onPieceSelected(Player player, PieceSize size) {
        if (game.gameOver || player != game.currentPlayer) return;
        if (!game.canSelect(size)) {
            String msg = (size == PieceSize.LARGE && game.totalMoves < 2)
                    ? "Large pieces are banned at the start!"
                    : "No " + size.label + " pieces left!";
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            return;
        }
        selectedSize = (selectedSize == size) ? null : size;
        updateUI();
    }

    private void onCellClicked(int cell) {
        if (game.gameOver) return;
        if (selectedSize == null) {
            Toast.makeText(this, "Pick a piece first!", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!game.place(cell, selectedSize)) {
            Piece top = game.getTopPiece(cell);
            String msg = (top != null && selectedSize.rank <= top.size.rank)
                    ? "Can't place " + selectedSize.label + " on a " + top.size.label + "!"
                    : "Invalid move!";
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            return;
        }
        selectedSize = null;
        updateUI();
    }

    private void restart() {
        game.reset();
        selectedSize = null;
        updateUI();
    }

    private void updateUI() {
        // Status text
        if (game.winner != null)
            binding.tvStatus.setText("🎉 " + game.winner.label + " Wins!");
        else if (game.gameOver)
            binding.tvStatus.setText("It's a Draw!");
        else if (selectedSize != null)
            binding.tvStatus.setText(game.currentPlayer.label + ": tap a highlighted cell");
        else
            binding.tvStatus.setText(game.currentPlayer.label + "'s turn — pick a piece");

        // Board
        binding.boardView.selectedSize = selectedSize;
        binding.boardView.invalidate();

        // Buttons
        Player[] players = Player.values();
        PieceSize[] sizes = PieceSize.values();
        String[] baseColors = { "#EF5350", "#42A5F5" };

        for (int pi = 0; pi < players.length; pi++) {
            Player player = players[pi];
            boolean isCurrent = (player == game.currentPlayer) && !game.gameOver;
            for (int si = 0; si < sizes.length; si++) {
                PieceSize size = sizes[si];
                Button btn = buttons[pi][si];
                int count = game.getCount(player, size);
                btn.setText(size.label + "\n×" + count);
                btn.setEnabled(isCurrent && game.canSelect(size));
                btn.setAlpha(count == 0 ? 0.3f : isCurrent ? 1.0f : 0.6f);
                String tint = (isCurrent && selectedSize == size) ? "#FFD700" : baseColors[pi];
                btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(tint)));
            }
        }
    }
}