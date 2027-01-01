package com.lakmal.keycraftsinhala.config;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import com.lakmal.keycraftsinhala.R;

/**
 * Single source of truth for theme style resolution, legacy theme migration,
 * and ThemePicker category mapping.
 */
public final class ThemeCatalog
{
  public static final String DEFAULT_THEME = "graphite_pro";
  public enum Category
  {
    PATTERNS,
    SYSTEM,
    LIGHT,
    DARK,
    HIGH_CONTRAST,
    SRI_LANKA,
    TERMINAL,
    VIBRANT
  }

  private ThemeCatalog() {}

  public static boolean isNightMode(int uiMode)
  {
    return (uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
  }

  public static int resolveStyleId(Resources res, String themeName, SharedPreferences prefs)
  {
    int uiMode = (res == null || res.getConfiguration() == null) ? 0 :
        res.getConfiguration().uiMode;
    boolean night = isNightMode(uiMode);
    if (themeName == null)
      return night ? R.style.Dark : R.style.Light;
    switch (themeName)
    {
      case "system":
        if (prefs != null)
        {
          String pairTheme = night
              ? prefs.getString("night_theme", "dark")
              : prefs.getString("day_theme", "light");
          if (pairTheme != null && !"system".equals(pairTheme))
            return resolveStyleId(res, pairTheme, null);
        }
        return night ? R.style.Dark : R.style.Light;
      case "monet":
        return night ? R.style.MonetDark : R.style.MonetLight;
      case "light": return R.style.Light;
      case "black": return R.style.Black;
      case "oled_black": return R.style.OledBlack;
      case "dark": return R.style.Dark;
      case "white": return R.style.White;
      case "desert": return R.style.Desert;
      case "jungle": return R.style.Jungle;
      case "monetlight": return R.style.MonetLight;
      case "monetdark": return R.style.MonetDark;
      case "rosepine": return R.style.RosePine;
      case "everforestlight": return R.style.EverforestLight;
      case "cobalt": return R.style.Cobalt;
      case "dracula": return R.style.Dracula;
      case "catppuccin_mocha": return R.style.CatppuccinMocha;
      case "catppuccin_latte": return R.style.CatppuccinLatte;
      case "tokyo_night": return R.style.TokyoNight;
      case "nord": return R.style.Nord;
      case "cyberpunk_neon": return R.style.CyberpunkNeon;
      case "sunset_glow": return R.style.SunsetGlow;
      case "lanka_maroon": return R.style.LankaMaroon;
      case "emerald_forest": return R.style.EmeraldForest;
      case "midnight_purple": return R.style.MidnightPurple;
      case "midnight_ocean": return R.style.MidnightOcean;
      case "graphite_pro": return R.style.GraphitePro;
      case "quiet_teal": return R.style.QuietTeal;
      case "matrix_green": return R.style.MatrixGreen;
      case "arctic_blue": return R.style.ArcticBlue;
      case "royal_gold": return R.style.RoyalGold;
      case "sinhala_sand": return R.style.SinhalaSand;
      case "soft_lavender": return R.style.SoftLavender;
      case "gruvbox_dark": return R.style.GruvboxDark;
      case "gruvbox_light": return R.style.GruvboxLight;
      case "solarized_dark": return R.style.SolarizedDark;
      case "sepia_warm": return R.style.SepiaWarm;
      case "high_contrast": return R.style.HighContrast;
      case "high_contrast_yellow": return R.style.HighContrastYellow;
      case "lanka_blue": return R.style.LankaBlue;
      case "unexpected_keyboard": return R.style.UnexpectedKeyboard;
      case "rose_quartz": return R.style.RoseQuartz;
      case "ocean_breeze": return R.style.OceanBreeze;
      case "citrus_pop": return R.style.CitrusPop;
      case "dumbara_weave": return R.style.DumbaraWeave;
      case "honeycomb": return R.style.Honeycomb;
      case "school_notebook": return R.style.SchoolNotebook;
      case "denim_stitch": return R.style.DenimStitch;
      case "planet_orbit": return R.style.PlanetOrbit;
      case "copper_night": return R.style.CopperNight;
      case "berry_noir": return R.style.BerryNoir;
      case "mint_matcha": return R.style.MintMatcha;
      case "glass": return R.style.Glass;
      case "aurora_flow": return R.style.AuroraFlow;
      case "zen_minimal": return R.style.ZenMinimal;
      case "soft_3d": return R.style.Soft3D;
      case "pixel_retro": return R.style.PixelRetro;
      // Deprecated aliases for backwards compatibility
      case "epaperblack":
      case "altblack":
        return R.style.Black;
      case "epaper":
        return R.style.White;
      case "pine":
      case "forest_mist":
        return R.style.EmeraldForest;
      case "quantum_neon":
      case "sinhala_tech":
      case "amoled_cyan":
        return R.style.CyberpunkNeon;
      case "cyber_purple":
        return R.style.MidnightPurple;
      case "neon_rose":
      case "gradientpurplepink":
        return R.style.SunsetGlow;
      case "sinhala_heritage":
        return R.style.LankaMaroon;
      case "aurora":
      case "ocean_teal":
        return R.style.MidnightOcean;
      default:
        return night ? R.style.Dark : R.style.Light;
    }
  }

  /** Map legacy theme preferences to the supported curated theme catalog. */
  public static String migrateThemePreference(String theme)
  {
    if (theme == null) return DEFAULT_THEME;
    switch (theme)
    {
      case "system": case "dark": case "light": case "black": case "oled_black":
      case "white": case "monet": case "graphite_pro": case "gruvbox_dark":
      case "solarized_dark": case "dracula": case "nord": case "tokyo_night":
      case "catppuccin_mocha": case "catppuccin_latte": case "sinhala_sand":
      case "lanka_maroon": case "high_contrast":
      case "dumbara_weave": case "honeycomb": case "school_notebook":
      case "denim_stitch": case "planet_orbit":
        return theme;
      case "monetlight": case "monetdark":
        return "monet";
      case "gruvbox_light": case "everforestlight": case "sepia_warm":
      case "desert": case "soft_lavender": case "rose_quartz": case "ocean_breeze": case "citrus_pop":
      case "mint_matcha": case "glass": case "soft_3d": case "zen_minimal":
        return "light";
      case "epaper": return "white";
      case "epaperblack": case "altblack": return "black";
      case "rosepine": case "midnight_purple": case "midnight_ocean":
      case "arctic_blue": case "cobalt": case "quiet_teal": case "copper_night":
      case "berry_noir": case "aurora_flow": case "pixel_retro":
      case "unexpected_keyboard": case "lanka_blue":
        return "graphite_pro";
      case "jungle": case "emerald_forest": case "pine": case "forest_mist":
        return "sinhala_sand";
      case "cyberpunk_neon": case "matrix_green": case "sunset_glow":
      case "royal_gold": case "quantum_neon": case "sinhala_tech":
      case "amoled_cyan": case "cyber_purple": case "neon_rose":
      case "gradientpurplepink": case "sinhala_heritage": case "aurora":
      case "ocean_teal":
        return "lanka_maroon";
      case "high_contrast_yellow":
        return "high_contrast";
      default:
        return DEFAULT_THEME;
    }
  }

  public static Category categoryOf(String key)
  {
    if (key == null) return null;
    switch (key)
    {
      case "dumbara_weave":
      case "honeycomb":
      case "school_notebook":
      case "denim_stitch":
      case "planet_orbit":
        return Category.PATTERNS;
      case "system":
      case "monet":
        return Category.SYSTEM;
      case "light":
      case "white":
      case "gruvbox_light":
      case "catppuccin_latte":
        return Category.LIGHT;
      case "dark":
      case "black":
      case "oled_black":
      case "graphite_pro":
        return Category.DARK;
      case "high_contrast":
      case "high_contrast_yellow":
        return Category.HIGH_CONTRAST;
      case "sinhala_sand":
      case "lanka_maroon":
      case "lanka_blue":
      case "sinhala_heritage":
        return Category.SRI_LANKA;
      case "gruvbox_dark":
      case "solarized_dark":
      case "dracula":
      case "nord":
      case "tokyo_night":
      case "catppuccin_mocha":
        return Category.TERMINAL;
      case "cyberpunk_neon":
      case "sunset_glow":
      case "aurora_flow":
      case "ocean_breeze":
      case "emerald_forest":
      case "midnight_purple":
      case "royal_gold":
      case "rose_quartz":
      case "citrus_pop":
      case "midnight_ocean":
      case "quiet_teal":
      case "arctic_blue":
      case "soft_lavender":
      case "berry_noir":
      case "mint_matcha":
      case "copper_night":
      case "cobalt":
      case "rosepine":
      case "desert":
      case "jungle":
        return Category.VIBRANT;
      default:
        return null;
    }
  }
}
