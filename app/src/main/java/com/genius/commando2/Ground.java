package com.genius.commando2;

import com.badlogic.gdx.Gdx;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/** The named g hit regions, addressed by one-based level and local timeline frame. */
final class Ground {
    private static final int STRIDE = 7;
    private final short[][][] stages = new short[4][][];

    Ground() {
        this(Gdx.files.internal("ground.bin").read(8192));
    }

    Ground(InputStream source) {
        try (DataInputStream in = new DataInputStream(source)) {
            short[][] masks = new short[in.readUnsignedShort()][];
            for (int i = 0; i < masks.length; i++) {
                short[] mask = masks[i] = new short[in.readUnsignedShort() * STRIDE];
                for (int j = 0; j < mask.length; j += STRIDE) {
                    for (int k = 0; k < 4; k++) mask[j+k] = in.readShort();
                    int flags = in.readUnsignedByte();
                    mask[j+4] = (short)(flags & 127);
                    if ((flags & 128) != 0) {
                        mask[j+5] = in.readShort();
                        mask[j+6] = in.readShort();
                    } else mask[j+5] = Short.MIN_VALUE;
                }
            }
            for (int i = 0; i < stages.length; i++) {
                short[][] frames = stages[i] = new short[in.readUnsignedShort()][];
                for (int j = 0; j < frames.length; j++) frames[j] = masks[in.readUnsignedShort()];
            }
        } catch (IOException e) {
            throw new IllegalStateException("Invalid level masks", e);
        }
    }

    // X-monotone segments have one crossing. Invert the quadratic using
    // the stable root, then evaluate its height in the original twips.
    private static float height(short[] e, int i, float x) {
        float dx = x - e[i], width = e[i+2] - e[i];
        int y = e[i+1], dy = e[i+3] - y;
        if (e[i+5] == Short.MIN_VALUE) return y + dx * dy / width;
        if (dx == 0) return y;
        double cx = e[i+5] - e[i], cy = e[i+6] - y;
        double t = dx / (cx + Math.sqrt(cx * cx + dx * (width - 2 * cx)));
        return (float)(y + t * (2 * cy + t * (dy - 2 * cy)));
    }

    /** Query the material at a tile-local point using the original get_ground_hit values. */
    int material(int mission, int frame, float x, float y) {
        return material(mission, frame, x, y, false);
    }

    // Shape hits include the right endpoint. Select the edge directly to
    // keep the exact probe x when the surface is sloped.
    int material(int mission, int frame, float x, float y, boolean rightInclusive) {
        if (mission < 1 || mission > stages.length) return 0;
        short[][] frames = stages[mission - 1];
        if (frame < 1 || frame > frames.length) return 0;
        short[] edges = frames[frame - 1];
        float tx = x * 20, ty = y * 20;
        int bits = 0;
        for (int i = 0; i < edges.length; i += STRIDE) {
            int x0 = edges[i], x1 = edges[i+2];
            if (rightInclusive ? tx <= x0 : tx < x0) break;
            if (rightInclusive ? tx > x1 : tx >= x1) continue;
            float hit = height(edges, i, tx);
            // The shape includes its right endpoint. At exact contact the
            // edge immediately to the left must also be at or above the point.
            if (rightInclusive && hit == ty && edges[i+5] == Short.MIN_VALUE
                    && edges[i+3] < edges[i+1]) continue;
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
        for (int i = 0; i < edges.length; i += STRIDE) {
            int x0 = edges[i], x1 = edges[i+2];
            if (tx < x0) break;
            if (tx >= x1 || (edges[i+4] & 3) == 0) continue;
            float hit = height(edges, i, tx);
            if (hit <= ty) bits ^= edges[i+4];
            else if (hit < next) next = hit;
        }
        return (bits & 3) != 0 ? y : next / 20;
    }
}
