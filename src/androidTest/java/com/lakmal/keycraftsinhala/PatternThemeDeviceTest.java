package com.lakmal.keycraftsinhala;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PatternThemeDeviceTest
{
  @Test public void previewAndKeyboardUseIdenticalFrames()
  {
    Context context = ApplicationProvider.getApplicationContext();
    String[] keys = context.getResources().getStringArray(R.array.pref_theme_values);
    String[] labels = context.getResources().getStringArray(R.array.pref_theme_entries);
    assertEquals(keys.length, labels.length);
    int count = 0;
    for (int i = 0; i < keys.length; i++)
    {
      int id = Config.getThemeId(context.getResources(), keys[i]);
      PatternKeyArt.Design design = PatternKeyArt.design(id);
      if (design == null) continue;
      assertFalse(labels[i].isEmpty());
      assertEquals(ThemePicker.ThemeCategory.PATTERNS, ThemePicker.categoryOf(keys[i]));
      count++;
      Theme theme = new Theme(new ContextThemeWrapper(context, id), null);
      PatternKeyArt art = new PatternKeyArt(design, 2f);
      for (int width : new int[]{48, 80, 288})
      {
        Paint fill = new Paint();
        fill.setColor(width > 100 ? theme.colorKeySpaceBar : theme.colorKey);
        Bitmap frame = Bitmap.createBitmap(width, 96, Bitmap.Config.ARGB_8888);
        Bitmap preview = Bitmap.createBitmap(width, 96, Bitmap.Config.ARGB_8888);
        art.draw(new Canvas(frame), 0, 0, width, 96, fill, null);
        GradientDrawable cap = art.preview(fill.getColor());
        cap.setBounds(0, 0, width, 96);
        cap.draw(new Canvas(preview));
        assertTrue(keys[i], frame.sameAs(preview));
        assertNotEquals(0, frame.getPixel(width / 2, 48));
        cap.setStroke(3, 0xffff0077);
        cap.draw(new Canvas(preview));
        assertFalse(keys[i], frame.sameAs(preview));
        frame.recycle();
        preview.recycle();
      }
    }
    assertEquals(5, count);
  }
}
