package com.buddyapps.iplay.sync;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import com.buddyapps.iplay.VideoItem;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decodes any local audio file supported by Android MediaCodec (mp3, m4a/aac, wav, flac, ogg/opus)
 * to 44.1 kHz stereo 16-bit PCM chunks with exact song timeline frame positions (ptsFrame).
 */
public class AudioDecoder {
    public static final int CHUNK_FRAMES = Adpcm.PACK_FRAMES; // 2048
    private static final int SAMPLE_RATE_OUT = Protocol.SAMPLE_RATE;

    public static class Chunk {
        public final long ptsFrame;
        public final int frames;
        public final short[] pcm;

        public Chunk(long ptsFrame, int frames, short[] pcm) {
            this.ptsFrame = ptsFrame;
            this.frames = frames;
            this.pcm = pcm;
        }
    }

    public interface Consumer {
        boolean onChunk(Chunk chunk);
    }

    public static boolean decode(Context context, VideoItem item, long startMs, Consumer consumer) {
        if (item == null || item.uriString == null || item.uriString.isEmpty()) return false;
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        ParcelFileDescriptor pfd = null;
        boolean started = false;
        boolean completed = false;
        try {
            if (item.uriString.startsWith("/")) {
                extractor.setDataSource(item.uriString);
            } else {
                Uri uri = Uri.parse(item.uriString);
                try {
                    extractor.setDataSource(context, uri, null);
                } catch (Exception firstEx) {
                    pfd = context.getContentResolver().openFileDescriptor(uri, "r");
                    if (pfd != null) {
                        extractor.setDataSource(pfd.getFileDescriptor());
                    } else {
                        throw firstEx;
                    }
                }
            }
            int trackIndex = -1;
            String mime = null;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String m = f.getString(MediaFormat.KEY_MIME);
                if (m != null && m.startsWith("audio/")) {
                    trackIndex = i;
                    mime = m;
                    format = f;
                    break;
                }
            }
            if (trackIndex < 0 || format == null || mime == null) return false;
            extractor.selectTrack(trackIndex);
            if (startMs > 0) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            }

            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, null, null, 0);
            codec.start();
            started = true;

            int sampleRate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            int pcmEncoding = format.containsKey("pcm-encoding")
                    ? format.getInteger("pcm-encoding") : AudioFormat.ENCODING_PCM_16BIT;

            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean sawEos = false;
            boolean firstOutput = true;
            long nextSrcBase = 0;
            long nextOutPts = (startMs * SAMPLE_RATE_OUT) / 1000L;
            int outCount = 0;
            long outStartPts = nextOutPts;
            short[] outBuf = new short[CHUNK_FRAMES * 2];

            long timeoutUs = 10000L;

            while (true) {
                if (!sawEos) {
                    int inIndex = codec.dequeueInputBuffer(timeoutUs);
                    if (inIndex >= 0) {
                        ByteBuffer inBuf = codec.getInputBuffer(inIndex);
                        int sampleSize = 0;
                        if (inBuf != null) {
                            inBuf.clear();
                            sampleSize = extractor.readSampleData(inBuf, 0);
                        }
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            sawEos = true;
                        } else {
                            long pts = extractor.getSampleTime();
                            codec.queueInputBuffer(inIndex, 0, sampleSize, Math.max(0, pts), 0);
                            extractor.advance();
                        }
                    }
                }

                int outIndex = codec.dequeueOutputBuffer(info, sawEos ? timeoutUs : 0);
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat newFmt = codec.getOutputFormat();
                    if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    }
                    if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    }
                    if (newFmt.containsKey("pcm-encoding")) {
                        pcmEncoding = newFmt.getInteger("pcm-encoding");
                    }
                    continue;
                }
                if (outIndex < 0) {
                    if (sawEos && outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) break;
                    continue;
                }

                if (info.size > 0) {
                    ByteBuffer outBufBb = codec.getOutputBuffer(outIndex);
                    if (outBufBb != null) {
                        outBufBb.order(ByteOrder.LITTLE_ENDIAN);
                        outBufBb.position(info.offset);
                        outBufBb.limit(info.offset + info.size);

                        int bytesPerSample = (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) ? 4 : 2;
                        int safeCh = Math.max(1, channels);
                        int frameBytes = safeCh * bytesPerSample;
                        int framesInBuf = info.size / frameBytes;

                        if (firstOutput) {
                            long ptsSrc = Math.max(0L, (info.presentationTimeUs * sampleRate) / 1000000L);
                            // Guard against broken VBR MP3 headers returning PTS=0 after seek
                            if (startMs > 500L && ptsSrc == 0L) {
                                ptsSrc = (startMs * sampleRate) / 1000L;
                            }
                            nextSrcBase = ptsSrc;
                            long expectedSrc = (nextOutPts * sampleRate) / SAMPLE_RATE_OUT;
                            // If decoded start is wildly off (>3s) from requested startMs, snap output clock to it
                            if (Math.abs(ptsSrc - expectedSrc) > (long) sampleRate * 3L) {
                                nextOutPts = (ptsSrc * SAMPLE_RATE_OUT) / sampleRate;
                                outStartPts = nextOutPts;
                            }
                            firstOutput = false;
                        }

                        short[] l = new short[framesInBuf];
                        short[] r = new short[framesInBuf];
                        for (int i = 0; i < framesInBuf; i++) {
                            if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                float fl = outBufBb.getFloat();
                                float fr = (safeCh >= 2) ? outBufBb.getFloat() : fl;
                                int skip = (safeCh - 2) * 4;
                                if (skip > 0) outBufBb.position(outBufBb.position() + skip);
                                l[i] = (short) clampShort(Math.round(fl * 32767f));
                                r[i] = (short) clampShort(Math.round(fr * 32767f));
                            } else {
                                short sl = outBufBb.getShort();
                                short sr = (safeCh >= 2) ? outBufBb.getShort() : sl;
                                int skip = (safeCh - 2) * 2;
                                if (skip > 0) outBufBb.position(outBufBb.position() + skip);
                                l[i] = sl;
                                r[i] = sr;
                            }
                        }

                        // Linear resampling to 44100 Hz stereo
                        long bufStartSrc = nextSrcBase;
                        long bufEndSrcInclusive = bufStartSrc + framesInBuf - 1;
                        while (true) {
                            double srcPos = (nextOutPts * (double) sampleRate) / SAMPLE_RATE_OUT;
                            if (srcPos > bufEndSrcInclusive) break;
                            if (srcPos >= bufStartSrc && framesInBuf > 0) {
                                int i0 = (int) (srcPos - bufStartSrc);
                                if (i0 < 0) i0 = 0;
                                int i1 = Math.min(framesInBuf - 1, i0 + 1);
                                double frac = srcPos - (bufStartSrc + i0);
                                if (frac < 0) frac = 0;
                                if (frac > 1) frac = 1;
                                double lv = l[i0] + (l[i1] - l[i0]) * frac;
                                double rv = r[i0] + (r[i1] - r[i0]) * frac;
                                outBuf[outCount * 2] = (short) clampShort((int) Math.round(lv));
                                outBuf[outCount * 2 + 1] = (short) clampShort((int) Math.round(rv));
                                if (outCount == 0) outStartPts = nextOutPts;
                                outCount++;
                                if (outCount == CHUNK_FRAMES) {
                                    Chunk c = new Chunk(outStartPts, outCount, outBuf.clone());
                                    outCount = 0;
                                    if (!consumer.onChunk(c)) {
                                        codec.releaseOutputBuffer(outIndex, false);
                                        return false;
                                    }
                                }
                            }
                            nextOutPts++;
                        }
                        nextSrcBase += framesInBuf;
                    }
                }

                boolean isEos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
                codec.releaseOutputBuffer(outIndex, false);
                if (isEos) break;
            }

            if (outCount > 0) {
                short[] tail = new short[outCount * 2];
                System.arraycopy(outBuf, 0, tail, 0, outCount * 2);
                if (!consumer.onChunk(new Chunk(outStartPts, outCount, tail))) return false;
            }
            completed = true;
        } catch (Exception e) {
            completed = false;
        } finally {
            try { if (codec != null) { if (started) codec.stop(); codec.release(); } } catch (Exception ignored) {}
            try { extractor.release(); } catch (Exception ignored) {}
            try { if (pfd != null) pfd.close(); } catch (Exception ignored) {}
        }
        return completed;
    }

    private static int clampShort(int v) {
        if (v > 32767) return 32767;
        if (v < -32768) return -32768;
        return v;
    }
}
