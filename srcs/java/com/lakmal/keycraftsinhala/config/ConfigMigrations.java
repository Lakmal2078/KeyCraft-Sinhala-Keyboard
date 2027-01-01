package com.lakmal.keycraftsinhala.config;

import android.content.SharedPreferences;
import com.lakmal.keycraftsinhala.Logs;
import com.lakmal.keycraftsinhala.prefs.LayoutsPreference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Versioned SharedPreferences schema migrations extracted from Config.
 */
public final class ConfigMigrations
{
  public static final int CONFIG_VERSION = 6;

  private ConfigMigrations() {}

  /** Normalize stale values that no longer exist in the numpad preference list. */
  public static String migrateShowNumpadPreference(String value)
  {
    if ("never".equals(value) || "landscape".equals(value) || "always".equals(value))
      return value;
    return "never";
  }

  public static void migrate(SharedPreferences prefs)
  {
    int savedVersion = prefs.getInt("version", 0);
    Logs.debug_config_migration(savedVersion, CONFIG_VERSION);
    if (savedVersion == CONFIG_VERSION)
      return;
    SharedPreferences.Editor e = prefs.edit();
    e.putInt("version", CONFIG_VERSION);
    switch (savedVersion)
    {
      case 0:
        List<LayoutsPreference.Layout> l = new ArrayList<>();
        l.add(migrateLayout(prefs.getString("layout", "system")));
        String sndLayout = prefs.getString("second_layout", "none");
        if (sndLayout != null && !sndLayout.equals("none"))
          l.add(migrateLayout(sndLayout));
        String customLayout = prefs.getString("custom_layout", "");
        if (customLayout != null && !customLayout.equals(""))
          l.add(LayoutsPreference.CustomLayout.parse(customLayout));
        LayoutsPreference.save_to_preferences(e, l);
        // Fallthrough
      case 1:
        boolean addNumberRow = prefs.getBoolean("number_row", false);
        e.putString("number_row", addNumberRow ? "no_symbols" : "no_number_row");
        // Fallthrough
      case 2:
        if (!prefs.contains("number_entry_layout"))
          e.putString("number_entry_layout",
              prefs.getBoolean("pin_entry_enabled", true) ? "pin" : "number");
        // Fallthrough
      case 3:
        if (prefs.contains("switch_input_immediate"))
          e.putString("change_method_key_replacement",
              prefs.getBoolean("switch_input_immediate", false) ? "prev" : "picker");
        // Fallthrough
      case 4:
        if (prefs.contains("theme"))
          e.putString("theme", ThemeCatalog.migrateThemePreference(
              prefs.getString("theme", ThemeCatalog.DEFAULT_THEME)));
        if (prefs.contains("day_theme"))
          e.putString("day_theme", ThemeCatalog.migrateThemePreference(
              prefs.getString("day_theme", "light")));
        if (prefs.contains("night_theme"))
          e.putString("night_theme", ThemeCatalog.migrateThemePreference(
              prefs.getString("night_theme", "dark")));
        Set<String> oldFavorites = prefs.getStringSet("favorite_themes", null);
        if (oldFavorites != null)
        {
          Set<String> migratedFavorites = new HashSet<>();
          for (String favorite : oldFavorites)
            migratedFavorites.add(ThemeCatalog.migrateThemePreference(favorite));
          e.putStringSet("favorite_themes", migratedFavorites);
        }
        // Fallthrough
      case 5:
        if (prefs.contains("show_numpad"))
          e.putString("show_numpad",
              migrateShowNumpadPreference(prefs.getString("show_numpad", "never")));
        // Fallthrough
      default:
        break;
    }
    e.apply();
  }

  private static LayoutsPreference.Layout migrateLayout(String name)
  {
    if (name == null || name.equals("system"))
      return new LayoutsPreference.SystemLayout();
    return new LayoutsPreference.NamedLayout(name);
  }
}
