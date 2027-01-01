package com.lakmal.keycraftsinhala;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.util.LruCache;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** One renderer per keyboard or gallery card. All dimensions are local to a key.
 * Only the frame is painted here. Labels, hit testing and layout stay unchanged. */
final class PatternKeyArt
{
  private static final int MAX_CACHED_FRAMES = 16;
  private static final int MAX_CACHE_WIDTH = 1024;
  private static final int MAX_CACHE_HEIGHT = 512;
  private static final Set<PatternKeyArt> INSTANCES =
      Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

  enum Design { WEAVE, HONEY, PAPER, DENIM, ORBIT }

  static Design design(int style)
  {
    if (style == R.style.DumbaraWeave) return Design.WEAVE;
    if (style == R.style.Honeycomb) return Design.HONEY;
    if (style == R.style.SchoolNotebook) return Design.PAPER;
    if (style == R.style.DenimStitch) return Design.DENIM;
    if (style == R.style.PlanetOrbit) return Design.ORBIT;
    return null;
  }

  static void clearAllCaches()
  {
    synchronized (INSTANCES)
    {
      for (PatternKeyArt art : INSTANCES)
        if (art != null) art.clearCache();
    }
  }

  private final Design design;
  private float density = -1f;
  private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path frame = new Path();
  private final Path trim = new Path();
  private final RectF rect = new RectF();
  private final LruCache<String, Bitmap> frameCache = new LruCache<>(MAX_CACHED_FRAMES);
  private DashPathEffect thread;

  PatternKeyArt(Design design, float density)
  {
    this.design = design;
    updateDensity(density);
    INSTANCES.add(this);
  }

  void clearCache()
  {
    frameCache.evictAll();
  }

  void updateDensity(float density)
  {
    if (density <= 0) density = 1f;
    if (this.density == density) return;
    this.density = density;
    clearCache();
    thread = design == Design.DENIM
        ? new DashPathEffect(new float[]{2.5f * density, 1.8f * density}, 0) : null;
  }

  private void stroke(int color, float width, int alpha)
  {
    ink.setStyle(Paint.Style.STROKE);
    ink.setStrokeWidth(width);
    ink.setColor(color);
    ink.setAlpha((color >>> 24) * alpha / 255);
    ink.setPathEffect(null);
  }

  void draw(Canvas c, float x, float y, float w, float h, Paint fill, Paint border,
      float radiusOverride)
  {
    float size = Math.min(w, h);
    if (size <= 0) return;
    int iw = (int) w;
    int ih = (int) h;
    if (iw == w && ih == h && iw > 0 && ih > 0 && iw <= MAX_CACHE_WIDTH && ih <= MAX_CACHE_HEIGHT)
    {
      int borderColor = border == null ? 0 : border.getColor();
      int borderWidthBits = border == null ? 0 : Float.floatToIntBits(border.getStrokeWidth());
      String key = iw + "x" + ih + ":" + fill.getColor() + ":" + fill.getAlpha()
          + ":" + borderColor + ":" + borderWidthBits + ":" + Float.floatToIntBits(radiusOverride);
      Bitmap cached = frameCache.get(key);
      if (cached == null || cached.isRecycled())
      {
        Bitmap bmp = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888);
        if (bmp != null)
        {
          drawDirect(new Canvas(bmp), 0f, 0f, w, h, fill, border, radiusOverride);
          frameCache.put(key, bmp);
          cached = bmp;
        }
      }
      if (cached != null && !cached.isRecycled())
      {
        c.drawBitmap(cached, x, y, null);
        return;
      }
    }
    drawDirect(c, x, y, w, h, fill, border, radiusOverride);
  }

  private void drawDirect(Canvas c, float x, float y, float w, float h, Paint fill, Paint border,
      float radiusOverride)
  {
    float size = Math.min(w, h);
    if (size <= 0) return;
    float unit = Math.min(density, size / 24f);
    float pad = Math.max(unit * .5f, border == null ? 0 : border.getStrokeWidth() / 2);
    if (size <= 2 * pad) return;
    int alpha = fill.getAlpha();
    c.save();
    c.translate(x, y);
    rect.set(pad, pad, w - pad, h - pad);
    frame.rewind();
    if (design == Design.HONEY && radiusOverride <= 0)
    {
      float tip = size * .19f;
      frame.moveTo(pad, tip);
      frame.lineTo(w / 2, pad);
      frame.lineTo(w - pad, tip);
      frame.lineTo(w - pad, h - tip);
      frame.lineTo(w / 2, h - pad);
      frame.lineTo(pad, h - tip);
      frame.close();
    }
    else
    {
      float r = radiusOverride > 0 ? radiusOverride : design == Design.ORBIT ? size * .5f :
          design == Design.DENIM ? 6 * unit : 2 * unit;
      frame.addRoundRect(rect, r, r, Path.Direction.CW);
    }
    ink.set(fill);
    ink.setAntiAlias(true);
    c.drawPath(frame, ink);
    c.save();
    c.clipPath(frame);
    switch (design)
    {
      case WEAVE:
        // Opposing stepped bands inspired by Dumbara woven borders.
        float pitch = w / Math.max(2, Math.round(w / (9 * unit)));
        float dy = 2.4f * unit;
        trim.rewind();
        for (int side = 0; side < 2; side++)
        {
          float center = side == 0 ? pad + dy : h - pad - dy;
          for (float i = 0; i < w - .1f; i += pitch)
          {
            trim.moveTo(i, center);
            trim.lineTo(i + pitch * .5f, center - dy);
            trim.lineTo(i + pitch, center);
            trim.lineTo(i + pitch * .5f, center + dy);
            trim.close();
          }
        }
        stroke(0xCCF3B968, unit, alpha);
        c.drawPath(trim, ink);
        stroke(0xDCE47048, 1.4f * unit, alpha);
        c.drawLine(0, pad + dy * 2.4f, w, pad + dy * 2.4f, ink);
        c.drawLine(0, h - pad - dy * 2.4f, w, h - pad - dy * 2.4f, ink);
        break;
      case HONEY:
        stroke(0x91A75A08, 1.7f * unit, alpha);
        c.drawPath(frame, ink);
        stroke(0xCFFFFFFF, 1.2f * unit, alpha);
        c.drawLine(2 * unit, size * .19f + unit, w / 2, pad + 2 * unit, ink);
        c.drawLine(w / 2, pad + 2 * unit, w - 2 * unit, size * .19f + unit, ink);
        break;
      case PAPER:
        stroke(0x553B87AF, .8f * unit, alpha);
        for (float line = h * .18f; line < h; line += h * .25f)
          c.drawLine(0, line, w, line, ink);
        stroke(0x96C44E52, unit, alpha);
        c.drawLine(4 * unit, 0, 4 * unit, h, ink);
        break;
      case DENIM:
        stroke(0x12BBDCF0, unit, alpha);
        for (float i = -h; i < w; i += 4 * unit)
          c.drawLine(i, h, i + h, 0, ink);
        rect.inset(2.2f * unit, 2.2f * unit);
        stroke(0xE0FFD18C, unit, alpha);
        ink.setPathEffect(thread);
        c.drawRoundRect(rect, 4 * unit, 4 * unit, ink);
        break;
      case ORBIT:
        rect.inset(1.6f * unit, 1.6f * unit);
        stroke(0x90B2A6FF, unit, alpha);
        c.drawRoundRect(rect, size / 2, size / 2, ink);
        stroke(0x77A4F8ED, unit, alpha);
        rect.set(-unit, h * .32f, w + unit, h * .68f);
        c.rotate(-12, w / 2, h / 2);
        c.drawArc(rect, 5, 170, false, ink);
        stroke(0xFFFFC288, unit, alpha);
        ink.setStyle(Paint.Style.FILL);
        c.drawCircle(w * .83f, h * .635f, 1.65f * unit, ink);
        break;
    }
    c.restore();
    if (border != null) c.drawPath(frame, border);
    c.restore();
  }

  /** The gallery controls the outline through the same border toggle as other cards. */
  GradientDrawable preview(int color)
  {
    return new GradientDrawable() {
      private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
      private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
      {
        fill.setColor(color);
        outline.setStyle(Paint.Style.STROKE);
        outline.setColor(0);
      }

      @Override public void setStroke(int width, int color)
      {
        outline.setStrokeWidth(width);
        outline.setColor(color);
        invalidateSelf();
      }

      @Override public void draw(Canvas canvas)
      {
        android.graphics.Rect bounds = getBounds();
        PatternKeyArt.this.draw(canvas, bounds.left, bounds.top, bounds.width(), bounds.height(),
            fill, outline.getAlpha() == 0 ? null : outline, 0f);
      }
    };
  }
}
