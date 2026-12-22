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
  static int[] background(Bitmap cover, int w, int h) {
    Bitmap tiny = Bitmap.createScaledBitmap(cover, 10, 10, true);
    int[] src = new int[w * h], palette = new int[100];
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
        double ribbon = Math.abs(v - .78 + .115 * Math.sin(u * 4 + v * 5));
        double band = Math.abs(v - .23 - .18 * Math.cos(4 * u + v));
        color = mix(color, 0xff85fafa, .24 * Math.exp(-ribbon * 37));
        src[y * w + x] = mix(color, 0xffdda2fc, .28 * Math.exp(-band * 31));
      }
    return src;
  }

  // Moving average in two passes so the blur radius does not affect rendering cost.
  static void blur(int[] in, int[] out, int width, int height, int radius) {
    int n = radius * 2 + 1;
    for (int y = 0; y < height; y++) {
      int r = 0, g = 0, b = 0, base = y * width;
      for (int x = -radius; x < width; x++) {
        int add = in[base + Math.min(width - 1, x + radius)];
        if (x == -radius) {
          r = Color.red(add) * radius;
          g = Color.green(add) * radius;
          b = Color.blue(add) * radius;
        }
        r += Color.red(add);
        g += Color.green(add);
        b += Color.blue(add);
        if (x < 0) continue;
        out[x * height + y] = Color.rgb(r / n, g / n, b / n);
        int drop = in[base + Math.max(0, x - radius)];
        r -= Color.red(drop);
        g -= Color.green(drop);
        b -= Color.blue(drop);
      }
    }
  }

  static Bitmap glass(int[] src, int w, int h, float[][] lenses, int[] settings) {
    double clear = settings[0] / 100., dark = settings[2] / 100., liquid = settings[3] / 100.;
    int[] dst = src.clone(), soft = src;
    int radius = settings[1] * 52 / 100;
    if (radius > 0) {
      int[] temp = new int[src.length];
      soft = new int[src.length];
      blur(src, temp, w, h, radius);
      blur(temp, soft, h, w, radius);
    }
    for (float[] l : lenses) {
      float cx = l[0], cy = l[1], rx = l[2], ry = l[3], r = l[4];
      for (int y = Math.max(0, (int) (cy - ry)); y < Math.min(h, cy + ry); y++)
        for (int x = Math.max(0, (int) (cx - rx)); x < Math.min(w, cx + rx); x++) {
          double dx = x - cx, dy = y - cy;
          double nx = Math.copySign(Math.max(0, Math.abs(dx) - rx + r), dx);
          double ny = Math.copySign(Math.max(0, Math.abs(dy) - ry + r), dy);
          double d = Math.sqrt(nx * nx + ny * ny);
          if (d > r) continue;
          double q = d / r, edge = q * q * q * q;
          double bend = liquid * (1.9 * edge + .25 * q);
          double shine = Math.max(0, (-.62 * nx - .78 * ny) / r);
          double rim = Math.max(0, (q - .89) * 9);
          int sx = Math.max(0, Math.min(w - 1, (int) (x - nx * bend)));
          int sy = Math.max(0, Math.min(h - 1, (int) (y - ny * bend)));
          int base = mix(soft[sy * w + sx], 0xff040617, dark * .85);
          base = mix(base, 0xffc9d4f7, (1 - clear) * .48 * (1 - dark * .75));
          dst[y * w + x] = mix(base, -1, liquid * (.13 * edge + .56 * shine * shine + .21 * rim));
        }
    }
    return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888);
  }
}
