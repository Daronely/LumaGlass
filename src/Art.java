package ir.daronely.luma;

import android.graphics.*;
import java.util.Random;

final class Art {
  static int mix(int a, int b, double t) {
    int k = (int) (255 * Math.max(0, Math.min(1, t))), j = 255 - k;
    return Color.rgb(
        (Color.red(a) * j + Color.red(b) * k) / 255,
        (Color.green(a) * j + Color.green(b) * k) / 255,
        (Color.blue(a) * j + Color.blue(b) * k) / 255);
  }

  static Bitmap cover(int seed) {
    Random random = new Random(seed);
    int n = 800;
    Bitmap image = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(image);
    Paint p = new Paint(3);
    float hue = seed == 0 ? 0 : random.nextInt(360);
    int[] sky = {
      0xff101437, 0xff484ea0, 0xffeb87ad, 0xffffbf89, 0xffbf638d, 0xff25234f, 0xff0a102b
    };
    for (int i = 0; i < sky.length; i++) {
      float[] hsv = new float[3];
      Color.colorToHSV(sky[i], hsv);
      hsv[0] = (hsv[0] + hue) % 360;
      sky[i] = Color.HSVToColor(hsv);
    }
    p.setShader(
        new LinearGradient(
            0,
            0,
            0,
            n,
            sky,
            new float[] {0, .26f, .48f, .57f, .62f, .81f, 1},
            Shader.TileMode.CLAMP));
    c.drawPaint(p);
    p.setShader(null);
    for (int i = 0; i < 620; i++) {
      p.setColor(0x99ffffff);
      c.drawCircle(random.nextInt(n), random.nextInt(370), random.nextFloat() * 1.5f, p);
    }
    int sun = seed == 0 ? 460 : 200 + random.nextInt(400);
    p.setShader(new RadialGradient(sun, 334, 290, 0xafffe7bd, 0x00ffbb88, Shader.TileMode.CLAMP));
    c.drawPaint(p);
    p.setShader(new LinearGradient(0, 210, 0, 455, 0xfffffff1, 0xffffcc9d, Shader.TileMode.CLAMP));
    c.drawCircle(sun, 334, 120, p);
    p.setShader(null);
    for (int i = 0; i < 4100; i++) {
      float y = 456 + random.nextFloat() * 344;
      float x = (float) (sun + random.nextGaussian() * (y - 330) * .32);
      p.setColor(Math.abs(x - sun) < (y - 360) * .38 ? 0x55ffe0ae : 0x20ffffff);
      c.drawRect(x, y, x + random.nextFloat() * 40, y + random.nextFloat() * 3, p);
    }
    for (int i = 0; i < 7; i++) {
      Path path = new Path();
      int base = 453 + i * i * 7, side = i % 2 == 0 ? 1 : -1;
      path.moveTo(side > 0 ? 0 : n, base);
      float a = random.nextFloat() * 6, b = random.nextFloat() * 8, noise = 0;
      for (int j = 0; j <= 800; j++) {
        double x = (side > 0 ? j : 800 - j), f = j / 800.;
        noise = noise * .91f + random.nextFloat() * 4 - 2;
        float height =
            (float)
                ((170
                        + 65 * Math.sin(x * .012 + a)
                        + 21 * Math.sin(x * .049 + b)
                        + noise
                        + 6 * Math.cos(x * .13))
                    * (1 - f * (1 + i * .36)));
        if (height < 0) break;
        path.lineTo((float) x, base - height);
      }
      path.lineTo(side > 0 ? 800f / (1 + i * .36f) : 800 - 800f / (1 + i * .36f), base);
      path.close();
      p.setColor(mix(sky[1], 0xff06091d, .17 + i * .135));
      c.drawPath(path, p);
    }
    for (int i = 0; i < 480; i++) {
      int x = random.nextInt(n), y = 455 + random.nextInt(345);
      p.setColor(0x24ffddff);
      c.drawRect(x, y, x + random.nextInt(56), y + 1, p);
    }
    return image;
  }

  // A small diffusion texture. Offset sampling at the rim creates refraction.
  static Bitmap backdrop(Bitmap cover, int w, int h, float[][] lenses) {
    Bitmap tiny = Bitmap.createScaledBitmap(cover, 10, 10, true);
    int[] src = new int[w * h], dst = new int[w * h], palette = new int[100];
    tiny.getPixels(palette, 0, 10, 0, 0, 10, 10);
    for (int y = 0; y < h; y++)
      for (int x = 0; x < w; x++) {
        double u = x / (double) w, v = y / (double) h;
        double wave = Math.sin(v * 8 + u * 2.7);
        double a = 1 + 7 * u, b = 4 + 2.9 * Math.sin(v * 6 - u * 3);
        int i = (int) a + 10 * (int) b;
        int color =
            mix(
                mix(palette[i], palette[i + 1], a % 1),
                mix(palette[i + 10], palette[i + 11], a % 1),
                b % 1);
        color = mix(color, 0xff090d22, .48 + .32 * v);
        color = mix(color, 0xff8071fa, .32 * Math.pow((1 + wave) / 2, 4));
        color =
            mix(
                color,
                0xff3ce8ed,
                .36 * Math.exp(-12 * ((u - .05) * (u - .05) + (v - .79) * (v - .79))));
        src[y * w + x] = color;
      }
    System.arraycopy(src, 0, dst, 0, src.length);
    for (float[] l : lenses) {
      float cx = l[0], cy = l[1], rx = l[2], ry = l[3], r = l[4];
      for (int y = Math.max(0, (int) (cy - ry)); y < Math.min(h, cy + ry); y++)
        for (int x = Math.max(0, (int) (cx - rx)); x < Math.min(w, cx + rx); x++) {
          double dx = x - cx, dy = y - cy;
          double nx = Math.copySign(Math.max(0, Math.abs(dx) - rx + r), dx);
          double ny = Math.copySign(Math.max(0, Math.abs(dy) - ry + r), dy);
          double d = Math.sqrt(nx * nx + ny * ny);
          if (d > r) continue;
          double edge = Math.pow(d / r, 4), bend = edge * 1.35;
          int sx = Math.max(0, Math.min(w - 1, (int) (x - nx * bend)));
          int sy = Math.max(0, Math.min(h - 1, (int) (y - ny * bend)));
          dst[y * w + x] = mix(src[sy * w + sx], -1, .055 + edge * (.16 - .11 * ny / r));
        }
    }
    return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888);
  }
}
