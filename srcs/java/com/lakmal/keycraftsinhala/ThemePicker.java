package com.lakmal.keycraftsinhala;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Categorized Gboard-inspired theme gallery with live keyboard previews, search, favorites, and explicit Apply action. */
final class ThemePicker
{
  public enum ThemeCategory
  {
    ALL,
    FAVORITES,
    PATTERNS,
    SYSTEM,
    LIGHT,
    DARK,
    HIGH_CONTRAST,
    SRI_LANKA,
    TERMINAL,
    VIBRANT
  }

  private static final String PREF_FAVORITES = "favorite_themes";

  private ThemePicker() {}

  public static ThemeCategory categoryOf(String key)
  {
    if (key == null) return null;
    switch (key)
    {
      case "dumbara_weave":
      case "honeycomb":
      case "school_notebook":
      case "denim_stitch":
      case "planet_orbit":
        return ThemeCategory.PATTERNS;
      case "system":
      case "monet":
        return ThemeCategory.SYSTEM;
      case "light":
      case "white":
      case "gruvbox_light":
      case "catppuccin_latte":
        return ThemeCategory.LIGHT;
      case "dark":
      case "black":
      case "oled_black":
      case "graphite_pro":
        return ThemeCategory.DARK;
      case "high_contrast":
      case "high_contrast_yellow":
        return ThemeCategory.HIGH_CONTRAST;
      case "sinhala_sand":
      case "lanka_maroon":
      case "lanka_blue":
      case "sinhala_heritage":
        return ThemeCategory.SRI_LANKA;
      case "gruvbox_dark":
      case "solarized_dark":
      case "dracula":
      case "nord":
      case "tokyo_night":
      case "catppuccin_mocha":
        return ThemeCategory.TERMINAL;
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
        return ThemeCategory.VIBRANT;
      default:
        return null;
    }
  }

  static final class PickerPalette
  {
    final int cardBackground;
    final int selectedCardBackground;
    final int cardBorder;
    final int primaryText;
    final int secondaryText;
    final int inputBackground;
    final int chipBackground;
    final int accent;
    final int accentText;

    PickerPalette(Context context)
    {
      Resources.Theme theme = context != null ? context.getTheme() : null;
      TypedArray attrs = theme != null ? theme.obtainStyledAttributes(new int[] {
        android.R.attr.colorBackground,
        android.R.attr.textColorPrimary,
        android.R.attr.textColorSecondary,
        android.R.attr.colorAccent
      }) : null;
      int surface = attrs != null ? colorAt(attrs, 0, 0xFFFAFAFA) : 0xFFFAFAFA;
      primaryText = attrs != null ? colorAt(attrs, 1, 0xFF202124) : 0xFF202124;
      secondaryText = attrs != null ? colorAt(attrs, 2, 0xFF666666) : 0xFF666666;
      accent = attrs != null ? colorAt(attrs, 3, 0xFF4285F4) : 0xFF4285F4;
      if (attrs != null)
        attrs.recycle();

      cardBackground = surface;
      selectedCardBackground = blend(surface, accent, 0.16f);
      cardBorder = blend(surface, primaryText, 0.18f);
      inputBackground = blend(surface, secondaryText, 0.12f);
      chipBackground = blend(surface, secondaryText, 0.16f);
      accentText = Theme.getContrastColor(accent);
    }
  }

  private static class CardHolder
  {
    final String value;
    final String entryName;
    final ThemeCategory category;
    final LinearLayout cardView;
    final GradientDrawable cardBg;
    final TextView titleView;
    final TextView starView;
    final TextView checkView;
    MiniKeyboardPreviewView previewView;

    CardHolder(String value, String entryName, ThemeCategory category,
        LinearLayout cardView, GradientDrawable cardBg,
        TextView titleView, TextView starView, TextView checkView)
    {
      this.value = value;
      this.entryName = entryName;
      this.category = category;
      this.cardView = cardView;
      this.cardBg = cardBg;
      this.titleView = titleView;
      this.starView = starView;
      this.checkView = checkView;
    }
  }

  static AlertDialog create(AlertDialog.Builder builder, Resources resources, SharedPreferences prefs)
  {
    final Context context = builder.getContext();
    final PickerPalette palette = new PickerPalette(context);
    final String[] values = (resources != null)
        ? resources.getStringArray(R.array.pref_theme_values) : new String[0];
    final String[] entries = (resources != null)
        ? resources.getStringArray(R.array.pref_theme_entries) : values;
    final String[] selected = { (prefs != null) ? prefs.getString("theme", Config.DEFAULT_THEME) : Config.DEFAULT_THEME };
    final boolean[] borders = { (prefs != null) && prefs.getBoolean("border_config", false) };
    final ThemeCategory[] activeCategory = { ThemeCategory.ALL };
    final String[] currentQuery = { "" };
    final Set<String> favorites = new HashSet<>();
    if (prefs != null)
    {
      Set<String> savedFavs = prefs.getStringSet(PREF_FAVORITES, null);
      if (savedFavs != null)
      {
        favorites.addAll(savedFavs);
      }
    }

    final Map<String, int[]> colorCache = new HashMap<>();

    LinearLayout root = new LinearLayout(context);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8));

    TextView hint = new TextView(context);
    hint.setText(getStringSafe(context, R.string.pref_theme_choose, "Choose a keyboard theme"));
    hint.setTextSize(14);
    hint.setTextColor(palette.secondaryText);
    root.addView(hint, new LinearLayout.LayoutParams(-1, -2));

    // Search bar
    final EditText searchInput = new EditText(context);
    searchInput.setHint(getStringSafe(context, R.string.pref_theme_search_hint, "Search themes…"));
    searchInput.setSingleLine(true);
    searchInput.setTextSize(14);
    searchInput.setBackground(rounded(palette.inputBackground, dp(context, 8)));
    searchInput.setTextColor(palette.primaryText);
    searchInput.setHintTextColor(palette.secondaryText);
    searchInput.setPadding(dp(context, 12), dp(context, 8), dp(context, 12), dp(context, 8));
    LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, -2);
    searchLp.topMargin = dp(context, 6);
    searchLp.bottomMargin = dp(context, 6);
    root.addView(searchInput, searchLp);

    // Category filter chips
    HorizontalScrollView chipScroll = new HorizontalScrollView(context);
    chipScroll.setHorizontalScrollBarEnabled(false);
    LinearLayout chipRow = new LinearLayout(context);
    chipRow.setOrientation(LinearLayout.HORIZONTAL);
    chipRow.setPadding(0, dp(context, 2), 0, dp(context, 6));

    final ThemeCategory[] categories = {
      ThemeCategory.ALL,
      ThemeCategory.FAVORITES,
      ThemeCategory.PATTERNS,
      ThemeCategory.SYSTEM,
      ThemeCategory.LIGHT,
      ThemeCategory.DARK,
      ThemeCategory.HIGH_CONTRAST,
      ThemeCategory.SRI_LANKA,
      ThemeCategory.TERMINAL,
      ThemeCategory.VIBRANT
    };

    final List<TextView> chipViews = new ArrayList<>();
    final List<CardHolder> cardHolders = new ArrayList<>();

    ScrollView scroll = new ScrollView(context);
    LinearLayout gallery = new LinearLayout(context);
    gallery.setOrientation(LinearLayout.VERTICAL);
    gallery.setPadding(0, dp(context, 4), 0, dp(context, 4));

    final TextView noResultsView = new TextView(context);
    noResultsView.setText(getStringSafe(context, R.string.pref_theme_no_results, "No matching themes found"));
    noResultsView.setTextSize(14);
    noResultsView.setGravity(Gravity.CENTER);
    noResultsView.setPadding(0, dp(context, 32), 0, dp(context, 32));
    noResultsView.setTextColor(palette.secondaryText);
    noResultsView.setVisibility(View.GONE);
    gallery.addView(noResultsView, new LinearLayout.LayoutParams(-1, -2));

    for (final ThemeCategory cat : categories)
    {
      final TextView chip = new TextView(context);
      chip.setText(getCategoryLabel(context, cat));
      chip.setTextSize(13);
      chip.setPadding(dp(context, 12), dp(context, 6), dp(context, 12), dp(context, 6));
      chip.setMinWidth(dp(context, 48));
      chip.setMinHeight(dp(context, 48));
      chip.setGravity(Gravity.CENTER);
      LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(-2, -2);
      chipLp.rightMargin = dp(context, 6);
      chip.setLayoutParams(chipLp);
      chip.setContentDescription(getCategoryLabel(context, cat));
      chip.setOnClickListener(v -> {
        activeCategory[0] = cat;
        updateChipStyles(context, chipViews, categories, activeCategory[0], palette);
        filterCards(cardHolders, noResultsView, currentQuery[0], activeCategory[0], favorites);
      });
      chipViews.add(chip);
      chipRow.addView(chip);
    }
    updateChipStyles(context, chipViews, categories, activeCategory[0], palette);
    chipScroll.addView(chipRow);
    root.addView(chipScroll, new LinearLayout.LayoutParams(-1, -2));

    // Build theme cards once
    buildCards(context, gallery, values, entries, selected, borders[0], cardHolders,
        colorCache, favorites, palette, () -> {
          if (activeCategory[0] == ThemeCategory.FAVORITES)
          {
            filterCards(cardHolders, noResultsView, currentQuery[0], activeCategory[0], favorites);
          }
        });

    scroll.addView(gallery, new ScrollView.LayoutParams(-1, -2));
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

    // Search filter listener
    searchInput.addTextChangedListener(new TextWatcher()
    {
      @Override
      public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

      @Override
      public void onTextChanged(CharSequence s, int start, int before, int count)
      {
        currentQuery[0] = (s != null) ? s.toString().trim() : "";
        filterCards(cardHolders, noResultsView, currentQuery[0], activeCategory[0], favorites);
      }

      @Override
      public void afterTextChanged(Editable s) {}
    });

    Switch borderSwitch = new Switch(context);
    borderSwitch.setText(getStringSafe(context, R.string.pref_theme_key_borders, "Key borders"));
    borderSwitch.setTextSize(15);
    borderSwitch.setMinHeight(dp(context, 48));
    borderSwitch.setChecked(borders[0]);
    borderSwitch.setPadding(dp(context, 4), dp(context, 8), dp(context, 4), dp(context, 8));
    borderSwitch.setOnCheckedChangeListener((button, checked) -> {
      borders[0] = checked;
      for (CardHolder holder : cardHolders)
      {
        if (holder.previewView != null)
          holder.previewView.setShowBorders(checked);
      }
    });
    root.addView(borderSwitch, new LinearLayout.LayoutParams(-1, -2));

    String applyLabel = getStringSafe(context, R.string.pref_theme_apply, "Apply");
    return builder.setTitle(R.string.pref_theme)
      .setView(root)
      .setNegativeButton(android.R.string.cancel, null)
      .setPositiveButton(applyLabel, (dialog, which) -> {
        if (prefs != null)
        {
          prefs.edit()
            .putString("theme", selected[0])
            .putBoolean("border_config", borders[0])
            .putStringSet(PREF_FAVORITES, new HashSet<>(favorites))
            .apply();
        }
      })
      .create();
  }

  private static void buildCards(Context context, LinearLayout gallery, String[] values,
      String[] entries, String[] selected, boolean borders, List<CardHolder> cardHolders,
      Map<String, int[]> colorCache, Set<String> favorites, PickerPalette palette,
      Runnable onFavoriteChanged)
  {
    if (values == null) return;
    for (int i = 0; i < values.length; i++)
    {
      final String value = values[i];
      final ThemeCategory cat = categoryOf(value);
      PatternKeyArt art = cat == ThemeCategory.PATTERNS
          ? new PatternKeyArt(PatternKeyArt.design(Config.getThemeId(context.getResources(), value)),
              context.getResources().getDisplayMetrics().density) : null;
      boolean chosen = value.equals(selected[0]);
      int[] colors = colorCache.get(value);
      if (colors == null)
      {
        colors = resolveThemeColors(context, value);
        colorCache.put(value, colors);
      }
      int keyboardColor = colors[0];
      int keyColor = colors[1];
      int textColor = colors[2];
      int activeColor = colors[3];
      int actionKeyColor = colors[4];
      int spaceKeyColor = colors[5];
      boolean hasGradient = colors[6] != 0;
      int gradStart = colors[7];
      int gradEnd = colors[8];

      LinearLayout card = new LinearLayout(context);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setPadding(dp(context, 10), dp(context, 9), dp(context, 10), dp(context, 9));
      GradientDrawable cardBg = rounded(chosen ? palette.selectedCardBackground : palette.cardBackground, dp(context, 12));
      cardBg.setStroke(dp(context, chosen ? 2 : 1), chosen ? palette.accent : palette.cardBorder);
      card.setBackground(cardBg);
      LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, -2);
      cardLp.bottomMargin = dp(context, 8);
      gallery.addView(card, cardLp);

      LinearLayout titleRow = new LinearLayout(context);
      titleRow.setGravity(Gravity.CENTER_VERTICAL);

      TextView title = new TextView(context);
      String entryName = (entries != null && i < entries.length && entries[i] != null) ? entries[i] : value;
      title.setText(entryName);
      title.setTextSize(15);
      title.setTextColor(palette.primaryText);
      title.setTypeface(null, chosen ? Typeface.BOLD : Typeface.NORMAL);
      titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

      // Favorite toggle star
      final TextView star = new TextView(context);
      boolean isFav = favorites.contains(value);
      star.setText(isFav ? "★" : "☆");
      star.setTextSize(20);
      star.setTextColor(isFav ? 0xFFF9A825 : palette.secondaryText);
      star.setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 2));
      star.setMinWidth(dp(context, 48));
      star.setMinHeight(dp(context, 48));
      star.setGravity(Gravity.CENTER);
      star.setContentDescription(isFav
          ? getStringSafe(context, R.string.pref_theme_favorite_remove, "Remove from favorites")
          : getStringSafe(context, R.string.pref_theme_favorite_add, "Add to favorites"));
      star.setOnClickListener(v -> {
        if (favorites.contains(value))
        {
          favorites.remove(value);
          star.setText("☆");
          star.setTextColor(palette.secondaryText);
          star.setContentDescription(getStringSafe(context, R.string.pref_theme_favorite_add, "Add to favorites"));
        }
        else
        {
          favorites.add(value);
          star.setText("★");
          star.setTextColor(0xFFF9A825);
          star.setContentDescription(getStringSafe(context, R.string.pref_theme_favorite_remove, "Remove from favorites"));
        }
        if (onFavoriteChanged != null)
        {
          onFavoriteChanged.run();
        }
      });
      titleRow.addView(star, new LinearLayout.LayoutParams(-2, -2));

      TextView check = new TextView(context);
      check.setText(chosen ? "✓" : "");
      check.setTextSize(22);
      check.setTextColor(palette.accent);
      check.setGravity(Gravity.CENTER);
      titleRow.addView(check, new LinearLayout.LayoutParams(dp(context, 30), -2));
      card.addView(titleRow);

      CardHolder holder = new CardHolder(value, entryName, cat, card, cardBg, title, star, check);
      MiniKeyboardPreviewView preview = new MiniKeyboardPreviewView(
          context, keyboardColor, keyColor, textColor, activeColor, actionKeyColor, spaceKeyColor,
          hasGradient, gradStart, gradEnd, art, borders);
      holder.previewView = preview;
      card.addView(preview, new LinearLayout.LayoutParams(-1, -2));
      card.setContentDescription(entryName + (chosen ? ", selected" : ""));

      card.setOnClickListener(v -> {
        String prev = selected[0];
        selected[0] = value;
        // In-place selection update: zero view allocations or recreation
        for (CardHolder h : cardHolders)
        {
          if (h.value.equals(prev))
          {
            h.cardBg.setColor(palette.cardBackground);
            h.cardBg.setStroke(dp(context, 1), palette.cardBorder);
            h.checkView.setText("");
            h.titleView.setTypeface(null, Typeface.NORMAL);
            h.cardView.setContentDescription(h.entryName);
          }
          else if (h.value.equals(value))
          {
            h.cardBg.setColor(palette.selectedCardBackground);
            h.cardBg.setStroke(dp(context, 2), palette.accent);
            h.checkView.setText("✓");
            h.titleView.setTypeface(null, Typeface.BOLD);
            h.cardView.setContentDescription(h.entryName + ", selected");
          }
        }
      });

      cardHolders.add(holder);
    }
  }

  private static void filterCards(List<CardHolder> cardHolders, TextView noResultsView,
      String query, ThemeCategory category, Set<String> favorites)
  {
    String q = (query != null) ? query.toLowerCase(Locale.ROOT) : "";
    int visibleCount = 0;
    for (CardHolder holder : cardHolders)
    {
      boolean categoryMatch = true;
      if (category == ThemeCategory.FAVORITES)
      {
        categoryMatch = favorites.contains(holder.value);
      }
      else if (category != ThemeCategory.ALL)
      {
        categoryMatch = (holder.category == category);
      }

      boolean queryMatch = true;
      if (!q.isEmpty())
      {
        queryMatch = holder.entryName.toLowerCase(Locale.ROOT).contains(q)
            || holder.value.toLowerCase(Locale.ROOT).contains(q);
      }

      boolean show = categoryMatch && queryMatch;
      holder.cardView.setVisibility(show ? View.VISIBLE : View.GONE);
      if (show)
      {
        visibleCount++;
      }
    }
    noResultsView.setVisibility(visibleCount == 0 ? View.VISIBLE : View.GONE);
  }

  private static void updateChipStyles(Context context, List<TextView> chips,
      ThemeCategory[] categories, ThemeCategory active, PickerPalette palette)
  {
    for (int i = 0; i < chips.size() && i < categories.length; i++)
    {
      TextView chip = chips.get(i);
      boolean isSelected = (categories[i] == active);
      chip.setBackground(rounded(isSelected ? palette.accent : palette.chipBackground, dp(context, 16)));
      chip.setTextColor(isSelected ? palette.accentText : palette.primaryText);
      chip.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
    }
  }

  private static String getCategoryLabel(Context context, ThemeCategory cat)
  {
    if (context != null)
    {
      try
      {
        switch (cat)
        {
          case ALL:
            return getStringSafe(context, R.string.pref_theme_category_all, "All");
          case FAVORITES:
            return getStringSafe(context, R.string.pref_theme_category_favorites, "Favorites");
          case PATTERNS:
            return getStringSafe(context, R.string.pref_theme_category_patterns, "Patterns");
          case SYSTEM:
            return getStringSafe(context, R.string.pref_theme_category_system, "System");
          case LIGHT:
            return getStringSafe(context, R.string.pref_theme_category_light, "Light");
          case DARK:
            return getStringSafe(context, R.string.pref_theme_category_dark, "Dark");
          case HIGH_CONTRAST:
            return getStringSafe(context, R.string.pref_theme_category_high_contrast, "High Contrast");
          case SRI_LANKA:
            return getStringSafe(context, R.string.pref_theme_category_sri_lanka, "Sri Lanka");
          case TERMINAL:
            return getStringSafe(context, R.string.pref_theme_category_terminal, "Terminal");
          case VIBRANT:
            return getStringSafe(context, R.string.pref_theme_category_vibrant, "Vibrant");
        }
      }
      catch (Exception ignored) {}
    }
    switch (cat)
    {
      case ALL: return "All";
      case FAVORITES: return "Favorites";
      case PATTERNS: return "Patterns";
      case SYSTEM: return "System";
      case LIGHT: return "Light";
      case DARK: return "Dark";
      case HIGH_CONTRAST: return "High Contrast";
      case SRI_LANKA: return "Sri Lanka";
      case TERMINAL: return "Terminal";
      case VIBRANT: return "Vibrant";
      default: return "";
    }
  }

  private static String getStringSafe(Context context, int resId, String fallback)
  {
    if (context != null)
    {
      try
      {
        String s = context.getString(resId);
        if (s != null) return s;
      }
      catch (Exception ignored) {}
    }
    return fallback;
  }

  private static int[] resolveThemeColors(Context context, String value)
  {
    Resources.Theme theme = null;
    if (context != null && context.getResources() != null)
    {
      theme = context.getResources().newTheme();
      if (theme != null)
      {
        theme.applyStyle(Config.getThemeId(context.getResources(), value), true);
      }
    }
    if (theme == null && context != null)
    {
      theme = context.getTheme();
    }
    TypedArray colors = theme != null ? theme.obtainStyledAttributes(R.styleable.keyboard) : null;
    int keyboardColor = 0xFF202020;
    int keyColor = 0xFF444444;
    int textColor = Color.WHITE;
    int activeColor = keyColor;
    int actionColor = keyColor;
    int spaceColor = keyColor;
    int hasGradient = 0;
    int gradStart = keyboardColor;
    int gradEnd = keyboardColor;
    if (colors != null)
    {
      keyboardColor = colors.getColor(R.styleable.keyboard_colorKeyboard, 0xFF202020);
      keyColor = colors.getColor(R.styleable.keyboard_colorKey, 0xFF444444);
      textColor = colors.getColor(R.styleable.keyboard_colorLabel, Color.WHITE);
      activeColor = colors.getColor(R.styleable.keyboard_colorKeyActivated, keyColor);
      actionColor = colors.getColor(R.styleable.keyboard_colorKeyAction, keyColor);
      spaceColor = colors.getColor(R.styleable.keyboard_colorKeySpaceBar, keyColor);
      if (colors.hasValue(R.styleable.keyboard_keyboardGradientStart)
          && colors.hasValue(R.styleable.keyboard_keyboardGradientEnd))
      {
        hasGradient = 1;
        gradStart = colors.getColor(R.styleable.keyboard_keyboardGradientStart, keyboardColor);
        gradEnd = colors.getColor(R.styleable.keyboard_keyboardGradientEnd, keyboardColor);
      }
      colors.recycle();
    }
    return new int[] {
      keyboardColor, keyColor, textColor, activeColor, actionColor, spaceColor,
      hasGradient, gradStart, gradEnd
    };
  }

  private static int dp(Context context, float value)
  {
    if (context == null || context.getResources() == null
        || context.getResources().getDisplayMetrics() == null)
    {
      return (int)(value + 0.5f);
    }
    return (int)(value * context.getResources().getDisplayMetrics().density + 0.5f);
  }

  private static int colorAt(TypedArray attributes, int index, int fallback)
  {
    ColorStateList colors = attributes.getColorStateList(index);
    return colors != null ? colors.getDefaultColor() : attributes.getColor(index, fallback);
  }

  private static int blend(int base, int overlay, float fraction)
  {
    float t = Math.max(0f, Math.min(1f, fraction));
    int red = Math.round(Color.red(base) * (1f - t) + Color.red(overlay) * t);
    int green = Math.round(Color.green(base) * (1f - t) + Color.green(overlay) * t);
    int blue = Math.round(Color.blue(base) * (1f - t) + Color.blue(overlay) * t);
    return Color.rgb(red, green, blue);
  }

  private static GradientDrawable rounded(int color, float radius)
  {
    GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(color);
    drawable.setCornerRadius(radius);
    return drawable;
  }

  /** Lightweight single-View canvas preview replacing ~34 TextViews per theme card. */
  static final class MiniKeyboardPreviewView extends View
  {
    private static final String[][] ROWS = {
      { "q", "w", "e", "r", "t", "y", "u", "i", "o", "p" },
      { "a", "s", "d", "f", "g", "h", "j", "k", "l" },
      { "⇧", "z", "x", "c", "v", "b", "n", "m", "⌫" },
      { "?123", ",", "☻", "සිං / EN", ".", "↵" }
    };

    private final int keyboardColor;
    private final int keyColor;
    private final int textColor;
    private final int activeColor;
    private final int actionKeyColor;
    private final int spaceKeyColor;
    private final int enterTextColor;
    private final boolean hasGradient;
    private final int gradStart;
    private final int gradEnd;
    private final PatternKeyArt patternArt;
    private final float density;
    private boolean showBorders;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint keyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int lastGradHeight = -1;

    MiniKeyboardPreviewView(Context context, int keyboardColor, int keyColor, int textColor,
        int activeColor, int actionKeyColor, int spaceKeyColor, boolean hasGradient,
        int gradStart, int gradEnd, PatternKeyArt patternArt, boolean showBorders)
    {
      super(context);
      this.keyboardColor = keyboardColor;
      this.keyColor = keyColor;
      this.textColor = textColor;
      this.activeColor = activeColor;
      this.actionKeyColor = actionKeyColor;
      this.spaceKeyColor = spaceKeyColor;
      this.enterTextColor = Theme.getContrastColor(activeColor);
      this.hasGradient = hasGradient;
      this.gradStart = gradStart;
      this.gradEnd = gradEnd;
      this.patternArt = patternArt;
      this.showBorders = showBorders;
      this.density = (context != null && context.getResources() != null
          && context.getResources().getDisplayMetrics() != null)
          ? context.getResources().getDisplayMetrics().density : 1f;

      bgPaint.setColor(keyboardColor);
      borderPaint.setStyle(Paint.Style.STROKE);
      borderPaint.setStrokeWidth(Math.max(1f, density));
      borderPaint.setColor(0x66808080);
      textPaint.setTextAlign(Paint.Align.CENTER);
      setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setShowBorders(boolean show)
    {
      if (showBorders == show) return;
      showBorders = show;
      invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec)
    {
      int h = Math.round((6 + 27 * 3 + 25 + 3 * 4 + 6) * density);
      int w = getDefaultSize(Math.round(280 * density), widthMeasureSpec);
      setMeasuredDimension(w, resolveSize(h, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas)
    {
      int w = getWidth();
      int h = getHeight();
      if (w <= 0 || h <= 0) return;
      if (hasGradient && lastGradHeight != h)
      {
        bgPaint.setShader(new LinearGradient(0, 0, 0, h, gradStart, gradEnd, Shader.TileMode.CLAMP));
        lastGradHeight = h;
      }
      float bgRadius = 8f * density;
      rect.set(0, 0, w, h);
      canvas.drawRoundRect(rect, bgRadius, bgRadius, bgPaint);

      float padH = 5f * density;
      float padV = 6f * density;
      float rowGap = 3f * density;
      float keyGap = 2f * density;
      float keyRadius = 4f * density;
      float usableW = Math.max(1f, w - padH * 2f);
      float y = padV;

      for (int ri = 0; ri < ROWS.length; ri++)
      {
        String[] row = ROWS[ri];
        float rowH = (ri == 3 ? 25f : 27f) * density;
        float totalWeight = 0f;
        for (int ki = 0; ki < row.length; ki++)
          totalWeight += keyWeight(ri, ki, row.length);
        float x = padH;
        for (int ki = 0; ki < row.length; ki++)
        {
          float kw = usableW * (keyWeight(ri, ki, row.length) / totalWeight);
          float kx = x + keyGap * 0.5f;
          float drawW = Math.max(1f, kw - keyGap);
          boolean isEnter = (ri == 3 && ki == row.length - 1);
          boolean isAction = (ri == 2 && (ki == 0 || ki == row.length - 1)) || (ri == 3 && ki == 0);
          boolean isSpace = (ri == 3 && ki == 3);
          int capColor = isEnter ? activeColor
              : isAction ? actionKeyColor
              : isSpace ? spaceKeyColor
              : keyColor;
          keyPaint.setColor(capColor);
          if (patternArt != null)
          {
            patternArt.draw(canvas, kx, y, Math.round(drawW), Math.round(rowH),
                keyPaint, showBorders ? borderPaint : null, 0f);
          }
          else
          {
            rect.set(kx, y, kx + drawW, y + rowH);
            canvas.drawRoundRect(rect, keyRadius, keyRadius, keyPaint);
            if (showBorders)
              canvas.drawRoundRect(rect, keyRadius, keyRadius, borderPaint);
          }
          textPaint.setColor(isEnter ? enterTextColor : textColor);
          textPaint.setTextSize((isSpace ? 9f : 11f) * density);
          Paint.FontMetrics fm = textPaint.getFontMetrics();
          float textY = y + rowH * 0.5f - (fm.ascent + fm.descent) * 0.5f;
          canvas.drawText(row[ki], kx + drawW * 0.5f, textY, textPaint);
          x += kw;
        }
        y += rowH + rowGap;
      }
    }

    private static float keyWeight(int ri, int ki, int rowLen)
    {
      if (ri == 3 && ki == 3) return 3.2f;
      if ((ri == 3 && ki == rowLen - 1)
          || (ri == 2 && (ki == 0 || ki == rowLen - 1))
          || (ri == 3 && ki == 0))
        return 1.3f;
      return 1.0f;
    }
  }
}