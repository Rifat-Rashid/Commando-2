package com.genius.commando2;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.badlogic.gdx.backends.android.AndroidAudio;

public final class MainActivity extends AndroidApplication {
    private final CommandoGame game = new CommandoGame();
    private AudioManager audioManager;
    private AudioFocusRequest request;
    private boolean active;
    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        if (active) postRunnable(() -> game.audioFocus(change == AudioManager.AUDIOFOCUS_GAIN));
    };

    @Override public AndroidAudio createAudio(
            Context context, AndroidApplicationConfiguration config) {
        return new MusicAudio(context, config);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        audioManager = getSystemService(AudioManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            request = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).build())
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(focus).build();
        }
        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        config.useAccelerometer = false;
        config.useCompass = false;
        config.useImmersiveMode = true;
        config.renderUnderCutout = true; // libGDX exposes the resulting safe insets.
        config.maxSimultaneousSounds = 24;
        // Keep long presses on the game surface out of the keyboard's accent picker.
        // Name entry has its own editable dialog window.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        initialize(game, config);
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (!focused) postRunnable(game::clearControls);
    }

    @Override protected void onResume() {
        super.onResume();
        active = true;
        int result = Build.VERSION.SDK_INT >= 26
            ? audioManager.requestAudioFocus(request)
            : audioManager.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        postRunnable(() -> game.audioFocus(result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED));
    }

    @Override protected void onPause() {
        active = false;
        super.onPause();
        if (Build.VERSION.SDK_INT >= 26) audioManager.abandonAudioFocusRequest(request);
        else audioManager.abandonAudioFocus(focus);
    }
}
