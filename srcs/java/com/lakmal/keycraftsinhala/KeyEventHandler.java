package com.lakmal.keycraftsinhala;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import java.util.Iterator;
import com.lakmal.keycraftsinhala.suggestions.Suggestions;
import com.lakmal.keycraftsinhala.transliteration.PhoneticParser;

public final class KeyEventHandler
  implements Config.IKeyEventHandler,
             ClipboardHistoryService.ClipboardPasteCallback,
             CurrentlyTypedWord.Callback
{
  Config _config;
  IReceiver _recv;
  Autocapitalisation _autocap;
  Suggestions _suggestions;
  CurrentlyTypedWord _typedword;
  /** State of the system modifiers. It is updated whether a modifier is down
      or up and a corresponding key event is sent. */
  Pointers.Modifiers _mods;
  /** Consistent with [_mods]. This is a mutable state rather than computed
      from [_mods] to ensure that the meta state is correct while up and down
      events are sent for the modifier keys. */
  int _meta_state = 0;
  /** Whether to force sending arrow keys to move the cursor when
      [setSelection] could be used instead. */
  boolean _move_cursor_force_fallback = false;
  /** Remember the action that was handled. This is used by autocorrect. */
  LastAction _last_action = null;
  LastAction _next_last_action = null;
  StringBuilder _sinhala_buffer = new StringBuilder();
  // Keep rendered text that no longer matches a prefix of the phonetic input.
  private String _edited_sinhala_prefix = "";
  // A bare consonant can still have a phonetic spelling that ends in a virama.
  private boolean _hide_final_virama = false;

  private boolean has_sinhala_composition()
  {
    return _sinhala_buffer.length() > 0 || !_edited_sinhala_prefix.isEmpty();
  }
  SinhalaLearner _sinhala_learner;
  PersonalWords personalWords;
  private final Context learningContext;
  String _last_committed_sinhala = null;
  String _sinhala_committed_text = "";
  int _max_sinhala_composing_len = 0;
  int _pending_commit_delta_sum = 0;
  boolean _runtime_fallback_commit_replace = false;

  public KeyEventHandler(Config conf, IReceiver recv, Suggestions sg)
  {
    this(conf, recv, sg, null, null);
  }

  public KeyEventHandler(Config conf, IReceiver recv, Suggestions sg, Context context)
  {
    this(conf, recv, sg, context, null);
  }

  public KeyEventHandler(Config conf, IReceiver recv, Suggestions sg, Context context,
      java.util.concurrent.Executor dictExecutor)
  {
    learningContext = context;
    _config = conf;
    _recv = recv;
    Handler handler = recv.getHandler();
    _autocap = new Autocapitalisation(handler,
        this.new Autocapitalisation_callback());
    _mods = Pointers.Modifiers.EMPTY;
    _suggestions = sg;
    _typedword = new CurrentlyTypedWord(handler, this);
    _sinhala_learner = new SinhalaLearner(context);
    personalWords = context == null ? new PersonalWords(null) : PersonalWords.open(context);
    if (_suggestions != null)
    {
      _suggestions.personalWords = personalWords;
      if (context != null)
      {
        if (dictExecutor != null)
          _suggestions.loadSinhalaDictionaryAsync(context, dictExecutor);
        else
          _suggestions.loadSinhalaDictionary(context);
      }
      _suggestions.setSinhalaLearner(_sinhala_learner);
    }
  }

  public void setSinhalaLearner(SinhalaLearner learner)
  {
    _sinhala_learner = learner;
    if (_suggestions != null)
      _suggestions.setSinhalaLearner(learner);
  }

  public SinhalaLearner getSinhalaLearner()
  {
    return _sinhala_learner;
  }

  private boolean is_commit_replace_mode()
  {
    return _config.editor_config.use_commit_replace_composing
        || _runtime_fallback_commit_replace;
  }

  private void reset_sinhala_composing_state()
  {
    _edited_sinhala_prefix = "";
    _hide_final_virama = false;
    _sinhala_committed_text = "";
    _max_sinhala_composing_len = 0;
    _pending_commit_delta_sum = 0;
    _runtime_fallback_commit_replace = false;
  }

  @Override
  public void finish_composing()
  {
    if (has_sinhala_composition())
    {
      if (!is_commit_replace_mode())
      {
        InputConnection conn = _recv.getCurrentInputConnection();
        if (conn != null)
        {
          conn.finishComposingText();
        }
      }
      _sinhala_buffer.setLength(0);
      reset_sinhala_composing_state();
      _suggestions.clear();
      _recv.set_suggestions(_suggestions);
    }
  }

  private static boolean is_ascii_letters(String s)
  {
    if (s == null || s.isEmpty())
      return false;
    int len = s.length();
    for (int i = 0; i < len; i++)
    {
      char c = s.charAt(i);
      if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')))
        return false;
    }
    return true;
  }

  /** Editing just started. */
  public void started()
  {
    // This method also runs when preferences are refreshed during active input.
    // Close any existing composition before resetting its backing state.
    finish_composing();
    if (learningContext != null && !_sinhala_learner.hasPersistentStorage())
    {
      setSinhalaLearner(new SinhalaLearner(learningContext));
      personalWords = PersonalWords.open(learningContext);
      _suggestions.personalWords = personalWords;
    }
    InputConnection ic = _recv.getCurrentInputConnection();
    _autocap.started(_config, ic);
    _suggestions.started();
    _typedword.started(_config, ic);
    _sinhala_buffer.setLength(0);
    reset_sinhala_composing_state();
    _move_cursor_force_fallback =
      _config.editor_config.should_move_cursor_force_fallback;
    previousSpaceNanos = 0;
    _last_action = null;
    _next_last_action = null;
    clearUndo();
    _last_committed_sinhala = null;
  }

  /** Selection has been updated. */
  public void selection_updated(int oldSelStart, int newSelStart, int newSelEnd, int candidatesStart, int candidatesEnd)
  {
    if (undoText != null && (newSelStart != newSelEnd || newSelStart != undoStart + undoText.length()))
      clearUndo();
    if (has_sinhala_composition())
    {
      if (newSelStart != newSelEnd)
      {
        finish_composing();
      }
      else if (is_commit_replace_mode())
      {
        if (oldSelStart >= 0 && newSelStart >= 0)
        {
          int actualDelta = newSelStart - oldSelStart;
          if (_pending_commit_delta_sum == 0)
          {
            if (actualDelta != 0 || newSelStart < _sinhala_committed_text.length())
              finish_composing();
          }
          else
          {
            _pending_commit_delta_sum -= actualDelta;
          }
        }
      }
      else if (candidatesStart != -1 && (newSelStart != candidatesEnd))
      {
        finish_composing();
      }
      else if (candidatesStart != -1 && candidatesEnd > candidatesStart
          && (candidatesEnd - candidatesStart) > _max_sinhala_composing_len)
      {
        recover_from_composing_expansion(newSelStart, candidatesStart, candidatesEnd);
      }
    }
    boolean moved = !has_sinhala_composition() && !_typedword.matchesSelection(newSelStart, newSelEnd);
    java.util.List<String> contextPredictions = java.util.Collections.emptyList();
    if (moved)
    {
      _last_committed_sinhala = null;
      _suggestions.resetContext();
      if (newSelStart == newSelEnd && !_config.editor_config.is_sensitive_input)
      {
        InputConnection editor = _recv.getCurrentInputConnection();
        CharSequence left = editor == null ? null : editor.getTextBeforeCursor(96, 0);
        if (left != null)
        {
          int end = left.length();
          while (end > 0 && SinhalaText.wordPart(left.charAt(end-1))) end--;
          String context = left.subSequence(0, end).toString().trim();
          if (!context.isEmpty() && SinhalaText.wordPart(context.charAt(context.length()-1)))
            contextPredictions = SinhalaPredictionEngine.getPredictions(context, _sinhala_learner);
        }
      }
    }
    if (moved) _suggestions.setContext(contextPredictions);
    _autocap.selection_updated(oldSelStart, newSelStart);
    if (!has_sinhala_composition())
      _typedword.selection_updated(newSelStart, newSelEnd);
    if (moved && _typedword.get().isEmpty() && !_typedword.is_selection_not_empty())
      _suggestions.set_predictions(contextPredictions);
  }

  public void selection_updated(int oldSelStart, int newSelStart, int newSelEnd)
  {
    selection_updated(oldSelStart, newSelStart, newSelEnd, -1, -1);
  }

  /** A key is being pressed. There will not necessarily be a corresponding
      [key_up] event. */
  @Override
  public void key_down(KeyValue key, boolean isSwipe)
  {
    if (key == null)
      return;
    // Stop auto capitalisation when pressing some keys
    switch (key.getKind())
    {
      case Modifier:
        switch (key.getModifier())
        {
          case CTRL:
          case ALT:
          case META:
            _autocap.stop();
            break;
        }
        break;
      case Compose_pending:
        _autocap.stop();
        break;
      case Slider:
        // Don't wait for the next key_up and move the cursor right away. This
        // is called after the trigger distance have been travelled.
        handle_slider(key.getSlider(), key.getSliderRepeat(), true);
        break;
      default: break;
    }
  }

  /** A key has been released. */
  @Override
  public void key_up(KeyValue key, Pointers.Modifiers mods)
  {
    if (key == null)
      return;
    if (key.getKind() != KeyValue.Kind.Editing || key.getEditing() != KeyValue.Editing.SPACE_BAR)
      previousSpaceNanos = 0;
    _next_last_action = LastAction.OTHER;
    Pointers.Modifiers old_mods = _mods;
    update_meta_state(mods);
    switch (key.getKind())
    {
      case Char: send_text(String.valueOf(key.getChar())); break;
      case String: send_text(key.getString()); break;
      case Event: _recv.handle_event_key(key.getEvent()); break;
      case Keyevent: send_key_down_up(key.getKeyevent()); break;
      case Modifier: break;
      case Editing: handle_editing_key(key.getEditing()); break;
      case Compose_pending: _recv.set_compose_pending(true); break;
      case Slider: handle_slider(key.getSlider(), key.getSliderRepeat(), false); break;
      case Macro: evaluate_macro(key.getMacro()); break;
      case Stateful: handle_stateful(key.getStateful()); break;
    }
    update_meta_state(old_mods);
    _last_action = _next_last_action;
  }

  @Override
  public void mods_changed(Pointers.Modifiers mods)
  {
    update_meta_state(mods);
  }

  @Override
  public void suggestion_entered(String text)
  {
    suggestion_entered(text, _config.suggestions_add_space);
    _last_action = _next_last_action;
  }

  public void suggestion_entered(String text, boolean add_space_after)
  {
    clearUndo();
    _next_last_action = LastAction.OTHER;
    InputConnection conn = _recv.getCurrentInputConnection();
    if (add_space_after && conn != null && !_config.editor_config.is_sensitive_input)
    {
      CharSequence following = conn.getTextAfterCursor(1, 0);
      if (following != null && following.length() > 0
          && !SinhalaText.wordPart(following.charAt(0))) add_space_after = false;
    }
    replacementAddedSpace = add_space_after;
    if (text.startsWith("📋 ") && conn != null)
    {
      String pasteText = (_suggestions.clipboard_full_text != null)
          ? _suggestions.clipboard_full_text
          : text.substring(2).trim();
      paste_from_clipboard_pane(pasteText);
      _suggestions.dismiss_clipboard_suggestion();
      _suggestions.clear();
      _recv.set_suggestions(_suggestions);
      _next_last_action = LastAction.SUGGESTION_ENTERED;
      return;
    }
    if (text.startsWith("= "))
    {
      text = text.substring(2);
      if (add_space_after)
        text = text + " ";
      String old = _typedword.get();
      int cur_rel = _typedword.cursor_relative();
      if (!replace_surrounding_text(old.length() + cur_rel, -cur_rel, text)) return;
      rememberUndo(conn, old, text);
      _next_last_action = LastAction.SUGGESTION_ENTERED;
      _suggestions.clear();
      _recv.set_suggestions(_suggestions);
      return;
    }
    if (has_sinhala_composition() && conn != null)
    {
      String typedSinglish = sinhala_suggestion_input();
      String rawText = text.trim();
      if (add_space_after)
        text = text + " ";
      if (!commit_sinhala_replacement(conn, text)) return;
      rememberUndo(conn, typedSinglish, text);
      _sinhala_buffer.setLength(0);
      _typedword.typed(text);
      _suggestions.clear();
      if (!_config.editor_config.is_sensitive_input && _sinhala_learner != null && is_ascii_letters(typedSinglish))
      {
        _sinhala_learner.recordCorrection(typedSinglish, rawText);
      }
      update_sinhala_predictions(conn, rawText);
      _next_last_action = LastAction.SUGGESTION_ENTERED;
      return;
    }
    String rawText = text.trim();
    if (add_space_after)
      text = text + " ";
    String old = _typedword.get();
    int cur_rel = _typedword.cursor_relative();
    if (old.length() > 0)
    {
      int cursor = old.length() + cur_rel;
      int left = cursor, right = cursor;
      while (left > 0 && SinhalaText.wordPart(old.charAt(left-1))) left--;
      while (right < old.length() && SinhalaText.wordPart(old.charAt(right))) right++;
      if (_config.smart_snippets_enabled && SmartSnippets.getSnippet(old) != null)
      {
        left = 0;
        right = old.length();
      }
      if (right < old.length() && add_space_after)
      {
        text = rawText;
        replacementAddedSpace = false;
      }
      if (!replace_surrounding_text(cursor-left, right-cursor, text)) return;
      rememberUndo(conn, old.substring(left, right), text);
    }
    else if (conn != null)
    {
      if (!conn.commitText(text, 1)) return;
      _typedword.typed(text);
    }
    _suggestions.clear();
    if (_config.sinhala_transliteration || SinhalaLearner.isValidSinhalaWord(rawText))
    {
      update_sinhala_predictions(conn, rawText);
    }
    else
    {
      java.util.List<String> nextWords = SinhalaTransliterator.getNextWordPredictions(rawText);
      if (!nextWords.isEmpty() && _config.suggestions_enabled)
      {
        _suggestions.set_predictions(nextWords);
      }
      else
      {
        _recv.set_suggestions(_suggestions);
      }
    }
    _next_last_action = LastAction.SUGGESTION_ENTERED;
  }

  private void update_sinhala_predictions(InputConnection conn, String committedWord)
  {
    if (_config.editor_config.is_sensitive_input)
    {
      _last_committed_sinhala = null;
      _suggestions.clear();
      _recv.set_suggestions(_suggestions);
      return;
    }

    String raw = (committedWord != null) ? committedWord.trim() : "";
    if (raw.length() <= SinhalaLearner.MAX_WORD_LENGTH) personalWords.learn(raw);
    if (_last_committed_sinhala != null)
    {
      if (_sinhala_learner != null)
        _sinhala_learner.recordTransition(_last_committed_sinhala, raw);
    }
    _last_committed_sinhala = raw;

    String contextText = raw;
    if (conn != null)
    {
      CharSequence before = conn.getTextBeforeCursor(40, 0);
      if (before != null && before.length() > 0)
        contextText = before.toString().trim();
    }
    java.util.List<String> nextWords = SinhalaPredictionEngine.getPredictions(contextText, _sinhala_learner);
    if (!nextWords.isEmpty() && _config.suggestions_enabled)
    {
      _suggestions.set_predictions(nextWords);
    }
    else
    {
      _recv.set_suggestions(_suggestions);
    }
  }

  @Override
  public void paste_from_clipboard_pane(String content)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    finish_composing();
    if (!conn.commitText(content, 1)) return;
    _last_committed_sinhala = null;
    _suggestions.resetContext();
    _autocap.typed(content);
    _typedword.typed(content);
    clearUndo();
    _last_action = _next_last_action = LastAction.OTHER;
  }

  @Override
  public void currently_typed_word(String word)
  {
    if (_config.sinhala_transliteration && has_sinhala_composition())
    {
      return;
    }
    int cursor = word.length() + _typedword.cursor_relative();
    _suggestions.currently_typed_word(SinhalaText.suggestionPrefix(word, cursor));
  }

  public void dictionary_changed()
  {
    if (has_sinhala_composition())
      _suggestions.currently_typed_word(sinhala_suggestion_input());
    else
      currently_typed_word(_typedword.get());
  }

  /** Update [_mods] to be consistent with the [mods], sending key events if
      needed. */
  void update_meta_state(Pointers.Modifiers mods)
  {
    // Released modifiers
    Iterator<KeyValue> it = _mods.diff(mods);
    while (it.hasNext())
      sendMetaKeyForModifier(it.next(), false);
    // Activated modifiers
    it = mods.diff(_mods);
    while (it.hasNext())
      sendMetaKeyForModifier(it.next(), true);
    _mods = mods;
  }

  void sendMetaKey(int eventCode, int meta_flags, boolean down)
  {
    if (down)
    {
      _meta_state = _meta_state | meta_flags;
      send_keyevent(KeyEvent.ACTION_DOWN, eventCode, _meta_state);
    }
    else
    {
      send_keyevent(KeyEvent.ACTION_UP, eventCode, _meta_state);
      _meta_state = _meta_state & ~meta_flags;
    }
  }

  void sendMetaKeyForModifier(KeyValue kv, boolean down)
  {
    switch (kv.getKind())
    {
      case Modifier:
        switch (kv.getModifier())
        {
          case CTRL:
            sendMetaKey(KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.META_CTRL_LEFT_ON | KeyEvent.META_CTRL_ON, down);
            break;
          case ALT:
            sendMetaKey(KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.META_ALT_LEFT_ON | KeyEvent.META_ALT_ON, down);
            break;
          case SHIFT:
            sendMetaKey(KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.META_SHIFT_LEFT_ON | KeyEvent.META_SHIFT_ON, down);
            break;
          case META:
            sendMetaKey(KeyEvent.KEYCODE_META_LEFT, KeyEvent.META_META_LEFT_ON | KeyEvent.META_META_ON, down);
            break;
          default:
            break;
        }
        break;
    }
  }

  void send_key_down_up(int keyCode)
  {
    send_key_down_up(keyCode, _meta_state);
  }

  /** Ignores currently pressed system modifiers. */
  void send_key_down_up(int keyCode, int metaState)
  {
    send_keyevent(KeyEvent.ACTION_DOWN, keyCode, metaState);
    send_keyevent(KeyEvent.ACTION_UP, keyCode, metaState);
  }

  void send_keyevent(int eventAction, int eventCode, int metaState)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    if (eventAction == KeyEvent.ACTION_DOWN)
      finish_composing();
    long now = System.currentTimeMillis();
    conn.sendKeyEvent(new KeyEvent(now, now, eventAction, eventCode, 0,
          metaState, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
          KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    if (eventAction == KeyEvent.ACTION_UP)
    {
      _autocap.event_sent(eventCode, metaState);
      _typedword.delayed_refresh();
    }
  }

  /** Commits Sinhala text and closes its composing span atomically. */
  private static boolean commit_sinhala_text(InputConnection conn, String text)
  {
    if (conn == null) return false;
    conn.beginBatchEdit();
    try { return conn.commitText(text, 1); }
    finally { conn.endBatchEdit(); }
  }

  /** Updates the active Sinhala composing region as one atomic editor operation. */
  private static boolean update_sinhala_composing_text(InputConnection conn, String text)
  {
    if (conn == null) return false;
    conn.beginBatchEdit();
    try { return conn.setComposingText(text, 1); }
    finally { conn.endBatchEdit(); }
  }

  private static boolean is_sinhala_cluster_continuation(char c)
  {
    return c == '\u200C' || c == '\u200D'
        || (c >= '\u0D81' && c <= '\u0D83')
        || (c >= '\u0DCA' && c <= '\u0DDF')
        || (c >= '\u0DF2' && c <= '\u0DF3')
        || Character.getType(c) == Character.NON_SPACING_MARK
        || Character.getType(c) == Character.COMBINING_SPACING_MARK;
  }

  private static int safe_common_prefix_length(String prev, String next)
  {
    int max = Math.min(prev.length(), next.length());
    int common = 0;
    while (common < max && prev.charAt(common) == next.charAt(common))
      common++;
    if (common > 0 && Character.isHighSurrogate(next.charAt(common - 1)))
      common--;
    while (common > 0)
    {
      if (common < prev.length() && is_sinhala_cluster_continuation(prev.charAt(common)))
      {
        common--;
        continue;
      }
      if (common < next.length() && is_sinhala_cluster_continuation(next.charAt(common)))
      {
        common--;
        continue;
      }
      if (prev.charAt(common - 1) == '\u200D' || next.charAt(common - 1) == '\u200D')
      {
        common--;
        continue;
      }
      if (Character.isHighSurrogate(next.charAt(common - 1)))
      {
        common--;
        continue;
      }
      break;
    }
    return common;
  }

  private boolean replace_sinhala_with_commit(InputConnection conn, String target, boolean finalizing)
  {
    if (conn == null) return false;
    String prev = _sinhala_committed_text;
    int common = safe_common_prefix_length(prev, target);
    int remove = prev.length() - common;
    String append = target.substring(common);
    if (remove > 0 || !append.isEmpty())
    {
      if (remove > 0)
      {
        if (_config.editor_config.is_sensitive_input) return false;
        CharSequence current = conn.getTextBeforeCursor(prev.length(), 0);
        if (current == null || !prev.contentEquals(current)) return false;
      }
      if (!editSurrounding(conn, remove, 0, append)) return false;
      if (!finalizing) _pending_commit_delta_sum += append.length() - remove;
    }
    _sinhala_committed_text = finalizing ? "" : target;
    return true;
  }

  private boolean update_sinhala_composing(InputConnection conn, String text)
  {
    if (is_commit_replace_mode())
    {
      if (!replace_sinhala_with_commit(conn, text, false))
      {
        finish_composing();
        _typedword.refresh_current_word();
        return false;
      }
    }
    else
    {
      if (text != null && text.length() > _max_sinhala_composing_len)
        _max_sinhala_composing_len = text.length();
      if (!update_sinhala_composing_text(conn, text))
      {
        finish_composing();
        _typedword.refresh_current_word();
        return false;
      }
    }
    return true;
  }

  private void clear_sinhala_composing(InputConnection conn)
  {
    if (is_commit_replace_mode())
    {
      replace_sinhala_with_commit(conn, "", true);
    }
    else
    {
      update_sinhala_composing_text(conn, "");
      if (conn != null)
        conn.finishComposingText();
    }
    reset_sinhala_composing_state();
  }

  private String composingPreview()
  {
    String preview = composingPreview(_sinhala_buffer.toString());
    return _hide_final_virama ? preview.substring(0, preview.length() - 1) : preview;
  }

  private String composingPreview(String input)
  {
    if (_config.literal_singlish || input.isEmpty())
      return _edited_sinhala_prefix + input;

    if (!_edited_sinhala_prefix.isEmpty()
        && SinhalaText.consonant(_edited_sinhala_prefix.charAt(_edited_sinhala_prefix.length() - 1)))
    {
      String continuation = PhoneticParser.parseAfterConsonant(input);
      if (continuation != null)
        return _edited_sinhala_prefix + continuation;
    }
    SinhalaLearner learner = _config.editor_config.is_sensitive_input ? null : _sinhala_learner;
    return _edited_sinhala_prefix + SinhalaTransliterator.transliterateWord(input, learner);
  }

  private String sinhala_suggestion_input()
  {
    return _edited_sinhala_prefix.isEmpty() && !_hide_final_virama
        ? _sinhala_buffer.toString() : composingPreview();
  }

  private void retain_sinhala_prefix(String remaining)
  {
    _hide_final_virama = false;
    if (!remaining.isEmpty() && remaining.startsWith(_edited_sinhala_prefix))
    {
      String withVirama = remaining + '්';
      int minPreviewLen = Math.max(0, remaining.length() - 2);
      for (int length = _sinhala_buffer.length(); length > 0; length--)
      {
        String preview = composingPreview(_sinhala_buffer.substring(0, length));
        if (preview.equals(remaining) || preview.equals(withVirama))
        {
          _sinhala_buffer.setLength(length);
          _hide_final_virama = preview.equals(withVirama);
          return;
        }
        if (preview.length() < minPreviewLen)
          break;
      }
    }
    _sinhala_buffer.setLength(0);
    _edited_sinhala_prefix = remaining;
  }

  private boolean commit_sinhala_replacement(InputConnection conn, String text)
  {
    boolean success = is_commit_replace_mode()
        ? replace_sinhala_with_commit(conn, text, true) : commit_sinhala_text(conn, text);
    reset_sinhala_composing_state();
    if (!success)
    {
      _sinhala_buffer.setLength(0);
      clearUndo();
      _typedword.refresh_current_word();
    }
    return success;
  }

  private void recover_from_composing_expansion(int newSelStart, int candidatesStart, int candidatesEnd)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    String expected = composingPreview();
    _runtime_fallback_commit_replace = true;
    int oldLen = candidatesEnd - candidatesStart;
    conn.beginBatchEdit();
    try
    {
      if (newSelStart == candidatesEnd)
      {
        conn.finishComposingText();
        if (!editSurrounding(conn, oldLen, 0, expected))
        {
          finish_composing();
          _typedword.refresh_current_word();
          return;
        }
      }
      else
      {
        conn.setComposingText(expected, 1);
        conn.finishComposingText();
      }
    }
    finally
    {
      conn.endBatchEdit();
    }
    _sinhala_committed_text = expected;
    _max_sinhala_composing_len = 0;
    _pending_commit_delta_sum += (candidatesStart + expected.length()) - newSelStart;
  }

  void send_text(String text)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    if (!text.equals(" ")) previousSpaceNanos = 0;

    boolean is_sinhala = _config.sinhala_transliteration
        && !_config.editor_config.is_password_input
        && (_meta_state & (KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON | KeyEvent.META_META_ON)) == 0;

    is_sinhala = is_sinhala && _config.editor_config.isProseField();
    String tracked = _typedword.get();
    boolean snippet = _config.smart_snippets_enabled
        && (tracked.startsWith("//") || tracked.startsWith(".."));
    // A function name is composed as Sinhala until the opening bracket makes
    // its calculator intent explicit. Restore its literal spelling then.
    if (is_sinhala && _config.quick_calculator_enabled && text.equals("(")
        && _edited_sinhala_prefix.isEmpty() && !_hide_final_virama
        && QuickCalculator.isFunction(_sinhala_buffer.toString()))
    {
      String function = _sinhala_buffer.toString();
      if (!commit_sinhala_replacement(conn, function)) return;
      _sinhala_buffer.setLength(0);
      _typedword.typed(function);
    }

    if (is_sinhala && !snippet && is_ascii_letters(text))
    {
      if (_hide_final_virama && !PhoneticParser.isVowel(text.charAt(0)))
      {
        _edited_sinhala_prefix = composingPreview();
        _sinhala_buffer.setLength(0);
      }
      _hide_final_virama = false;
      _sinhala_buffer.append(text);
      String transliterated = composingPreview();
      if (!update_sinhala_composing(conn, transliterated)) return;
      if (_config.suggestions_enabled)
        _suggestions.currently_typed_word(sinhala_suggestion_input());
      _next_last_action = LastAction.OTHER;
      return;
    }

    finish_composing();
    if (text.length() == 1 && SinhalaText.joiner(text.charAt(0)) && _recv.isSinhalaLayout()
        && (_config.editor_config.is_sensitive_input
            || !SinhalaText.canAppendJoiner(conn.getTextBeforeCursor(2, 0))))
      return;
    if (text.length() == 1 && SinhalaText.mark(text.charAt(0)) && !_config.editor_config.is_sensitive_input)
    {
      CharSequence before = conn.getTextBeforeCursor(16, 0);
      if (before == null) return;
      int remove = SinhalaText.replaceBeforeMark(before, text.charAt(0));
      int forward = SinhalaText.replaceAfterMark(conn.getTextAfterCursor(8, 0), text.charAt(0));
      if (remove < 0 || forward < 0) return;
      if (remove > 0 || forward > 0)
      {
        if (_typedword.is_selection_not_empty())
        {
          replaceSelectedMark(conn, remove, forward, text);
          return;
        }
        if (replace_surrounding_text(remove, forward, text))
          _typedword.refresh_current_word();
        return;
      }
    }
    // Updating the word tracker publishes candidates synchronously.
    if (conn.commitText(text, 1))
    {
      _autocap.typed(text);
      _typedword.typed(text);
    }
  }

  /** Commits image content (GIF, PNG, JPEG, WebP) to the focused app.
      Returns [false] when the app does not accept the MIME type. */
  public boolean commit_content(android.net.Uri uri, String mime)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return false;
    finish_composing();
    return ContentCommitter.commit(conn, _config.editor_config.info, uri, mime);
  }

  @Override
  public boolean paste_image_from_clipboard_pane(android.net.Uri uri, String mime)
  {
    return commit_content(uri, mime);
  }

  // Extend the selection instead of deleting a sign before the editor accepts
  // the replacement. Preserve the original selection direction on failure.
  private void replaceSelectedMark(InputConnection conn, int before, int after, String text)
  {
    ExtractedText pos = get_cursor_pos(conn);
    if (pos == null || pos.selectionStart < 0 || pos.selectionEnd < 0
        || pos.selectionStart == pos.selectionEnd) return;
    int a = pos.startOffset + pos.selectionStart;
    int b = pos.startOffset + pos.selectionEnd;
    int start = Math.min(a, b) - before;
    int end = Math.max(a, b) + after;
    if (start < 0) return;
    conn.beginBatchEdit();
    try
    {
      if (!conn.setSelection(start, end)) return;
      if (!conn.commitText(text, 1))
      {
        conn.setSelection(a, b);
        return;
      }
      clearUndo();
      _typedword.selection_updated(start + text.length(), start + text.length());
    }
    finally { conn.endBatchEdit(); }
  }

  boolean replace_surrounding_text(int before, int after, String text)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null) return false;
    if (!editSurrounding(conn, before, after, text))
    {
      clearUndo();
      _last_committed_sinhala = null;
      _suggestions.resetContext();
      _typedword.refresh_current_word();
      return false;
    }
    _typedword.remove_surrounding_text(before, after);
    _typedword.typed(text);
    return true;
  }

  // Some editors accept deletion but reject the subsequent commit. Restore
  // only when the cursor and both surrounding fragments still match.
  private boolean editSurrounding(InputConnection conn, int before, int after, String text)
  {
    if (before == 0 && after == 0) return conn.commitText(text, 1);
    if (_typedword.is_selection_not_empty()) return false;
    if (_config.editor_config.is_sensitive_input) return false;
    conn.beginBatchEdit();
    try
    {
      CharSequence l = conn.getTextBeforeCursor(before + 12, 0);
      CharSequence r = conn.getTextAfterCursor(after + 12, 0);
      if (l == null || r == null || l.length() < before || r.length() < after) return false;
      String left = l.toString(), right = r.toString();
      int split = left.length() - before;
      int cursor = cursorPosition(conn);
      if (!conn.deleteSurroundingText(before, after)) return false;
      if (text.isEmpty() || conn.commitText(text, 1)) return true;
      if (cursor >= before && conn == _recv.getCurrentInputConnection()
          && cursorPosition(conn) == cursor - before
          && left.substring(0, split).equals(stringOrNull(conn.getTextBeforeCursor(12, 0)))
          && right.substring(after).equals(stringOrNull(conn.getTextAfterCursor(12, 0))))
      {
        if (conn.commitText(left.substring(split) + right.substring(0, after), 1) && after > 0)
          conn.setSelection(cursor, cursor);
      }
      return false;
    }
    finally { conn.endBatchEdit(); }
  }

  private static String stringOrNull(CharSequence value)
  {
    return value == null ? null : value.toString();
  }

  /** See {!InputConnection.performContextMenuAction}. */
  void send_context_menu_action(int id)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    conn.performContextMenuAction(id);
  }

  @SuppressLint("InlinedApi")
  void handle_editing_key(KeyValue.Editing ev)
  {
    switch (ev)
    {
      case COPY: if(_typedword.is_selection_not_empty()) send_context_menu_action(android.R.id.copy); break;
      case PASTE: send_context_menu_action(android.R.id.paste); break;
      case CUT: if(_typedword.is_selection_not_empty()) send_context_menu_action(android.R.id.cut); break;
      case SELECT_ALL: send_context_menu_action(android.R.id.selectAll); break;
      case SHARE: send_context_menu_action(android.R.id.shareText); break;
      case PASTE_PLAIN: send_context_menu_action(android.R.id.pasteAsPlainText); break;
      case UNDO: send_context_menu_action(android.R.id.undo); break;
      case REDO: send_context_menu_action(android.R.id.redo); break;
      case REPLACE: send_context_menu_action(android.R.id.replaceText); break;
      case ASSIST: send_context_menu_action(android.R.id.textAssist); break;
      case AUTOFILL: send_context_menu_action(android.R.id.autofill); break;
      case DELETE_WORD: handle_delete_word(); break;
      case FORWARD_DELETE_WORD: handle_forward_delete_word(); break;
      case SELECTION_CANCEL: cancel_selection(); break;
      case SPACE_BAR: handle_space_bar(); break;
      case BACKSPACE: handle_backspace(); break;
    }
  }

  static ExtractedTextRequest _move_cursor_req = null;

  /** Query the cursor position. The extracted text is empty. Returns [null] if
      the editor doesn't support this operation. */
  ExtractedText get_cursor_pos(InputConnection conn)
  {
    if (_move_cursor_req == null)
    {
      _move_cursor_req = new ExtractedTextRequest();
      _move_cursor_req.hintMaxChars = 0;
    }
    return conn.getExtractedText(_move_cursor_req, 0);
  }

  /** [r] might be negative, in which case the direction is reversed. */
  void handle_slider(KeyValue.Slider s, int r, boolean key_down)
  {
    finish_composing();
    switch (s)
    {
      case Cursor_left: move_cursor(-r); break;
      case Cursor_right: move_cursor(r); break;
      case Cursor_up: move_cursor_vertical(-r); break;
      case Cursor_down: move_cursor_vertical(r); break;
      case Selection_cursor_left: move_cursor_sel(r, true, key_down); break;
      case Selection_cursor_right: move_cursor_sel(r, false, key_down); break;
    }
  }

  void handle_stateful(KeyValue.Stateful st)
  {
    switch (st)
    {
      case Complete_first:
      case Complete_second:
      case Complete_third:
      case Complete_emoji:
        suggestion_entered(st.toString());
        break;
      case Toggle_language:
        toggle_language();
        break;
    }
  }

  public void toggle_language()
  {
    finish_composing();
    _last_committed_sinhala = null;
    clearUndo();
    _suggestions.resetContext();
    _config.sinhala_transliteration = !_config.sinhala_transliteration;
    Config.globalPrefs().edit().putBoolean("sinhala_transliteration", _config.sinhala_transliteration).apply();
    _recv.language_changed();
  }

  /** Move the cursor right or left, if possible without sending key events.
      Unlike arrow keys, the selection is not removed even if shift is not on.
      Falls back to sending arrow keys events if the editor do not support
      moving the cursor or a modifier other than shift is pressed. */
  void move_cursor(int d)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    ExtractedText et = get_cursor_pos(conn);
    if (et != null && can_set_selection(conn))
    {
      int sel_start = et.selectionStart;
      int sel_end = et.selectionEnd;
      // Continue expanding the selection even if shift is not pressed
      if (sel_end != sel_start)
      {
        sel_end += d;
        if (sel_end == sel_start) // Avoid making the selection empty
          sel_end += d;
      }
      else
      {
        sel_end += d;
        // Leave 'sel_start' where it is if shift is pressed
        if ((_meta_state & KeyEvent.META_SHIFT_ON) == 0)
          sel_start = sel_end;
      }
      if (conn.setSelection(sel_start, sel_end))
        return; // Fallback to sending key events if [setSelection] failed
    }
    move_cursor_fallback(d);
  }

  /** Move one of the two side of a selection. If [sel_left] is true, the left
      position is moved, otherwise the right position is moved. */
  void move_cursor_sel(int d, boolean sel_left, boolean key_down)
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    ExtractedText et = get_cursor_pos(conn);
    if (et != null && can_set_selection(conn))
    {
      int sel_start = et.selectionStart;
      int sel_end = et.selectionEnd;
      // Reorder the selection when the slider has just been pressed. The
      // selection might have been reversed if one end crossed the other end
      // with a previous slider.
      if (key_down && sel_start > sel_end)
      {
        sel_start = et.selectionEnd;
        sel_end = et.selectionStart;
      }
      do
      {
        if (sel_left)
          sel_start += d;
        else
          sel_end += d;
        // Move the cursor twice if moving it once would make the selection
        // empty and stop selection mode.
      } while (sel_start == sel_end);
      if (conn.setSelection(sel_start, sel_end))
        return; // Fallback to sending key events if [setSelection] failed
    }
    move_cursor_fallback(d);
  }

  /** Returns whether the selection can be set using [conn.setSelection()].
      This can happen on Termux or when system modifiers are activated for
      example. */
  boolean can_set_selection(InputConnection conn)
  {
    final int system_mods =
      KeyEvent.META_CTRL_ON | KeyEvent.META_ALT_ON | KeyEvent.META_META_ON;
    return !_move_cursor_force_fallback && (_meta_state & system_mods) == 0;
  }

  void move_cursor_fallback(int d)
  {
    if (d < 0)
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_LEFT, -d);
    else
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_RIGHT, d);
  }

  /** Move the cursor up and down. This sends UP and DOWN key events that might
      make the focus exit the text box. */
  void move_cursor_vertical(int d)
  {
    if (d < 0)
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_UP, -d);
    else
      send_key_down_up_repeat(KeyEvent.KEYCODE_DPAD_DOWN, d);
  }

  void evaluate_macro(KeyValue[] keys)
  {
    if (keys.length == 0)
      return;
    // Ignore modifiers that are activated at the time the macro is evaluated
    mods_changed(Pointers.Modifiers.EMPTY);
    evaluate_macro_loop(keys, 0, Pointers.Modifiers.EMPTY, _autocap.pause());
  }

  /** Evaluate the macro iteratively to prevent stack recursion overhead during long sequences. */
  void evaluate_macro_loop(final KeyValue[] keys, int i, Pointers.Modifiers mods, final boolean autocap_paused)
  {
    while (i < keys.length)
    {
      boolean should_delay = false;
      KeyValue kv = KeyModifier.modify_no_modmap(keys[i], mods);
      if (kv != null)
      {
        if (kv.hasFlagsAny(KeyValue.FLAG_LATCH))
        {
          // Non-special latchable keys clear latched modifiers
          if (!kv.hasFlagsAny(KeyValue.FLAG_SPECIAL))
            mods = Pointers.Modifiers.EMPTY;
          mods = mods.with_extra_mod(kv);
        }
        else
        {
          key_down(kv, false);
          key_up(kv, mods);
          mods = Pointers.Modifiers.EMPTY;
        }
        should_delay = wait_after_macro_key(kv);
      }
      i++;
      if (should_delay)
      {
        final int nextI = i;
        final Pointers.Modifiers nextMods = mods;
        _recv.getHandler().postDelayed(new Runnable() {
          public void run()
          {
            evaluate_macro_loop(keys, nextI, nextMods, autocap_paused);
          }
        }, 1000/30);
        return;
      }
    }
    _autocap.unpause(autocap_paused);
  }

  boolean wait_after_macro_key(KeyValue kv)
  {
    switch (kv.getKind())
    {
      case Keyevent:
      case Editing:
      case Event:
        return true;
      case Slider:
        return _move_cursor_force_fallback;
      default:
        return false;
    }
  }

  /** Repeat calls to [send_key_down_up]. */
  void send_key_down_up_repeat(int event_code, int repeat)
  {
    while (repeat-- > 0)
      send_key_down_up(event_code);
  }

  void cancel_selection()
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn == null)
      return;
    ExtractedText et = get_cursor_pos(conn);
    if (et == null) return;
    final int curs = et.selectionStart;
    // Notify the receiver as Android's [onUpdateSelection] is not triggered.
    if (conn.setSelection(curs, curs))
      _recv.selection_state_changed(false);
  }

  /** The word that was replaced by a suggestion when the last action was to
      enter a suggestion (with the space bar or the candidates view) or [null]
      otherwise. */
  String last_replaced_word = null;
  /** Bound to one editing session and one exact UTF-16 range. */
  private InputConnection undoEditor;
  private String undoText;
  private int undoStart;

  private void clearUndo()
  {
    last_replaced_word = null;
    undoEditor = null;
    undoText = null;
    undoStart = -1;
  }

  private int cursorPosition(InputConnection conn)
  {
    ExtractedText pos = get_cursor_pos(conn);
    return pos != null && pos.selectionStart >= 0 && pos.selectionStart == pos.selectionEnd
        ? pos.startOffset + pos.selectionStart : -1;
  }

  private void rememberUndo(InputConnection conn, String old, String inserted)
  {
    if (conn == null || _config.editor_config.is_sensitive_input || inserted.isEmpty()) return;
    int start = cursorPosition(conn) - inserted.length();
    if (start < 0) return;
    undoStart = start;
    undoEditor = conn;
    undoText = inserted;
    last_replaced_word = old;
  }

  private boolean canUndo(InputConnection conn)
  {
    if (conn == null || conn != undoEditor || undoText == null || _typedword.is_selection_not_empty()
        || cursorPosition(conn) != undoStart + undoText.length()) return false;
    CharSequence current = conn.getTextBeforeCursor(undoText.length(), 0);
    return current != null && undoText.contentEquals(current);
  }

  boolean replacementAddedSpace;

  private long previousSpaceNanos;

  /** Implement autocorrect and Sinhala auto-transliteration when enabled in the settings. */
  void handle_space_bar()
  {
    long now = System.nanoTime();
    boolean secondSpace = previousSpaceNanos != 0 && now - previousSpaceNanos <= 500000000L;
    previousSpaceNanos = now;
    InputConnection conn = _recv.getCurrentInputConnection();
    if (has_sinhala_composition() && conn != null)
    {
      // The literal-preview mode commits the original spelling on space.
      // Alternative candidates are committed only when the user taps one.
      String committedSinhala = composingPreview();
      if (!commit_sinhala_replacement(conn, committedSinhala + " ")) return;
      _sinhala_buffer.setLength(0);
      _typedword.typed(committedSinhala + " ");
      _suggestions.clear();
      if (!_config.literal_singlish || SinhalaLearner.isValidSinhalaWord(committedSinhala))
        update_sinhala_predictions(conn, committedSinhala);
      else
      {
        _last_committed_sinhala = null;
        _recv.set_suggestions(_suggestions);
      }
      _next_last_action = LastAction.OTHER;
      return;
    }
    if (!_typedword.is_selection_not_empty()
        && _typedword.cursor_relative() == 0
        && _last_action == LastAction.OTHER)
    {
      String typed = _typedword.get();
      if (_config.editor_config.isProseField() && !_config.editor_config.is_no_suggestions
          && _config.space_bar_auto_complete && _suggestions.count > 0
          && _suggestions.suggestions[0] != null
          && !_suggestions.suggestions[0].startsWith("📋 "))
      {
        // Don't replace the typed word if unecessary to avoid flickering
        String w = _suggestions.suggestions[0];
        if (("teh".equals(typed) && "the".equals(w)) || ("adn".equals(typed) && "and".equals(w)))
        {
          suggestion_entered(w, true);
          return;
        }
      }
    }
    if (conn != null && secondSpace && _config.editor_config.isProseField() && _config.double_space_period && !_typedword.is_selection_not_empty()
        && !_config.editor_config.is_sensitive_input && !_config.editor_config.is_no_suggestions)
    {
      CharSequence before = conn.getTextBeforeCursor(3, 0);
      if (before != null && before.length() >= 2 && before.charAt(before.length()-1) == ' ')
      {
        char prev = before.charAt(before.length()-2);
        if (Character.isLetter(prev) || SinhalaText.mark(prev))
        {
          replace_surrounding_text(1, 0, ". ");
          return;
        }
      }
    }
    String word = _typedword.get();
    boolean completeWord = !_typedword.is_selection_not_empty() && _typedword.cursor_relative() == 0;
    if (conn == null || !conn.commitText(" ", 1)) return;
    _autocap.typed(" ");
    _typedword.typed(" ");
    if (completeWord && SinhalaLearner.isValidSinhalaWord(word))
      update_sinhala_predictions(conn, word);
    else
      _last_committed_sinhala = null;
  }

  void handle_delete_word()
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn != null && !_config.editor_config.is_sensitive_input)
    {
      CharSequence before = conn.getTextBeforeCursor(50, 0);
      if (before != null && before.length() > 0)
      {
        int len = before.length();
        int i = len;
        // Skip trailing spaces
        while (i > 0 && Character.isWhitespace(before.charAt(i - 1)))
          i--;
        // Skip word characters
        while (i > 0 && !Character.isWhitespace(before.charAt(i - 1)))
          i--;
        int deleteCount = len - i;
        if (deleteCount > 0)
        {
          conn.deleteSurroundingText(deleteCount, 0);
          _typedword.remove_surrounding_text(deleteCount, 0);
          return;
        }
      }
    }
    send_key_down_up(KeyEvent.KEYCODE_DEL, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON);
  }

  void handle_forward_delete_word()
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (conn != null && !_config.editor_config.is_sensitive_input)
    {
      CharSequence after = conn.getTextAfterCursor(50, 0);
      if (after != null && after.length() > 0)
      {
        int len = after.length();
        int i = 0;
        // Skip leading spaces
        while (i < len && Character.isWhitespace(after.charAt(i)))
          i++;
        // Skip word characters
        while (i < len && !Character.isWhitespace(after.charAt(i)))
          i++;
        if (i > 0)
        {
          conn.deleteSurroundingText(0, i);
          _typedword.remove_surrounding_text(0, i);
          return;
        }
      }
    }
    send_key_down_up(KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON);
  }

  /** Undo the last autocorrect. */
  void handle_backspace()
  {
    InputConnection conn = _recv.getCurrentInputConnection();
    if (has_sinhala_composition() && conn != null)
    {
      if (_config.literal_singlish)
        _sinhala_buffer.deleteCharAt(_sinhala_buffer.length() - 1);
      else
      {
        String visible = composingPreview();
        int count = SinhalaText.backspaceLength(visible);
        if (count == 0 && !visible.isEmpty())
          count = Character.charCount(visible.codePointBefore(visible.length()));
        retain_sinhala_prefix(visible.substring(0, visible.length() - count));
      }
      if (has_sinhala_composition())
      {
        String transliterated = composingPreview();
        if (!update_sinhala_composing(conn, transliterated)) return;
        if (_config.suggestions_enabled)
          _suggestions.currently_typed_word(sinhala_suggestion_input());
      }
      else
      {
        clear_sinhala_composing(conn);
        _typedword.refresh_current_word();
      }
      _next_last_action = LastAction.OTHER;
      return;
    }

    if (_last_action == LastAction.SUGGESTION_ENTERED
        && last_replaced_word != null && canUndo(conn))
    {
      String original = last_replaced_word + (replacementAddedSpace ? " " : "");
      int length = undoText.length();
      clearUndo();
      if (replace_surrounding_text(length, 0, original))
      {
        _typedword.refresh_current_word();
        _next_last_action = LastAction.SUGGESTION_UNDO;
      }
    }
    else
    {
      clearUndo();
      if (conn != null && !_typedword.is_selection_not_empty() && !_config.editor_config.is_sensitive_input)
      {
        CharSequence before = null;
        CharSequence after = null;
        boolean hasAfter = false;
        if (android.os.Build.VERSION.SDK_INT >= 31)
        {
          android.view.inputmethod.SurroundingText surrounding = conn.getSurroundingText(8, 8, 0);
          if (surrounding != null && surrounding.getText() != null)
          {
            CharSequence full = surrounding.getText();
            int selStart = Math.max(0, Math.min(surrounding.getSelectionStart(), full.length()));
            int selEnd = Math.max(selStart, Math.min(surrounding.getSelectionEnd(), full.length()));
            before = full.subSequence(0, selStart);
            after = full.subSequence(selEnd, full.length());
            hasAfter = true;
          }
        }
        if (!hasAfter)
          before = conn.getTextBeforeCursor(8, 0);
        int count = before == null ? 0 : SinhalaText.backspaceLength(before);
        if (count > 0)
        {
          if (!hasAfter)
            after = conn.getTextAfterCursor(8, 0);
          if (after == null) return;
          int forward = SinhalaText.backspaceFollowingLength(before, count, after);
          if (forward == 8) return;
          if (conn.deleteSurroundingText(count, forward))
          {
            _typedword.backspace_deleted(count);
            return;
          }
        }
      }
      send_key_down_up(KeyEvent.KEYCODE_DEL);
    }
  }

  public static interface IReceiver extends Suggestions.Callback
  {
    public void handle_event_key(KeyValue.Event ev);
    public void set_shift_state(boolean state, boolean lock);
    public void set_compose_pending(boolean pending);
    public void selection_state_changed(boolean selection_is_ongoing);
    public InputConnection getCurrentInputConnection();
    public Handler getHandler();
    public void language_changed();
    default boolean isSinhalaLayout() { return false; }
  }

  class Autocapitalisation_callback implements Autocapitalisation.Callback
  {
    @Override
    public void update_shift_state(boolean should_enable, boolean should_disable)
    {
      if (should_enable && !_recv.isSinhalaLayout())
        _recv.set_shift_state(true, false);
      else if (should_disable)
        _recv.set_shift_state(false, false);
    }
  }

  public static enum LastAction
  {
    SUGGESTION_ENTERED,
    SUGGESTION_UNDO,
    OTHER
  }
}
