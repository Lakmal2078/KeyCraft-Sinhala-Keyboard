package com.lakmal.keycraftsinhala;

import android.content.Intent;
import android.content.res.Resources;
import android.os.Handler;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import com.lakmal.keycraftsinhala.suggestions.CandidatesView;
import com.lakmal.keycraftsinhala.suggestions.Suggestions;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.MockMakers;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class InputPrivacyTest
{
  private Config config;
  private Config previousConfig;
  private Keyboard2 keyboard;

  @Before
  public void setUp() throws Exception
  {
    previousConfig = Config.globalConfig();
    config = new Config();
    config.editor_config = new EditorConfig();
    config.suggestions_enabled = true;
    config.sinhala_transliteration = true;
    config.quick_calculator_enabled = true;
    config.smart_snippets_enabled = true;
    config.clipboard_suggestion_enabled = true;
    setField(Config.class, null, "_globalConfig", config);
    keyboard = mock(Keyboard2.class, CALLS_REAL_METHODS);
    setField(Keyboard2.class, keyboard, "_config", config);
  }

  @After
  public void tearDown() throws Exception
  {
    setField(Config.class, null, "_globalConfig", previousConfig);
  }

  @Test
  public void sensitiveFlagsHideCandidatesWhileNoSuggestionsKeepsCandidatesVisible() throws Exception
  {
    for (int flags : new int[] { InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
        InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT })
    {
      refreshEditor(InputType.TYPE_CLASS_TEXT | flags, 0);
      assertFalse(config.editor_config.is_sensitive_input);
      assertTrue(config.editor_config.is_no_suggestions);
      assertTrue(config.editor_config.should_show_candidates_view);
      assertTrue((Boolean)invoke("should_show_candidates"));
    }

    refreshEditor(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    assertTrue(config.editor_config.is_sensitive_input);
    assertFalse(config.editor_config.should_show_candidates_view);
    assertFalse((Boolean)invoke("should_show_candidates"));

    refreshEditor(InputType.TYPE_CLASS_TEXT, 0);
    assertFalse(config.editor_config.is_sensitive_input);
    assertFalse(config.editor_config.is_no_suggestions);
    assertTrue(config.editor_config.should_show_candidates_view);
    assertTrue((Boolean)invoke("should_show_candidates"));
  }

  @Test
  public void translateNeverReadsOrExportsPasswordSelections() throws Exception
  {
    for (int inputType : new int[] {
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD })
    {
      refreshEditor(inputType, 0);
      assertTrue(config.editor_config.is_sensitive_input);
      assertTrue(config.editor_config.is_password_input);
      invoke("launch_translate");
    }
    verify(keyboard, never()).getCurrentInputConnection();
    verify(keyboard, never()).getPackageManager();
    verify(keyboard, never()).startActivity(any(Intent.class));
  }

  @Test
  public void privateEditorBlocksTranslateAndRestoresToolbarOnOrdinaryInput() throws Exception
  {
    ViewGroup toolbar = mock(ViewGroup.class);
    View translate = mock(View.class);
    when(toolbar.findViewById(R.id.toolbar_btn_translate)).thenReturn(translate);
    setField(Keyboard2.class, keyboard, "_quick_toolbar", toolbar);
    setField(Keyboard2.class, keyboard, "_candidates_view", mock(CandidatesView.class));

    refreshEditor(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    assertTrue(config.editor_config.is_sensitive_input);
    assertFalse(config.editor_config.is_password_input);
    assertFalse(config.editor_config.should_show_candidates_view);
    invoke("launch_translate");
    invoke("update_top_bar_visibility");
    verify(translate).setEnabled(false);
    verify(keyboard, never()).getCurrentInputConnection();
    verify(keyboard, never()).startActivity(any(Intent.class));

    refreshEditor(InputType.TYPE_CLASS_TEXT, 0);
    assertFalse(config.editor_config.is_sensitive_input);
    assertFalse(config.editor_config.is_password_input);
    invoke("update_top_bar_visibility");
    verify(translate).setEnabled(true);
  }

  @Test
  public void translationFailureLogsNoSelectionOrExceptionMessage() throws Exception
  {
    doThrow(new SecurityException("synthetic private selection"))
      .when(keyboard).getCurrentInputConnection();
    List<String> warnings = new ArrayList<>();
    Logs._warn_sink = warnings::add;
    try
    {
      invoke("launch_translate");
    }
    finally
    {
      Logs._warn_sink = null;
    }
    assertEquals(java.util.Collections.singletonList("Unable to launch translation: SecurityException"), warnings);
    assertFalse(warnings.get(0).contains("synthetic private selection"));
    verify(keyboard, never()).startActivity(any(Intent.class));
  }

  @Test
  public void oversizedSelectionBlocksTranslateLaunch() throws Exception
  {
    refreshEditor(InputType.TYPE_CLASS_TEXT, 0);
    InputConnection ic = mock(InputConnection.class);
    when(ic.getSelectedText(0)).thenReturn("a".repeat(Keyboard2.MAX_TRANSLATE_CHARS + 1));
    doReturn(ic).when(keyboard).getCurrentInputConnection();

    invoke("launch_translate");

    verify(keyboard, never()).startActivity(any(Intent.class));
  }

  @Test
  public void emojiRecentsAreNotPersistedOnSensitiveInput()
  {
    refreshEditor(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    assertFalse(EmojiGridView.shouldPersistEmojiRecents(config));
    refreshEditor(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 0);
    assertFalse(EmojiGridView.shouldPersistEmojiRecents(config));
    refreshEditor(InputType.TYPE_CLASS_TEXT, 0);
    assertTrue(EmojiGridView.shouldPersistEmojiRecents(config));
  }

  @Test
  public void wordDeleteAndForwardDeleteNeverReadSensitiveEditorText()
  {
    refreshEditor(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, 0);
    KeyEventHandler.IReceiver recv = mock(KeyEventHandler.IReceiver.class);
    InputConnection ic = mock(InputConnection.class);
    when(recv.getCurrentInputConnection()).thenReturn(ic);
    when(recv.getHandler()).thenReturn(mock(Handler.class));
    KeyEventHandler handler = new KeyEventHandler(
        config, recv, new Suggestions(mock(Suggestions.Callback.class), config));

    handler.handle_delete_word();
    handler.handle_forward_delete_word();

    verify(ic, never()).getTextBeforeCursor(anyInt(), anyInt());
    verify(ic, never()).getTextAfterCursor(anyInt(), anyInt());
    verify(ic, atLeastOnce()).sendKeyEvent(any());
  }

  @Test
  public void autocapitalisationSelectionUpdateDoesNotReadWhenDisabled()
  {
    InputConnection ic = mock(InputConnection.class);
    Autocapitalisation autocap = new Autocapitalisation(mock(Handler.class), (e, d) -> {});
    refreshEditor(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, 0);
    config.autocapitalisation = true;
    autocap.started(config, ic);
    autocap.selection_updated(3, 0);
    verify(ic, never()).getTextAfterCursor(anyInt(), anyInt());
  }

  @Test
  public void pinnedClipboardStoreEnforcesItemAndLengthBounds()
  {
    List<String> input = new ArrayList<>();
    input.add("x".repeat(PinnedClipboardStore.MAX_ENTRY_CHARS + 50));
    for (int i = 0; i < PinnedClipboardStore.MAX_PINNED_ITEMS + 10; i++)
      input.add("item-" + i);
    List<String> sanitized = PinnedClipboardStore.sanitizeEntries(input);
    assertEquals(PinnedClipboardStore.MAX_PINNED_ITEMS, sanitized.size());
    assertEquals(PinnedClipboardStore.MAX_ENTRY_CHARS, sanitized.get(0).length());
  }

  @Test
  public void customLayoutXmlRejectsOversizedPayload()
  {
    String huge = "<keyboard>" + " ".repeat(KeyboardData.MAX_CUSTOM_LAYOUT_XML_CHARS) + "</keyboard>";
    try
    {
      KeyboardData.load_string_exn(huge);
      fail("Expected IllegalArgumentException for oversized custom layout XML");
    }
    catch (IllegalArgumentException expected)
    {
      assertTrue(expected.getMessage().contains("maximum"));
    }
    catch (Exception other)
    {
      fail("Unexpected exception: " + other);
    }
  }

  @Test
  public void directBootLearnedPrefsMigrationSkipsUnknownLegacyTypes()
  {
    android.content.Context ctx = mock(android.content.Context.class);
    android.content.Context deviceCtx = mock(android.content.Context.class);
    android.os.UserManager um = mock(android.os.UserManager.class);
    android.content.SharedPreferences legacy = mock(android.content.SharedPreferences.class);
    android.content.SharedPreferences target = mock(android.content.SharedPreferences.class);
    android.content.SharedPreferences.Editor legacyEditor = mock(android.content.SharedPreferences.Editor.class);
    android.content.SharedPreferences.Editor targetEditor = mock(android.content.SharedPreferences.Editor.class);

    when(ctx.getSystemService(android.os.UserManager.class)).thenReturn(um);
    when(um.isUserUnlocked()).thenReturn(true);
    when(ctx.getApplicationContext()).thenReturn(ctx);
    when(ctx.isDeviceProtectedStorage()).thenReturn(false);
    when(ctx.createDeviceProtectedStorageContext()).thenReturn(deviceCtx);
    when(deviceCtx.getSharedPreferences("learned", android.content.Context.MODE_PRIVATE)).thenReturn(legacy);
    when(ctx.getSharedPreferences("learned", android.content.Context.MODE_PRIVATE)).thenReturn(target);

    java.util.Map<String, Object> legacyEntries = new java.util.LinkedHashMap<>();
    legacyEntries.put("valid_str", "අම්මා");
    legacyEntries.put("unexpected_obj", new Object());
    doReturn(legacyEntries).when(legacy).getAll();
    when(target.contains(anyString())).thenReturn(false);
    when(target.edit()).thenReturn(targetEditor);
    when(targetEditor.putString(anyString(), anyString())).thenReturn(targetEditor);
    when(targetEditor.commit()).thenReturn(true);
    when(legacy.edit()).thenReturn(legacyEditor);
    when(legacyEditor.clear()).thenReturn(legacyEditor);
    when(legacyEditor.commit()).thenReturn(true);

    assertSame(target, DirectBootAwarePreferences.get_learned_prefs(ctx, "learned"));
    verify(targetEditor).putString("valid_str", "අම්මා");
    verify(legacyEditor).clear();
  }

  private void refreshEditor(int inputType, int options)
  {
    EditorInfo info = mock(EditorInfo.class);
    info.inputType = inputType;
    info.imeOptions = options;
    info.packageName = "synthetic.editor";
    config.editor_config.refresh(info, mock(Resources.class));
  }

  private Object invoke(String name) throws Exception
  {
    Method method = Keyboard2.class.getDeclaredMethod(name);
    method.setAccessible(true);
    return method.invoke(keyboard);
  }

  private static void setField(Class<?> type, Object target, String name, Object value)
      throws Exception
  {
    Field field = type.getDeclaredField(name);
    field.setAccessible(true);
    field.set(target, value);
  }
}
