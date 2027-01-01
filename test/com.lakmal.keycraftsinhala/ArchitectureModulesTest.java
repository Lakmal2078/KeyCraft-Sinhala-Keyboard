package com.lakmal.keycraftsinhala;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import com.lakmal.keycraftsinhala.config.ConfigMigrations;
import com.lakmal.keycraftsinhala.config.ThemeCatalog;
import com.lakmal.keycraftsinhala.dict.DictionaryDownloader;
import com.lakmal.keycraftsinhala.suggestions.SuggestionPolicy;
import com.lakmal.keycraftsinhala.suggestions.Suggestions;
import com.lakmal.keycraftsinhala.transliteration.SinglishLexicon;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ArchitectureModulesTest
{
  @Test
  public void singlishLexiconLoadsExternalizedClasspathResources()
  {
    assertTrue("Expected >1300 externalized Singlish words", SinglishLexicon.wordCount() >= 1300);
    assertEquals("අම්මා", SinglishLexicon.lookupWord("amma"));
    assertEquals("නිවැරදි", SinglishLexicon.lookupWord("niwaradhi"));
    assertEquals("ශ්‍රී ලංකාව", SinglishLexicon.phrases().get("sri lanka"));
    assertEquals("අම්මා", SinhalaTransliterator.transliterateWord("amma"));
    assertEquals("ශ්‍රී ලංකාව", SinhalaTransliterator.transliterate("sri lanka"));
  }

  @Test
  public void gestureWorksInPureJvmTestWithInjectedCircleSensitivity()
  {
    Gesture g = new Gesture(0, 2);
    assertEquals(Gesture.Name.Swipe, g.get_gesture());
    assertFalse(g.changed_direction(1)); // delta 1 < 2
    assertTrue(g.changed_direction(3));  // delta 3 >= 2 -> clockwise circle
    assertEquals(Gesture.Name.Circle, g.get_gesture());
    assertTrue(g.changed_direction(1));  // reverses -> cancelled
    assertEquals(Gesture.Name.None, g.get_gesture());
  }

  @Test
  public void suggestionPolicyEvaluatesCandidatesWithoutGlobalConfig()
  {
    EditorInfo prose = mock(EditorInfo.class);
    prose.inputType = InputType.TYPE_CLASS_TEXT;
    prose.imeOptions = 0;
    prose.packageName = "com.example.chat";
    assertTrue(SuggestionPolicy.should_show_candidates(prose, true));
    assertFalse(SuggestionPolicy.should_show_candidates(prose, false));

    EditorInfo termux = mock(EditorInfo.class);
    termux.inputType = InputType.TYPE_NULL;
    termux.imeOptions = 0;
    termux.packageName = "com.termux";
    assertFalse(SuggestionPolicy.should_show_candidates(termux, true));
    assertTrue(SuggestionPolicy.is_terminal_package("com.termux.x11"));
  }

  @Test
  public void suggestionsAcceptsInjectedClipboardSupplierWithoutStaticService()
  {
    Config cfg = new Config();
    cfg.editor_config = new EditorConfig();
    cfg.editor_config.should_show_candidates_view = true;
    cfg.suggestions_enabled = true;
    cfg.clipboard_suggestion_enabled = true;
    Suggestions.Callback cb = mock(Suggestions.Callback.class);
    Suggestions s = new Suggestions(cb, cfg);
    s.setClipboardSupplier(() -> "injected clip text");
    // In JVM unit tests VERSION.SDK_INT defaults to 0; test dismissal path directly.
    s.dismiss_clipboard_suggestion();
    assertFalse(s.should_show_clipboard_suggestion("injected clip text"));
    assertTrue(s.should_show_clipboard_suggestion("different clip text"));
  }

  @Test
  public void themeCatalogUnifiesStyleResolutionMigrationAndCategory()
  {
    Resources res = mock(Resources.class);
    Configuration conf = new Configuration();
    conf.uiMode = Configuration.UI_MODE_NIGHT_YES;
    when(res.getConfiguration()).thenReturn(conf);

    assertEquals(R.style.DumbaraWeave, ThemeCatalog.resolveStyleId(res, "dumbara_weave", null));
    assertEquals(ThemeCatalog.Category.PATTERNS, ThemeCatalog.categoryOf("dumbara_weave"));
    assertEquals("dumbara_weave", ThemeCatalog.migrateThemePreference("dumbara_weave"));
    assertEquals("lanka_maroon", ThemeCatalog.migrateThemePreference("sinhala_heritage"));
    assertEquals(R.style.Dark, ThemeCatalog.resolveStyleId(res, "unknown_theme", null));
  }

  @Test
  public void configMigrationsNormalizesLegacyNumpadAndBumpsVersion()
  {
    assertEquals("never", ConfigMigrations.migrateShowNumpadPreference("1"));
    assertEquals("always", ConfigMigrations.migrateShowNumpadPreference("always"));

    SharedPreferences prefs = mock(SharedPreferences.class);
    SharedPreferences.Editor editor = mock(SharedPreferences.Editor.class, RETURNS_SELF);
    when(prefs.getInt("version", 0)).thenReturn(5);
    when(prefs.contains("show_numpad")).thenReturn(true);
    when(prefs.getString("show_numpad", "never")).thenReturn("1");
    when(prefs.edit()).thenReturn(editor);

    ConfigMigrations.migrate(prefs);

    verify(editor).putInt("version", ConfigMigrations.CONFIG_VERSION);
    verify(editor).putString("show_numpad", "never");
    verify(editor).apply();
  }

  @Test
  public void dictionaryDownloaderUrlValidatesLocale() throws Exception
  {
    assertTrue(DictionaryDownloader.urlOfDictionary("si").toString().endsWith("/si.dict"));
    try
    {
      DictionaryDownloader.urlOfDictionary("../evil");
      fail("Expected IllegalArgumentException");
    }
    catch (IllegalArgumentException expected) {}
  }
}
