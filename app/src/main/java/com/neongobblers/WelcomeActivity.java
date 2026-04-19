package com.neongobblers;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/**
 * WelcomeActivity — the main menu / launcher screen of Neon Gobblers.
 *
 * Responsibilities:
 *  - Display the four game-mode buttons with neon-border styling.
 *  - Show the difficulty selection overlay when "vs Computer" is chosen.
 *  - Host a settings icon (⚙) that opens a sound/haptic/score dialog.
 *  - Read and persist user preferences via SharedPreferences.
 *
 * TODO: animate the hero orbs on the welcome screen.
 * TODO: add a persistent high-score display below the mode buttons.
 */
public class WelcomeActivity extends AppCompatActivity {

    private static final String TAG       = "WelcomeActivity";
    private static final String PREFS_NAME  = "NeonGobblersPrefs";
    private static final String KEY_RED_SCORE  = "red_score";
    private static final String KEY_BLUE_SCORE = "blue_score";
    private static final String KEY_SOUND_ON   = "sound_on";
    private static final String KEY_HAPTIC_ON  = "haptic_on";

    private View root;
    private View difficultyOverlay;
    private SharedPreferences prefs;

    // ─────────────────────────────────────────────────────────────────────────
    // Lifecycle
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        root              = findViewById(R.id.welcome_root);
        difficultyOverlay = findViewById(R.id.difficulty_overlay);

        // Apply persisted audio/haptic prefs on every launch
        applyAudioPrefs();

        // Fade-in entrance
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(500).start();

        // ── Settings button ────────────────────────────────────────────────
        // TODO: add an ImageButton with id="btn_settings" to activity_welcome.xml
        //       and replace the cast below with the real view.
        View btnSettings = findViewById(R.id.btn_settings);
        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> showSettingsDialog());
        } else {
            Log.w(TAG, "btn_settings not found in layout — settings dialog unreachable until layout is updated");
        }

        // ── Mode buttons ────────────────────────────────────────────────────
        LinearLayout btnVsComputer = findViewById(R.id.btn_vs_computer);
        LinearLayout btnLocal1v1   = findViewById(R.id.btn_local_1v1);
        LinearLayout btnHowToPlay  = findViewById(R.id.btn_how_to_play);

        setupModeButton(btnVsComputer, "#7c3aed");
        setupModeButton(btnLocal1v1,   "#0ea5e9");
        setupModeButton(btnHowToPlay,  "#14b8a6");

        btnVsComputer.setOnClickListener(v -> difficultyOverlay.setVisibility(View.VISIBLE));
        btnLocal1v1  .setOnClickListener(v -> launchGame("local_1v1",   null));
        btnHowToPlay .setOnClickListener(v -> {
            startActivity(new Intent(this, HowToPlayActivity.class));
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });

        // ── Difficulty overlay ───────────────────────────────────────────────
        findViewById(R.id.btn_diff_easy)  .setOnClickListener(v -> launchGame("vs_computer", "easy"));
        findViewById(R.id.btn_diff_medium).setOnClickListener(v -> launchGame("vs_computer", "medium"));
        findViewById(R.id.btn_diff_hard)  .setOnClickListener(v -> launchGame("vs_computer", "hard"));
        findViewById(R.id.btn_diff_cancel).setOnClickListener(v -> difficultyOverlay.setVisibility(View.GONE));
    }

    @Override
    public void onBackPressed() {
        if (difficultyOverlay.getVisibility() == View.VISIBLE) {
            difficultyOverlay.setVisibility(View.GONE);
        } else {
            super.onBackPressed();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Settings dialog
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Show the in-game settings overlay with:
     *  - Sound on/off toggle
     *  - Haptic on/off toggle
     *  - Clear all scores button
     *
     * TODO: replace Switch widgets with MaterialSwitch once MDC is up-to-date.
     */
    private void showSettingsDialog() {
        Log.d(TAG, "showSettingsDialog()");

        boolean soundOn  = prefs.getBoolean(KEY_SOUND_ON,  true);
        boolean hapticOn = prefs.getBoolean(KEY_HAPTIC_ON, true);

        // Build a simple custom view inline; replace with an inflated layout
        // (R.layout.dialog_settings) for richer UI if desired.
        // TODO: create res/layout/dialog_settings.xml for a proper neon-styled dialog.
        final boolean[] soundRef  = {soundOn};
        final boolean[] hapticRef = {hapticOn};

        CharSequence[] items = {"🔊  Sound effects", "📳  Haptic feedback", "🗑  Clear all scores"};
        boolean[]      checked = {soundOn, hapticOn, false};

        new AlertDialog.Builder(this, R.style.NeonDialog)
                .setTitle("Settings")
                .setMultiChoiceItems(items, checked, (dialog, which, isChecked) -> {
                    if (which == 0) soundRef[0]  = isChecked;
                    if (which == 1) hapticRef[0] = isChecked;
                    if (which == 2 && isChecked) {
                        // Confirmation for destructive action
                        new AlertDialog.Builder(this, R.style.NeonDialog)
                                .setTitle("Clear Scores?")
                                .setMessage("All match scores will be reset to zero.")
                                .setPositiveButton("Reset", (d2, w2) -> {
                                    prefs.edit()
                                         .putInt(KEY_RED_SCORE,  0)
                                         .putInt(KEY_BLUE_SCORE, 0)
                                         .apply();
                                    Log.d(TAG, "Scores cleared by user");
                                    Toast.makeText(this, "Scores cleared", Toast.LENGTH_SHORT).show();
                                })
                                .setNegativeButton("Cancel", (d2, w2) -> {
                                    // Uncheck the "clear" tick visually
                                    ((AlertDialog) dialog).getListView()
                                                          .setItemChecked(2, false);
                                })
                                .show();
                    }
                })
                .setPositiveButton("Done", (dialog, which) -> {
                    // Persist chosen preferences
                    prefs.edit()
                         .putBoolean(KEY_SOUND_ON,  soundRef[0])
                         .putBoolean(KEY_HAPTIC_ON, hapticRef[0])
                         .apply();
                    applyAudioPrefs();
                    Log.d(TAG, "Settings saved: sound=" + soundRef[0] + " haptic=" + hapticRef[0]);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Read persisted preferences and push them to SoundManager. */
    private void applyAudioPrefs() {
        boolean soundOn = prefs.getBoolean(KEY_SOUND_ON, true);
        com.neongobblers.utils.SoundManager.getInstance(this).setMuted(!soundOn);
        // TODO: wire hapticOn into HapticManager.setEnabled() once the method exists
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Navigation helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void launchGame(@NonNull String mode, String difficulty) {
        difficultyOverlay.setVisibility(View.GONE);
        Intent intent = new Intent(this, GameActivity.class);
        intent.putExtra("GAME_MODE", mode);
        if (difficulty != null) intent.putExtra("DIFFICULTY", difficulty);
        Log.d(TAG, "launchGame() mode=" + mode + " difficulty=" + difficulty);
        startActivity(intent);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // UI helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void setupModeButton(@NonNull View button, @NonNull String colorHex) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#110d21"));
        bg.setStroke((int) dp(2), Color.parseColor(colorHex));
        bg.setCornerRadius(dp(12));
        button.setBackground(bg);

        button.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(100).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100).start();
                    break;
            }
            return false;
        });
    }

    private float dp(float val) {
        return val * getResources().getDisplayMetrics().density;
    }
}
