package com.lakmal.keycraftsinhala;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.PersistableBundle;
import java.lang.reflect.Field;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ClipboardHistoryServiceTest
{
  private ClipboardManager clipboard;
  private Handler handler;
  private ClipboardHistoryService service;
  private ClipboardManager.OnPrimaryClipChangedListener systemListener;
  private ClipboardHistoryService.OnClipboardHistoryChange historyListener;
  private ClipboardHistoryService.ClipboardPasteCallback pasteCallback;
  private Config previousConfig;
  private ClipboardHistoryService previousService;
  private ClipboardHistoryService.ClipboardPasteCallback previousPasteCallback;

  @Before
  public void setUp() throws Exception
  {
    previousConfig = Config.globalConfig();
    previousService = ClipboardHistoryService._service;
    previousPasteCallback = ClipboardHistoryService._paste_callback;
    ClipboardHistoryService._service = null;
    ClipboardHistoryService._paste_callback = null;
    Config config = new Config();
    config.clipboard_history_enabled = true;
    config.clipboard_history_duration = -1;
    setGlobalConfig(config);

    clipboard = mock(ClipboardManager.class);
    Context context = mock(Context.class);
    when(context.getSystemService(Context.CLIPBOARD_SERVICE)).thenReturn(clipboard);
    handler = mock(Handler.class);
    service = new ClipboardHistoryService(context, handler);
    ClipboardHistoryService._service = service;
    pasteCallback = mock(ClipboardHistoryService.ClipboardPasteCallback.class);
    ClipboardHistoryService._paste_callback = pasteCallback;
    historyListener = mock(ClipboardHistoryService.OnClipboardHistoryChange.class);
    service.set_on_clipboard_history_change(historyListener);

    ArgumentCaptor<ClipboardManager.OnPrimaryClipChangedListener> listener =
        ArgumentCaptor.forClass(ClipboardManager.OnPrimaryClipChangedListener.class);
    verify(clipboard).addPrimaryClipChangedListener(listener.capture());
    systemListener = listener.getValue();
  }

  @After
  public void tearDown() throws Exception
  {
    try
    {
      ClipboardHistoryService.on_destroy();
    }
    finally
    {
      ClipboardHistoryService._service = previousService;
      ClipboardHistoryService._paste_callback = previousPasteCallback;
      setGlobalConfig(previousConfig);
    }
  }

  @Test
  public void destroyPurgesHistoryEvenForExistingServiceReferences()
  {
    service.add_clip("synthetic first entry");
    service.add_clip("synthetic second entry");
    List<ClipboardHistoryService.HistoryEntry> retainedHistory = service._history;
    assertEquals(2, retainedHistory.size());

    ClipboardHistoryService.on_destroy();

    assertTrue(retainedHistory.isEmpty());
    assertTrue(service.clear_expired_and_get_history().isEmpty());
    assertNull(ClipboardHistoryService._service);
    assertNull(ClipboardHistoryService.get_current_clip());
  }

  @Test
  public void destroyDetachesHistoryListenerBeforePurging()
  {
    service.add_clip("synthetic entry");
    clearInvocations(historyListener);

    ClipboardHistoryService.on_destroy();

    assertNull(service._listener);
    verifyNoInteractions(historyListener);
  }

  @Test
  public void destroyUnregistersTheExactSystemListenerWithoutChangingClipboard()
  {
    assertNotNull(systemListener);

    ClipboardHistoryService.on_destroy();

    verify(clipboard).removePrimaryClipChangedListener(same(systemListener));
    // Registration was already verified in setUp. Teardown must not erase the
    // user's system clipboard or read it back into the history.
    verifyNoMoreInteractions(clipboard);
  }

  @Test
  public void destroyDisconnectsPasteCallback()
  {
    ClipboardHistoryService.paste("synthetic before teardown");
    verify(pasteCallback).paste_from_clipboard_pane("synthetic before teardown");
    clearInvocations(pasteCallback);

    ClipboardHistoryService.on_destroy();
    ClipboardHistoryService.paste("synthetic after teardown");

    assertNull(ClipboardHistoryService._paste_callback);
    verifyNoInteractions(pasteCallback);
  }

  @Test
  public void repeatedDestroyUnregistersOnlyOnce()
  {
    ClipboardHistoryService.on_destroy();
    ClipboardHistoryService.on_destroy();

    verify(clipboard, times(1)).removePrimaryClipChangedListener(same(systemListener));
    assertNull(ClipboardHistoryService._service);
    assertNull(ClipboardHistoryService._paste_callback);
  }

  @Test
  public void destroyWithoutServiceStillClearsPasteCallback()
  {
    ClipboardHistoryService.on_destroy();
    clearInvocations(clipboard);
    ClipboardHistoryService._paste_callback = pasteCallback;

    ClipboardHistoryService.on_destroy();
    ClipboardHistoryService.paste("synthetic entry");

    assertNull(ClipboardHistoryService._paste_callback);
    verifyNoInteractions(clipboard, pasteCallback);
  }

  @Test
  public void registeredSystemListenerImportsClipWithoutDescription()
  {
    ClipData clip = textClip();
    when(clipboard.getPrimaryClip()).thenReturn(clip);

    systemListener.onPrimaryClipChanged();

    assertEquals(1, service.clear_expired_and_get_history().size());
    verify(historyListener).on_clipboard_history_change();
  }

  @Test
  public void clipDescriptionWithoutExtrasIsAccepted()
  {
    ClipData clip = textClip();
    ClipDescription description = mock(ClipDescription.class);
    when(clip.getDescription()).thenReturn(description);
    when(clipboard.getPrimaryClip()).thenReturn(clip);

    service.add_current_clip();

    assertEquals(1, service.clear_expired_and_get_history().size());
    // All supported devices (API 29+) can read ClipDescription extras.
    // A missing bundle must be checked and treated as unmarked.
    verify(description).getExtras();
  }

  @Test
  public void sensitivityMarkerUsesTheKeySupportedBeforeAndroid13()
  {
    ClipDescription description = mock(ClipDescription.class);
    PersistableBundle extras = mock(PersistableBundle.class);
    when(description.getExtras()).thenReturn(extras);
    when(extras.getBoolean("android.content.extra.IS_SENSITIVE", false)).thenReturn(true);
    assertTrue(ClipboardHistoryService.isMarkedSensitive(description));
    when(extras.getBoolean("android.content.extra.IS_SENSITIVE", false)).thenReturn(false);
    assertFalse(ClipboardHistoryService.isMarkedSensitive(description));
    when(description.getExtras()).thenReturn(null);
    assertFalse(ClipboardHistoryService.isMarkedSensitive(description));
  }

  @Test
  public void absentClipboardDoesNotNotifyHistoryListener()
  {
    service.add_current_clip();

    assertTrue(service.clear_expired_and_get_history().isEmpty());
    verifyNoInteractions(historyListener);
  }

  @Test
  public void disconnectedClipboardDoesNotDiscardExistingHistory()
  {
    service.add_clip("synthetic entry");
    clearInvocations(historyListener);
    when(clipboard.getPrimaryClip()).thenThrow(new SecurityException("Disconnected"));

    service.add_current_clip();

    assertEquals(1, service.clear_expired_and_get_history().size());
    verifyNoInteractions(historyListener);
  }

  @Test
  public void disablingClipboardHistoryThroughSettingsPurgesVolatileEntries()
  {
    service.add_clip("synthetic clipboard item");
    assertEquals(1, service._history.size());
    clearInvocations(historyListener, handler);

    Config.globalConfig().clipboard_history_enabled = false;
    ClipboardHistoryService.clear_history_if_disabled();

    assertTrue(service._history.isEmpty());
    verify(historyListener).on_clipboard_history_change();
    verify(handler).removeCallbacks(service._expire_history);
  }

  @Test
  public void settingsRefreshDoesNotPurgeHistoryWhileFeatureRemainsEnabled()
  {
    service.add_clip("synthetic clipboard item");
    clearInvocations(historyListener);

    Config.globalConfig().clipboard_history_enabled = true;
    ClipboardHistoryService.clear_history_if_disabled();

    assertEquals(1, service._history.size());
    verifyNoInteractions(historyListener);
  }

  @Test
  public void previewReadsSystemClipboardWithoutRetainingHistory()
  {
    Config.globalConfig().clipboard_history_enabled = false;
    ClipData currentClip = textClip();
    when(clipboard.getPrimaryClip()).thenReturn(currentClip);
    systemListener.onPrimaryClipChanged();

    assertEquals("synthetic clipboard entry", ClipboardHistoryService.get_current_clip());
    assertTrue(service._history.isEmpty());
    verifyNoInteractions(historyListener);
  }

  @Test
  public void previewNeverFallsBackToStaleHistory()
  {
    service.add_clip("old history");
    ClipData currentClip = textClip();
    when(clipboard.getPrimaryClip()).thenReturn(currentClip);
    assertEquals("synthetic clipboard entry", ClipboardHistoryService.get_current_clip());
    when(clipboard.getPrimaryClip()).thenReturn(null);
    assertNull(ClipboardHistoryService.get_current_clip());
  }

  @Test
  public void expiryCallbackPurgesAndRefreshesAnOpenPane()
  {
    service._history.add(new ClipboardHistoryService.HistoryEntry("expired", 0));
    service._history.add(new ClipboardHistoryService.HistoryEntry("retained", Long.MAX_VALUE));

    service._expire_history.run();

    assertEquals(java.util.Collections.singletonList("retained"), service.clear_expired_and_get_history());
    assertFalse(service.contains_history_entry("expired"));
    verify(historyListener).on_clipboard_history_change();
  }

  @Test
  public void finiteRetentionSchedulesExpiryAndClearCancelsIt()
  {
    Config.globalConfig().clipboard_history_duration = 1;
    service.add_clip("expires in a minute");
    verify(handler).postDelayed(same(service._expire_history), longThat(delay -> delay > 0 && delay <= 60000));
    clearInvocations(handler);

    service.clear_history();

    verify(handler).removeCallbacks(service._expire_history);
    verifyNoMoreInteractions(handler);
  }

  @Test
  public void detachingOldPaneDoesNotUnregisterNewPane()
  {
    ClipboardHistoryService.OnClipboardHistoryChange replacement = mock(ClipboardHistoryService.OnClipboardHistoryChange.class);
    service.set_on_clipboard_history_change(replacement);
    service.remove_on_clipboard_history_change(historyListener);
    service.add_clip("new clip");
    verify(replacement).on_clipboard_history_change();
  }

  @Test
  public void removingHistoryDoesNotClearAnUnrelatedCurrentClip()
  {
    service.add_clip("old history");
    ClipData currentClip = textClip();
    when(clipboard.getPrimaryClip()).thenReturn(currentClip);
    service.remove_history_entry("old history");
    verify(clipboard, never()).setText(any());
    verify(clipboard, never()).clearPrimaryClip();
  }

  @Test
  public void getCurrentClipFiltersLikelyOtpCodes()
  {
    for (String otp : new String[] { "1234", "482910", "123 456", "4829-1034" })
    {
      ClipData clip = textClipWith(otp);
      when(clipboard.getPrimaryClip()).thenReturn(clip);
      assertNull("Expected OTP to be filtered from get_current_clip: " + otp,
          ClipboardHistoryService.get_current_clip());
    }
    ClipData normalClip = textClipWith("Order 123456 confirmed");
    when(clipboard.getPrimaryClip()).thenReturn(normalClip);
    assertEquals("Order 123456 confirmed", ClipboardHistoryService.get_current_clip());
  }

  @Test
  public void imageClipWithZeroMimeTypesDoesNotCrash()
  {
    ClipData clip = mock(ClipData.class);
    ClipData.Item item = mock(ClipData.Item.class);
    ClipDescription desc = mock(ClipDescription.class);
    when(desc.getMimeTypeCount()).thenReturn(0);
    when(desc.getMimeType(anyInt())).thenThrow(new IndexOutOfBoundsException("no mime types"));
    when(item.getText()).thenReturn(null);
    when(item.getUri()).thenReturn(mock(android.net.Uri.class));
    when(clip.getDescription()).thenReturn(desc);
    when(clip.getItemCount()).thenReturn(1);
    when(clip.getItemAt(0)).thenReturn(item);
    when(clipboard.getPrimaryClip()).thenReturn(clip);

    service.add_current_clip();
    assertTrue(service.get_entries().isEmpty());
  }

  @Test
  public void volatileTtlIsBoundedEvenWhenConfiguredNegativeOne()
  {
    long now = 1_000_000L;
    long expiry = ClipboardHistoryService.computeExpiryTimestamp(now, -1);
    assertEquals(now + java.util.concurrent.TimeUnit.MINUTES.toMillis(
        ClipboardHistoryService.MAX_VOLATILE_TTL_MINUTES), expiry);
    assertTrue(expiry < Long.MAX_VALUE);
  }

  @Test
  public void thumbnailSampleSizeRejectsOversizedPixelFlood()
  {
    assertEquals(-1, ThumbnailLoader.computeInSampleSize(0, 100, 96));
    assertEquals(-1, ThumbnailLoader.computeInSampleSize(100, -1, 96));
    assertEquals(-1, ThumbnailLoader.computeInSampleSize(
        ThumbnailLoader.MAX_IMAGE_DIMENSION + 1, 512, 96));
    assertEquals(1, ThumbnailLoader.computeInSampleSize(96, 96, 96));
    assertEquals(16, ThumbnailLoader.computeInSampleSize(2000, 2000, 96));
  }

  private static ClipData textClip()
  {
    return textClipWith("synthetic clipboard entry");
  }

  private static ClipData textClipWith(String text)
  {
    ClipData clip = mock(ClipData.class);
    ClipData.Item item = mock(ClipData.Item.class);
    when(item.getText()).thenReturn(text);
    when(clip.getItemCount()).thenReturn(1);
    when(clip.getItemAt(0)).thenReturn(item);
    return clip;
  }

  private static void setGlobalConfig(Config config) throws Exception
  {
    Field field = Config.class.getDeclaredField("_globalConfig");
    field.setAccessible(true);
    field.set(null, config);
  }
}
