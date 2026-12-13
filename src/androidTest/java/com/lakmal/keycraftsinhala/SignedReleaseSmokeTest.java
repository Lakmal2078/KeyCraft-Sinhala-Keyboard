package com.lakmal.keycraftsinhala;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.UiAutomation;
import android.graphics.Rect;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.function.Predicate;
import org.junit.Test;

public class SignedReleaseSmokeTest
{
  private static final String RELEASE = "com.lakmal.keycraftsinhala";
  private static final String EDITOR = RELEASE + ":id/launcher_tryhere_area";

  @Test
  public void signedKeyboardCommitsInputInItsLauncher()
  {
    assumeTrue("Requires the separately installed signed release",
        "true".equals(InstrumentationRegistry.getArguments().getString("signedReleaseSmoke")));
    UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
    AccessibilityServiceInfo info = automation.getServiceInfo();
    info.flags |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        | AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS;
    automation.setServiceInfo(info);

    // Scroll view සහ editor node එක සොයා ගැනීම
    AccessibilityNodeInfo scroll = await(automation, n ->
        (RELEASE + ":id/launcher_scroll_view").equals(n.getViewIdResourceName()));
    AccessibilityNodeInfo editor = find(scroll, n -> EDITOR.equals(n.getViewIdResourceName()));
    if (editor == null)
    {
      scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
      editor = await(automation, n -> EDITOR.equals(n.getViewIdResourceName()));
    }

    // Editor මත touch event යවා IME පෙන්වීම
    Rect bounds = new Rect();
    editor.getBoundsInScreen(bounds);
    long downTime = SystemClock.uptimeMillis();
    for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP})
    {
      MotionEvent event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action,
          bounds.centerX(), bounds.centerY(), 0);
      event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
      try
      {
        assertTrue("Could not tap the release typing editor", automation.injectInputEvent(event, true));
      }
      finally
      {
        event.recycle();
      }
    }

    // Release package හි clickable/enabled Button nodes හඳුනා ගැනීම
    Predicate<AccessibilityNodeInfo> isReleaseKey = n -> n.isEnabled()
        && n.isClickable()
        && RELEASE.equals(String.valueOf(n.getPackageName()))
        && "android.widget.Button".contentEquals(n.getClassName() == null ? "" : n.getClassName());

    Predicate<AccessibilityNodeInfo> isKeyA = isReleaseKey.and(n ->
        "a".equalsIgnoreCase(String.valueOf(n.getText()))
            || "a".equalsIgnoreCase(String.valueOf(n.getContentDescription())));

    long deadline = SystemClock.uptimeMillis() + 20_000;
    boolean committed = false;
    while (SystemClock.uptimeMillis() < deadline && !committed)
    {
      // මුලින් 'a' යතුර සොයයි; නොමැති නම් label සහිත ඕනෑම release key එකක් භාවිත කරයි
      AccessibilityNodeInfo key = findAcrossWindows(automation, isKeyA);
      if (key == null)
      {
        key = findAcrossWindows(automation, isReleaseKey.and(n ->
            !TextUtils.isEmpty(n.getText()) || !TextUtils.isEmpty(n.getContentDescription())));
      }
      if (key != null)
      {
        key.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        AccessibilityNodeInfo updatedEditor = findAcrossWindows(automation, n ->
            EDITOR.equals(n.getViewIdResourceName())
                && !TextUtils.isEmpty(n.getText()));
        if (updatedEditor != null)
        {
          committed = true;
          break;
        }
      }
      SystemClock.sleep(250);
    }

    assertNotNull("Expected release keyboard key node", findAcrossWindows(automation, isReleaseKey));
    assertTrue("Release key did not commit input into launcher editor", committed);
  }

  private static AccessibilityNodeInfo findAcrossWindows(UiAutomation automation,
      Predicate<AccessibilityNodeInfo> predicate)
  {
    for (AccessibilityWindowInfo window : automation.getWindows())
    {
      AccessibilityNodeInfo found = find(window.getRoot(), predicate);
      if (found != null)
        return found;
    }
    return null;
  }

  private static AccessibilityNodeInfo await(UiAutomation automation,
      Predicate<AccessibilityNodeInfo> predicate)
  {
    long deadline = SystemClock.uptimeMillis() + 20_000;
    do
    {
      AccessibilityNodeInfo found = findAcrossWindows(automation, predicate);
      if (found != null)
        return found;
      SystemClock.sleep(250);
    }
    while (SystemClock.uptimeMillis() < deadline);
    throw new AssertionError("Expected release keyboard accessibility node was unavailable");
  }

  private static AccessibilityNodeInfo find(AccessibilityNodeInfo node,
      Predicate<AccessibilityNodeInfo> predicate)
  {
    if (node == null)
      return null;
    if (node.isVisibleToUser() && predicate.test(node))
      return node;
    for (int index = 0; index < node.getChildCount(); index++)
    {
      AccessibilityNodeInfo found = find(node.getChild(index), predicate);
      if (found != null)
        return found;
    }
    return null;
  }
}
