package com.lakmal.keycraftsinhala;

import android.os.Handler;
import com.lakmal.keycraftsinhala.suggestions.Suggestions;
import com.lakmal.keycraftsinhala.transliteration.PhoneticRule;
import com.lakmal.keycraftsinhala.transliteration.PhoneticRuleSet;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import juloo.cdict.Cdict;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SuggestionsTest
{
  private Config config;
  private Suggestions suggestions;
  private Suggestions.Callback callback;

  @Before
  public void setUp()
  {
    config = new Config();
    config.editor_config = new EditorConfig();
    config.editor_config.should_show_candidates_view = true;
    config.suggestions_enabled = true;
    config.quick_calculator_enabled = true;
    callback = mock(Suggestions.Callback.class);
    suggestions = new Suggestions(callback, config);
  }

  @Test
  public void emptyWordPublishesClearedCandidatesWithoutClipboardPreview()
  {
    suggestions.started();
    suggestions.currently_typed_word("2+2");
    assertEquals("= 4", suggestions.suggestions[0]);
    clearInvocations(callback);
    suggestions.currently_typed_word("");
    assertEquals(0, suggestions.count);
    assertNull(suggestions.suggestions[0]);
    verify(callback).set_suggestions(suggestions);
  }

  @Test
  public void startingWithoutClipboardStillPublishesEmptyState()
  {
    config.clipboard_suggestion_enabled = false;
    suggestions.started();
    verify(callback).set_suggestions(suggestions);
  }

  @Test
  public void ambiguousSinhalaPrefixKeepsLiteralSpellingVisible()
  {
    config.sinhala_transliteration = true;
    suggestions.started();
    suggestions.currently_typed_word("la");
    assertTrue(Arrays.asList(suggestions.suggestions).contains("la"));
    assertNotEquals("la", suggestions.suggestions[0]);
    assertEquals("la", suggestions.suggestions[Suggestions.VISIBLE_COUNT - 1]);
    assertTrue(suggestions.count > Suggestions.VISIBLE_COUNT);
    assertNotNull(suggestions.suggestions[Suggestions.VISIBLE_COUNT]);
  }

  @Test
  public void sensitiveEditorDoesNotGenerateProductivityCandidates()
  {
    config.editor_config.is_sensitive_input = true;
    suggestions.started();
    suggestions.currently_typed_word("2+2");
    assertEquals(0, suggestions.count);
  }

  @Test
  public void hostOptOutOverridesAllFeaturesAndClearsPreviousCandidates()
  {
    suggestions.started();
    suggestions.currently_typed_word("2+2");
    assertEquals(1, suggestions.count);
    config.sinhala_transliteration = true;
    config.smart_snippets_enabled = true;
    config.clipboard_suggestion_enabled = true;
    config.editor_config.should_show_candidates_view = false;
    suggestions.started();
    clearInvocations(callback);

    suggestions.currently_typed_word("2+2");
    suggestions.currently_typed_word("amma");
    suggestions.currently_typed_word("//lk");
    suggestions.set_predictions(Arrays.asList("private prediction"));

    assertEquals(0, suggestions.count);
    assertNull(suggestions.clipboard_full_text);
    assertNull(suggestions.emoji_suggestion);
    verifyNoInteractions(callback);
  }

  @Test
  public void privateModeDropsExistingCandidatesAndPredictions()
  {
    suggestions.started();
    suggestions.set_predictions(Arrays.asList("previous editor"));
    config.editor_config.is_sensitive_input = true;
    suggestions.started();
    clearInvocations(callback);
    suggestions.set_predictions(Arrays.asList("private prediction"));
    suggestions.currently_typed_word("2+2");
    assertEquals(0, suggestions.count);
    assertNull(suggestions.suggestions[0]);
    verifyNoInteractions(callback);
  }

  @Test
  public void wiredSinhalaLearnerSurfacesLearnedCorrectionForUnknownWord()
  {
    config.sinhala_transliteration = true;
    SinhalaLearner learner = new SinhalaLearner((android.content.SharedPreferences) null);
    learner.recordCorrection("keycraftword", "සිංහලවචනය");
    suggestions.setSinhalaLearner(learner);
    suggestions.started();

    suggestions.currently_typed_word("keycraftword");

    assertTrue("Expected learned correction in suggestions",
        Arrays.asList(suggestions.suggestions).contains("සිංහලවචනය"));
  }

  @Test
  public void sensitiveInputSuppressesSinhalaLearnerSuggestions()
  {
    config.sinhala_transliteration = true;
    SinhalaLearner learner = new SinhalaLearner((android.content.SharedPreferences) null);
    learner.recordCorrection("keycraftword", "සිංහලවචනය");
    suggestions.setSinhalaLearner(learner);
    config.editor_config.is_sensitive_input = true;
    suggestions.started();

    suggestions.currently_typed_word("keycraftword");

    assertEquals(0, suggestions.count);
    assertFalse(Arrays.asList(suggestions.suggestions).contains("සිංහලවචනය"));
  }

  @Test
  public void staleAsyncSuggestionResultNeverOverwritesNewerQuery() throws Exception
  {
    File dictFile = new File("assets/dict/si.dict");
    assertTrue(dictFile.exists());
    Cdict[] dicts = Cdict.of_bytes(Files.readAllBytes(dictFile.toPath()));
    config.current_dictionary_name = "si";
    config.current_dictionary = dicts[0];

    List<Runnable> queuedBg = new ArrayList<>();
    Handler immediateMain = mock(Handler.class);
    when(immediateMain.post(any(Runnable.class))).thenAnswer(inv -> {
      ((Runnable) inv.getArgument(0)).run();
      return true;
    });
    suggestions.setAsyncExecutor(queuedBg::add, immediateMain);
    suggestions.started();
    clearInvocations(callback);

    // Fire an earlier query ("ක") followed immediately by a newer query ("කර").
    suggestions.currently_typed_word("ක");
    suggestions.currently_typed_word("කර");
    assertEquals(2, queuedBg.size());

    // Newer task finishes first and publishes "කර" candidates.
    queuedBg.get(1).run();
    assertTrue(suggestions.count > 0);
    String[] newerSnapshot = Arrays.copyOf(suggestions.suggestions, suggestions.count);
    for (String s : newerSnapshot)
      assertTrue("Expected newer prefix match for කර, got: " + s, s.startsWith("කර"));

    // Stale task runs late: must be completely discarded without invoking callback or clobbering suggestions.
    clearInvocations(callback);
    queuedBg.get(0).run();
    verifyNoInteractions(callback);
    assertEquals(newerSnapshot.length, suggestions.count);
    assertArrayEquals(newerSnapshot, Arrays.copyOf(suggestions.suggestions, suggestions.count));
  }

  @Test
  public void phoneticRuleSetBucketLookupPreservesNdhRuleAndReusesInstances()
  {
    String[][] rules = {
      { "nd", "ඳ" },
      { "ndh", "ඳ" },
      { "n", "න" },
      { "th", "ත" },
      { "t", "ට" }
    };
    PhoneticRule first = PhoneticRuleSet.findLongestMatch("ndha", 0, rules);
    PhoneticRule second = PhoneticRuleSet.findLongestMatch("ndha", 0, rules);
    assertNotNull(first);
    assertEquals("ndh", first.input);
    assertSame("Expected cached PhoneticRule instance (zero allocation)", first, second);

    PhoneticRule ndOnly = PhoneticRuleSet.findLongestMatch("nda", 0, rules);
    assertNotNull(ndOnly);
    assertEquals("nd", ndOnly.input);

    // Ensure "nd" does not match when input starts with "ndh" even if "ndh" isn't in the rule table.
    String[][] withoutNdh = { { "nd", "ඳ" }, { "n", "න" } };
    PhoneticRule guarded = PhoneticRuleSet.findLongestMatch("ndha", 0, withoutNdh);
    assertNotNull(guarded);
    assertEquals("n", guarded.input);
  }

  @Test
  public void emptyPointersReturnsSingletonEmptyModifiers()
  {
    Pointers pointers = new Pointers(mock(Pointers.IPointerEventHandler.class), config);
    assertSame(Pointers.Modifiers.EMPTY, pointers.getModifiers());
  }

  @Test
  public void transientPreferenceKeysSkipFullLayoutRebuild()
  {
    assertTrue(Keyboard2.isTransientPreferenceKey("floating_offset_x"));
    assertTrue(Keyboard2.isTransientPreferenceKey("floating_offset_y"));
    assertFalse(Keyboard2.isTransientPreferenceKey("theme"));
    assertFalse(Keyboard2.isTransientPreferenceKey("floating_keyboard"));
    assertFalse(Keyboard2.isTransientPreferenceKey(null));
  }
}
