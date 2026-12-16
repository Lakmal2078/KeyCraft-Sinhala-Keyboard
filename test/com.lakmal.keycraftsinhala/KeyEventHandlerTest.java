package com.lakmal.keycraftsinhala;

import android.os.Handler;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;
import com.lakmal.keycraftsinhala.suggestions.Suggestions;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class KeyEventHandlerTest
{
  private KeyEventHandler.IReceiver receiver;
  private Config config;
  private InputConnection connection;
  private KeyEventHandler handler;
  private Suggestions suggestions;
  private StringBuilder document;

  @Before
  public void setUp()
  {
    config = new Config();
    config.literal_singlish = false; // Exercise legacy live composition unless a test opts into literal preview.
    config.editor_config = new EditorConfig();
    config.editor_config.initial_text_before_cursor = "";
    config.editor_config.should_show_candidates_view = true;
    config.suggestions_enabled = true;
    config.quick_calculator_enabled = true;
    config.smart_snippets_enabled = true;
    config.suggestions_add_space = true;
    connection = mock(InputConnection.class);
    when(connection.setComposingText(any(CharSequence.class), anyInt())).thenReturn(true);
    when(connection.getExtractedText(any(), anyInt())).thenAnswer(call -> {
      android.view.inputmethod.ExtractedText pos = new android.view.inputmethod.ExtractedText();
      pos.selectionStart = pos.selectionEnd = document.length();
      return pos;
    });
    document = new StringBuilder();
    when(connection.getTextBeforeCursor(anyInt(), anyInt())).thenAnswer(call ->
        document.substring(Math.max(0, document.length() - (int)call.getArgument(0))));
    when(connection.getTextAfterCursor(anyInt(), anyInt())).thenReturn("");
    when(connection.commitText(any(CharSequence.class), anyInt())).thenAnswer(call -> {
      document.append((CharSequence)call.getArgument(0));
      return true;
    });
    when(connection.deleteSurroundingText(anyInt(), anyInt())).thenAnswer(call -> {
      int count = call.getArgument(0);
      document.delete(Math.max(0, document.length() - count), document.length());
      return true;
    });
    receiver = mock(KeyEventHandler.IReceiver.class);
    when(receiver.getCurrentInputConnection()).thenReturn(connection);
    when(receiver.getHandler()).thenReturn(mock(Handler.class));
    suggestions = new Suggestions(receiver, config);
    handler = new KeyEventHandler(config, receiver, suggestions);
    handler.started();
  }

  private void type(String text)
  {
    for (int i = 0; i < text.length(); i++)
      handler.key_up(KeyValue.makeCharKey(text.charAt(i)), Pointers.Modifiers.EMPTY);
  }

  @Test
  public void literalPreviewPreservesEnglishAndConvertsOnlyOnSelection()
  {
    config.literal_singlish = new Config().literal_singlish;
    assertTrue(config.literal_singlish);
    config.sinhala_transliteration = true;
    type("API");
    handler.handle_space_bar();
    assertEquals("API ", document.toString());
    type("niwaradhi");
    verify(connection).setComposingText("niwaradhi", 1);
    assertEquals("නිවැරදි", suggestions.suggestions[0]);
    handler.suggestion_entered("නිවැරදි", false);
    assertEquals("API නිවැරදි", document.toString());
  }

  @Test
  public void directSinhalaTapCommitsBeforePublishingSuggestions()
  {
    config.sinhala_transliteration = true;
    config.literal_singlish = true;
    when(receiver.isSinhalaLayout()).thenReturn(true);
    when(connection.getTextBeforeCursor(anyInt(), anyInt())).thenAnswer(call -> document.toString());
    for (String key : new String[]{"ක", "ෙ", "ර"})
    {
      clearInvocations(receiver, connection);
      type(key);
      org.mockito.InOrder calls = inOrder(connection, receiver);
      calls.verify(connection).commitText(key, 1);
      calls.verify(receiver).set_suggestions(suggestions);
      verify(connection, never()).setComposingText(any(), anyInt());
    }
    assertEquals("කෙර", document.toString());
  }

  @Test
  public void directKeysReplaceOnlyThePriorSign()
  {
    when(connection.getTextBeforeCursor(anyInt(), anyInt())).thenAnswer(call -> document.toString());
    type("කෙේර");
    assertEquals("කේර", document.toString());
    handler.handle_backspace();
    handler.handle_backspace();
    assertEquals("ක", document.toString());
  }

  @Test
  public void candidateKeepsPrecedingComma()
  {
    type("මල,ගෙ");
    handler.suggestion_entered("ගෙදර", false);
    assertEquals("මල,ගෙදර", document.toString());
  }

  @Test
  public void candidateTapArmsUndoForThatReplacement()
  {
    type("teh");
    handler.suggestion_entered("the");
    assertEquals("the ", document.toString());
    handler.handle_backspace();
    assertEquals("teh ", document.toString());
  }

  @Test
  public void nextWordTapCannotReusePreviousReplacement()
  {
    type("teh");
    handler.suggestion_entered("the");
    handler.suggestion_entered("world");
    handler.handle_backspace();
    assertEquals("the world ", document.toString());
    verify(connection, never()).deleteSurroundingText(6, 0);
    verify(connection, atLeastOnce()).sendKeyEvent(any(KeyEvent.class));
    assertNull(handler.last_replaced_word);
  }

  @Test
  public void editingRestartDropsReplacementMetadata()
  {
    type("teh");
    handler.suggestion_entered("the");
    handler.started();
    assertNull(handler.last_replaced_word);
    assertNull(handler._last_action);
  }

  @Test
  public void clipboardPaneCommitsLiteralAsciiInSinhalaMode()
  {
    config.sinhala_transliteration = true;
    handler.paste_from_clipboard_pane("amma");
    assertEquals("amma", document.toString());
    assertEquals("amma", handler._typedword.get());
    assertEquals(0, handler._sinhala_buffer.length());
    verify(connection, never()).setComposingText(any(), anyInt());
  }

  @Test
  public void clipboardCandidateUsesFullLiteralText()
  {
    config.sinhala_transliteration = true;
    suggestions.clipboard_full_text = "amma\nhello";
    handler.suggestion_entered("📋 amma hello");
    assertEquals("amma\nhello", document.toString());
    assertNull(handler.last_replaced_word);
  }

  @Test
  public void calculatorReceivesAndReplacesTheWholeExpression()
  {
    type("(2+3)*4");
    assertEquals("= 20", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);
    assertEquals("20 ", document.toString());
  }

  @Test
  public void spaceAutocompletePreservesNumberedListsAndCitations()
  {
    config.space_bar_auto_complete = true;
    for (String literal : new String[] { "(1)", "(2023)", "(.5)" })
    {
      type(literal);
      handler.key_up(KeyValue.getKeyByName("space"), Pointers.Modifiers.EMPTY);
    }
    assertEquals("(1) (2023) (.5) ", document.toString());
  }

  @Test
  public void functionAndCommaExpressionsReachCalculator()
  {
    type("sqrt(144)");
    assertEquals("= 12", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);
    type("1,000*2");
    assertEquals("= 2000", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);
    assertEquals("12 2000 ", document.toString());
  }

  @Test
  public void functionNameIsRestoredToLiteralAtBracketInSinhalaMode()
  {
    config.sinhala_transliteration = true;
    type("sqrt(144)");
    assertEquals("= 12", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);
    assertEquals("12 ", document.toString());
  }

  @Test
  public void snippetAliasesWorkWhenTypedInSinhalaMode()
  {
    config.sinhala_transliteration = true;
    type("//lk");
    assertEquals("ශ්‍රී ලංකා", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);
    type("..sinhala");
    assertEquals("සිංහල", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);
    assertEquals("ශ්‍රී ලංකා සිංහල ", document.toString());
    verify(connection, never()).setComposingText(any(), anyInt());
  }

  @Test
  public void passwordEditorDoesNotTrackOrTransliterateTypedText()
  {
    type("old");
    handler._typedword.delayed_refresh();
    config.editor_config.is_sensitive_input = true;
    config.editor_config.is_password_input = true;
    config.sinhala_transliteration = true;
    handler.started();
    clearInvocations(connection);

    type("private");
    handler._typedword.delayed_refresh_run.run();
    handler.selection_updated(0, 7, 7, -1, -1);
    handler.selection_updated(7, 0, 7, -1, -1);

    assertEquals("oldprivate", document.toString());
    assertEquals("", handler._typedword.get());
    assertEquals(0, suggestions.count);
    assertEquals(0, handler._sinhala_buffer.length());
    assertTrue(handler._typedword.is_selection_not_empty());
    verify(connection, never()).setComposingText(any(), anyInt());
    verify(connection, never()).getTextBeforeCursor(anyInt(), anyInt());
    verify(connection, never()).getSurroundingText(anyInt(), anyInt(), anyInt());
  }

  @Test
  public void spaceCommitsSinhalaTransliterationInsteadOfFirstSuggestion()
  {
    config.sinhala_transliteration = true;
    type("ka");

    assertEquals("කළා", suggestions.suggestions[0]);
    handler.handle_space_bar();

    assertEquals("ක ", document.toString());
    assertEquals(0, handler._sinhala_buffer.length());
    assertTrue(suggestions.is_prediction);
  }

  @Test
  public void tappingSinhalaSuggestionStillCommitsSelectedCandidate()
  {
    config.sinhala_transliteration = true;
    type("ka");

    assertEquals("කළා", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0]);

    assertEquals("කළා ", document.toString());
    assertEquals(0, handler._sinhala_buffer.length());
    assertTrue(suggestions.is_prediction);
  }

  @Test
  public void incognitoEditorAllowsSinhalaTransliterationWithoutTracking()
  {
    type("old");
    handler._typedword.delayed_refresh();
    config.editor_config.is_sensitive_input = true;
    config.editor_config.is_password_input = false;
    config.sinhala_transliteration = true;
    handler.started();
    clearInvocations(connection);

    type("sinhala");
    handler.handle_space_bar();

    assertEquals("oldසිංහල ", document.toString());
    assertEquals("", handler._typedword.get());
    assertEquals(0, suggestions.count);
    assertEquals(0, handler._sinhala_buffer.length());
  }

  private void liveComposition()
  {
    config.sinhala_transliteration = true;
    config.editor_config.use_commit_replace_composing = true;
  }

  @Test public void liveAmmaBackspaceRemovesVisibleUnits()
  {
    liveComposition();
    type("amma");
    assertEquals("අම්මා", document.toString());
    handler.handle_backspace();
    assertEquals("අම්ම", document.toString());
    handler.handle_backspace();
    assertEquals("අම", document.toString());
    handler.handle_backspace();
    assertEquals("අ", document.toString());
    handler.handle_backspace();
    assertEquals("", document.toString());
  }

  @Test public void liveOtherVowelAndViramaDeletion()
  {
    liveComposition();
    type("kaa");
    assertEquals("කා", document.toString());
    handler.handle_backspace();
    assertEquals("ක", document.toString());
    handler.handle_backspace();
    type("amm");
    assertEquals("අම්ම්", document.toString());
    handler.handle_backspace();
    assertEquals("අම්ම", document.toString());
  }

  @Test public void liveBackspaceAndRetypingUseTheWholeWord()
  {
    liveComposition();
    type("nirmanaya");
    assertEquals("නිර්මාණය", document.toString());
    handler.key_up(KeyValue.getKeyByName("backspace"), Pointers.Modifiers.EMPTY);
    assertEquals("නිර්මාණ", document.toString());
    type("yak");
    assertEquals("නිර්මාණයක්", document.toString());
    handler.handle_space_bar();
    assertEquals("නිර්මාණයක් ", document.toString());
  }

  @Test public void liveBackspaceLetsTheUserReplaceAVowelSign()
  {
    config.sinhala_transliteration = true;
    type("amma");
    handler.key_up(KeyValue.getKeyByName("backspace"), Pointers.Modifiers.EMPTY);
    verify(connection).setComposingText("අම්ම", 1);
    type("i");
    verify(connection).setComposingText("අම්මි", 1);
    handler.handle_space_bar();
    assertEquals("අම්මි ", document.toString());
  }

  @Test public void liveBackspaceLetsTheUserRetypeAVowelInAnIrregularSpelling()
  {
    liveComposition();
    type("nirmanaya");
    handler.handle_backspace();
    handler.handle_backspace();
    handler.handle_backspace();
    assertEquals("නිර්ම", document.toString());
    type("aa");
    assertEquals("නිර්මා", document.toString());
  }

  @Test public void literalSuggestionsUseTheCorrectSpellingAfterBackspace()
  {
    liveComposition();
    config.literal_singlish = true;
    type("nirmanayax");
    handler.handle_backspace();
    assertEquals("nirmanaya", document.toString());
    assertEquals("නිර්මාණය", suggestions.suggestions[0]);
    handler.suggestion_entered(suggestions.suggestions[0], false);
    assertEquals("නිර්මාණය", document.toString());
  }

  @Test public void liveEditedSuggestionPreservesPrefix()
  {
    type("x, ");
    liveComposition();
    type("amma");
    handler.handle_backspace();
    handler.suggestion_entered("අම්මා", false);
    assertEquals("x, අම්මා", document.toString());
  }

  @Test public void liveEditedCompositionDoesNotRestoreDeletedSign()
  {
    liveComposition();
    type("amma");
    handler.handle_backspace();
    type("ka");
    assertEquals("අම්මක", document.toString());
    handler.handle_space_bar();
    assertEquals("අම්මක ", document.toString());
  }

  @Test public void liveCursorAndSelectionFinishComposition()
  {
    config.sinhala_transliteration = true;
    type("amma");
    handler.handle_backspace();
    verify(connection).setComposingText("අම්ම", 1);
    handler.selection_updated(4, 2, 2, 0, 4);
    verify(connection).finishComposingText();
    type("amma");
    handler.selection_updated(5, 1, 3, 0, 5);
    verify(connection, times(2)).finishComposingText();
  }

  @Test public void liveModeRefreshFinishesEditedComposition()
  {
    config.sinhala_transliteration = true;
    type("amma");
    handler.handle_backspace();
    config.sinhala_transliteration = false;
    handler.started();
    verify(connection).finishComposingText();
    type("ක");
    config.sinhala_transliteration = true;
    handler.started();
    type("amma");
    verify(connection, atLeastOnce()).setComposingText("අම්මා", 1);
  }

  @Test public void literalBackspaceStillRemovesLatinCharacter()
  {
    liveComposition();
    config.literal_singlish = true;
    type("amma");
    handler.handle_backspace();
    assertEquals("amm", document.toString());
  }

  @Test
  public void directSinhalaJoinersRequireConsonantAndVirama()
  {
    when(receiver.isSinhalaLayout()).thenReturn(true);
    when(connection.getTextBeforeCursor(anyInt(), anyInt())).thenAnswer(call -> document.toString());
    for (String name : new String[]{"zwj", "zwnj"})
    {
      document.setLength(0);
      KeyValue joiner = KeyValue.getKeyByName(name);
      handler.key_up(joiner, Pointers.Modifiers.EMPTY);
      assertEquals("", document.toString());
      type("ක්");
      handler.key_up(joiner, Pointers.Modifiers.EMPTY);
      assertEquals("ක්" + joiner.getChar(), document.toString());
      handler.key_up(joiner, Pointers.Modifiers.EMPTY);
      assertEquals("ක්" + joiner.getChar(), document.toString());
    }
  }

  @Test public void defaultLiteralModePreservesMixedInputAndPaste()
  {
    config.literal_singlish = new Config().literal_singlish;
    config.editor_config.use_commit_replace_composing = true;
    config.sinhala_transliteration = true;
    for (String input : new String[]{"API", "hello", "example.com", "me@example.com",
        "x=main(42)", "123", "aayuboovan"})
    {
      String previous = document.toString();
      type(input);
      handler.handle_space_bar();
      assertEquals(previous + input + " ", document.toString());
    }
    type("API");
    handler.paste_from_clipboard_pane("hello");
    assertTrue(document.toString().endsWith("APIhello"));
    type("aayuboovan");
    handler.suggestion_entered("ආයුබෝවන්", false);
    assertTrue(document.toString().endsWith("APIhelloආයුබෝවන්"));
  }

  @Test public void rejectedCompositionCannotArmLearningOrUndo()
  {
    config.sinhala_transliteration = true;
    when(connection.setComposingText(any(CharSequence.class), anyInt())).thenReturn(false);
    type("a");
    assertEquals("", handler._sinhala_buffer.toString());
    assertNull(handler.last_replaced_word);
    assertNull(handler._last_committed_sinhala);
  }
}
