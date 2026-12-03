package com.lakmal.keycraftsinhala;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import org.junit.Test;

public class KeyboardWindowMetricsTest
{
  @Test
  public void usesConstrainedWindowWidthWhenAvailable()
  {
    assertEquals(720, Keyboard2View.resolveAvailableWidth(720, 1440));
  }

  @Test
  public void fallsBackToDisplayWidthForUnspecifiedMeasureSpec()
  {
    assertEquals(1440, Keyboard2View.resolveAvailableWidth(0, 1440));
  }

  @Test
  public void preservesFullWidthWhenWindowMatchesDisplay()
  {
    assertEquals(1440, Keyboard2View.resolveAvailableWidth(1440, 1440));
  }

  @Test
  public void limitsRowsToConstrainedWindowHeight()
  {
    assertEquals(70f, Keyboard2View.resolveMaxRowHeight(300, 20f, 4f), 0.001f);
  }

  @Test
  public void leavesConfiguredHeightUnchangedWhenWindowHeightIsUnspecified()
  {
    assertEquals(Float.POSITIVE_INFINITY,
        Keyboard2View.resolveMaxRowHeight(0, 20f, 4f), 0f);
  }

  @Test
  public void avoidsZeroHeightRowsInVerySmallWindows()
  {
    assertEquals(1f, Keyboard2View.resolveMaxRowHeight(10, 20f, 4f), 0.001f);
  }

  @Test
  public void applyPaneHeightOverridesWrapContentAfterSetInputView()
  {
    ViewGroup pane = mock(ViewGroup.class);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    when(pane.getLayoutParams()).thenReturn(lp);

    Keyboard2.applyPaneHeight(pane, 780);

    assertEquals(780, lp.height);
    verify(pane).setLayoutParams(lp);
  }

  @Test
  public void setFlexibleChildWeightSetsZeroHeightAndUnitWeight()
  {
    View child = mock(View.class);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, 600);
    when(child.getLayoutParams()).thenReturn(lp);

    Keyboard2.setFlexibleChildWeight(child);

    assertEquals(0, lp.height);
    assertEquals(1f, lp.weight, 0.001f);
    verify(child).setLayoutParams(lp);
  }
}
