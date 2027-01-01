package com.lakmal.keycraftsinhala;

import android.content.res.Resources;
import android.os.Build.VERSION;
import android.text.InputType;
import android.text.TextUtils;
import android.view.inputmethod.EditorInfo;
import com.lakmal.keycraftsinhala.suggestions.SuggestionPolicy;

public final class EditorConfig
{
  /** Key that replaces the "ACTION" key. Might be [null] to remove that key. */
  public KeyValue action_key_replacement = null;
  /** Key that replaces the "ENTER" key. Might be [null] to not replace the
      enter key. */
  public KeyValue enter_key_replacement = null;
  public int actionId;
  /** Whether selection mode turns on automatically when text is selected. */
  public boolean selection_mode_enabled = true;
  /** Whether the numeric layout should be shown by default. */
  public boolean numeric_layout = false;
  /** Workaround some apps which answers to [getExtractedText] but do not react
      to [setSelection] while returning [true]. */
  public boolean should_move_cursor_force_fallback = false;

  /** Autocapitalisation. */
  public int caps_mode; // Argument for [getCursorCapsMode()]
  // Whether caps state is on initially.
  public boolean caps_initially_enabled = false;
  // Whether caps state should be updated right away.
  public boolean caps_initially_updated = false;

  /** CurrentlyTypedWord. */
  public CharSequence initial_text_before_cursor = null; // Might be [null].
  public CharSequence initial_text_after_cursor = null; // Might be [null].
  public int initial_sel_start;
  public int initial_sel_end;

  /** Suggestions. */
  // Doesn't override [_config.suggestions_enabled].
  public boolean should_show_candidates_view;
  public boolean is_sensitive_input;
  /** Whether the input is a password field. Transliteration is disabled for
      password fields but not for other sensitive contexts like incognito
      browsing. */
  public boolean is_password_input;
  /** Whether the host set TYPE_TEXT_FLAG_NO_SUGGESTIONS (suppresses automatic
      spacebar autocorrect and passive clipboard suggestions). */
  public boolean is_no_suggestions = false;
  /** Whether Sinhala composing updates should use atomic delete+commit instead
      of setComposingText to avoid Blink/WebView/Compose DOM composition bugs. */
  public boolean use_commit_replace_composing = false;

  /** The editor info of the focused field, used to commit content (GIF etc.).
      Set by [refresh]. */
  public EditorInfo info = null;

  public EditorConfig() {}

  public boolean isProseField()
  {
    if (info == null) return true;
    if ((info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
    switch (info.inputType & InputType.TYPE_MASK_VARIATION)
    {
      case InputType.TYPE_TEXT_VARIATION_URI:
      case InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
      case InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
      case InputType.TYPE_TEXT_VARIATION_PASSWORD:
      case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
      case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
        return false;
      default:
        return true;
    }
  }

  public void refresh(EditorInfo info, Resources res)
  {
    Config global = Config.globalConfig();
    refresh(info, res, global == null || global.suggestions_enabled);
  }

  public void refresh(EditorInfo info, Resources res, boolean suggestionsEnabled)
  {
    if (info == null)
    {
      this.info = null;
      action_key_replacement = null;
      enter_key_replacement = null;
      actionId = 0;
      selection_mode_enabled = true;
      numeric_layout = false;
      should_move_cursor_force_fallback = false;
      caps_mode = 0;
      caps_initially_enabled = false;
      caps_initially_updated = false;
      initial_text_before_cursor = null;
      initial_text_after_cursor = null;
      initial_sel_start = 0;
      initial_sel_end = 0;
      should_show_candidates_view = false;
      is_sensitive_input = false;
      is_password_input = false;
      is_no_suggestions = false;
      use_commit_replace_composing = false;
      return;
    }
    this.info = info;
    int inputType = info.inputType & InputType.TYPE_MASK_CLASS;
    int options = info.imeOptions;
    /* Selection mode.
       Editors with [TYPE_NULL] are for example Termux and Emacs. */
    selection_mode_enabled = inputType != InputType.TYPE_NULL;
    enter_key_replacement = null;
    /* Action key. Looks at [info.actionLabel] first. */
    if (info.actionLabel != null)
    {
      actionId = info.actionId;
      action_key_replacement =
        KeyValue.makeActionKey(info.actionLabel.toString());
    }
    else
    {
      actionId = options & EditorInfo.IME_MASK_ACTION;
      String label = actionLabel_of_imeAction(actionId, res);
      action_key_replacement = null;
      if (label != null)
      {
        action_key_replacement = KeyValue.makeActionKey(label);
        // Swap the enter and action keys
        if ((options & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0)
        {
          enter_key_replacement = action_key_replacement;
          action_key_replacement = KeyValue.ENTER;
        }
      }
    }
    /* Numeric layout */
    switch (inputType)
    {
      case InputType.TYPE_CLASS_NUMBER:
      case InputType.TYPE_CLASS_PHONE:
      case InputType.TYPE_CLASS_DATETIME:
        numeric_layout = true;
        break;
      default:
        numeric_layout = false;
        break;
    }
    /* setSelection fallback */
    should_move_cursor_force_fallback = _should_move_cursor_force_fallback(info);
    /* Autocapitalisation */
    caps_mode = info.inputType & TextUtils.CAP_MODE_SENTENCES;
    caps_initially_enabled = (info.initialCapsMode != 0);
    caps_initially_updated = caps_should_update_state(info);
    /* CurrentlyTypedWord */
    is_sensitive_input = SuggestionPolicy.is_sensitive_input(info.inputType, info.imeOptions);
    is_password_input = SuggestionPolicy.is_password_input(info.inputType);
    is_no_suggestions = SuggestionPolicy.is_no_suggestions(info.inputType);
    use_commit_replace_composing = _should_use_commit_replace_composing(info);
    initial_text_before_cursor = null;
    initial_text_after_cursor = null;
    if (!is_sensitive_input && VERSION.SDK_INT >= 30)
    {
      initial_text_before_cursor = info.getInitialTextBeforeCursor(20, 0);
      initial_text_after_cursor = info.getInitialTextAfterCursor(20, 0);
    }
    initial_sel_start = info.initialSelStart;
    initial_sel_end = info.initialSelEnd;
    /* Suggestions */
    should_show_candidates_view = SuggestionPolicy.should_show_candidates(info, suggestionsEnabled);
  }

  String actionLabel_of_imeAction(int action, Resources res)
  {
    int id;
    switch (action)
    {
      case EditorInfo.IME_ACTION_NEXT: id = R.string.key_action_next; break;
      case EditorInfo.IME_ACTION_DONE: id = R.string.key_action_done; break;
      case EditorInfo.IME_ACTION_GO: id = R.string.key_action_go; break;
      case EditorInfo.IME_ACTION_PREVIOUS: id = R.string.key_action_prev; break;
      case EditorInfo.IME_ACTION_SEARCH: id = R.string.key_action_search; break;
      case EditorInfo.IME_ACTION_SEND: id = R.string.key_action_send; break;
      case EditorInfo.IME_ACTION_UNSPECIFIED:
      case EditorInfo.IME_ACTION_NONE:
      default: return null;
    }
    return res.getString(id);
  }

  boolean _should_move_cursor_force_fallback(EditorInfo info)
  {
    // This catch Acode: which sets several variations at once.
    if ((info.inputType & InputType.TYPE_MASK_VARIATION &
          InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0)
      return true;
    // Godot editor: Doesn't handle setSelection() but returns true.
    return info.packageName != null && info.packageName.startsWith("org.godotengine.editor");
  }

  static boolean _should_use_commit_replace_composing(EditorInfo info)
  {
    if (info == null)
      return false;
    int inputClass = info.inputType & InputType.TYPE_MASK_CLASS;
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    if (inputClass == InputType.TYPE_CLASS_TEXT
        && variation == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT)
      return true;
    String pkg = info.packageName;
    if (pkg == null)
      return false;
    return pkg.equals("com.android.chrome")
        || pkg.startsWith("com.chrome.")
        || pkg.equals("com.google.android.apps.bard")
        || pkg.equals("com.google.android.googlequicksearchbox")
        || pkg.equals("com.openai.chatgpt")
        || pkg.equals("com.anthropic.claude")
        || pkg.equals("com.sec.android.app.sbrowser")
        || pkg.equals("com.microsoft.emmx")
        || pkg.equals("com.brave.browser")
        || pkg.startsWith("org.mozilla.")
        || pkg.startsWith("com.opera.")
        || pkg.startsWith("com.duckduckgo.")
        || pkg.startsWith("com.vivaldi.")
        || pkg.startsWith("org.chromium.");
  }

  /** Whether the caps state should be updated when input starts. [inputType]
      is the field from the editor info object. */
  boolean caps_should_update_state(EditorInfo info)
  {
    int class_ = info.inputType & InputType.TYPE_MASK_CLASS;
    int variation = info.inputType & InputType.TYPE_MASK_VARIATION;
    if (class_ != InputType.TYPE_CLASS_TEXT)
      return false;
    switch (variation)
    {
      case InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE:
      case InputType.TYPE_TEXT_VARIATION_NORMAL:
      case InputType.TYPE_TEXT_VARIATION_PERSON_NAME:
      case InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE:
      case InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT:
      case InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT:
        return true;
      default:
        return false;
    }
  }
}
