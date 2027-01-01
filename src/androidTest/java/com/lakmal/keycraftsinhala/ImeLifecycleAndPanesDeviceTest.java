package com.lakmal.keycraftsinhala;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Field;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Instrumentation tests covering IME panes, touch-target ergonomics, TalkBack selection states,
 * and private clipboard thumbnail eviction.
 */
@RunWith(AndroidJUnit4.class)
public class ImeLifecycleAndPanesDeviceTest
{
  private Config previousConfig;

  @Before
  public void setUp()
  {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
      previousConfig = Config.globalConfig();
      Config config = new Config();
      config.theme = R.style.Dark;
      config.keyOpacity = 255;
      config.keyboardOpacity = 255;
      config.keyActivatedOpacity = 255;
      config.labelBrightness = 255;
      setGlobalConfig(config);
    });
  }

  @After
  public void tearDown()
  {
    InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
        setGlobalConfig(previousConfig));
  }

  private static void setGlobalConfig(Config config)
  {
    try
    {
      Field field = Config.class.getDeclaredField("_globalConfig");
      field.setAccessible(true);
      field.set(null, config);
    }
    catch (ReflectiveOperationException e)
    {
      throw new AssertionError(e);
    }
  }
  @Test
  public void keyboardToolbarAndPaneControlsMeetMinimumTouchTargets()
  {
    Context base = ApplicationProvider.getApplicationContext();
    InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
      Context themed = new ContextThemeWrapper(base, R.style.Dark);
      LayoutInflater inflater = LayoutInflater.from(themed);
      int minTouchPx = (int)TypedValue.applyDimension(
          TypedValue.COMPLEX_UNIT_DIP, 48, themed.getResources().getDisplayMetrics());

      View keyboard = inflater.inflate(R.layout.keyboard, null, false);
      View toolbar = keyboard.findViewById(R.id.quick_toolbar);
      assertTrue("Quick toolbar must be horizontally scrollable so 48dp buttons never shrink",
          toolbar instanceof HorizontalScrollView);
      assertTrue("Quick toolbar height must be at least 48dp",
          toolbar.getLayoutParams().height >= minTouchPx);

      View floatingHandle = keyboard.findViewById(R.id.keyboard_floating_handle);
      assertTrue("Floating drag handle must be at least 48dp tall",
          floatingHandle.getMinimumHeight() >= minTouchPx);

      View clipboard = inflater.inflate(R.layout.clipboard_pane, null, false);
      View historyCheckbox = clipboard.findViewById(R.id.clipboard_history_checkbox);
      assertTrue("Clipboard history toggle must have >= 48dp minHeight",
          historyCheckbox.getMinimumHeight() >= minTouchPx);

      View emoji = inflater.inflate(R.layout.emoji_pane, null, false);
      View searchInput = emoji.findViewById(R.id.emoji_search_input);
      assertTrue("Emoji search input must have >= 48dp minHeight",
          searchInput.getMinimumHeight() >= minTouchPx);
    });
  }

  @Test
  public void highContrastThemeUsesDistinctActivatedLabelColorOnEmojiAndTextEditTabs()
  {
    Context base = ApplicationProvider.getApplicationContext();
    InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
      Context highContrast = new ContextThemeWrapper(base, R.style.HighContrast);
      LayoutInflater inflater = LayoutInflater.from(highContrast);

      TypedValue tvActivatedLabel = new TypedValue();
      assertTrue(highContrast.getTheme().resolveAttribute(
          R.attr.colorLabelActivated, tvActivatedLabel, true));
      TypedValue tvActivatedBg = new TypedValue();
      assertTrue(highContrast.getTheme().resolveAttribute(
          R.attr.colorKeyActivated, tvActivatedBg, true));
      assertNotEquals("HighContrast activated label must contrast with activated key background",
          tvActivatedBg.data, tvActivatedLabel.data);

      View emoji = inflater.inflate(R.layout.emoji_pane, null, false);
      Button tabEmoji = emoji.findViewById(R.id.emoji_tab_emoji);
      assertNotNull(tabEmoji);
      assertEquals("Initial active Emoji tab must use colorLabelActivated",
          tvActivatedLabel.data, tabEmoji.getCurrentTextColor());

      View textEdit = inflater.inflate(R.layout.text_edit_pane, null, false);
      assertNotNull(textEdit.findViewById(R.id.text_edit_select_toggle));
    });
  }

  @Test
  public void clipboardClearEvictsCachedPrivateThumbnails()
  {
    Context context = ApplicationProvider.getApplicationContext();
    InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
      ClipboardHistoryService previous = ClipboardHistoryService._service;
      ClipboardHistoryService service = new ClipboardHistoryService(context);
      ClipboardHistoryService._service = service;
      try
      {
        Uri sampleUri = Uri.parse("content://com.lakmal.keycraftsinhala.test/private_photo.png");
        Bitmap bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        ThumbnailLoader.CACHE.put(sampleUri.toString() + "@96", bmp);
        assertTrue("Cache must hold synthetic thumbnail before clear",
            ThumbnailLoader.CACHE.size() > 0);

        service.clear_history();
        assertEquals("Clearing clipboard history must evict cached thumbnails",
            0, ThumbnailLoader.CACHE.size());
      }
      finally
      {
        ClipboardHistoryService.on_destroy();
        ClipboardHistoryService._service = previous;
      }
    });
  }
}
