package ir.daronely.luma;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.nio.*;
import java.util.concurrent.*;

// Read a few seconds ahead of playback without capturing microphone or system audio.
final class Pulse {
  private final ExecutorService executor = Executors.newSingleThreadExecutor();
  private Future<?> job;
  volatile int position;
  volatile boolean active;
  volatile float[] levels = new float[0];

  void close() {
    executor.shutdownNow();
  }

  void load(Context context, String url) {
    if (job != null) job.cancel(true);
    position = 0;
    levels = new float[0];
    job = executor.submit(() -> decode(context, url));
  }

  float level(int ms) {
    float[] a = levels;
    int i = Math.max(0, ms / 50);
    return i < a.length ? a[i] : 0;
  }

  void decode(Context context, String url) {
    MediaExtractor ex = new MediaExtractor();
    MediaCodec codec = null;
    try {
      ex.setDataSource(context, Uri.parse(url), null);
      int n = 0;
      while (n < ex.getTrackCount()
          && !ex.getTrackFormat(n).getString(MediaFormat.KEY_MIME).startsWith("audio/")) n++;
      if (n == ex.getTrackCount()) return;
      ex.selectTrack(n);
      MediaFormat format = ex.getTrackFormat(n);
      long duration = format.getLong(MediaFormat.KEY_DURATION);
      float[] a = new float[(int) Math.min(2000000, 1 + duration / 50000)];
      codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
      codec.configure(format, null, null, 0);
      codec.start();
      MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      boolean eos = false, done = false;
      int latest = 0;
      while (!Thread.currentThread().isInterrupted()) {
        int wanted = position;
        if (wanted > latest + 8000 || wanted < latest - 7500) {
          codec.flush();
          ex.seekTo(Math.max(0, wanted - 800) * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
          latest = wanted;
          eos = done = false;
        }
        if (done || latest > wanted + (active ? 4500 : 800)) {
          Thread.sleep(active ? 90 : 350);
          continue;
        }
        int in = eos ? -1 : codec.dequeueInputBuffer(4000);
        if (in >= 0) {
          ByteBuffer buffer = codec.getInputBuffer(in);
          int len = ex.readSampleData(buffer, 0);
          eos = len < 0;
          codec.queueInputBuffer(
              in,
              0,
              Math.max(0, len),
              eos ? 0 : ex.getSampleTime(),
              eos ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
          if (!eos) ex.advance();
        }
        int out = codec.dequeueOutputBuffer(info, 5000);
        if (out < 0) continue;
        ByteBuffer b = codec.getOutputBuffer(out).order(ByteOrder.nativeOrder());
        double energy = 0;
        int samples = 0;
        for (int j = info.offset; j < info.offset + info.size - 1; j += 18) {
          double v = b.getShort(j) / 32768.;
          energy += v * v;
          samples++;
        }
        latest = (int) Math.max(0, info.presentationTimeUs / 1000);
        int i = latest / 50;
        if (i < a.length && samples > 0) {
          a[i] = Math.max(a[i], (float) Math.min(1, Math.sqrt(energy / samples) * 4.5));
          levels = a;
        }
        done = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
        codec.releaseOutputBuffer(out, false);
      }
    } catch (Exception unavailable) {
      // Some providers and protected formats support playback only.
    } finally {
      if (codec != null) codec.release();
      ex.release();
    }
  }
}
