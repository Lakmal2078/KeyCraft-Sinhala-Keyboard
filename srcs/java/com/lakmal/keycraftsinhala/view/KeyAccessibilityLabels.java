package com.lakmal.keycraftsinhala.view;

import android.content.Context;
import android.view.KeyEvent;
import com.lakmal.keycraftsinhala.KeyValue;
import com.lakmal.keycraftsinhala.R;
import java.util.Locale;

/** Localized spoken TalkBack labels for KeyValue instances. */
public final class KeyAccessibilityLabels
{
  private KeyAccessibilityLabels() {}

  public static String forKeyValue(Context ctx, KeyValue value)
  {
    if (value == null)
      return a11yString(ctx, R.string.a11y_key_empty, "Empty key");
    switch (value.getKind())
    {
      case Editing:
        switch (value.getEditing())
        {
          case BACKSPACE: return a11yString(ctx, R.string.a11y_key_backspace, "Backspace");
          case FORWARD_DELETE_WORD: return a11yString(ctx, R.string.a11y_key_forward_delete_word, "Forward delete word");
          case DELETE_WORD: return a11yString(ctx, R.string.a11y_key_delete_word, "Delete word");
          case SPACE_BAR: return a11yString(ctx, R.string.a11y_key_space, "Space");
          case COPY: return a11yString(ctx, R.string.a11y_key_copy, "Copy");
          case CUT: return a11yString(ctx, R.string.a11y_key_cut, "Cut");
          case PASTE: return a11yString(ctx, R.string.a11y_key_paste, "Paste");
          case PASTE_PLAIN: return a11yString(ctx, R.string.a11y_key_paste_plain, "Paste as plain text");
          case SELECT_ALL: return a11yString(ctx, R.string.a11y_key_select_all, "Select all");
          case UNDO: return a11yString(ctx, R.string.a11y_key_undo, "Undo");
          case REDO: return a11yString(ctx, R.string.a11y_key_redo, "Redo");
          default: return humanize(ctx, value.getEditing().name());
        }
      case Modifier:
        switch (value.getModifier())
        {
          case SHIFT: return a11yString(ctx, R.string.a11y_key_shift, "Shift");
          case CTRL: return a11yString(ctx, R.string.a11y_key_ctrl, "Control");
          case ALT: return a11yString(ctx, R.string.a11y_key_alt, "Alt");
          case META: return a11yString(ctx, R.string.a11y_key_meta, "Meta");
          case FN: return a11yString(ctx, R.string.a11y_key_fn, "Function");
          default: return humanize(ctx, value.getModifier().name());
        }
      case Event:
        switch (value.getEvent())
        {
          case CONFIG: return a11yString(ctx, R.string.a11y_key_settings, "Settings");
          case ACTION: return value.getString().isEmpty()
              ? a11yString(ctx, R.string.a11y_key_action, "Action") : value.getString();
          case HIDE_SELF: return a11yString(ctx, R.string.a11y_key_hide_keyboard, "Hide keyboard");
          case CHANGE_METHOD_PICKER:
          case CHANGE_METHOD_PREV:
          case CHANGE_METHOD_NEXT:
            return a11yString(ctx, R.string.a11y_key_change_keyboard, "Change keyboard");
          case SWITCH_TEXT:
          case SWITCH_BACK_EMOJI:
            return a11yString(ctx, R.string.a11y_key_switch_text, "Switch to text layout");
          case SWITCH_BACK_CLIPBOARD:
            return a11yString(ctx, R.string.a11y_key_switch_back_clipboard, "Switch back clipboard");
          case SWITCH_NUMERIC: return a11yString(ctx, R.string.a11y_key_switch_numeric, "Switch to numeric layout");
          case SWITCH_EMOJI: return a11yString(ctx, R.string.a11y_key_open_emoji, "Open emoji keyboard");
          case SWITCH_CLIPBOARD: return a11yString(ctx, R.string.a11y_key_open_clipboard, "Open clipboard history");
          case SWITCH_FORWARD: return a11yString(ctx, R.string.a11y_key_next_layout, "Next layout");
          case SWITCH_BACKWARD: return a11yString(ctx, R.string.a11y_key_previous_layout, "Previous layout");
          case SWITCH_GREEKMATH: return a11yString(ctx, R.string.a11y_key_greek_math, "Greek and math symbols");
          case CAPS_LOCK: return a11yString(ctx, R.string.a11y_key_caps_lock, "Caps lock");
          case SWITCH_VOICE_TYPING:
            return a11yString(ctx, R.string.a11y_key_voice_typing, "Voice typing");
          case SWITCH_VOICE_TYPING_CHOOSER:
            return a11yString(ctx, R.string.a11y_key_voice_typing_chooser, "Switch voice typing chooser");
          case CHANGE_DICTIONARY: return a11yString(ctx, R.string.a11y_key_change_dictionary, "Change language dictionary");
          default: return humanize(ctx, value.getEvent().name());
        }
      case Keyevent:
        switch (value.getKeyevent())
        {
          case KeyEvent.KEYCODE_ENTER: return a11yString(ctx, R.string.a11y_key_enter, "Enter");
          case KeyEvent.KEYCODE_DPAD_UP: return a11yString(ctx, R.string.a11y_key_arrow_up, "Arrow up");
          case KeyEvent.KEYCODE_DPAD_DOWN: return a11yString(ctx, R.string.a11y_key_arrow_down, "Arrow down");
          case KeyEvent.KEYCODE_DPAD_LEFT: return a11yString(ctx, R.string.a11y_key_arrow_left, "Arrow left");
          case KeyEvent.KEYCODE_DPAD_RIGHT: return a11yString(ctx, R.string.a11y_key_arrow_right, "Arrow right");
          case KeyEvent.KEYCODE_PAGE_UP: return a11yString(ctx, R.string.a11y_key_page_up, "Page up");
          case KeyEvent.KEYCODE_PAGE_DOWN: return a11yString(ctx, R.string.a11y_key_page_down, "Page down");
          case KeyEvent.KEYCODE_MOVE_HOME: return a11yString(ctx, R.string.a11y_key_home, "Home");
          case KeyEvent.KEYCODE_MOVE_END: return a11yString(ctx, R.string.a11y_key_end, "End");
          case KeyEvent.KEYCODE_FORWARD_DEL: return a11yString(ctx, R.string.a11y_key_forward_delete, "Forward delete");
          case KeyEvent.KEYCODE_TAB: return a11yString(ctx, R.string.a11y_key_tab, "Tab");
          case KeyEvent.KEYCODE_ESCAPE: return a11yString(ctx, R.string.a11y_key_escape, "Escape");
          case KeyEvent.KEYCODE_INSERT: return a11yString(ctx, R.string.a11y_key_insert, "Insert");
          default:
            String evLabel = value.getString();
            if (evLabel != null && !evLabel.isEmpty() && !value.hasFlagsAny(KeyValue.FLAG_KEY_FONT))
              return evLabel;
            return humanize(ctx, KeyEvent.keyCodeToString(value.getKeyevent()).replace("KEYCODE_", ""));
        }
      case Slider:
        switch (value.getSlider())
        {
          case Cursor_left: return a11yString(ctx, R.string.a11y_key_cursor_left, "Move cursor left");
          case Cursor_right: return a11yString(ctx, R.string.a11y_key_cursor_right, "Move cursor right");
          case Cursor_up: return a11yString(ctx, R.string.a11y_key_cursor_up, "Move cursor up");
          case Cursor_down: return a11yString(ctx, R.string.a11y_key_cursor_down, "Move cursor down");
          case Selection_cursor_left: return a11yString(ctx, R.string.a11y_key_selection_left, "Expand selection left");
          case Selection_cursor_right: return a11yString(ctx, R.string.a11y_key_selection_right, "Expand selection right");
          default: return humanize(ctx, value.getSlider().name());
        }
      case Compose_pending:
        return a11yString(ctx, R.string.a11y_key_compose_pending, "Compose pending");
      case Stateful:
        if (value.getStateful() == KeyValue.Stateful.Toggle_language)
        {
          String cur = value.getString();
          String mode = ("සි".equals(cur))
              ? a11yString(ctx, R.string.a11y_language_sinhala, "Sinhala")
              : a11yString(ctx, R.string.a11y_language_english, "English");
          if (ctx != null)
          {
            try
            {
              return ctx.getString(R.string.a11y_key_toggle_language_fmt, mode);
            }
            catch (Exception _ignored) {}
          }
          return "Switch language, " + mode;
        }
        return value.getString() != null && !value.getString().isEmpty()
            ? value.getString() : humanize(ctx, value.getStateful().name());
      case Placeholder:
        switch (value.getPlaceholder())
        {
          case COMPOSE_CANCEL: return a11yString(ctx, R.string.a11y_key_cancel_compose, "Cancel compose");
          case REMOVED: return a11yString(ctx, R.string.a11y_key_placeholder, "Placeholder");
          default: return humanize(ctx, value.getPlaceholder().name());
        }
      case Char:
        switch (value.getChar())
        {
          case '\t': return a11yString(ctx, R.string.a11y_key_tab, "Tab");
          case '\n': return a11yString(ctx, R.string.a11y_key_new_line, "New line");
          case '\u00A0': return a11yString(ctx, R.string.a11y_key_nbsp, "Non-breaking space");
          case '\u202F': return a11yString(ctx, R.string.a11y_key_nnbsp, "Narrow non-breaking space");
          case '\u200D': return a11yString(ctx, R.string.a11y_key_zwj, "Zero width joiner");
          case '\u200C': return a11yString(ctx, R.string.a11y_key_zwnj, "Zero width non-joiner");
          default: break;
        }
        // fall through
      default:
        String label = value.getString();
        return (label == null || label.length() == 0)
            ? humanize(ctx, value.getKind().name()) : label;
    }
  }

  public static String a11yString(Context ctx, int resId, String fallback)
  {
    if (ctx == null)
      return fallback;
    try
    {
      String localized = ctx.getString(resId);
      return (localized != null && !localized.isEmpty()) ? localized : fallback;
    }
    catch (Exception ignored)
    {
      return fallback;
    }
  }

  private static String humanize(Context ctx, String value)
  {
    String lower = value.replace('_', ' ').toLowerCase(Locale.ROOT);
    if (lower.length() == 0)
      return a11yString(ctx, R.string.a11y_key_keyboard_key, "Keyboard key");
    return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
  }
}
