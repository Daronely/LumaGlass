package ir.daronely.luma;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import java.util.*;

public class Audio extends Service {
  static class Track {
    String url, title, artist;
    boolean fav;

    Track(String url, String title, String artist) {
      this.url = url;
      this.title = title;
      this.artist = artist;
    }
  }

  final ArrayList<Track> tracks = new ArrayList<>();
  final ArrayDeque<Integer> history = new ArrayDeque<>();
  int index, repeat, duration;
  boolean shuffle, ready, playing, resume, started;
  final Handler timer = new Handler(Looper.getMainLooper());
  final Runnable expire =
      () -> {
        if (!playing && started) {
          started = false;
          getSystemService(NotificationManager.class).cancel(1);
          stopSelf();
        }
      };
  MediaPlayer player;
  MediaSession session;
  AudioManager manager;
  AudioFocusRequest focus;
  SharedPreferences prefs;
  Runnable update;
  final AudioAttributes attrs =
      new AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
          .build();

  class Link extends Binder {
    Audio get() {
      return Audio.this;
    }
  }

  public IBinder onBind(Intent intent) {
    return new Link();
  }

  Track current() {
    return tracks.get(index);
  }

  int position() {
    return ready ? player.getCurrentPosition() : 0;
  }

  void refresh() {
    if (update != null) update.run();
  }

  void save() {
    SharedPreferences.Editor e = prefs.edit().putInt("count", tracks.size()).putInt("index", index);
    int i = 0;
    for (Track t : tracks) {
      e.putString("url" + i, t.url)
          .putString("name" + i, t.title)
          .putString("artist" + i, t.artist)
          .putBoolean("fav" + i, t.fav);
      i++;
    }
    e.apply();
  }

  BroadcastReceiver noisy =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          pause();
        }
      };

  public void onCreate() {
    prefs = getSharedPreferences("library", 0);
    for (int i = 0; i < prefs.getInt("count", 0); i++) {
      Track t =
          new Track(
              prefs.getString("url" + i, ""),
              prefs.getString("name" + i, ""),
              prefs.getString("artist" + i, ""));
      t.fav = prefs.getBoolean("fav" + i, false);
      tracks.add(t);
    }
    if (tracks.isEmpty())
      tracks.add(
          new Track(
              "android.resource://" + getPackageName() + "/raw/tide",
              "Glass Tide",
              "Luma Ensemble"));
    index = prefs.getInt("index", 0);
    manager = getSystemService(AudioManager.class);
    focus =
        new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(
                change -> {
                  if (change == AudioManager.AUDIOFOCUS_GAIN) {
                    if (resume) play();
                  } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    if (playing) {
                      hold();
                      resume = true;
                    }
                  } else if (change == AudioManager.AUDIOFOCUS_LOSS) pause();
                })
            .build();
    getSystemService(NotificationManager.class)
        .createNotificationChannel(
            new NotificationChannel("music", "Playback", NotificationManager.IMPORTANCE_LOW));
    registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    session = new MediaSession(this, "Luma");
    session.setCallback(
        new MediaSession.Callback() {
          public void onPlay() {
            play();
          }

          public void onPause() {
            pause();
          }

          public void onStop() {
            pause();
          }

          public void onSkipToNext() {
            skip(1);
          }

          public void onSkipToPrevious() {
            skip(-1);
          }

          public void onSeekTo(long p) {
            seek((int) p);
          }
        });
    session.setActive(true);
    load(false);
  }

  void load(boolean auto) {
    if (player != null) player.release();
    ready = playing = resume = false;
    duration = index == 0 ? 46080 : 0;
    prefs.edit().putInt("index", index).apply();
    player = new MediaPlayer();
    player.setAudioAttributes(attrs);
    player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
    player.setOnPreparedListener(
        p -> {
          if (p != player) return;
          ready = true;
          duration = Math.max(0, p.getDuration());
          if (playing) begin();
          else report();
        });
    player.setOnCompletionListener(
        p -> {
          if (p != player || !ready) return;
          if (repeat == 2) {
            p.seekTo(0);
            p.start();
            report();
          } else if (index == tracks.size() - 1 && !shuffle && repeat == 0) {
            pause();
            seek(0);
          } else skip(1);
        });
    player.setOnErrorListener(
        (p, a, b) -> {
          if (p == player) failed();
          return true;
        });
    try {
      player.setDataSource(this, Uri.parse(current().url));
      player.prepareAsync();
      if (auto) play();
      else report();
    } catch (Exception e) {
      failed();
    }
  }

  void failed() {
    ready = false;
    if (player != null) player.release();
    player = null;
    pause();
    Toast.makeText(this, "Cannot open this track • فایل قابل پخش نیست", 0).show();
  }

  void select(int i) {
    if (index != i) {
      history.push(index);
      if (history.size() > 100) history.removeLast();
    }
    index = i;
    load(true);
  }

  void skip(int d) {
    int n = tracks.size();
    if (d < 0 && !history.isEmpty()) {
      index = history.pop();
      load(true);
      return;
    }
    if (shuffle && n > 1 && d > 0) d = 1 + (int) (Math.random() * (n - 1));
    if (d < 0) {
      index = (index + d + n) % n;
      load(true);
    } else select((index + d + n) % n);
  }

  void seek(int ms) {
    if (ready) {
      player.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
      report();
    }
  }

  void begin() {
    try {
      player.start();
      report();
    } catch (IllegalStateException e) {
      failed();
    }
  }

  void play() {
    if (player == null) {
      load(true);
      return;
    }
    if (!started) {
      startService(new Intent(this, Audio.class));
      started = true;
    }
    timer.removeCallbacks(expire);
    playing = true;
    resume = false;
    report();
    if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
      pause();
      return;
    }
    if (ready) begin();
  }

  void hold() {
    if (ready && playing) player.pause();
    playing = false;
    report();
    stopForeground(STOP_FOREGROUND_DETACH);
  }

  void pause() {
    resume = false;
    hold();
    manager.abandonAudioFocusRequest(focus);
    timer.removeCallbacks(expire);
    if (started) timer.postDelayed(expire, 600000);
  }

  void report() {
    Track t = current();
    session.setMetadata(
        new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, t.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, t.artist)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
            .build());
    session.setPlaybackState(
        new PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY
                    | PlaybackState.ACTION_PAUSE
                    | PlaybackState.ACTION_PLAY_PAUSE
                    | PlaybackState.ACTION_SKIP_TO_NEXT
                    | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    | PlaybackState.ACTION_SEEK_TO)
            .setState(playing ? (ready ? 3 : 6) : 2, position(), playing ? 1 : 0)
            .build());
    if (started) {
      PendingIntent open =
          PendingIntent.getActivity(
              this, 0, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE);
      Notification.Builder b =
          new Notification.Builder(this, "music")
              .setSmallIcon(R.drawable.logo)
              .setContentTitle(t.title)
              .setContentText(t.artist)
              .setContentIntent(open)
              .setOnlyAlertOnce(true)
              .setStyle(
                  new Notification.MediaStyle()
                      .setMediaSession(session.getSessionToken())
                      .setShowActionsInCompactView(0, 1, 2));
      int[] icons = {
        android.R.drawable.ic_media_previous,
        playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
        android.R.drawable.ic_media_next
      };
      for (int i = 0; i < 3; i++)
        b.addAction(
            icons[i],
            new String[] {"Previous", playing ? "Pause" : "Play", "Next"}[i],
            PendingIntent.getService(
                this,
                i,
                new Intent(this, Audio.class).setAction("" + i),
                PendingIntent.FLAG_IMMUTABLE));
      startForeground(1, b.build());
    }
    refresh();
  }

  public int onStartCommand(Intent i, int flags, int id) {
    if (i != null && i.getAction() != null)
      switch (i.getAction()) {
        case "0":
          skip(-1);
          break;
        case "1":
          if (playing) pause();
          else play();
          break;
        case "2":
          skip(1);
          break;
      }
    return START_NOT_STICKY;
  }

  public void onDestroy() {
    timer.removeCallbacks(expire);
    unregisterReceiver(noisy);
    manager.abandonAudioFocusRequest(focus);
    session.release();
    if (player != null) player.release();
    getSystemService(NotificationManager.class).cancel(1);
    super.onDestroy();
  }
}
