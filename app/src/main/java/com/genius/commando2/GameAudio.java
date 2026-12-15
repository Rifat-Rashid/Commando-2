package com.genius.commando2;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.utils.Disposable;

/** Source character IDs, including shared tracks used by multiple stage scripts. */
public final class GameAudio implements Disposable {
    private static final int[][] STAGES = {
        {}, {3499,3500,3501}, {4586,4587,4588,4589}, {5808,5809,5810,4587}, {6781,6782,6783,6784}
    };
    // Pairs of one-based stage background frame and DefineSound ID, from play_music calls.
    private static final int[][] CUES = {
        {},
        {16,3500, 37,3501},
        {9,4587, 15,4587, 21,4587, 27,4587, 31,4588, 45,4589},
        {12,4587, 17,5808, 22,4587, 27,5808, 32,4587, 37,5808, 50,5809, 60,5809,
         70,4587, 75,5809, 80,4587, 85,5809, 90,4587, 95,5809, 102,5810},
        {22,4587, 27,6781, 36,6782, 42,6782, 48,6782, 53,6783, 58,6783, 65,6784, 70,4587,
         76,4587, 81,4587, 86,4587, 91,4587, 96,6782, 101,6782, 106,6782, 111,6782,
         116,6782, 121,6782, 126,6782, 136,6784, 141,6784}
    };
    private static final int[] WEAPON = {
        0,32,32,27,27,0,0,0,28,29, 30,31,0,0,0,23,24,25,26,0,
        0,0,14,15,16,17,18,0,0,0, 12,13,0,0,0,35,36,37,38,39,
        0,0,0,40,41,42,20,21,0,0, 0,19,43,44,40,0,0,0,45,46,16
    };

    private final Sound[] sounds = new Sound[113];
    private final long[] streams = new long[sounds.length];
    private Music track;
    private float savedPosition;
    private int current;
    private boolean paused, resumeTrack;
    private boolean effectsEnabled = true, musicEnabled = true;

    public GameAudio() {
        // SoundPool decodes asynchronously. The first taps need both menu cues.
        load(53);
        load(91);
        load(57); // Jump
        // A missed loop start would silence the entire scene.
        load(77);
        load(93);
        load(109);
        for (int id = 12; id < sounds.length; id++) {
            if (sounds[id] == null) load(id);
        }
    }

    private void load(int id) {
        sounds[id] = Gdx.audio.newSound(Gdx.files.internal("audio/" + id + ".mp3"));
        streams[id] = -1;
    }

    public void weapon(int id) {
        if (id > 0 && id < WEAPON.length) play(WEAPON[id]);
    }

    public void play(int id) {
        if (id >= 9 && id <= 11 || id >= 3499) music(id);
        else effect(id, false);
    }

    public void loop(int id) {
        effect(id, true);
    }

    private void effect(int id, boolean loop) {
        if (paused || !effectsEnabled || id < 12 || id >= sounds.length) return;
        // play_soundAction stops the same linkage first, but distinct sounds overlap.
        stop(id);
        streams[id] = loop ? sounds[id].loop() : sounds[id].play();
    }

    public void stop(int id) {
        if (id >= 12 && id < sounds.length && streams[id] >= 0) {
            sounds[id].stop(streams[id]);
            streams[id] = -1;
        } else if (current == id) music(0);
    }

    public void stageFrame(int stage, int frame) {
        int[] cues = CUES[stage];
        for (int i = 0; i < cues.length; i += 2) {
            if (cues[i] == frame) {
                music(cues[i + 1]);
                return;
            }
        }
    }

    public void music(int stage, int segment) {
        music(STAGES[stage][segment - 1]);
    }

    public void music(int id) {
        if (current == id) return;
        current = id;
        if (track != null) track.dispose();
        track = null;
        resumeTrack = false;
        if (id == 0 || !musicEnabled) return;
        stopEffects();
        track = Gdx.audio.newMusic(Gdx.files.internal("audio/" + id + ".mp3"));
        track.setLooping(id != 10 && id != 11);
        if (paused) resumeTrack = true;
        else track.play();
    }

    public void settings(boolean effects, boolean music) {
        effectsEnabled = effects;
        if (!effects || (musicEnabled && !music)) stopEffects();
        if (music != musicEnabled) {
            musicEnabled = music;
            int requested = current;
            current = -1;
            music(requested);
        }
    }

    public void pause() {
        // The Android backend can independently restart media on return from Home.
        if (!paused) resumeTrack = false;
        paused = true;
        if (track != null && track.isPlaying()) {
            resumeTrack = true;
            track.pause();
        }
        for (int i = 12; i < sounds.length; i++)
            if (streams[i] >= 0) sounds[i].pause(streams[i]);
    }

    public void background() {
        pause();
        // Release the backend player so it cannot auto-start behind the pause menu.
        if (track != null && current != 10 && current != 11) {
            savedPosition = track.getPosition();
            track.dispose();
            track = null;
            resumeTrack = true;
        }
    }

    public void resume() {
        if (!paused) return;
        paused = false;
        if (resumeTrack) {
            if (track == null) {
                track = Gdx.audio.newMusic(Gdx.files.internal("audio/" + current + ".mp3"));
                track.setLooping(true);
                track.setPosition(savedPosition);
            }
            track.play();
        }
        for (int i = 12; i < sounds.length; i++)
            if (streams[i] >= 0) sounds[i].resume(streams[i]);
    }

    private void stopEffects() {
        for (int i = 12; i < sounds.length; i++) stop(i);
    }

    public void stop() {
        music(0);
        stopEffects();
    }

    @Override public void dispose() {
        stop();
        for (int i = 12; i < sounds.length; i++) sounds[i].dispose();
    }
}
