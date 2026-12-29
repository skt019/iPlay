package com.buddyapps.iplay.sync;

import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class Protocol {
    public static final int TCP_PORT = 47891;
    public static final int UDP_PORT = 47892;
    public static final int MAX_CLIENTS = 20;

    public static final int T_JSON = 2;
    public static final int T_AUDIO = 16;
    public static final int T_MIC = 18;
    public static final int T_SYNC = 21;

    public static final int SAMPLE_RATE = 44100;
    public static final int AUDIO_HEADER_BYTES = 14; // token(4) + ptsFrame(8) + validFrames(2)
    public static final int ADPCM_BYTES = Adpcm.PACK_BLOCKS * Adpcm.BLOCK_BYTES; // 2064
    public static final int AUDIO_PAYLOAD_BYTES = AUDIO_HEADER_BYTES + ADPCM_BYTES; // 2078

    public static class Frame {
        public int type;
        public byte[] data;
        public Frame(int type, byte[] data) { this.type = type; this.data = data; }
    }

    public static class AudioMsg {
        public int token;
        public long ptsFrame;
        public int frames;
        public short[] pcm;
    }

    public static byte[] frame(int type, byte[] payload) {
        byte[] out = new byte[5 + payload.length];
        out[0] = (byte) type;
        int len = payload.length;
        out[1] = (byte) ((len >> 24) & 0xFF);
        out[2] = (byte) ((len >> 16) & 0xFF);
        out[3] = (byte) ((len >> 8) & 0xFF);
        out[4] = (byte) (len & 0xFF);
        System.arraycopy(payload, 0, out, 5, payload.length);
        return out;
    }

    public static byte[] jsonFrame(JSONObject o) {
        return frame(T_JSON, o.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] audioFrame(int token, long ptsFrame, int frames, short[] pcm, int[] stepState) {
        byte[] payload = new byte[AUDIO_PAYLOAD_BYTES];
        ByteBuffer bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN);
        bb.putInt(token);
        bb.putLong(ptsFrame);
        bb.putShort((short) frames);

        byte[] adpcm = new byte[ADPCM_BYTES];
        for (int b = 0; b < Adpcm.PACK_BLOCKS; b++) {
            int blockFrames = Math.max(0, Math.min(Adpcm.FRAMES_PER_BLOCK, frames - b * Adpcm.FRAMES_PER_BLOCK));
            Adpcm.encodeBlock(pcm, b * Adpcm.FRAMES_PER_BLOCK, blockFrames,
                    adpcm, b * Adpcm.BLOCK_BYTES, stepState);
        }
        System.arraycopy(adpcm, 0, payload, AUDIO_HEADER_BYTES, ADPCM_BYTES);
        return frame(T_AUDIO, payload);
    }

    public static AudioMsg parseAudio(byte[] payload) {
        if (payload == null || payload.length < AUDIO_PAYLOAD_BYTES) return null;
        ByteBuffer bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN);
        AudioMsg m = new AudioMsg();
        m.token = bb.getInt();
        m.ptsFrame = bb.getLong();
        m.frames = bb.getShort() & 0xFFFF;
        if (m.frames <= 0 || m.frames > Adpcm.PACK_FRAMES) return null;

        m.pcm = new short[Adpcm.PACK_FRAMES * 2];
        for (int b = 0; b < Adpcm.PACK_BLOCKS; b++) {
            int blockFrames = Math.max(0, Math.min(Adpcm.FRAMES_PER_BLOCK, m.frames - b * Adpcm.FRAMES_PER_BLOCK));
            Adpcm.decodeBlock(payload, AUDIO_HEADER_BYTES + b * Adpcm.BLOCK_BYTES,
                    m.pcm, b * Adpcm.FRAMES_PER_BLOCK, blockFrames);
        }
        return m;
    }

    public static byte[] syncFrame(int token, long speakerFrame) {
        byte[] payload = new byte[12];
        ByteBuffer bb = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN);
        bb.putInt(token);
        bb.putLong(speakerFrame);
        return frame(T_SYNC, payload);
    }

    public static void writeRaw(OutputStream out, int type, byte[] payload) throws IOException {
        byte[] f = frame(type, payload);
        out.write(f, 0, f.length);
        out.flush();
    }

    public static Frame readFrame(DataInputStream in) throws IOException {
        int type;
        try {
            type = in.readUnsignedByte();
        } catch (EOFException eof) {
            return null;
        }
        int len;
        try {
            len = in.readInt();
        } catch (EOFException eof) {
            return null;
        }
        if (len < 0 || len > 4 * 1024 * 1024) throw new IOException("Bad frame length " + len);
        byte[] data = new byte[len];
        try {
            in.readFully(data);
        } catch (EOFException eof) {
            return null;
        }
        return new Frame(type, data);
    }

    // WebSocket helpers (RFC 6455 server side; uses android.util.Base64 for minSdk 24)
    public static String wsAccept(String key) {
        try {
            String s = key.trim() + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] hash = md.digest(s.getBytes(StandardCharsets.US_ASCII));
            return Base64.encodeToString(hash, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    public static byte[] wsFrame(int opcode, byte[] payload) {
        int len = payload.length;
        int headerLen = (len < 126) ? 2 : (len <= 65535 ? 4 : 10);
        ByteArrayOutputStream bos = new ByteArrayOutputStream(headerLen + len);
        bos.write(0x80 | (opcode & 0x0F));
        if (len < 126) {
            bos.write(len);
        } else if (len <= 65535) {
            bos.write(126);
            bos.write((len >> 8) & 0xFF);
            bos.write(len & 0xFF);
        } else {
            bos.write(127);
            long l = len;
            for (int i = 7; i >= 0; i--) bos.write((int) (l >> (i * 8)) & 0xFF);
        }
        bos.write(payload, 0, payload.length);
        return bos.toByteArray();
    }

    public static byte[] wsBinary(int msgType, byte[] payload) {
        byte[] inner = new byte[1 + payload.length];
        inner[0] = (byte) msgType;
        System.arraycopy(payload, 0, inner, 1, payload.length);
        return wsFrame(2, inner);
    }

    public static byte[] wsText(String text) {
        return wsFrame(1, text.getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] readWsFrame(InputStream in, int[] opcodeOut) throws IOException {
        int b0 = in.read();
        if (b0 < 0) return null;
        int b1 = in.read();
        if (b1 < 0) return null;
        int opcode = b0 & 0x0F;
        boolean masked = (b1 & 0x80) != 0;
        long len = b1 & 0x7F;
        if (len == 126) {
            int hi = in.read(), lo = in.read();
            if (hi < 0 || lo < 0) return null;
            len = (hi << 8) | lo;
        } else if (len == 127) {
            len = 0;
            for (int i = 0; i < 8; i++) {
                int v = in.read();
                if (v < 0) return null;
                len = (len << 8) | v;
            }
        }
        if (len > 2 * 1024 * 1024) return null;
        byte[] mask = new byte[4];
        if (masked) {
            int r = 0;
            while (r < 4) {
                int n = in.read(mask, r, 4 - r);
                if (n < 0) return null;
                r += n;
            }
        }
        byte[] data = new byte[(int) len];
        int r = 0;
        while (r < data.length) {
            int n = in.read(data, r, data.length - r);
            if (n < 0) return null;
            r += n;
        }
        if (masked) {
            for (int i = 0; i < data.length; i++) data[i] ^= mask[i & 3];
        }
        if (opcodeOut != null && opcodeOut.length > 0) opcodeOut[0] = opcode;
        return data;
    }
}
