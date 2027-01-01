package com.lakmal.keycraftsinhala.dict;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import com.lakmal.keycraftsinhala.DeviceLocales;
import com.lakmal.keycraftsinhala.R;

/** Pure UI widget displaying downloadable/installed dictionaries. */
public class DictionaryListView extends LinearLayout
{
  List<DictView> _dict_views;
  Dictionaries _dictionaries;
  Set<String> _pending = new HashSet<String>();

  static final int MAX_DICTIONARY_BYTES = DictionaryDownloader.MAX_DICTIONARY_BYTES;
  static final int MAX_COMPRESSED_DICTIONARY_BYTES = DictionaryDownloader.MAX_COMPRESSED_DICTIONARY_BYTES;

  public DictionaryListView(Context ctx, AttributeSet attrs)
  {
    super(ctx, attrs);
    setOrientation(LinearLayout.VERTICAL);
    _dictionaries = Dictionaries.instance(ctx);
    _dict_views = new ArrayList<DictView>();
    boolean device_locales =
      attrs.getAttributeBooleanValue(null, "device_locales", true);
    if (device_locales)
      inflate_views_device_locales(ctx);
    else
      inflate_views_all(ctx);
    refresh();
  }

  private boolean shouldShowDictionary(String dict_name)
  {
    return SupportedDictionaries.hasPinnedSha256(dict_name)
        || _dictionaries.get_installed().contains(dict_name);
  }

  void inflate_views_device_locales(Context ctx)
  {
    SupportedDictionaries ds = SupportedDictionaries.get(ctx.getResources());
    DeviceLocales locales = DeviceLocales.load(ctx);
    for (DeviceLocales.Loc loc : locales.installed)
    {
      if (loc.dictionary != null && shouldShowDictionary(loc.dictionary))
      {
        int idx = ds.find(loc.dictionary);
        if (idx >= 0)
          inflate_item(ctx, ds, idx);
      }
    }
  }

  void inflate_views_all(Context ctx)
  {
    SupportedDictionaries ds = SupportedDictionaries.get(ctx.getResources());
    for (int i = 0; i < ds.length(); i++)
    {
      if (shouldShowDictionary(ds.dict_name(i)))
        inflate_item(ctx, ds, i);
    }
  }

  void inflate_item(Context ctx, SupportedDictionaries ds, int i)
  {
    View v = LayoutInflater.from(ctx)
      .inflate(R.layout.dictionary_download_item, this, false);
    _dict_views.add(this.new DictView(v, ds, i));
    addView(v);
  }

  /** Filter dictionary items by display name or locale code. Returns count of visible items. */
  public int filter(String query)
  {
    String q = (query == null) ? "" : query.trim().toLowerCase(Locale.ROOT);
    int visible = 0;
    for (DictView d : _dict_views)
    {
      boolean show = q.isEmpty()
          || d.display_name.toLowerCase(Locale.ROOT).contains(q)
          || d.dict_name.toLowerCase(Locale.ROOT).contains(q);
      d.root_view.setVisibility(show ? View.VISIBLE : View.GONE);
      if (show)
        visible++;
    }
    return visible;
  }

  /** Update the "installed" status of item views. */
  void refresh()
  {
    Set<String> installed = _dictionaries.get_installed();
    for (DictView d : _dict_views)
      d.refresh(installed);
  }

  enum DownloadStatus
  {
    SUCCESS,
    UNVERIFIED,
    NETWORK_ERROR
  }

  interface DictionaryBytesSupplier extends DictionaryDownloader.DictionaryBytesSupplier {}

  private static DownloadStatus mapStatus(DictionaryDownloader.DownloadStatus status)
  {
    switch (status)
    {
      case SUCCESS: return DownloadStatus.SUCCESS;
      case UNVERIFIED: return DownloadStatus.UNVERIFIED;
      default: return DownloadStatus.NETWORK_ERROR;
    }
  }

  void toggle_installed(String dict_name)
  {
    final Context appCtx = getContext() != null && getContext().getApplicationContext() != null
        ? getContext().getApplicationContext() : getContext();
    run_dictionary_action(dict_name, () -> {
      if (_dictionaries.get_installed().contains(dict_name))
        _dictionaries.uninstall(dict_name);
      else
      {
        DictionaryDownloader.DownloadStatus status =
            DictionaryDownloader.installWithStatus(appCtx, _dictionaries, dict_name);
        if (status == DictionaryDownloader.DownloadStatus.SUCCESS)
          post_toast(R.string.dictionaries_download_success);
        else if (status == DictionaryDownloader.DownloadStatus.UNVERIFIED)
          post_toast(R.string.dictionaries_download_unverified);
        else
          post_toast(R.string.dictionaries_download_failed);
      }
    });
  }

  /** Run action [r] for dictionary [name] on the bounded downloader executor. */
  void run_dictionary_action(String name, Runnable r)
  {
    if (_pending.contains(name))
      return;
    _pending.add(name);
    DictionaryDownloader.executeAsync(() -> {
      try
      {
        r.run();
      }
      finally
      {
        post(() -> {
          _pending.remove(name);
          if (isAttachedToWindow())
            refresh();
        });
      }
    });
    refresh();
  }

  final class DictView implements View.OnClickListener
  {
    public final View root_view;
    public final String dict_name;
    public final String display_name;
    public final ImageView download_button;
    public final ProgressBar download_progress;

    public DictView(View view, SupportedDictionaries ds, int dict_index)
    {
      root_view = view;
      dict_name = ds.dict_name(dict_index);
      display_name = ds.display_name(dict_index);
      float size_mb = ds.size(dict_index) / 1048576.f;
      ((TextView)view.findViewById(R.id.dictionary_download_locale))
        .setText(display_name);
      ((TextView)view.findViewById(R.id.dictionary_download_size))
        .setText(getContext().getString(R.string.dictionary_download_size_format,
            NumberFormat.getInstance().format(size_mb)));
      download_button =
        (ImageView)view.findViewById(R.id.dictionary_download_button);
      download_progress =
        (ProgressBar)view.findViewById(R.id.dictionary_download_progress);
      if (download_progress != null)
        download_progress.setContentDescription(
            getContext().getString(R.string.dictionaries_downloading_desc));
      download_button.setOnClickListener(this);
    }

    public void refresh(Set<String> installed)
    {
      boolean pending = _pending.contains(dict_name);
      boolean is_installed = installed.contains(dict_name);
      if (download_progress != null)
        download_progress.setVisibility(pending ? View.VISIBLE : View.GONE);
      download_button.setVisibility(pending ? View.GONE : View.VISIBLE);
      if (!pending)
      {
        download_button.setImageResource(is_installed ? R.drawable.ic_delete : R.drawable.ic_download);
        download_button.setContentDescription(
            download_button.getContext().getString(
                is_installed ? R.string.dictionaries_delete_button : R.string.dictionaries_download_button));
      }
    }

    @Override
    public void onClick(View v)
    {
      toggle_installed(dict_name);
    }
  }

  // Compatibility delegators to DictionaryDownloader for existing package tests.
  static URL url_of_dictionary(String dict_name) throws MalformedURLException
  {
    return DictionaryDownloader.urlOfDictionary(dict_name);
  }

  DownloadStatus install_dictionary_with_status(
      String dict_name,
      DictionaryBytesSupplier remoteFetcher,
      DictionaryBytesSupplier assetFetcher)
  {
    return mapStatus(DictionaryDownloader.installWithStatus(
        _dictionaries, dict_name, remoteFetcher, assetFetcher));
  }

  static void requireCompleteResponse(int status) throws IOException
  {
    DictionaryDownloader.requireCompleteResponse(status);
  }

  static void verifyDictionaryIntegrity(String dictName, byte[] data, String expectedSha256Hex)
  {
    DictionaryDownloader.verifyDictionaryIntegrity(dictName, data, expectedSha256Hex);
  }

  static byte[] read_bounded(InputStream input, int maxBytes) throws IOException
  {
    return DictionaryDownloader.readBounded(input, maxBytes);
  }

  void post_toast(int msg_id)
  {
    post(() -> {
      if (isAttachedToWindow())
        Toast.makeText(getContext(), msg_id, Toast.LENGTH_SHORT).show();
    });
  }
}
