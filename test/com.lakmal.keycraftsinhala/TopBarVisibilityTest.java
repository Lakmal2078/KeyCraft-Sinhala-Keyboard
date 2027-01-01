package com.lakmal.keycraftsinhala;

import android.view.inputmethod.EditorInfo;
import org.junit.Test;
import static org.junit.Assert.*;

public class TopBarVisibilityTest
{
  @Test
  public void collapsesEmptyCandidatesBarForTermuxAndTermuxX11()
  {
    EditorInfo termuxX11 = new EditorInfo();
    termuxX11.packageName = "com.termux.x11";
    assertTrue(Keyboard2.shouldCollapseEmptyCandidatesBar(termuxX11));

    EditorInfo termux = new EditorInfo();
    termux.packageName = "com.termux";
    assertTrue(Keyboard2.shouldCollapseEmptyCandidatesBar(termux));

    EditorInfo regularApp = new EditorInfo();
    regularApp.packageName = "com.whatsapp";
    assertFalse(Keyboard2.shouldCollapseEmptyCandidatesBar(regularApp));
    assertFalse(Keyboard2.shouldCollapseEmptyCandidatesBar(null));
  }

  @Test
  public void termuxX11HidesCandidatesWhenIdleAndShowsWhenSuggestionsExist()
  {
    // Portrait, quick toolbar off, idle -> hidden (no blank gap above keyboard)
    assertFalse(Keyboard2.shouldShowCandidatesBar(true, false, false, false, false, true));
    // Portrait, quick toolbar off, active suggestions -> shown dynamically
    assertTrue(Keyboard2.shouldShowCandidatesBar(true, false, true, false, false, true));
    // Landscape/side-by-side, quick toolbar off, idle -> hidden
    assertFalse(Keyboard2.shouldShowCandidatesBar(true, false, false, false, true, true));
    // Landscape/side-by-side, quick toolbar off, active suggestions -> shown
    assertTrue(Keyboard2.shouldShowCandidatesBar(true, false, true, false, true, true));
  }

  @Test
  public void regularAppKeepsExistingTopBarBehavior()
  {
    // Portrait, toolbar off, idle -> keeps candidates bar visible
    assertTrue(Keyboard2.shouldShowCandidatesBar(true, false, false, false, false, false));
    // Portrait, toolbar on, idle -> hides candidates in favor of toolbar
    assertFalse(Keyboard2.shouldShowCandidatesBar(true, true, false, false, false, false));
    // Portrait, toolbar on, active suggestions -> shows candidates unless overridden
    assertTrue(Keyboard2.shouldShowCandidatesBar(true, true, true, false, false, false));
    assertFalse(Keyboard2.shouldShowCandidatesBar(true, true, true, true, false, false));
  }
}
