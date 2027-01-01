package com.lakmal.keycraftsinhala;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import juloo.cdict.Cdict;
import com.lakmal.keycraftsinhala.dict.Dictionaries;
import com.lakmal.keycraftsinhala.prefs.CustomExtraKeysPreference;
import com.lakmal.keycraftsinhala.prefs.ExtraKeysPreference;
import com.lakmal.keycraftsinhala.prefs.LayoutsPreference;

public class Config
{
  // Keep in sync with the theme preference's default in res/xml/settings.xml.
  public static final String DEFAULT_THEME =
      com.lakmal.keycraftsinhala.config.ThemeCatalog.DEFAULT_THEME;

  /**
   * Width of the Android phones is around 300-600dp in portrait, 600-1400dp in landscape,
   * depending on the user's size settings.
   *
   * 600 dp seems a reasonable midpoint to determine whether the current orientation of the device is "wide"
   * (landsacpe, tablet, unfolded foldable etc.) or not, to switch to a different layout.
   */
  public static final int WIDE_DEVICE_THRESHOLD = 600;

  private final SharedPreferences _prefs;

  // From resources
  public final float marginTop;
  public final float keyPadding;

  public final float labelTextSize;
  public final float sublabelTextSize;

  // From preferences
  /** [null] represent the [system] layout. */
  public List<KeyboardData> layouts;
  public boolean show_numpad = false;
  // From the 'numpad_layout' option, also apply to the numeric pane.
  public boolean inverse_numpad = false;
  public boolean add_number_row;
  public boolean number_row_symbols;
  public float swipe_dist_px;
  public float slide_step_px;
  public boolean suggestions_enabled;
  public boolean suggestions_add_space;
  // Let the system handle vibration when false.
  public boolean vibrate_custom;
  // Control the vibration if [vibrate_custom] is true.
  public long vibrate_duration;
  public boolean sound_on_keypress;
  public long longPressTimeout;
  public long longPressInterval;
  public boolean keyrepeat_enabled;
  public float margin_bottom;
  public int keyboard_rows_height_pixels;
  public int screenHeightPixels;
  public float horizontal_margin;
  public float key_vertical_margin;
  public float key_horizontal_margin;
  public int labelBrightness; // 0 - 255
  public int keyboardOpacity; // 0 - 255
  public float customBorderRadius; // 0 - 1
  public float customBorderLineWidth; // dp
  public int keyOpacity; // 0 - 255
  public int keyActivatedOpacity; // 0 - 255
  public boolean double_tap_lock_shift;
  public float characterSize; // Ratio
  public int theme; // Values are R.style.*
  public boolean theme_follows_system = false;
  public boolean autocapitalisation;
  public KeyValue change_method_key_replacement;
  public NumberLayout selected_number_layout;
  public boolean borderConfig;
  /** User-selected key corner style; "theme" preserves the theme-defined radius. */
  public String keyShape = "theme";
  public int circle_sensitivity;
  public boolean clipboard_history_enabled;
  public int clipboard_history_duration;
  public boolean space_bar_auto_complete;
  public boolean sinhala_transliteration;
  public boolean literal_singlish = true;
  public boolean double_space_period;
  public boolean physical_keyboard_hide;
  public Typeface custom_font = null;
  public boolean high_contrast_labels;
  public boolean quick_calculator_enabled;
  public boolean smart_snippets_enabled;
  public boolean clipboard_suggestion_enabled;
  public boolean show_quick_toolbar;
  public String one_hand_mode = "off";
  public boolean floating_keyboard = false;
  public int floating_offset_x = 0;
  public int floating_offset_y = 0;
  public boolean custom_colors_enabled = false;
  public int custom_bg_color = 0xFF1E1E2E;
  public int custom_accent_color = 0xFF3D5AFE;

  // Dynamically set
  /** Configuration options implied by the connected editor. */
  public EditorConfig editor_config;
  public boolean shouldOfferVoiceTyping;
  public ExtraKeys extra_keys_subtype;
  public Map<KeyValue, KeyboardData.PreferredPos> extra_keys_param;
  public Map<KeyValue, KeyboardData.PreferredPos> extra_keys_custom;
  public DeviceLocales device_locales = null;
  public Cdict current_dictionary = null; // Might be 'null'.
  public Cdict emoji_dictionary = null; // Might be 'null'.
  public String current_dictionary_name = null; // Internal name for the current dictionary
  public IKeyEventHandler handler;
  public boolean orientation_landscape = false;
  public boolean foldable_unfolded = false;
  public boolean wide_screen = false;
  /** Index in 'layouts' of the currently used layout. See
      [get_current_layout()] and [set_current_layout()]. */
  int current_layout_narrow;
  int current_layout_wide;
  /** Whether to automatically split the layout. */
  public boolean split_layout;

  /** Package-private constructor for testing and proxy subclassing */
  Config()
  {
    _prefs = null;
    marginTop = 0f;
    keyPadding = 0f;
    labelTextSize = 0.33f;
    sublabelTextSize = 0.22f;
    editor_config = new EditorConfig();
  }

  private Config(SharedPreferences prefs, Resources res,
      Boolean foldableUnfolded, Dictionaries dicts)
  {
    _prefs = prefs;
    editor_config = new EditorConfig();
    // static values
    marginTop = res.getDimension(R.dimen.margin_top);
    keyPadding = res.getDimension(R.dimen.key_padding);
    labelTextSize = 0.33f;
    sublabelTextSize = 0.22f;
    // from prefs
    refresh(res, foldableUnfolded, dicts);
    // initialized later
    shouldOfferVoiceTyping = false;
    extra_keys_subtype = null;
  }

  /*
   ** Reload prefs
   */
  public void refresh(Resources res, Boolean foldableUnfolded, Dictionaries dicts)
  {
    DisplayMetrics dm = res.getDisplayMetrics();
    orientation_landscape = res.getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    foldable_unfolded = Boolean.TRUE.equals(foldableUnfolded);

    float characterSizeScale = 1.f;
    String show_numpad_s = _prefs.getString("show_numpad", "never");
    show_numpad = "always".equals(show_numpad_s);
    int keyboardHeightPercent;
    if (orientation_landscape)
    {
      if ("landscape".equals(show_numpad_s))
        show_numpad = true;
      keyboardHeightPercent = _prefs.getInt(foldable_unfolded ? "keyboard_height_landscape_unfolded" : "keyboard_height_landscape", 42);
      characterSizeScale = 1.25f;
    }
    else
    {
      keyboardHeightPercent = _prefs.getInt(foldable_unfolded ? "keyboard_height_unfolded" : "keyboard_height", 30);
    }
    keyboardHeightPercent = Math.max(10, Math.min(65, keyboardHeightPercent));
    layouts = LayoutsPreference.load_from_preferences(res, _prefs);
    inverse_numpad = _prefs.getString("numpad_layout", "high_first").equals("low_first");
    String number_row = _prefs.getString("number_row", "no_number_row");
    add_number_row = !number_row.equals("no_number_row");
    number_row_symbols = number_row.equals("symbols");
    suggestions_enabled = _prefs.getBoolean("suggestions", true);
    suggestions_add_space = _prefs.getBoolean("suggestions_add_space", true);
    // The baseline for the swipe distance correspond to approximately the
    // width of a key in portrait mode, as most layouts have 10 columns.
    // Multipled by the DPI ratio because most swipes are made in the diagonals.
    // The option value uses an unnamed scale where the baseline is around 25.
    float dpi_ratio = Math.max(dm.xdpi, dm.ydpi) / Math.min(dm.xdpi, dm.ydpi);
    float swipe_scaling = Math.min(dm.widthPixels, dm.heightPixels) / 10.f * dpi_ratio;
    float swipe_dist_value = parseFloatPref(_prefs, "swipe_dist", 15f);
    swipe_dist_px = _prefs.getBoolean("enable_swipes", true)
        ? swipe_dist_value / 25.f * swipe_scaling : Float.POSITIVE_INFINITY;
    float slider_sensitivity = parseFloatPref(_prefs, "slider_sensitivity", 30f) / 100.f;
    slide_step_px = slider_sensitivity * swipe_scaling;
    vibrate_custom = _prefs.getBoolean("vibrate_custom", false);
    vibrate_duration = _prefs.getInt("vibrate_duration", 20);
    sound_on_keypress = _prefs.getBoolean("sound_on_keypress", false);
    longPressTimeout = _prefs.getInt("longpress_timeout", 600);
    longPressInterval = _prefs.getInt("longpress_interval", 65);
    keyrepeat_enabled = _prefs.getBoolean("keyrepeat_enabled", true);
    margin_bottom = get_dip_pref_oriented(dm, "margin_bottom", 7, 3);
    key_vertical_margin = get_dip_pref(dm, "key_vertical_margin", 1.5f) / 100;
    key_horizontal_margin = get_dip_pref(dm, "key_horizontal_margin", 2) / 100;
    // Label brightness is used as the alpha channel
    labelBrightness = _prefs.getInt("label_brightness", 100) * 255 / 100;
    // Keyboard opacity
    keyboardOpacity = _prefs.getInt("keyboard_opacity", 100) * 255 / 100;
    keyOpacity = _prefs.getInt("key_opacity", 100) * 255 / 100;
    keyActivatedOpacity = _prefs.getInt("key_activated_opacity", 100) * 255 / 100;
    // keyboard border settings
    borderConfig = _prefs.getBoolean("border_config", false);
    keyShape = _prefs.getString("key_shape", "theme");
    customBorderRadius = _prefs.getInt("custom_border_radius", 0) / 100.f;
    customBorderLineWidth = get_dip_pref(dm, "custom_border_line_width", 0);
    screenHeightPixels = dm.heightPixels;
    // Row height is proportional to the screen size.
    // The keyboard is keyboardHeightPercent of the screen height on 16/9
    // screens (or less) and with a 3.95 high layout (in KeyboardData unit).
    // Avoid a 48dp floor so portrait/landscape height sliders can shrink rows cleanly.
    float base_height = Math.min(dm.heightPixels, dm.widthPixels * 16.f / 9.f);
    int preferredRowHeight = (int)(base_height * keyboardHeightPercent / 395);
    keyboard_rows_height_pixels = Math.max(1, preferredRowHeight);
    horizontal_margin =
      get_dip_pref_oriented(dm, "horizontal_margin", 3, 28);
    double_tap_lock_shift = _prefs.getBoolean("lock_double_tap", false);
    characterSize =
      _prefs.getFloat("character_size", 1.15f)
      * characterSizeScale;
    String theme_name = _prefs.getString("theme", DEFAULT_THEME);
    theme_follows_system = "system".equals(theme_name) || "monet".equals(theme_name);
    theme = getThemeId(res, theme_name, _prefs);
    autocapitalisation = _prefs.getBoolean("autocapitalisation", true);
    change_method_key_replacement = get_change_method_key_replacement(_prefs);
    extra_keys_param = ExtraKeysPreference.get_extra_keys(_prefs);
    extra_keys_custom = CustomExtraKeysPreference.get(_prefs);
    selected_number_layout = NumberLayout.of_string(_prefs.getString("number_entry_layout", "pin"));
    current_layout_narrow = _prefs.getInt("current_layout_portrait", 0);
    current_layout_wide = _prefs.getInt("current_layout_landscape", 0);
    circle_sensitivity = parseIntPref(_prefs, "circle_sensitivity", 2);
    clipboard_history_enabled = _prefs.getBoolean("clipboard_history_enabled", false);
    clipboard_history_duration = parseIntPref(_prefs, "clipboard_history_duration", 5);
    space_bar_auto_complete = _prefs.getBoolean("space_bar_auto_complete", false);
    literal_singlish = _prefs.getBoolean("literal_singlish", true);
    double_space_period = _prefs.getBoolean("double_space_period", false);
    sinhala_transliteration = _prefs.getBoolean("sinhala_transliteration", true);
    physical_keyboard_hide = _prefs.getString("physical_keyboard_behavior", "hide").equals("hide");
    custom_font = get_custom_font(_prefs.getString("keyboard_font", "default"));
    high_contrast_labels = _prefs.getBoolean("high_contrast_labels", false);
    quick_calculator_enabled = _prefs.getBoolean("quick_calculator_enabled", true);
    smart_snippets_enabled = _prefs.getBoolean("smart_snippets_enabled", true);
    clipboard_suggestion_enabled = _prefs.getBoolean("clipboard_suggestion_enabled", false);
    show_quick_toolbar = _prefs.getBoolean("show_quick_toolbar", true);
    one_hand_mode = _prefs.getString("one_hand_mode", "off");
    floating_keyboard = _prefs.getBoolean("floating_keyboard", false);
    floating_offset_x = _prefs.getInt("floating_offset_x", 0);
    floating_offset_y = _prefs.getInt("floating_offset_y", 0);
    custom_colors_enabled = _prefs.getBoolean("custom_colors_enabled", false);
    custom_bg_color = _prefs.getInt("custom_bg_color", 0xFF1E1E2E);
    custom_accent_color = _prefs.getInt("custom_accent_color", 0xFF3D5AFE);
    float screen_width_dp = dm.widthPixels / dm.density;
    wide_screen = screen_width_dp >= WIDE_DEVICE_THRESHOLD;
    split_layout = get_split_layout();
  }

  public int get_current_layout()
  {
    return (wide_screen)
            ? current_layout_wide : current_layout_narrow;
  }

  public void set_current_layout(int l)
  {
    if (wide_screen)
      current_layout_wide = l;
    else
      current_layout_narrow = l;

    SharedPreferences.Editor e = _prefs.edit();
    e.putInt("current_layout_portrait", current_layout_narrow);
    e.putInt("current_layout_landscape", current_layout_wide);
    e.apply();
  }

  public void set_clipboard_history_enabled(boolean e)
  {
    clipboard_history_enabled = e;
    _prefs.edit().putBoolean("clipboard_history_enabled", e).apply();
  }

  private float get_dip_pref(DisplayMetrics dm, String pref_name, float def)
  {
    float value;
    try { value = _prefs.getInt(pref_name, -1); }
    catch (Exception e) { value = _prefs.getFloat(pref_name, -1f); }
    if (value < 0f)
      value = def;
    return (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, dm));
  }

  /** [get_dip_pref] depending on orientation. */
  float get_dip_pref_oriented(DisplayMetrics dm, String pref_base_name, float def_port, float def_land)
  {
    final String suffix;
    if (foldable_unfolded) {
      suffix = orientation_landscape ? "_landscape_unfolded" : "_portrait_unfolded";
    } else {
      suffix = orientation_landscape ? "_landscape" : "_portrait";
    }

    float def = orientation_landscape ? def_land : def_port;
    return get_dip_pref(dm, pref_base_name + suffix, def);
  }

  public static boolean isNightMode(int uiMode)
  {
    return (uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
  }

  static int getThemeId(Resources res, String theme_name)
  {
    return com.lakmal.keycraftsinhala.config.ThemeCatalog.resolveStyleId(res, theme_name, null);
  }

  static int getThemeId(Resources res, String theme_name, SharedPreferences prefs)
  {
    return com.lakmal.keycraftsinhala.config.ThemeCatalog.resolveStyleId(res, theme_name, prefs);
  }

  private static Typeface get_custom_font(String font_name)
  {
    switch (font_name)
    {
      case "sans_bold": return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
      case "serif": return Typeface.create(Typeface.SERIF, Typeface.NORMAL);
      case "monospace": return Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
      case "rounded":
        try { return Typeface.create("sans-serif-rounded", Typeface.NORMAL); }
        catch (Throwable t) { return Typeface.create(Typeface.DEFAULT, Typeface.NORMAL); }
      case "default":
      default: return null;
    }
  }

  private static KeyValue get_change_method_key_replacement(SharedPreferences prefs)
  {
    switch (prefs.getString("change_method_key_replacement", "prev"))
    {
      case "prev": return KeyValue.CHANGE_METHOD_PREV;
      case "next": return KeyValue.CHANGE_METHOD_NEXT;
      default:
      case "picker": return KeyValue.CHANGE_METHOD;
    }
  }

  final boolean get_split_layout()
  {
    switch (_prefs.getString("split_layout", "wide"))
    {
      case "wide": return wide_screen;
      case "landscape": return orientation_landscape;
      default: return false;
    }
  }

  private static Config _globalConfig = null;

  public static void initGlobalConfig(SharedPreferences prefs, Resources res,
      Boolean foldableUnfolded, Dictionaries dicts)
  {
    migrate(prefs);
    _globalConfig = new Config(prefs, res, foldableUnfolded, dicts);
    LayoutModifier.init(_globalConfig, res);
  }

  public static Config globalConfig()
  {
    return _globalConfig;
  }

  public static SharedPreferences globalPrefs()
  {
    return _globalConfig._prefs;
  }

  public static interface IKeyEventHandler
  {
    public void key_down(KeyValue value, boolean is_swipe);
    public void key_up(KeyValue value, Pointers.Modifiers mods);
    public void mods_changed(Pointers.Modifiers mods);
    public void suggestion_entered(String text);
    public void finish_composing();
  }

  /** Config migrations (delegated to ConfigMigrations & ThemeCatalog). */
  static String migrateThemePreference(String theme)
  {
    return com.lakmal.keycraftsinhala.config.ThemeCatalog.migrateThemePreference(theme);
  }

  static String migrateShowNumpadPreference(String value)
  {
    return com.lakmal.keycraftsinhala.config.ConfigMigrations.migrateShowNumpadPreference(value);
  }

  public static void migrate(SharedPreferences prefs)
  {
    com.lakmal.keycraftsinhala.config.ConfigMigrations.migrate(prefs);
  }

  static float parseFloatPref(SharedPreferences prefs, String key, float fallback)
  {
    try
    {
      String raw = prefs.getString(key, null);
      if (raw == null)
        return fallback;
      String trimmed = raw.trim();
      if (trimmed.isEmpty())
        return fallback;
      float val = Float.parseFloat(trimmed);
      return (Float.isNaN(val) || Float.isInfinite(val)) ? fallback : val;
    }
    catch (Exception _e)
    {
      return fallback;
    }
  }

  static int parseIntPref(SharedPreferences prefs, String key, int fallback)
  {
    try
    {
      String raw = prefs.getString(key, null);
      if (raw == null)
        return fallback;
      String trimmed = raw.trim();
      if (trimmed.isEmpty())
        return fallback;
      return Integer.parseInt(trimmed);
    }
    catch (Exception _e)
    {
      return fallback;
    }
  }
}
