package com.lakmal.keycraftsinhala;

import android.view.HapticFeedbackConstants;
import android.view.View;
import com.lakmal.keycraftsinhala.view.KeyAccessibilityLabels;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class UxAccessibilityTest
{
  @Test
  public void vibratorCompatRespectsSystemHapticSettingWithoutIgnoringViewFlags()
  {
    View view = mock(View.class);
    Config cfg = new Config();
    cfg.vibrate_custom = false;
    when(view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)).thenReturn(false);
    when(view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)).thenReturn(false);

    VibratorCompat.vibrate(view, cfg);

    verify(view).performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    verify(view).performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    // Must never bypass Android's touch-feedback setting via FLAG_IGNORE_VIEW_SETTING
    verify(view, never()).performHapticFeedback(anyInt(), eq(HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING));
    // Must not touch Context/Vibrator fallback when system haptics are disabled
    verify(view, never()).getContext();
  }

  @Test
  public void themeContrastColorUsesWcagRelativeLuminance()
  {
    assertEquals(0xFFFFFFFF, Theme.getContrastColor(0xFF000000));
    assertEquals(0xFF121212, Theme.getContrastColor(0xFFFFFFFF));
    // Pure blue has low WCAG luminance (~0.072) -> white text
    assertEquals(0xFFFFFFFF, Theme.getContrastColor(0xFF0000FF));
    // Bright yellow has high WCAG luminance (~0.928) -> dark text
    assertEquals(0xFF121212, Theme.getContrastColor(0xFFFFFF00));
    // Light Google blue accent #1A73E8 -> white text (>4.5:1)
    assertEquals(0xFFFFFFFF, Theme.getContrastColor(0xFF1A73E8));
  }

  @Test
  public void fontScaleIsClampedSafelyForKeyLabels()
  {
    assertEquals(1.0f, Keyboard2View.clampFontScale(0f), 1e-5f);
    assertEquals(1.0f, Keyboard2View.clampFontScale(Float.NaN), 1e-5f);
    assertEquals(0.85f, Keyboard2View.clampFontScale(0.5f), 1e-5f);
    assertEquals(1.15f, Keyboard2View.clampFontScale(1.15f), 1e-5f);
    assertEquals(1.35f, Keyboard2View.clampFontScale(2.0f), 1e-5f);
  }

  @Test
  public void toggleLanguageKeyHasDescriptiveAccessibilityLabel()
  {
    KeyValue toggle = KeyValue.getKeyByName("toggle_language");
    assertNotNull(toggle);
    String label = KeyAccessibilityLabels.forKeyValue(null, toggle);
    assertTrue("Expected descriptive language-switch label, got: " + label,
        label.toLowerCase(java.util.Locale.ROOT).contains("switch language"));
  }
}
