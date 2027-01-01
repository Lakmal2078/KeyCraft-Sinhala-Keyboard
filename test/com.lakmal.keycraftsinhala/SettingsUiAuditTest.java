package com.lakmal.keycraftsinhala;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import com.lakmal.keycraftsinhala.config.ThemeCatalog;
import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.Map;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/**
 * Automated UI & Settings Audit Test Suite.
 * Verifies key shape calculations, border rendering logic, real Config preference loading,
 * theme catalog coverage across all 32 curated themes, Sinhala glyph non-clipping,
 * touch area hit detection, and height/font-scale clamping.
 */
public class SettingsUiAuditTest
{
  private SharedPreferences mockPrefs;
  private Resources mockResources;

  @Before
  public void setUp()
  {
    mockPrefs = mock(SharedPreferences.class);
    when(mockPrefs.getBoolean(anyString(), anyBoolean()))
        .thenAnswer(inv -> inv.getArgument(1));
    when(mockPrefs.getInt(anyString(), anyInt()))
        .thenAnswer(inv -> inv.getArgument(1));
    when(mockPrefs.getFloat(anyString(), anyFloat()))
        .thenAnswer(inv -> inv.getArgument(1));
    when(mockPrefs.getString(anyString(), any()))
        .thenAnswer(inv -> inv.getArgument(1));

    mockResources = mock(Resources.class);
    DisplayMetrics dm = new DisplayMetrics();
    dm.widthPixels = 1080;
    dm.heightPixels = 2400;
    dm.density = 3.0f;
    dm.xdpi = 420f;
    dm.ydpi = 420f;
    Configuration conf = new Configuration();
    conf.orientation = Configuration.ORIENTATION_PORTRAIT;
    conf.uiMode = Configuration.UI_MODE_NIGHT_NO;
    when(mockResources.getDisplayMetrics()).thenReturn(dm);
    when(mockResources.getConfiguration()).thenReturn(conf);
  }

  @Test
  public void keyboardAccessibilityLabelsDescribeEditingActions()
  {
    KeyValue[] backspaceValues = new KeyValue[9];
    backspaceValues[0] = KeyValue.getKeyByName("backspace");
    KeyboardData.Key backspace = new KeyboardData.Key(backspaceValues, null, 0,
        1f, 0f, null, KeyboardData.Key.Role.Action);

    KeyValue[] spaceValues = new KeyValue[9];
    spaceValues[0] = KeyValue.getKeyByName("space");
    KeyboardData.Key space = new KeyboardData.Key(spaceValues, null, 0,
        1f, 0f, null, KeyboardData.Key.Role.Space_bar);

    assertEquals("Backspace", Keyboard2View.accessibilityLabelForKey(backspace));
    assertEquals("Space", Keyboard2View.accessibilityLabelForKey(space));
    assertEquals("Keyboard key", Keyboard2View.accessibilityLabelForKey(null));
  }

  @Test
  public void soundOnKeypressAndSinhalaFlagsReflectSharedPreferencesInConfig() throws Exception
  {
    Config config = new Config();
    Field prefsField = Config.class.getDeclaredField("_prefs");
    prefsField.setAccessible(true);
    prefsField.set(config, mockPrefs);

    when(mockPrefs.getBoolean("sound_on_keypress", false)).thenReturn(true);
    when(mockPrefs.getBoolean("literal_singlish", true)).thenReturn(false);
    when(mockPrefs.getBoolean("vibrate_custom", false)).thenReturn(true);
    when(mockPrefs.getInt("vibrate_duration", 20)).thenReturn(35);
    config.refresh(mockResources, false, null);

    assertTrue("Config must load enabled sound_on_keypress", config.sound_on_keypress);
    assertFalse("Config must respect disabled literal_singlish", config.literal_singlish);
    assertTrue("Config must load enabled vibrate_custom", config.vibrate_custom);
    assertEquals(35, config.vibrate_duration);

    when(mockPrefs.getBoolean("sound_on_keypress", false)).thenReturn(false);
    when(mockPrefs.getBoolean("literal_singlish", true)).thenReturn(true);
    config.refresh(mockResources, false, null);

    assertFalse("Config must turn off sound_on_keypress when pref is false", config.sound_on_keypress);
    assertTrue("Config must restore literal_singlish when pref is true", config.literal_singlish);
  }

  @Test
  public void testKeyBorderRadiusPreservesKeyShapeWhenCustomRadiusZero()
  {
    float shapeRadius = 12.0f;
    float keyWidth = 100.0f;

    float roundedRadius = Theme.computeKeyBorderRadius("rounded", keyWidth, shapeRadius, true, 0.0f);
    assertEquals("When customRadius is 0, rounded shape radius must be preserved",
        keyWidth * 0.16f, roundedRadius, 0.001f);

    float squircleRadius = Theme.computeKeyBorderRadius("squircle", keyWidth, shapeRadius, false, 0.2f);
    assertEquals("When customBorder is disabled, shape radius must be preserved",
        keyWidth * 0.28f, squircleRadius, 0.001f);

    float customRadius = 0.25f;
    float scaledRadius = Theme.computeKeyBorderRadius("rounded", keyWidth, shapeRadius, true, customRadius);
    assertEquals("When customRadius > 0, radius is calculated from keyWidth",
        customRadius * keyWidth, scaledRadius, 0.001f);
  }

  @Test
  public void testThemeCategorizationAndStyleResolutionCoversAllThirtyTwoThemes()
  {
    String[] themes = {
      "system", "dark", "light", "black", "oled_black", "white", "monet",
      "graphite_pro", "gruvbox_dark", "solarized_dark", "dracula", "nord",
      "tokyo_night", "catppuccin_mocha", "catppuccin_latte", "sinhala_sand",
      "lanka_maroon", "high_contrast",
      "cyberpunk_neon", "sunset_glow", "aurora_flow", "ocean_breeze",
      "emerald_forest", "midnight_purple", "royal_gold", "rose_quartz", "citrus_pop",
      "dumbara_weave", "honeycomb", "school_notebook", "denim_stitch", "planet_orbit"
    };

    Map<ThemePicker.ThemeCategory, Integer> counts =
        new EnumMap<>(ThemePicker.ThemeCategory.class);
    for (String t : themes)
    {
      ThemePicker.ThemeCategory cat = ThemePicker.categoryOf(t);
      assertNotNull("Theme " + t + " must belong to a defined ThemePicker category", cat);
      assertNotNull("Theme " + t + " must belong to a defined ThemeCatalog category",
          ThemeCatalog.categoryOf(t));
      assertTrue("Theme " + t + " must resolve to a non-zero style resource",
          ThemeCatalog.resolveStyleId(mockResources, t, mockPrefs) != 0);
      counts.put(cat, counts.getOrDefault(cat, 0) + 1);
    }

    assertEquals("Total curated themes must be 32", 32, themes.length);
    assertEquals(Integer.valueOf(2), counts.get(ThemePicker.ThemeCategory.SYSTEM));
    assertEquals(Integer.valueOf(3), counts.get(ThemePicker.ThemeCategory.LIGHT));
    assertEquals(Integer.valueOf(4), counts.get(ThemePicker.ThemeCategory.DARK));
    assertEquals(Integer.valueOf(1), counts.get(ThemePicker.ThemeCategory.HIGH_CONTRAST));
    assertEquals(Integer.valueOf(2), counts.get(ThemePicker.ThemeCategory.SRI_LANKA));
    assertEquals(Integer.valueOf(6), counts.get(ThemePicker.ThemeCategory.TERMINAL));
    assertEquals(Integer.valueOf(9), counts.get(ThemePicker.ThemeCategory.VIBRANT));
    assertEquals(Integer.valueOf(5), counts.get(ThemePicker.ThemeCategory.PATTERNS));
  }

  @Test
  public void testSinhalaSublabelPreservesComplexUnicodeLigatures()
  {
    String complexKra = "\u0D9A\u0DCA\u200D\u0DBB"; // ක්‍ර
    String complexKsha = "\u0D9A\u0DCA\u200D\u0DC2"; // ක්ෂ

    assertTrue("Complex Sinhala ligature with ZWJ must be detected as complex script",
        Keyboard2View.isComplexScript(complexKra));
    assertTrue("Complex Sinhala ligature must be detected as complex script",
        Keyboard2View.isComplexScript(complexKsha));
    assertFalse("Plain ASCII text should not be flagged as complex script",
        Keyboard2View.isComplexScript("ABC"));
  }

  @Test
  public void testTouchHitMarginTolerance()
  {
    assertTrue("Touch margin tolerance should be at least 4 pixels",
        Keyboard2View.TOUCH_MARGIN_TOLERANCE_PX >= 4.0f);
  }

  @Test
  public void keyboardHeightAndRowScalingClampSafelyAcrossExtremes() throws Exception
  {
    Config config = new Config();
    Field prefsField = Config.class.getDeclaredField("_prefs");
    prefsField.setAccessible(true);
    prefsField.set(config, mockPrefs);

    // Extreme low (1%) clamps to 10%
    when(mockPrefs.getInt("keyboard_height", 30)).thenReturn(1);
    config.refresh(mockResources, false, null);
    int minHeight = config.keyboard_rows_height_pixels;

    // Default (30%) sits strictly between min and max
    when(mockPrefs.getInt("keyboard_height", 30)).thenReturn(30);
    config.refresh(mockResources, false, null);
    int defaultHeight = config.keyboard_rows_height_pixels;

    // Extreme high (200%) clamps to 65%
    when(mockPrefs.getInt("keyboard_height", 30)).thenReturn(200);
    config.refresh(mockResources, false, null);
    int maxHeight = config.keyboard_rows_height_pixels;

    assertTrue("Row height must remain positive at minimum clamp", minHeight > 0);
    assertTrue("Default height must exceed minimum clamp", defaultHeight > minHeight);
    assertTrue("Maximum clamp must exceed default height", maxHeight > defaultHeight);

    // resolveMaxRowHeight bounds rows when IME window offers limited vertical room
    assertEquals(Float.POSITIVE_INFINITY,
        Keyboard2View.resolveMaxRowHeight(0, 10f, 4f), 0f);
    assertEquals(95f,
        Keyboard2View.resolveMaxRowHeight(400, 20f, 4f), 0.001f);
    assertEquals(1f,
        Keyboard2View.resolveMaxRowHeight(10, 50f, 4f), 0.001f);
  }
}
