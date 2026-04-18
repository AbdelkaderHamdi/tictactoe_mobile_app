====================================================================
  NEON GOBBLERS — res/raw/ Sound Asset Guide
====================================================================

Place the following .ogg files in this directory (res/raw/).
All files MUST be named exactly as shown — SoundManager references
them by resource ID (R.raw.<name>) at build time.

--------------------------------------------------------------------
sound_place.ogg
--------------------------------------------------------------------
  PURPOSE : Played when a piece is placed on an empty board cell.
  FEEL    : A short, satisfying click or soft thud — like placing a
            wooden game token on a hard surface.
  DURATION: ~80–120 ms
  PITCH   : Medium-low (neutral confirmation)
  VOLUME  : Medium — present but not intrusive
  EXAMPLES: Wooden block tap, soft mallet hit, padded click

--------------------------------------------------------------------
sound_gobble.ogg
--------------------------------------------------------------------
  PURPOSE : Played when a larger piece captures (gobbles) a smaller
            piece beneath it.
  FEEL    : A deep, punchy "whomp" with a slight low-end smack.
            Should feel weighty and impactful — the player wants to
            feel the power of gobbling.
  DURATION: ~150–250 ms
  PITCH   : Low-mid with a fast attack and short tail
  VOLUME  : Slightly louder than sound_place
  EXAMPLES: Thick book drop, deep bass punch, pillow thwap

--------------------------------------------------------------------
sound_win.ogg
--------------------------------------------------------------------
  PURPOSE : Played when a player achieves three-in-a-row and wins.
  FEEL    : A short, bright fanfare or ascending chime. Celebratory
            but quick — it should not outstay its welcome while the
            win overlay animates.
  DURATION: ~500–800 ms
  PITCH   : High, harmonically rich (C maj arpeggio works perfectly)
  VOLUME  : Full — this is the payoff sound
  EXAMPLES: Marimba ascending run, synth chime sequence, bell chord

--------------------------------------------------------------------
sound_select.ogg
--------------------------------------------------------------------
  PURPOSE : Played when the player taps to select a piece from their
            hand or from the board.
  FEEL    : A very soft, subtle tick or blip — just enough to confirm
            the selection registered without breaking concentration.
  DURATION: ~30–60 ms
  PITCH   : High (above 1 kHz) and very quiet
  VOLUME  : Low — barely audible at normal listening volume
  EXAMPLES: UI tick, plastic bead touch, light stylus tap

====================================================================
  Recommended Tools for Creating/Sourcing .ogg Files
====================================================================

  FREE SOURCES
  • freesound.org               (search by feel keywords above)
  • zapsplat.com                (game UI / board game category)
  • sonniss.com/gameaudiogdc    (GDC free game audio packs)

  CREATION
  • Audacity (free)  — record, trim, export as OGG Vorbis q5
  • BFXR / ChipTone  — retro/synth sound generation (web-based)
  • Leshy SFMaker    — quick procedural game SFX

  EXPORT SETTINGS (for Audacity)
  • Format  : OGG Vorbis
  • Quality : 5 (good balance of size vs. quality for short SFX)
  • Channels: Mono (saves ~50% file size, sounds fine on phone speakers)
  • Sample  : 44100 Hz

====================================================================
  File Size Target
====================================================================

  sound_select.ogg  →  < 5 KB
  sound_place.ogg   →  < 10 KB
  sound_gobble.ogg  →  < 15 KB
  sound_win.ogg     →  < 30 KB

====================================================================
