package com.lakmal.keycraftsinhala;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.net.Uri;
import android.os.Build.VERSION;
import android.os.Handler;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Manages in-memory clipboard history.
 *
 * Security & Privacy Guarantees:
 * - Ephemeral / In-Memory only: History entries are stored only in volatile RAM (List<HistoryEntry>)
 *   and are NEVER written to disk, database, or SharedPreferences.
 * - Explicit User Opt-In: Clipboard history is disabled by default (clipboard_history_enabled = false).
 * - Sensitive Data Protection: On Android 7+ (API 24+), clips marked with EXTRA_IS_SENSITIVE
 *   (passwords, OTPs, auth tokens) are discarded and never added to history.
 * - Auto-Expiry: Entries expire automatically after the configured retention window (TTL).
 * - Immediate Purge: Toggling the history setting off immediately clears all in-memory entries.
 * - Zero Leakage: No clipboard data is ever sent across the network or output to log streams.
 */
public final class ClipboardHistoryService
{
  /** Start the service on startup and start listening to clipboard changes. */
  public static void on_startup(Context ctx, ClipboardPasteCallback cb)
  {
    get_service(ctx);
    _paste_callback = cb;
  }

  /** Start the service if it hasn't been started before. */
  public static ClipboardHistoryService get_service(Context ctx)
  {
    if (_service == null)
      _service = new ClipboardHistoryService(ctx);
    return _service;
  }

  public static void set_history_enabled(boolean e)
  {
    Config cfg = Config.globalConfig();
    if (cfg != null)
      cfg.set_clipboard_history_enabled(e);
    if (_service == null)
      return;
    if (e)
      _service.add_current_clip();
    else
      _service.clear_history();
  }

  /** Purge volatile history when settings changes disable the feature. */
  public static void clear_history_if_disabled()
  {
    Config config = Config.globalConfig();
    if (_service != null && config != null && !config.clipboard_history_enabled)
      _service.clear_history();
  }

  /** Send the given string to the editor. */
  public static void paste(String clip)
  {
    if (_paste_callback != null)
      _paste_callback.paste_from_clipboard_pane(clip);
  }

  /** Send the image at [uri] to the editor. Returns [false] when the focused
      app does not accept it. */
  public static boolean paste_image(Uri uri, String mime)
  {
    if (_paste_callback == null)
      return false;
    return _paste_callback.paste_image_from_clipboard_pane(uri, mime);
  }

  public static synchronized void on_destroy()
  {
    _paste_callback = null;
    if (_service != null)
    {
      _service._listener = null;
      _service.clear_history();
      if (_service._cm != null)
        _service._cm.removePrimaryClipChangedListener(_service._system_listener);
      _service = null;
    }
  }

  /** The maximum size limits the amount of user data stored in memory but also
      gives a sense to the user that the history is not persisted and can be
      forgotten as soon as the app stops. */
  public static final int MAX_HISTORY_SIZE = 6;
  /** Cap even "until app stops" (-1) retention so resident IME RAM never holds clips forever. */
  static final int MAX_VOLATILE_TTL_MINUTES = 24 * 60;

  static ClipboardHistoryService _service = null;
  static ClipboardPasteCallback _paste_callback = null;

  ClipboardManager _cm;
  List<HistoryEntry> _history;
  OnClipboardHistoryChange _listener = null;
  private final ClipboardManager.OnPrimaryClipChangedListener _system_listener;
  private final Handler _handler;
  final Runnable _expire_history = new Runnable()
  {
    public void run()
    {
      clear_expired_and_get_history();
      if (_listener != null)
        _listener.on_clipboard_history_change();
    }
  };

  ClipboardHistoryService(Context ctx)
  {
    this(ctx, new Handler(ctx.getMainLooper()));
  }

  ClipboardHistoryService(Context ctx, Handler handler)
  {
    _handler = handler;
    _history = new ArrayList<HistoryEntry>();
    _cm = (ClipboardManager)ctx.getSystemService(Context.CLIPBOARD_SERVICE);
    _system_listener = this.new SystemListener();
    if (_cm != null)
      _cm.addPrimaryClipChangedListener(_system_listener);
  }

  public synchronized List<String> clear_expired_and_get_history()
  {
    long now_ms = System.currentTimeMillis();
    List<String> dst = new ArrayList<String>();
    Iterator<HistoryEntry> it = _history.iterator();
    while (it.hasNext())
    {
      HistoryEntry ent = it.next();
      if (ent.expiry_timestamp <= now_ms)
      {
        if (ent.uri != null)
          ThumbnailLoader.evictUri(ent.uri);
        it.remove();
      }
      else
        dst.add(ent.content);
    }
    schedule_expiry(now_ms);
    return dst;
  }

  private void schedule_expiry(long now_ms)
  {
    _handler.removeCallbacks(_expire_history);
    long next = Long.MAX_VALUE;
    for (HistoryEntry ent : _history)
      next = Math.min(next, ent.expiry_timestamp);
    if (next != Long.MAX_VALUE)
      _handler.postDelayed(_expire_history, Math.max(0, next - now_ms));
  }

  public synchronized boolean contains_history_entry(String clip)
  {
    return clear_expired_and_get_history().contains(clip);
  }

  public static String get_current_clip()
  {
    if (_service == null)
      return null;
    ClipData clip = _service.read_current_clip();
    if (clip == null || clip.getItemCount() == 0)
      return null;
    CharSequence text = clip.getItemAt(0).getText();
    if (text == null)
      return null;
    String value = text.toString();
    return isLikelyOtp(value) ? null : value;
  }

  /** This will call [on_clipboard_history_change]. */
  public synchronized void remove_history_entry(String clip)
  {
    int last_pos = _history.size() - 1;
    boolean first_pos_changed = false;
    for (int pos = last_pos; pos >= 0; pos--)
    {
      HistoryEntry ent = _history.get(pos);
      if (!ent.content.equals(clip))
        continue;
      // Removing the current clipboard (index 0), clear the system clipboard.
      if (pos == 0)
        first_pos_changed = true;
      if (ent.uri != null)
        ThumbnailLoader.evictUri(ent.uri);
      _history.remove(pos);
    }
    // History can differ from the current clipboard (for example after a
    // sensitive copy). Never clear an unrelated current clip.
    if (first_pos_changed && _cm != null && clip.equals(get_current_clip()))
    {
      _cm.clearPrimaryClip();
    }
    schedule_expiry(System.currentTimeMillis());
    if (_listener != null)
      _listener.on_clipboard_history_change();
  }

  /** Add clipboard entries to the history, skipping consecutive duplicates and
      empty strings. */
  public synchronized void add_clip(String clip)
  {
    Config cfg = Config.globalConfig();
    if (cfg == null || !cfg.clipboard_history_enabled)
      return;
    clear_expired_and_get_history();
    int size = _history.size();
    if (clip == null || isLikelyOtp(clip) || clip.equals("") || (size > 0 && _history.get(0).content.equals(clip)))
      return;
    if (size >= MAX_HISTORY_SIZE)
    {
      HistoryEntry evicted = _history.remove(size - 1);
      if (evicted.uri != null)
        ThumbnailLoader.evictUri(evicted.uri);
    }
    long now_ms = System.currentTimeMillis();
    _history.add(0, new HistoryEntry(clip, computeExpiryTimestamp(now_ms, get_history_ttl_minutes())));
    schedule_expiry(now_ms);
    if (_listener != null)
      _listener.on_clipboard_history_change();
  }

  /** Add an image clip (GIF, PNG, JPEG, WebP) to the history. Like text
      entries it lives only in memory and expires with the same TTL. */
  public synchronized void add_image_clip(Uri uri, String mime)
  {
    Config cfg = Config.globalConfig();
    if (cfg == null || !cfg.clipboard_history_enabled)
      return;
    if (uri == null || !"content".equals(uri.getScheme())
        || !ContentCommitter.is_supported_mime(mime))
      return;
    clear_expired_and_get_history();
    if (!_history.isEmpty() && uri.equals(_history.get(0).uri))
      return;
    if (_history.size() >= MAX_HISTORY_SIZE)
    {
      HistoryEntry evicted = _history.remove(_history.size() - 1);
      if (evicted.uri != null)
        ThumbnailLoader.evictUri(evicted.uri);
    }
    String label = "[" + ("image/gif".equals(mime) ? "GIF" : "Image") + "]";
    long now_ms = System.currentTimeMillis();
    _history.add(0, new HistoryEntry(label, uri, mime,
        computeExpiryTimestamp(now_ms, get_history_ttl_minutes())));
    schedule_expiry(now_ms);
    if (_listener != null)
      _listener.on_clipboard_history_change();
  }

  /** Current entries (text and image) with expired ones removed. */
  public synchronized List<HistoryEntry> get_entries()
  {
    clear_expired_and_get_history();
    return new ArrayList<HistoryEntry>(_history);
  }

  /** Removes exactly this entry, without touching the system clipboard. */
  public synchronized void remove_entry(HistoryEntry entry)
  {
    if (!_history.remove(entry))
      return;
    if (entry != null && entry.uri != null)
      ThumbnailLoader.evictUri(entry.uri);
    schedule_expiry(System.currentTimeMillis());
    if (_listener != null)
      _listener.on_clipboard_history_change();
  }

  public synchronized void clear_history()
  {
    _handler.removeCallbacks(_expire_history);
    _history.clear();
    ThumbnailLoader.clear();
    if (_listener != null)
      _listener.on_clipboard_history_change();
  }

  public void set_on_clipboard_history_change(OnClipboardHistoryChange l) { _listener = l; }

  public void remove_on_clipboard_history_change(OnClipboardHistoryChange l)
  {
    if (_listener == l)
      _listener = null;
  }

  public static interface OnClipboardHistoryChange
  {
    public void on_clipboard_history_change();
  }

  /** Add what is currently in the system clipboard into the history. */
  void add_current_clip()
  {
    Config cfg = Config.globalConfig();
    if (cfg == null || !cfg.clipboard_history_enabled)
      return;
    ClipData clip = read_current_clip();
    if (clip == null)
      return;
    int count = clip.getItemCount();
    for (int i = 0; i < count; i++)
    {
      ClipData.Item item = clip.getItemAt(i);
      CharSequence text = item.getText();
      if (text != null)
        add_clip(text.toString());
      else if (item.getUri() != null)
      {
        // Read the MIME type only for image items, never for text clips.
        String mime = findSupportedImageMime(clip.getDescription());
        add_image_clip(item.getUri(), mime);
      }
    }
  }

  private ClipData read_current_clip()
  {
    if (_cm == null)
      return null;
    ClipData clip = null;
    // getPrimaryClip might throw when the keyboard is disconnected.
    try { clip = _cm.getPrimaryClip(); } catch (Exception _e) {}
    if (clip == null)
      return null;
    // The sensitivity key also works before API 33 via the literal key in extras.
    if (clip.getDescription() != null
        && shouldRejectSensitiveClip(VERSION.SDK_INT, isMarkedSensitive(clip.getDescription())))
      return null;
    return clip;
  }

  static String findSupportedImageMime(ClipDescription description)
  {
    if (description == null)
      return null;
    int mimeCount = description.getMimeTypeCount();
    for (int i = 0; i < mimeCount; i++)
    {
      String candidate = description.getMimeType(i);
      if (ContentCommitter.is_supported_mime(candidate))
        return candidate;
    }
    return null;
  }

  static long computeExpiryTimestamp(long nowMs, int ttlMinutes)
  {
    int boundedMinutes = (ttlMinutes <= 0 || ttlMinutes > MAX_VOLATILE_TTL_MINUTES)
        ? MAX_VOLATILE_TTL_MINUTES : ttlMinutes;
    return nowMs + TimeUnit.MINUTES.toMillis(boundedMinutes);
  }

  /** Conservative heuristic: standalone 4–8 decimal digits, optionally separated. */
  static boolean isLikelyOtp(String text)
  {
    if (text == null) return false;
    String value = text.trim();
    int digits = 0;
    for (int i = 0; i < value.length(); i++)
    {
      char c = value.charAt(i);
      if (Character.isDigit(c)) digits++;
      else if (c != ' ' && c != '-') return false;
    }
    return digits >= 4 && digits <= 8;
  }

  /** True only when the platform exposes and marks a clip as sensitive. */
  static boolean shouldRejectSensitiveClip(int sdkInt, boolean markedSensitive)
  {
    return sdkInt >= 24 && markedSensitive;
  }

  static boolean isMarkedSensitive(ClipDescription description)
  {
    android.os.PersistableBundle extras = description.getExtras();
    return extras != null
        && extras.getBoolean("android.content.extra.IS_SENSITIVE", false);
  }

  int get_history_ttl_minutes() {
    Config cfg = Config.globalConfig();
    return (cfg != null) ? cfg.clipboard_history_duration : 5;
  }

  final class SystemListener implements ClipboardManager.OnPrimaryClipChangedListener
  {
    public SystemListener() {}

    @Override
    public void onPrimaryClipChanged()
    {
      add_current_clip();
    }
  }

  static final class HistoryEntry
  {
    /** Text shown in the list. For images this is a label such as "[GIF]". */
    public final String content;

    /** Non-null only for image entries. */
    public final Uri uri;
    /** MIME type of the image entry, or [null] for text entries. */
    public final String mime;

    /** Time at which the entry expires. */
    public final long expiry_timestamp;

    public HistoryEntry(String c, long expiry)
    {
      this(c, null, null, expiry);
    }

    public HistoryEntry(String c, Uri u, String m, long expiry)
    {
      content = c;
      uri = u;
      mime = m;
      expiry_timestamp = expiry;
    }
  }

  public interface ClipboardPasteCallback
  {
    public void paste_from_clipboard_pane(String content);

    /** Commits an image to the focused app. Returns [false] when it is not
        accepted. Default: images are not supported. */
    public default boolean paste_image_from_clipboard_pane(Uri uri, String mime)
    {
      return false;
    }
  }
}
