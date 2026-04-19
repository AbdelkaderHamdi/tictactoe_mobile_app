package com.neongobblers.utils;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import com.neongobblers.R;

/**
 * SoundManager — Singleton SoundPool wrapper for Neon Gobblers.
 *
 * Usage:
 *   SoundManager.getInstance(context).playPlace();
 *
 * Assets required in res/raw/:
 *   sound_place.ogg, sound_gobble.ogg, sound_win.ogg, sound_select.ogg
 */
public class SoundManager {

    private static SoundManager instance;

    // SoundPool and sound IDs
    private SoundPool soundPool;
    private int idPlace   = -1;
    private int idGobble  = -1;
    private int idWin     = -1;
    private int idSelect  = -1;

    // Track which sounds have finished loading
    private boolean loadedPlace   = false;
    private boolean loadedGobble  = false;
    private boolean loadedWin     = false;
    private boolean loadedSelect  = false;

    private boolean isMuted = false;

    // ─────────────────────────────────────────────────────────────────────────
    // Singleton
    // ─────────────────────────────────────────────────────────────────────────

    private SoundManager(Context context) {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(5)
                .setAudioAttributes(attrs)
                .build();

        // Register load-complete listener so we never play an un-loaded sound
        soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (status != 0) return; // load failed, leave flag false
            if (sampleId == idPlace)  loadedPlace  = true;
            if (sampleId == idGobble) loadedGobble = true;
            if (sampleId == idWin)    loadedWin    = true;
            if (sampleId == idSelect) loadedSelect = true;
        });

        // Load assets from res/raw/
        Context appCtx = context.getApplicationContext();
        idPlace  = soundPool.load(appCtx, R.raw.sound_place,  1);
        idGobble = soundPool.load(appCtx, R.raw.sound_gobble, 1);
        idWin    = soundPool.load(appCtx, R.raw.sound_win,    1);
        idSelect = soundPool.load(appCtx, R.raw.sound_select, 1);
    }

    /** Returns the shared SoundManager instance, creating it on first call. */
    public static SoundManager getInstance(Context context) {
        if (instance == null) {
            instance = new SoundManager(context);
        }
        return instance;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Playback helpers
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Plays a loaded sound at full volume with no looping.
     * Silently skips if the pool is not ready or playback is muted.
     */
    private void play(int soundId, boolean loaded) {
        if (isMuted || !loaded || soundId == -1 || soundPool == null) return;
        soundPool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────────────────────

    /** Short click/thud — played when a piece is placed on the board. */
    public void playPlace() {
        play(idPlace, loadedPlace);
    }

    /** Satisfying "whomp" — played when a piece gobbles (captures) another. */
    public void playGobble() {
        play(idGobble, loadedGobble);
    }

    /** Short fanfare/chime — played when a player wins. */
    public void playWin() {
        play(idWin, loadedWin);
    }

    /** Soft tick — played when a piece is selected from the hand or board. */
    public void playSelect() {
        play(idSelect, loadedSelect);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Mute control
    // ─────────────────────────────────────────────────────────────────────────

    /** @return true if all audio is currently suppressed. */
    public boolean isMuted() {
        return isMuted;
    }

    /** Mute or un-mute all game sounds. */
    public void setMuted(boolean muted) {
        this.isMuted = muted;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Lifecycle
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Release the SoundPool.  Call from Application.onTerminate() or when
     * the app is truly done (not just backgrounded).
     */
    public void release() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        loadedPlace = loadedGobble = loadedWin = loadedSelect = false;
        instance = null;
    }
}
