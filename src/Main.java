package ir.daronely.luma;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
  Audio audio;
  Deck deck;
  boolean fa = Locale.getDefault().getLanguage().equals("fa"), visible;
  ExecutorService worker = Executors.newSingleThreadExecutor();

  String s(String en, String persian) {
    return fa ? persian : en;
  }

  int dp(float v) {
    return Math.round(v * getResources().getDisplayMetrics().density);
  }

  ServiceConnection connection =
      new ServiceConnection() {
        public void onServiceConnected(ComponentName name, IBinder binder) {
          audio = ((Audio.Link) binder).get();
          audio.update = () -> deck.sync();
          deck.sync();
        }

        public void onServiceDisconnected(ComponentName name) {
          audio = null;
        }
      };

  public void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().setStatusBarColor(0);
    getWindow().setNavigationBarColor(0);
    getWindow().getDecorView().setSystemUiVisibility(1792);
    setVolumeControlStream(AudioManager.STREAM_MUSIC);
    for (int i = 0; i < 4; i++)
      glass[i] = getSharedPreferences("glass", 0).getInt("g" + i, defaults[i]);
    deck = new Deck();
    setContentView(deck);
    bindService(new Intent(this, Audio.class), connection, BIND_AUTO_CREATE);
  }

  public void onStart() {
    super.onStart();
    visible = true;
    deck.post(tick);
  }

  public void onStop() {
    visible = false;
    pulse.active = false;
    deck.removeCallbacks(tick);
    super.onStop();
  }

  public void onDestroy() {
    if (audio != null) audio.update = null;
    unbindService(connection);
    pulse.close();
    worker.shutdown();
    super.onDestroy();
  }

  Runnable tick =
      new Runnable() {
        public void run() {
          if (!visible) return;
          if (audio != null && !deck.scrub) deck.time(audio.position());
          deck.postDelayed(this, audio != null && audio.playing ? 55 : 500);
        }
      };

  final int[] defaults = {76, 42, 18, 83};
  int[] glass = defaults.clone();
  final Pulse pulse = new Pulse();

  void settings() {
    Dialog dialog =
        new Dialog(this) {
          boolean leaving;

          public void dismiss() {
            if (leaving) return;
            if (!isShowing() || isFinishing() || isDestroyed()) {
              super.dismiss();
              return;
            }
            leaving = true;
            View panel = findViewById(android.R.id.content);
            panel.animate().cancel();
            panel
                .animate()
                .scaleX(.82f)
                .scaleY(.66f)
                .alpha(0)
                .translationY(-dp(32))
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .setDuration(215)
                .withEndAction(() -> super.dismiss())
                .start();
          }
        };
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
    Window window = dialog.getWindow();
    window.setWindowAnimations(0);
    window.setBackgroundDrawable(new ColorDrawable(0));
    window.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    window.setDimAmount(.10f);
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setLayoutDirection(fa ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
    box.setPadding(dp(20), dp(15), dp(20), dp(10));
    GradientDrawable bg =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[] {0xf338395a, 0xf00c162e});
    bg.setCornerRadius(dp(30));
    bg.setStroke(dp(1), 0x99ecffff);
    box.setBackground(bg);
    TextView title = new TextView(this);
    title.setText(s("Liquid Glass", "تنظیمات شیشه"));
    title.setTextSize(21);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setTextColor(-1);
    box.addView(title, -1, dp(39));
    String[] labels = {
      s("Transparency", "شفافیت"),
      s("Blur", "محو شدن پس‌زمینه"),
      s("Darkness", "تیرگی"),
      s("Refraction", "شدت شکست نور")
    };
    SeekBar[] sliders = new SeekBar[4];
    for (int i = 0; i < 4; i++) {
      int k = i;
      LinearLayout row = new LinearLayout(this);
      TextView name = new TextView(this), value = new TextView(this);
      name.setText(labels[i]);
      name.setTextSize(15);
      name.setTextColor(-1);
      value.setTextColor(0xffa4fff7);
      value.setTextSize(14);
      value.setText(glass[i] + "%");
      row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
      row.addView(value);
      box.addView(row, -1, dp(24));
      SeekBar bar = sliders[i] = new SeekBar(this);
      bar.setContentDescription(labels[i]);
      bar.setMax(100);
      bar.setProgress(glass[i]);
      android.content.res.ColorStateList tint =
          android.content.res.ColorStateList.valueOf(0xff9aedf4);
      bar.setProgressTintList(tint);
      bar.setThumbTintList(tint);
      bar.setOnSeekBarChangeListener(
          new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar b) {}

            public void onStopTrackingTouch(SeekBar b) {}

            public void onProgressChanged(SeekBar b, int v, boolean user) {
              glass[k] = v;
              value.setText(v + "%");
              getSharedPreferences("glass", 0).edit().putInt("g" + k, v).apply();
              deck.render();
            }
          });
      box.addView(bar, -1, dp(40));
    }
    LinearLayout actions = new LinearLayout(this);
    for (int i = 0; i < 2; i++) {
      Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
      b.setText(i == 0 ? s("Reset", "بازنشانی") : s("Done", "تأیید"));
      b.setTextColor(i == 0 ? 0xffd5daf8 : 0xff9ffff3);
      if (i == 0)
        b.setOnClickListener(
            v -> {
              for (int j = 0; j < 4; j++) sliders[j].setProgress(defaults[j]);
            });
      else b.setOnClickListener(v -> dialog.dismiss());
      actions.addView(b, new LinearLayout.LayoutParams(0, dp(48), 1));
    }
    box.addView(actions);
    ScrollView scroll = new ScrollView(this);
    scroll.addView(box);
    dialog.setContentView(scroll);
    dialog.setCanceledOnTouchOutside(true);
    window.setLayout(
        Math.min(dp(370), deck.getWidth() - dp(26)), WindowManager.LayoutParams.WRAP_CONTENT);
    WindowManager.LayoutParams params = window.getAttributes();
    params.y = dp(12);
    window.setAttributes(params);
    dialog.show();
    View panel = dialog.findViewById(android.R.id.content);
    panel.setPivotX(dp(35));
    panel.setPivotY(dp(24));
    panel.setScaleX(.55f);
    panel.setScaleY(.38f);
    panel.setTranslationY(-dp(22));
    panel.setAlpha(.1f);
    panel
        .animate()
        .translationY(0)
        .alpha(1)
        .scaleX(1)
        .scaleY(1)
        .setDuration(465)
        .setInterpolator(new android.view.animation.OvershootInterpolator(.85f))
        .start();
  }

  void add() {
    startActivityForResult(
        new Intent(Intent.ACTION_OPEN_DOCUMENT)
            .setType("audio/*")
            .addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true),
        4);
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != 4 || result != RESULT_OK || data == null) return;
    ArrayList<Uri> urls = new ArrayList<>();
    if (data.getClipData() != null)
      for (int i = 0; i < data.getClipData().getItemCount(); i++)
        urls.add(data.getClipData().getItemAt(i).getUri());
    else if (data.getData() != null) urls.add(data.getData());
    for (Uri url : urls)
      try {
        getContentResolver().takePersistableUriPermission(url, 1);
      } catch (SecurityException ignored) {
      }
    worker.execute(
        () -> {
          ArrayList<Audio.Track> items = new ArrayList<>();
          for (Uri url : urls) {
            MediaMetadataRetriever m = new MediaMetadataRetriever();
            try {
              m.setDataSource(this, url);
              String title = m.extractMetadata(7), artist = m.extractMetadata(2);
              if (title == null)
                try (android.database.Cursor c =
                    getContentResolver().query(url, null, null, null, null)) {
                  if (c != null && c.moveToFirst())
                    title = c.getString(c.getColumnIndexOrThrow("_display_name"));
                }
              items.add(
                  new Audio.Track(
                      url.toString(),
                      title == null ? "Audio" : title,
                      artist == null ? s("Unknown artist", "هنرمند ناشناس") : artist));
            } catch (Exception ignored) {
            } finally {
              try {
                m.release();
              } catch (Exception ignored) {
              }
            }
          }
          runOnUiThread(
              () -> {
                if (isDestroyed()) return;
                if (audio == null) return;
                HashMap<String, Integer> map = new HashMap<>();
                for (Audio.Track t : audio.tracks) map.put(t.url, map.size());
                for (Audio.Track t : items)
                  if (!map.containsKey(t.url)) {
                    map.put(t.url, audio.tracks.size());
                    audio.tracks.add(t);
                  }
                audio.save();
                if (!items.isEmpty()) audio.select(map.get(items.get(0).url));
                if (items.size() < urls.size())
                  Toast.makeText(
                          this,
                          s("Some files could not be read", "خواندن بعضی فایل‌ها ممکن نشد"),
                          0)
                      .show();
              });
        });
  }

  Bitmap art(Audio.Track t) {
    if (t.url.startsWith("android.resource")) return Art.cover(0);
    MediaMetadataRetriever m = new MediaMetadataRetriever();
    try {
      m.setDataSource(this, Uri.parse(t.url));
      byte[] bytes = m.getEmbeddedPicture();
      if (bytes != null) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1280) o.inSampleSize *= 2;
        Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
        if (b != null) return b;
      }
    } catch (Exception ignored) {
    } finally {
      try {
        m.release();
      } catch (Exception ignored) {
      }
    }
    return Art.cover(t.url.hashCode());
  }

  void queue(boolean favorites) {
    if (audio == null) return;
    ArrayList<Audio.Track> list = new ArrayList<>();
    for (Audio.Track t : audio.tracks) if (!favorites || t.fav) list.add(t);
    String[] names = new String[list.size()];
    for (int i = 0; i < names.length; i++) {
      Audio.Track t = list.get(i);
      names[i] =
          (t == audio.current() ? "▶  " : "") + (t.fav ? "♥  " : "") + t.title + "\n" + t.artist;
    }
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(favorites ? s("Favorites", "علاقه‌مندی‌ها") : s("Play queue", "صف پخش"))
            .setItems(names, (dialog, i) -> audio.select(audio.tracks.indexOf(list.get(i))))
            .setNeutralButton(
                favorites ? s("All", "همه") : s("Favorites", "علاقه‌مندی‌ها"),
                (dialog, i) -> queue(!favorites))
            .setPositiveButton(s("+ Add music", "افزودن آهنگ"), (dialog, i) -> add())
            .create();
    if (names.length == 0)
      d.setMessage(s("Tap the heart to save a track.", "برای ذخیرهٔ آهنگ، قلب را لمس کن."));
    d.getWindow().setWindowAnimations(R.style.GlassMotion);
    d.show();
    GradientDrawable bg =
        new GradientDrawable(
            GradientDrawable.Orientation.TL_BR, new int[] {0xdb433c68, 0xec101530});
    bg.setCornerRadius(dp(28));
    bg.setStroke(dp(1), 0x66ffffff);
    d.getWindow().setBackgroundDrawable(bg);
    if (Build.VERSION.SDK_INT >= 31) d.getWindow().setBackgroundBlurRadius(dp(36));
    d.getWindow().setDimAmount(.35f);
    d.getListView()
        .setOnItemLongClickListener(
            (v, row, i, id) -> {
              Audio.Track t = list.get(i);
              if (t == audio.tracks.get(0)) return true;
              d.dismiss();
              new AlertDialog.Builder(this)
                  .setTitle(t.title)
                  .setPositiveButton(
                      s("Remove from queue", "حذف از صف"),
                      (dialog, k) -> {
                        Audio.Track cur = audio.current();
                        audio.tracks.remove(t);
                        audio.history.clear();
                        if (cur == t) {
                          audio.pause();
                          audio.index = 0;
                          audio.load(false);
                        } else audio.index = audio.tracks.indexOf(cur);
                        audio.save();
                        deck.sync();
                      })
                  .setNegativeButton(android.R.string.cancel, null)
                  .show();
              return true;
            });
  }

  class Deck extends FrameLayout {
    float unit, H, top, bottom, side, mid, track, offset;
    boolean wide;
    float[][] lenses;
    Shader[] borders = new Shader[6];
    Shader playGradient, edgeTexture;
    final RectF field = new RectF();
    Bitmap wall, cover;
    Paint p = new Paint(3);
    Audio.Track shown;
    boolean scrub;
    int revision;
    ImageView art;
    ImageButton play, heart, shuffle, repeat;
    TextView header, title, artist, start, end, footer, one;
    SeekBar seek;
    ArrayList<View> buttons = new ArrayList<>();

    Deck() {
      super(Main.this);
      setWillNotDraw(false);
      setBackgroundColor(0xff10132c);
      setLayoutDirection(LAYOUT_DIRECTION_LTR);
      setOnApplyWindowInsetsListener(
          (v, i) -> {
            top = i.getSystemWindowInsetTop();
            bottom = i.getSystemWindowInsetBottom();
            requestLayout();
            return i;
          });
      header = label(12, true);
      header.setLetterSpacing(fa ? 0 : .19f);
      button(R.drawable.settings, s("Glass settings", "تنظیمات شیشه"), v -> settings());
      button(R.drawable.plus, s("Add music", "افزودن آهنگ"), v -> add());
      art = new ImageView(Main.this);
      art.setScaleType(ImageView.ScaleType.CENTER_CROP);
      art.setOutlineProvider(
          new ViewOutlineProvider() {
            public void getOutline(View v, Outline o) {
              o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), unit * 26);
            }
          });
      art.setClipToOutline(true);
      art.setElevation(dp(9));
      addView(art);
      title = label(27, true);
      artist = label(16, false);
      title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
      artist.setGravity(title.getGravity());
      heart =
          button(
              R.drawable.heart,
              s("Favorite", "پسندیدن"),
              v -> {
                Audio.Track t = audio.current();
                t.fav = !t.fav;
                audio.save();
                sync();
              });
      seek = new SeekBar(Main.this);
      seek.setMax(10000);
      seek.setPadding(0, 0, 0, 0);
      seek.setThumb(null);
      seek.setProgressDrawable(new ColorDrawable(0));
      seek.setBackground(null);
      seek.setContentDescription(s("Track position", "زمان پخش"));
      addView(seek);
      seek.setOnSeekBarChangeListener(
          new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar b) {
              scrub = true;
            }

            public void onStopTrackingTouch(SeekBar b) {
              scrub = false;
              if (audio != null)
                audio.seek((int) (audio.duration * (double) b.getProgress() / 10000.));
            }

            public void onProgressChanged(SeekBar b, int v, boolean user) {
              if (user && audio != null) {
                int ms = (int) (audio.duration * (v / 10000.));
                start.setText(clock(ms));
                if (!scrub) audio.seek(ms);
              }
              invalidate();
            }
          });
      start = label(12, false);
      end = label(12, false);
      shuffle =
          button(
              R.drawable.shuffle,
              s("Shuffle", "تصادفی"),
              v -> {
                audio.shuffle = !audio.shuffle;
                sync();
              });
      button(R.drawable.prev, s("Previous", "قبلی"), v -> audio.skip(-1));
      play =
          button(
              R.drawable.play,
              "Play",
              v -> {
                if (audio.playing) audio.pause();
                else audio.play();
              });
      button(R.drawable.next, s("Next", "بعدی"), v -> audio.skip(1));
      repeat =
          button(
              R.drawable.repeat,
              s("Repeat", "تکرار"),
              v -> {
                audio.repeat = (audio.repeat + 1) % 3;
                sync();
              });
      one = label(10, true);
      one.setText("1");
      one.setVisibility(INVISIBLE);
      footer = label(14, true);
      footer.setOnClickListener(v -> queue(false));
    }

    TextView label(int size, boolean bold) {
      TextView v = new TextView(Main.this);
      v.setTextColor(bold ? -1 : 0xd9ffffff);
      v.setTypeface(Typeface.create("sans-serif" + (bold ? "-medium" : ""), 0));
      v.setGravity(Gravity.CENTER);
      v.setSingleLine();
      v.setEllipsize(android.text.TextUtils.TruncateAt.END);
      v.setTag(size);
      addView(v);
      return v;
    }

    ImageButton button(int icon, String desc, OnClickListener listener) {
      ImageButton v = new ImageButton(Main.this);
      v.setImageResource(icon);
      v.setBackground(null);
      v.setScaleType(ImageView.ScaleType.FIT_CENTER);
      v.setContentDescription(desc);
      v.setOnClickListener(
          b -> {
            if (audio == null) return;
            b.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            b.animate().cancel();
            b.animate()
                .setInterpolator(new android.view.animation.AccelerateInterpolator())
                .scaleX(.82f)
                .scaleY(.82f)
                .setDuration(75)
                .withEndAction(
                    () ->
                        b.animate()
                            .scaleX(1)
                            .scaleY(1)
                            .setDuration(340)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(2.5f))
                            .start())
                .start();
            listener.onClick(b);
          });
      buttons.add(v);
      addView(v);
      return v;
    }

    String clock(int ms) {
      int t = ms / 1000;
      return t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60;
    }

    void time(int ms) {
      pulse.active = audio.playing;
      pulse.position = ms;
      String str = clock(ms);
      if (!str.contentEquals(start.getText())) start.setText(str);
      seek.setProgress((int) (10000.0 * ms / Math.max(1, audio.duration)));
    }

    void sync() {
      Audio.Track t = audio.current();
      title.setText(t.title);
      artist.setText(t.artist);
      header.setText(s("NOW PLAYING", "در حال پخش"));
      footer.setText(
          s("Play queue   ·   ", "صف پخش   ·   ")
              + (audio.index + 1)
              + " / "
              + audio.tracks.size());
      heart.setImageResource(t.fav ? R.drawable.liked : R.drawable.heart);
      heart.setSelected(t.fav);
      shuffle.setSelected(audio.shuffle);
      repeat.setSelected(audio.repeat > 0);
      heart.setColorFilter(t.fav ? 0xffff95b9 : -1);
      if (previousPlaying != audio.playing) {
        previousPlaying = audio.playing;
        play.setRotation(audio.playing ? -32 : 32);
        android.animation.ObjectAnimator.ofFloat(play, "rotation", 0f).setDuration(310).start();
      }
      play.setImageResource(audio.playing ? R.drawable.pause : R.drawable.play);
      play.setContentDescription(audio.playing ? s("Pause", "مکث") : s("Play", "پخش"));
      play.setColorFilter(0xff171832);
      shuffle.setColorFilter(audio.shuffle ? 0xff77fff3 : 0xccffffff);
      repeat.setColorFilter(audio.repeat > 0 ? 0xff77fff3 : 0xccffffff);
      one.setVisibility(audio.repeat == 2 ? VISIBLE : INVISIBLE);
      end.setText(clock(audio.duration));
      if (t != shown) {
        shown = t;
        pulse.load(getApplicationContext(), t.url);
        revision++;
        worker.execute(
            () -> {
              Bitmap b = art(t);
              post(
                  () -> {
                    if (shown != t || isDestroyed()) return;
                    cover = b;
                    art.setImageBitmap(b);
                    art.setAlpha(.2f);
                    art.setScaleX(.95f);
                    art.setScaleY(.95f);
                    art.animate().alpha(1).scaleX(1).scaleY(1).setDuration(360).start();
                    render();
                  });
            });
      }
      invalidate();
    }

    float envelope, phase, marker = 15;
    long lastFrame;
    boolean previousPlaying;
    Bitmap source;
    int[] pixels;
    int sourceWidth;
    boolean rendering, again;

    void render() {
      if (rendering) {
        again = true;
        return;
      }
      if (cover == null || lenses == null || isDestroyed()) return;
      int id = ++revision;
      rendering = true;
      int[] style = glass.clone();
      Bitmap b = cover;
      float[][] shapes = lenses;
      int h = (int) Math.ceil(H), width = wide ? 720 : 390;
      worker.execute(
          () -> {
            if (source != b || sourceWidth != width || pixels.length != width * h) {
              pixels = Art.background(b, width, h);
              source = b;
              sourceWidth = width;
            }
            Bitmap result = Art.glass(pixels, width, h, shapes, style);
            post(
                () -> {
                  rendering = false;
                  if (again) {
                    again = false;
                    postOnAnimation(this::render);
                  }
                  if (id == revision) {
                    wall = result;
                    edgeTexture =
                        new BitmapShader(result, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                    invalidate();
                  }
                });
          });
    }

    void place(View v, float x, float y, float w, float h) {
      int a = Math.round(getWidth() / 2f + (x - 195 + offset - w / 2) * unit),
          b = Math.round(top + (y - h / 2) * unit);
      int width = Math.round(w * unit), height = Math.round(h * unit);
      if (v instanceof TextView) {
        TextView text = (TextView) v;
        text.setTextSize(0, (int) v.getTag() * unit);
      }
      v.measure(
          MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
          MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
      v.layout(a, b, a + width, b + height);
    }

    void icon(int i, float x, float y, int size) {
      ImageButton v = (ImageButton) buttons.get(i);
      int box = i == 5 ? 76 : 52;
      int pad = Math.round((box - size) * unit / 2);
      v.setPadding(pad, pad, pad, pad);
      place(v, x, y, box, box);
    }

    protected void onLayout(boolean change, int l, int t, int r, int b) {
      float old = H;
      wide = getWidth() > getHeight() * 1.23f;
      offset = wide ? 165 : 0;
      unit =
          wide
              ? Math.min(getWidth() / 720f, (getHeight() - top - bottom) / 425f)
              : Math.min(getWidth() / 390f, (getHeight() - top - bottom) / 644f);
      if (unit <= 0) return;
      H = (getHeight() - top - bottom) / unit;
      side = Math.min(316, H - 432);
      mid = (H - 267) / 2;
      track = H - 242;
      float cy = H - 144;
      if (wide) {
        side = 294;
        mid = H / 2;
      }
      lenses =
          new float[][] {
            {46, 39, 23, 23, 23},
            {344, 39, 23, 23, 23},
            {195, mid, side / 2 + 7, side / 2 + 7, 32},
            {338, H - 306, 24, 24, 24},
            {195, cy, 175, 51, 51},
            {195, H - 49, 98, 24, 24}
          };
      if (wide) {
        for (float[] lens : lenses) lens[0] += 330;
        lenses[2][0] = 173;
      }
      if (change || old != H || playGradient == null) {
        for (int i = 0; i < lenses.length; i++) {
          float[] shape = lenses[i];
          borders[i] =
              new LinearGradient(
                  shape[0] - shape[2],
                  shape[1] - shape[3],
                  shape[0] + shape[2],
                  shape[1] + shape[3],
                  new int[] {0xeaffffff, 0x33ffffff, 0x1affffff, 0xb0ffffff},
                  null,
                  Shader.TileMode.CLAMP);
        }
        playGradient =
            new LinearGradient(172, H - 181, 222, H - 105, -1, 0xffc2eaff, Shader.TileMode.CLAMP);
        field.set(0, 0, 390 + 2 * offset, H);
      }
      place(header, 195, 39, 230, 42);
      icon(0, 46, 39, 22);
      icon(1, 344, 39, 24);
      place(art, wide ? -157 : 195, mid, side, side);
      place(title, 165, H - 320, 266, 45);
      place(artist, 165, H - 286, 266, 30);
      icon(2, 338, H - 306, 23);
      place(seek, 195, track, 326, 44);
      place(start, 54, track + 29, 66, 21);
      place(end, 336, track + 29, 66, 21);
      icon(3, 53, cy, 20);
      icon(4, 111, cy, 30);
      icon(5, 195, cy, 33);
      icon(6, 279, cy, 30);
      icon(7, 337, cy, 20);
      place(one, 337, cy, 12, 14);
      place(footer, 195, H - 49, 196, 48);
      if (change || old != H) render();
    }

    float touchX, touchY;
    long pressedAt;
    boolean pressed;

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
      touchX = event.getX();
      touchY = event.getY();
      pressedAt = SystemClock.uptimeMillis();
      pressed =
          event.getActionMasked() != MotionEvent.ACTION_UP
              && event.getActionMasked() != MotionEvent.ACTION_CANCEL;
      invalidate();
      return super.dispatchTouchEvent(event);
    }

    protected void onDraw(Canvas c) {
      if (lenses == null) return;
      c.save();
      c.translate(getWidth() / 2f - (195 + offset) * unit, top);
      c.scale(unit, unit);
      if (wall != null) {
        c.drawBitmap(wall, null, field, p);
        p.setShader(edgeTexture);
        float a = getWidth() / unit, h = getHeight() / unit;
        c.drawRect(-a, -h, 0, h, p);
        c.drawRect(390 + 2 * offset, -h, a, h, p);
        c.drawRect(0, -h, 390 + 2 * offset, 0, p);
        c.drawRect(0, H, 390 + 2 * offset, h, p);
        p.setShader(null);
      }
      float glow = pressed ? 1 : Math.max(0, 1 - (SystemClock.uptimeMillis() - pressedAt) / 420f);
      Shader sheen = null;
      if (glow > 0) {
        float tx = (touchX - getWidth() / 2f) / unit + 195 + offset, ty = (touchY - top) / unit;
        sheen =
            new RadialGradient(
                tx,
                ty,
                95 + 70 * (1 - glow),
                Color.argb((int) ((40 + glass[3] * .68f) * glow), 210, 248, 255),
                0x00d2f8ff,
                Shader.TileMode.CLAMP);
        if (!pressed) postInvalidateOnAnimation();
      }
      int border = 0;
      for (float[] lens : lenses) {
        float x = lens[0], y = lens[1], w = lens[2], h = lens[3], r = lens[4];
        if (sheen != null) {
          p.setShader(sheen);
          c.drawRoundRect(x - w, y - h, x + w, y + h, r, r, p);
        }
        p.setShader(borders[border++]);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.15f);
        c.drawRoundRect(x - w, y - h, x + w, y + h, r, r, p);
        p.setStyle(Paint.Style.FILL);
        p.setShader(null);
      }
      c.translate(2 * offset, 0);
      p.setShader(playGradient);
      c.drawCircle(195, H - 144, 38, p);
      p.setShader(null);
      float progress = seek.getProgress() / 10000f;
      float cursor = 33 + 324 * progress;
      boolean running = audio != null && audio.playing && visible && !scrub;
      int ms = audio == null ? 0 : (int) (audio.duration * progress);
      long now = SystemClock.uptimeMillis();
      float dt = Math.min(.06f, (now - lastFrame) / 1000f);
      lastFrame = now;
      float target = running ? pulse.level(ms) : 0;
      envelope += (target - envelope) * (1 - (float) Math.exp(-dt * (target > envelope ? 24 : 7)));
      if (running) phase += dt * (2.5f + 6 * envelope);
      float near = 0;
      for (int i = 0; i < 82; i++) {
        float x = 33 + i * 4;
        float pattern =
            (float) Math.abs(Math.sin(i * .27) * Math.cos(i * .085) + .35 * Math.sin(i * 12.7));
        float energy = running ? pulse.level(ms + (i % 11) * 50) : 0;
        float h = 2 + Math.min(11, pattern * 6 + energy * 4 + envelope * 3);
        if (running) h += 1.2f * (1 + (float) Math.sin(phase * 2 + i * .57));
        if (Math.abs(x - cursor) < 11) near = Math.max(near, h);
        if (Math.abs(x - cursor) < 4.5f) continue;
        p.setColor(x < cursor ? -1 : 0x70d7f0ff);
        c.drawRoundRect(x - 1.2f, track - h, x + 1.2f, track + h, 2, 2, p);
      }
      float desired =
          Math.max(
              near + 4,
              13 + envelope * 6 + (running ? 1.4f * (1 + (float) Math.sin(phase * 2)) : 0));
      marker = Math.max(near + 4, marker + (desired - marker) * (1 - (float) Math.exp(-dt * 14)));
      float m = Math.min(23, marker + (scrub ? 4 : 0)), radius = scrub ? 3.5f : 2.5f;
      p.setColor(0x44020a21);
      c.drawRoundRect(
          cursor - radius - 2, track - m - 1, cursor + radius + 2, track + m + 1, 5, 5, p);
      p.setColor(0x5092ffff);
      c.drawRoundRect(cursor - radius - 1, track - m, cursor + radius + 1, track + m, 4, 4, p);
      p.setColor(-1);
      c.drawRoundRect(cursor - radius, track - m, cursor + radius, track + m, radius, radius, p);
      p.setColor(0xffa4fff7);
      c.drawCircle(cursor, track - m + 2, radius + 1, p);
      p.setColor(-1);
      if (running || envelope > .01f || Math.abs(marker - desired) > .15f)
        postInvalidateOnAnimation();
      c.restore();
    }
  }
}
