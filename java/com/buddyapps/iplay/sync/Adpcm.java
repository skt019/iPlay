package com.buddyapps.iplay.sync;

/**
 * Stereo IMA ADPCM codec, block-based for independent block decoding.
 * Each block encodes 1024 stereo frames into 1032 bytes:
 *   bytes 0..1: initial L predictor (LE short)
 *   byte  2:    initial L step index
 *   byte  3:    reserved (0)
 *   bytes 4..5: initial R predictor (LE short)
 *   byte  6:    initial R step index
 *   byte  7:    reserved (0)
 *   bytes 8..519:   L nibbles for samples 1..1023 (low nibble first)
 *   bytes 520..1031: R nibbles for samples 1..1023 (low nibble first)
 */
public class Adpcm {
    public static final int FRAMES_PER_BLOCK = 1024;
    public static final int BLOCK_BYTES = 1032;
    public static final int PACK_BLOCKS = 2;
    public static final int PACK_FRAMES = FRAMES_PER_BLOCK * PACK_BLOCKS; // 2048 frames

    private static final int[] STEP_TABLE = {
        7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31,
        34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130,
        143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449,
        494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411,
        1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024, 3327, 3660, 4026,
        4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487,
        12635, 13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
    };

    private static final int[] INDEX_TABLE = {
        -1, -1, -1, -1, 2, 4, 6, 8,
        -1, -1, -1, -1, 2, 4, 6, 8
    };

    public static void encodeBlock(short[] pcm, int frameOffset, int frames, byte[] out, int outOff, int[] stepState) {
        if (frames <= 0) {
            for (int i = 0; i < BLOCK_BYTES; i++) out[outOff + i] = 0;
            return;
        }
        int lIdx = stepState[0];
        int rIdx = stepState[1];
        int base = frameOffset * 2;
        int lPred = pcm[base];
        int rPred = pcm[base + 1];

        out[outOff] = (byte) (lPred & 0xFF);
        out[outOff + 1] = (byte) ((lPred >> 8) & 0xFF);
        out[outOff + 2] = (byte) lIdx;
        out[outOff + 3] = 0;
        out[outOff + 4] = (byte) (rPred & 0xFF);
        out[outOff + 5] = (byte) ((rPred >> 8) & 0xFF);
        out[outOff + 6] = (byte) rIdx;
        out[outOff + 7] = 0;

        for (int ch = 0; ch < 2; ch++) {
            int pred = (ch == 0) ? lPred : rPred;
            int idx = (ch == 0) ? lIdx : rIdx;
            int outBytePos = outOff + 8 + ch * 512;
            int byteVal = 0;
            for (int i = 1; i < FRAMES_PER_BLOCK; i++) {
                int sample = (i < frames) ? pcm[base + i * 2 + ch] : pred;
                int step = STEP_TABLE[idx];
                int diff = sample - pred;
                int nibble = 0;
                if (diff < 0) {
                    nibble = 8;
                    diff = -diff;
                }
                int tempStep = step;
                if (diff >= tempStep) { nibble |= 4; diff -= tempStep; }
                tempStep >>= 1;
                if (diff >= tempStep) { nibble |= 2; diff -= tempStep; }
                tempStep >>= 1;
                if (diff >= tempStep) { nibble |= 1; diff -= tempStep; }

                int diffq = step >> 3;
                if ((nibble & 4) != 0) diffq += step;
                if ((nibble & 2) != 0) diffq += step >> 1;
                if ((nibble & 1) != 0) diffq += step >> 2;
                if ((nibble & 8) != 0) pred -= diffq; else pred += diffq;
                if (pred > 32767) pred = 32767;
                if (pred < -32768) pred = -32768;

                idx += INDEX_TABLE[nibble & 15];
                if (idx < 0) idx = 0;
                if (idx > 88) idx = 88;

                if ((i & 1) == 1) {
                    byteVal = nibble & 0xF;
                } else {
                    out[outBytePos++] = (byte) ((byteVal | ((nibble & 0xF) << 4)) & 0xFF);
                    byteVal = 0;
                }
            }
            out[outBytePos] = (byte) (byteVal & 0xF);
            if (ch == 0) lIdx = idx; else rIdx = idx;
        }
        stepState[0] = lIdx;
        stepState[1] = rIdx;
    }

    public static void decodeBlock(byte[] in, int inOff, short[] pcmOut, int outFrameOffset, int frames) {
        if (frames <= 0) return;
        int framesToWrite = Math.min(frames, FRAMES_PER_BLOCK);
        for (int ch = 0; ch < 2; ch++) {
            int lPred = (in[inOff + ch * 4] & 0xFF) | ((in[inOff + ch * 4 + 1] & 0xFF) << 8);
            if (lPred >= 32768) lPred -= 65536;
            int idx = in[inOff + ch * 4 + 2] & 0xFF;
            if (idx > 88) idx = 88;

            int base = outFrameOffset * 2 + ch;
            pcmOut[base] = (short) lPred;

            int bytePos = inOff + 8 + ch * 512;
            int byteVal = 0;
            for (int i = 1; i < framesToWrite; i++) {
                if ((i & 1) == 1) {
                    byteVal = in[bytePos++] & 0xFF;
                    int nibble = byteVal & 0xF;
                    lPred = decodeNibble(nibble, lPred, idx);
                    idx = nextIndex(idx, nibble);
                    pcmOut[base + i * 2] = (short) lPred;
                } else {
                    int nibble = (byteVal >> 4) & 0xF;
                    lPred = decodeNibble(nibble, lPred, idx);
                    idx = nextIndex(idx, nibble);
                    pcmOut[base + i * 2] = (short) lPred;
                }
            }
        }
    }

    private static int decodeNibble(int nibble, int pred, int idx) {
        int step = STEP_TABLE[idx];
        int diffq = step >> 3;
        if ((nibble & 4) != 0) diffq += step;
        if ((nibble & 2) != 0) diffq += step >> 1;
        if ((nibble & 1) != 0) diffq += step >> 2;
        if ((nibble & 8) != 0) pred -= diffq; else pred += diffq;
        if (pred > 32767) pred = 32767;
        if (pred < -32768) pred = -32768;
        return pred;
    }

    private static int nextIndex(int idx, int nibble) {
        idx += INDEX_TABLE[nibble & 15];
        if (idx < 0) idx = 0;
        if (idx > 88) idx = 88;
        return idx;
    }
}
