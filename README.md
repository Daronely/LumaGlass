# Luma

پخش‌کنندهٔ موسیقی آفلاین اندروید با کنترل‌های شیشه‌ای و رابط فارسی و انگلیسی

[Download the signed APK](https://github.com/Daronely/LumaGlass/releases/latest/download/Luma.apk) • Android 10 and newer

Press **+** and select one or several audio files. Tap the queue at the bottom to switch tracks, or long-press an imported track to remove it from Luma. The original file stays on the device. Tap the heart to save a favorite. Repeat cycles through off, queue and single track.

با دکمهٔ **+** یک یا چند آهنگ انتخاب کنید. از پایین صفحه صف پخش را باز کنید. با نگه داشتن انگشت روی آهنگ واردشده، آن را از صف حذف کنید. فایل اصلی روی گوشی باقی می‌ماند. زبان برنامه با زبان گوشی هماهنگ می‌شود.

## Implementation

- Native Android Java views, Canvas and the platform media stack. No WebView, analytics, ads or network permission.
- The background samples the cover art and applies a diffusion gradient and curved edge displacement for each glass surface. Textures are cached between track and layout changes. The seek bar uses a decorative waveform.
- MediaSession, foreground playback, audio focus and headphone disconnect handling. Playback formats depend on installed Android codecs.
- The system picker grants access to selected documents. The queue and hearts are stored locally. Moved files may need to be added again.
- Glass Tide is an original bundled instrumental. The optional compose.py script regenerates it using Python, NumPy and FFmpeg.

## Building

Use JDK 17, Android SDK Platform 35, Build Tools 35.0.0, bash and zip. Set ANDROID_HOME to the SDK root. Set KEYSTORE to a single-key PKCS12 keystore and PASSFILE to a private file containing its password. Keep both outside the source tree. Run ./build.sh to compile, align, sign and verify Luma.apk. To use Eclipse Compiler for Java instead of javac, set ECJ to the path to ecj-3.38.0.jar.

Package ir.daronely.luma. Reuse the signing key and increment versionCode for updates.
