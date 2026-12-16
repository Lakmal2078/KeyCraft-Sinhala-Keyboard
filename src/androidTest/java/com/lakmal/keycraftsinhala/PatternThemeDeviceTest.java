package com.lakmal.keycraftsinhala;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PatternThemeDeviceTest
{
  @Test public void previewAndKeyboardUseIdenticalFrames()
  {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(this::compareFrames);
  }

  private void compareFrames()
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
      Context themed = new ContextThemeWrapper(context, id);
      Theme theme = new Theme(themed, null);
      assertNotEquals(keys[i], theme.activatedColor, theme.lockedColor);
      Config config = new Config();
      config.theme = id;
      config.keyOpacity = 255;
      Keyboard2View view = new Keyboard2View(themed, null, config);
      PatternKeyArt art = new PatternKeyArt(design, themed.getResources().getDisplayMetrics().density);
      for (int width : new int[]{48, 80, 288})
      {
        KeyboardData.Key.Role role = width > 100 ? KeyboardData.Key.Role.Space_bar
            : KeyboardData.Key.Role.Normal;
        Theme.Computed.Key key = new Theme.Computed.Key(theme, config, width, false, role);
        Bitmap frame = Bitmap.createBitmap(width, 96, Bitmap.Config.ARGB_8888);
        Bitmap preview = Bitmap.createBitmap(width, 96, Bitmap.Config.ARGB_8888);
        view.drawKeyFrame(new Canvas(frame), 0, 0, width, 96, key);
        GradientDrawable cap = art.preview(key.bg_paint.getColor());
        cap.setBounds(0, 0, width, 96);
        cap.draw(new Canvas(preview));
        assertTrue(keys[i], frame.sameAs(preview));
        assertNotEquals(0, frame.getPixel(width / 2, 48));
        cap.setStroke(3, 0xffff0077);
        cap.draw(new Canvas(preview));
        assertFalse(keys[i], frame.sameAs(preview));
        // Change only the radius, keeping the same border in both frames.
        config.borderConfig = true;
        config.customBorderRadius = .05f;
        frame.eraseColor(0);
        preview.eraseColor(0);
        view.drawKeyFrame(new Canvas(frame), 0, 0, width, 96,
            new Theme.Computed.Key(theme, config, width, false, role));
        config.customBorderRadius = .5f;
        view.drawKeyFrame(new Canvas(preview), 0, 0, width, 96,
            new Theme.Computed.Key(theme, config, width, false, role));
        assertFalse(keys[i], frame.sameAs(preview));
        config.borderConfig = false;
        config.customBorderRadius = 0f;
        frame.recycle();
        preview.recycle();
      }
    }
    assertEquals(5, count);
  }

  @Test public void densityChangeRebuildsDenimStitches()
  {
    PatternKeyArt reused = new PatternKeyArt(PatternKeyArt.Design.DENIM, 1f);
    PatternKeyArt fresh = new PatternKeyArt(PatternKeyArt.Design.DENIM, 2f);
    Bitmap actual = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
    Bitmap expected = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
    GradientDrawable before = reused.preview(0xff002244);
    GradientDrawable after = fresh.preview(0xff002244);
    before.setBounds(0, 0, 96, 96);
    after.setBounds(0, 0, 96, 96);
    before.draw(new Canvas(actual));
    after.draw(new Canvas(expected));
    assertFalse(actual.sameAs(expected));
    reused.updateDensity(2f);
    actual.eraseColor(0);
    before.draw(new Canvas(actual));
    assertTrue(actual.sameAs(expected));
    actual.recycle();
    expected.recycle();
  }
}
