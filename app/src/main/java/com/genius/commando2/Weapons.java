package com.genius.commando2;

import com.badlogic.gdx.Gdx;
import java.util.Arrays;

/** Indexed by the original 1-based right-arm frame. Tab indices are zero-based. */
final class Weapons {
    private static final int SIZE = 61;
    final int[][] tabs = new int[9][5];
    final String[] name = new String[SIZE];
    final int[] level = new int[SIZE], delay = new int[SIZE], symbol = new int[SIZE],
        frame = new int[SIZE], count = new int[SIZE], variation = new int[SIZE],
        start = new int[SIZE], altDelay = new int[SIZE], altStart = new int[SIZE];
    final float[] speed = new float[SIZE], power = new float[SIZE],
        gravity = new float[SIZE], spread = new float[SIZE], totalPower = new float[SIZE],
        acceleration = new float[SIZE];

    Weapons() {
        this(Gdx.files.internal("weapons.csv").readString("UTF-8"));
    }

    Weapons(String data) {
        int[] used = new int[tabs.length];
        String[] lines = data.split("\\r?\\n");
        for (int i = 1; i < lines.length; i++) {
            String[] row = lines[i].split(",");
            int k = Integer.parseInt(row[0]);
            name[k] = row[1];
            level[k] = Integer.parseInt(row[2]);
            int tab = Integer.parseInt(row[3]);
            if (tab >= 0) tabs[tab][used[tab]++] = k;
            delay[k] = Integer.parseInt(row[4]);
            symbol[k] = Integer.parseInt(row[5]);
            frame[k] = Integer.parseInt(row[6]);
            count[k] = Integer.parseInt(row[7]);
            speed[k] = Float.parseFloat(row[8]);
            power[k] = Float.parseFloat(row[9]);
            gravity[k] = Float.parseFloat(row[10]);
            spread[k] = Float.parseFloat(row[11]);
            totalPower[k] = Float.parseFloat(row[12]);
            acceleration[k] = Float.parseFloat(row[13]);
            variation[k] = Integer.parseInt(row[14]);
            start[k] = Integer.parseInt(row[15]);
            altDelay[k] = Integer.parseInt(row[16]);
            altStart[k] = Integer.parseInt(row[17]);
        }
        for (int i = 0; i < tabs.length; i++)
            tabs[i] = Arrays.copyOf(tabs[i], used[i]);
    }
}
