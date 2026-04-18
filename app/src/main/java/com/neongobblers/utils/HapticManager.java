package com.neongobblers.utils;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * HapticManager — Singleton vibration helper for Neon Gobblers.
 *
 * Requires android.permission.VIBRATE in AndroidManifest.xml.
 *
 * Usage:
 *   HapticManager.getInstance(context).vibrateOnPlace();
 */
public class HapticManager {

    private static HapticManager instance;

    private final Vibrator vibrator;

    // ─────────────────────────────────────────────────────────────────────────
    // Singleton
    // ─────────────────────────────────────────────────────────────────────────

    private HapticManager(Context context) {
        vibrator = resolveVibrator(context.getApplicationContext());
    }

    /** Returns the shared HapticManager instance, creating it on first call. */
    public static HapticManager getInstance(Context context) {
        if (instance == null) {
            instance = new HapticManager(context);
        }
        return instance;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public game-event API
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Short 30 ms pulse — piece placed on an empty cell.
     * Crisp and light; confirms the action without demanding attention.
     */
    public void vibrateOnPlace() {
        oneShot(30, VibrationEffect.DEFAULT_AMPLITUDE);
    }

    /**
     * Double pulse: 30 ms · silence 50 ms · 60 ms — gobble / capture.
     * The two-hit rhythm mimics the physical sensation of one piece
     * landing on top of another.
     */
    public void vibrateOnGobble() {
        // Pattern: [delay, on, off, on]  — delay=0, first hit, gap, second hit
        waveform(new long[]{0, 30, 50, 60});
    }

    /**
     * Long 200 ms rumble — match won.
     * Noticeable and celebratory without being overbearing.
     */
    public void vibrateOnWin() {
        oneShot(200, VibrationEffect.DEFAULT_AMPLITUDE);
    }

    /**
     * Rapid 3× error pulse: 20 ms · 30 ms · 20 ms · 30 ms · 20 ms.
     * The staccato triple tap immediately signals an invalid move.
     */
    public void vibrateOnInvalid() {
        // Pattern: [delay, on, off, on, off, on]
        waveform(new long[]{0, 20, 30, 20, 30, 20});
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Internal helpers
    // ─────────────────────────────────────────────────────────────────────────

    /** Single-shot vibration with API-level dispatch. */
    private void oneShot(long ms, int amplitude) {
        if (vibrator == null || !vibrator.hasVibrator()) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, amplitude));
        } else {
            //noinspection deprecation
            vibrator.vibrate(ms);
        }
    }

    /** Waveform vibration (no repeat) with API-level dispatch. */
    private void waveform(long[] pattern) {
        if (vibrator == null || !vibrator.hasVibrator()) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, /* repeat= */ -1));
        } else {
            //noinspection deprecation
            vibrator.vibrate(pattern, /* repeat= */ -1);
        }
    }

    /**
     * Obtain a Vibrator correctly across API levels:
     * - API 31+ → VibratorManager  (Context.VIBRATOR_MANAGER_SERVICE)
     * - API <31 → direct VIBRATOR_SERVICE
     *
     * Returns null when the service is unavailable (emulator / no hardware).
     */
    private static Vibrator resolveVibrator(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibratorManager vm = (VibratorManager)
                        context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                return (vm != null) ? vm.getDefaultVibrator() : null;
            } else {
                return (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            }
        } catch (Exception e) {
            return null; // Silently degrade — haptics are enhancement, not core
        }
    }
}
