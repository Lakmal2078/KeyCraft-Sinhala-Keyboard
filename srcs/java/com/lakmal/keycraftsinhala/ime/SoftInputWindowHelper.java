package com.lakmal.keycraftsinhala.ime;

import android.app.Dialog;
import android.os.Build.VERSION;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * Configures the IME SoftInputWindow for API 35+ edge-to-edge drawing and
 * consistent bottom-anchored input area layout params.
 */
public final class SoftInputWindowHelper
{
  private SoftInputWindowHelper() {}

  public static void apply(Dialog dialog, boolean isFullscreenMode)
  {
    final Window window = (dialog != null) ? dialog.getWindow() : null;
    if (window == null)
      return;
    // On API >= 35, Keyboard2View behaves as edge-to-edge.
    // APIs 30 to 34 have visual artifacts when edge-to-edge is enabled.
    if (VERSION.SDK_INT >= 35)
    {
      WindowManager.LayoutParams wattrs = window.getAttributes();
      if (wattrs != null)
      {
        wattrs.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        wattrs.setFitInsetsTypes(0);
        window.setAttributes(wattrs);
      }
      window.setDecorFitsSystemWindows(false);
    }
    updateLayoutHeightOf(window, ViewGroup.LayoutParams.MATCH_PARENT);
    final View inputArea = window.findViewById(android.R.id.inputArea);
    if (inputArea == null)
      return;
    final ViewParent parent = inputArea.getParent();
    if (!(parent instanceof View))
      return;
    final View inputAreaParent = (View) parent;

    updateLayoutHeightOf(
        inputAreaParent,
        isFullscreenMode
            ? ViewGroup.LayoutParams.MATCH_PARENT
            : ViewGroup.LayoutParams.WRAP_CONTENT);
    updateLayoutGravityOf(inputAreaParent, Gravity.BOTTOM);
  }

  private static void updateLayoutHeightOf(final Window window, final int layoutHeight)
  {
    if (window == null)
      return;
    final WindowManager.LayoutParams params = window.getAttributes();
    if (params != null && params.height != layoutHeight)
    {
      params.height = layoutHeight;
      window.setAttributes(params);
    }
  }

  private static void updateLayoutHeightOf(final View view, final int layoutHeight)
  {
    if (view == null)
      return;
    final ViewGroup.LayoutParams params = view.getLayoutParams();
    if (params != null && params.height != layoutHeight)
    {
      params.height = layoutHeight;
      view.setLayoutParams(params);
    }
  }

  private static void updateLayoutGravityOf(final View view, final int layoutGravity)
  {
    if (view == null)
      return;
    final ViewGroup.LayoutParams lp = view.getLayoutParams();
    if (lp instanceof LinearLayout.LayoutParams)
    {
      final LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) lp;
      if (params.gravity != layoutGravity)
      {
        params.gravity = layoutGravity;
        view.setLayoutParams(params);
      }
    }
    else if (lp instanceof FrameLayout.LayoutParams)
    {
      final FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) lp;
      if (params.gravity != layoutGravity)
      {
        params.gravity = layoutGravity;
        view.setLayoutParams(params);
      }
    }
  }
}
