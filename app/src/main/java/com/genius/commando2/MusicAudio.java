package com.genius.commando2;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.badlogic.gdx.backends.android.AndroidFileHandle;
import com.badlogic.gdx.backends.android.DefaultAndroidAudio;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;

import java.io.IOException;

/** Stream the next pass from the same asset without a seek at the loop boundary. */
final class MusicAudio extends DefaultAndroidAudio {
    MusicAudio(Context context, AndroidApplicationConfiguration config) {
        super(context, config);
    }

    @Override public Music newMusic(FileHandle file) {
        return new Track((AndroidFileHandle)file);
    }

    private final class Track implements Music {
        private final AndroidFileHandle asset;
        private MediaPlayer current, next;
        private int repeats;
        private boolean playing, linked;
        private float volume = 1, pan;
        private OnCompletionListener listener;

        Track(AndroidFileHandle asset) {
            this.asset = asset;
            current = createMediaPlayer();
            try {
                open(current);
                current.prepare();
            } catch (IOException | RuntimeException error) {
                current.release();
                throw new GdxRuntimeException("Cannot play " + asset, error);
            }
        }

        private void open(MediaPlayer player) throws IOException {
            try (AssetFileDescriptor fd = asset.getAssetFileDescriptor()) {
                player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            }
            // Serialize callbacks with game input, lifecycle and track changes.
            player.setOnCompletionListener(p -> Gdx.app.postRunnable(() -> advance(p)));
        }

        private void queue() {
            if (repeats == 0 || next != null) return;
            try {
                next = createMediaPlayer();
                open(next);
                next.setOnPreparedListener(p -> Gdx.app.postRunnable(() -> link(p)));
                next.setOnErrorListener((p, what, extra) -> {
                    Gdx.app.postRunnable(() -> fallback(p));
                    return true;
                });
                next.prepareAsync();
            } catch (IOException | RuntimeException error) {
                fallback(next);
            }
        }

        private void link(MediaPlayer player) {
            if (next != player) return;
            try {
                mix(player);
                current.setNextMediaPlayer(player);
                linked = true;
            } catch (IllegalStateException | IllegalArgumentException error) {
                fallback(player);
            }
        }

        private void fallback(MediaPlayer player) {
            if (current == null || next != player) return;
            if (next != null) next.release();
            next = null;
            linked = false;
            current.setLooping(true);
        }

        private void advance(MediaPlayer finished) {
            if (finished != current) return;
            if (next == null) {
                playing = false;
                if (listener != null) listener.onCompletion(this);
                return;
            }
            // Resume very near the end can beat asynchronous preparation.
            if (!linked) {
                current.seekTo(0);
                if (playing) current.start();
                return;
            }
            linked = false;
            current = next;
            next = null;
            finished.release();
            repeats--;
            if (!playing && current.isPlaying()) current.pause();
            queue();
        }

        @Override public void setLooping(boolean loop) {
            repeats = loop ? 998 : 0;
            if (loop) {
                queue();
            } else {
                if (linked) current.setNextMediaPlayer(null);
                if (next != null) next.release();
                next = null;
                linked = false;
                current.setLooping(false);
            }
        }

        @Override public boolean isLooping() { return repeats != 0; }
        @Override public boolean isPlaying() { return playing; }
        @Override public void play() { current.start(); playing = true; }

        @Override public void pause() {
            playing = false;
            if (current.isPlaying()) current.pause();
            if (linked && next.isPlaying()) next.pause();
        }

        @Override public void stop() { pause(); setPosition(0); }
        @Override public void setPosition(float seconds) { current.seekTo((int)(1000 * seconds)); }
        @Override public float getPosition() { return current.getCurrentPosition() / 1000f; }
        @Override public void setVolume(float volume) { setPan(pan, volume); }
        @Override public float getVolume() { return volume; }
        @Override public void setPan(float pan, float volume) {
            this.pan = pan;
            this.volume = volume;
            mix(current);
            if (linked) mix(next);
        }

        private void mix(MediaPlayer player) {
            player.setVolume(volume * Math.min(1, 1 - pan), volume * Math.min(1, 1 + pan));
        }

        @Override public void setOnCompletionListener(OnCompletionListener listener) {
            this.listener = listener;
        }

        @Override public void dispose() {
            if (current != null) current.release();
            if (next != null) next.release();
            current = next = null;
            linked = false;
            playing = false;
        }
    }
}
