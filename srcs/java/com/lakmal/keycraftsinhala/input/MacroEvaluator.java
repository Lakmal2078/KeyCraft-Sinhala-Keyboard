package com.lakmal.keycraftsinhala.input;

import android.os.Handler;
import com.lakmal.keycraftsinhala.Autocapitalisation;
import com.lakmal.keycraftsinhala.KeyModifier;
import com.lakmal.keycraftsinhala.KeyValue;
import com.lakmal.keycraftsinhala.Pointers;

/**
 * Iterative, delay-paced macro evaluator extracted from KeyEventHandler.
 */
public final class MacroEvaluator
{
  public interface Host
  {
    void modsChanged(Pointers.Modifiers mods);
    void keyDown(KeyValue kv, boolean isSwipe);
    void keyUp(KeyValue kv, Pointers.Modifiers mods);
    Handler getHandler();
    boolean isMoveCursorForceFallback();
  }

  private final Host _host;
  private final Autocapitalisation _autocap;

  public MacroEvaluator(Host host, Autocapitalisation autocap)
  {
    _host = host;
    _autocap = autocap;
  }

  public void evaluate(KeyValue[] keys)
  {
    if (keys == null || keys.length == 0)
      return;
    // Ignore modifiers that are activated at the time the macro is evaluated.
    _host.modsChanged(Pointers.Modifiers.EMPTY);
    evaluateLoop(keys, 0, Pointers.Modifiers.EMPTY, _autocap.pause());
  }

  private void evaluateLoop(
      final KeyValue[] keys, int i, Pointers.Modifiers mods, final boolean autocapPaused)
  {
    while (i < keys.length)
    {
      boolean shouldDelay = false;
      KeyValue kv = KeyModifier.modify_no_modmap(keys[i], mods);
      if (kv != null)
      {
        if (kv.hasFlagsAny(KeyValue.FLAG_LATCH))
        {
          if (!kv.hasFlagsAny(KeyValue.FLAG_SPECIAL))
            mods = Pointers.Modifiers.EMPTY;
          mods = mods.with_extra_mod(kv);
        }
        else
        {
          _host.keyDown(kv, false);
          _host.keyUp(kv, mods);
          mods = Pointers.Modifiers.EMPTY;
        }
        shouldDelay = waitAfterMacroKey(kv);
      }
      i++;
      if (shouldDelay)
      {
        final int nextI = i;
        final Pointers.Modifiers nextMods = mods;
        _host.getHandler().postDelayed(
            () -> evaluateLoop(keys, nextI, nextMods, autocapPaused), 1000 / 30);
        return;
      }
    }
    _autocap.unpause(autocapPaused);
  }

  private boolean waitAfterMacroKey(KeyValue kv)
  {
    switch (kv.getKind())
    {
      case Keyevent:
      case Editing:
      case Event:
        return true;
      case Slider:
        return _host.isMoveCursorForceFallback();
      default:
        return false;
    }
  }
}
