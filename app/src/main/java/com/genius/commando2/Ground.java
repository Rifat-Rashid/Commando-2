package com.genius.commando2;

import com.badlogic.gdx.Gdx;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** The named g hit regions, addressed by one-based level and local timeline frame. */
final class Ground {
    private final short[][][] stages = new short[4][][];

    Ground() {
        this(Gdx.files.internal("ground.bin").read(8192));
    }

    Ground(InputStream source) {
        try (DataInputStream in = new DataInputStream(source)) {
            short[][] masks = new short[in.readUnsignedShort()][];
            for (int i = 0; i < masks.length; i++) {
                short[] mask = masks[i] = new short[in.readUnsignedShort() * 5];
                for (int j = 0; j < mask.length; j++) mask[j] = j%5==4 ? in.readByte() : in.readShort();
            }
            for (int i = 0; i < stages.length; i++) {
                short[][] frames = stages[i] = new short[in.readUnsignedShort()][];
                for (int j = 0; j < frames.length; j++) frames[j] = masks[in.readUnsignedShort()];
            }
        } catch (IOException e) {
            throw new IllegalStateException("Invalid level masks", e);
        }
    }

    /** Query the material at a tile-local point using the original get_ground_hit values. */
    int material(int mission, int frame, float x, float y) {
        if (mission < 1 || mission > stages.length) return 0;
        short[][] frames = stages[mission - 1];
        if (frame < 1 || frame > frames.length) return 0;
        short[] edges = frames[frame - 1];
        float tx = x * 20, ty = y * 20;
        int bits = 0;
        for (int i = 0; i < edges.length; i += 5) {
            int x0 = edges[i], x1 = edges[i+2];
            if (tx < x0) break;
            if (tx >= x1) continue;
            float hit = edges[i+1] + (tx - x0) * (edges[i+3] - edges[i+1]) / (x1 - x0);
            if (hit <= ty) bits ^= edges[i+4];
        }
        if (bits == 0) return 0;
        int index = Integer.numberOfTrailingZeros(bits);
        return index < 2 ? index + 1 : 1 - index;
    }

    /** Nearest positive (solid) material below the local pixel, skipping fluid regions. */
    float floor(int mission, int frame, float x, float y) {
        if (mission < 1 || mission > stages.length) return 9999;
        short[][] frames = stages[mission - 1];
        if (frame < 1 || frame > frames.length) return 9999;
        short[] edges = frames[frame - 1];
        float tx = x * 20, ty = y * 20, next = 9999 * 20;
        int bits = 0;
        for (int i = 0; i < edges.length; i += 5) {
            int x0 = edges[i], x1 = edges[i+2];
            if (tx < x0) break;
            if (tx >= x1 || (edges[i+4] & 3) == 0) continue;
            float hit = edges[i+1] + (tx - x0) * (edges[i+3] - edges[i+1]) / (x1 - x0);
            if (hit <= ty) bits ^= edges[i+4];
            else if (hit < next) next = hit;
        }
        return (bits & 3) != 0 ? y : next / 20;
    }
}
