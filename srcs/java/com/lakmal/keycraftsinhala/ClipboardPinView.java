package com.lakmal.keycraftsinhala;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONException;

public final class ClipboardPinView extends NonScrollListView
{
  private static final ExecutorService STORE_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
    Thread t = new Thread(r, "KeyCraft-PinStore");
    t.setDaemon(true);
    return t;
  });

  private List<String> _entries = new ArrayList<>();
  private final ClipboardPinEntriesAdapter _adapter;
  private final PinnedClipboardStore _store;
  private int _loadGeneration = 0;

  public ClipboardPinView(Context ctx, AttributeSet attrs)
  {
    super(ctx, attrs);
    _store = new PinnedClipboardStore(ctx);
    _adapter = new ClipboardPinEntriesAdapter();
    setAdapter(_adapter);
  }

  @Override
  protected void onAttachedToWindow()
  {
    super.onAttachedToWindow();
    final int gen = ++_loadGeneration;
    STORE_EXECUTOR.execute(() -> {
      List<String> loaded;
      try
      {
        loaded = _store.load();
      }
      catch (GeneralSecurityException | IOException | JSONException | RuntimeException e)
      {
        loaded = new ArrayList<>();
      }
      final List<String> result = loaded;
      post(() -> {
        if (gen != _loadGeneration || !isAttachedToWindow())
          return;
        _entries = result;
        _adapter.notifyDataSetChanged();
        notifySiblingEmptyStates();
      });
    });
  }

  @Override
  protected void onDetachedFromWindow()
  {
    _loadGeneration++;
    super.onDetachedFromWindow();
  }

  /** Pin a clipboard and report whether the change was saved. */
  public boolean add_entry(String text)
  {
    List<String> updated = new ArrayList<>(_entries);
    updated.add(0, text);
    return persist(updated);
  }

  /** Remove the entry at index [pos] and persist the change. */
  public void remove_entry(int pos)
  {
    if (pos < 0 || pos >= _entries.size())
      return;
    List<String> updated = new ArrayList<>(_entries);
    updated.remove(pos);
    persist(updated);
  }

  private boolean persist(List<String> updated)
  {
    try
    {
      // Check that encrypted or legacy entries are readable before replacing them.
      if (!_store.load().equals(_entries))
        throw new IOException("Pinned clipboard changed");
      _store.save(updated);
    }
    catch (GeneralSecurityException | JSONException e)
    {
      offerCorruptedStoreReset(updated);
      return false;
    }
    catch (IOException | RuntimeException e)
    {
      Toast.makeText(getContext(), R.string.clipboard_pin_storage_error, Toast.LENGTH_SHORT).show();
      return false;
    }
    _entries = PinnedClipboardStore.sanitizeEntries(updated);
    _adapter.notifyDataSetChanged();
    notifySiblingEmptyStates();
    invalidate();
    return true;
  }

  private void offerCorruptedStoreReset(final List<String> updated)
  {
    android.os.IBinder token = getWindowToken();
    if (token == null)
    {
      Toast.makeText(getContext(), R.string.clipboard_pin_storage_error, Toast.LENGTH_SHORT).show();
      return;
    }
    AlertDialog dialog = new AlertDialog.Builder(getContext())
        .setTitle(R.string.clipboard_pin_reset_title)
        .setMessage(R.string.clipboard_pin_reset_message)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.clipboard_pin_reset_action, (d, w) -> {
          try
          {
            _store.resetCorruptedStore();
            _store.save(updated);
            _entries = PinnedClipboardStore.sanitizeEntries(updated);
            _adapter.notifyDataSetChanged();
            notifySiblingEmptyStates();
            invalidate();
          }
          catch (GeneralSecurityException | IOException | RuntimeException ex)
          {
            Toast.makeText(getContext(), R.string.clipboard_pin_storage_error, Toast.LENGTH_SHORT).show();
          }
        })
        .create();
    Utils.show_dialog_on_ime(dialog, token);
  }

  private void notifySiblingEmptyStates()
  {
    if (getParent() instanceof View)
    {
      View hv = ((View)getParent()).findViewById(R.id.clipboard_history_view);
      if (hv instanceof ClipboardHistoryView)
        ((ClipboardHistoryView)hv).refreshEmptyStates();
    }
  }

  /** Send the specified entry to the editor. */
  public void paste_entry(int pos)
  {
    ClipboardHistoryService.paste(_entries.get(pos));
  }

  class ClipboardPinEntriesAdapter extends BaseAdapter
  {
    public ClipboardPinEntriesAdapter() {}

    @Override
    public int getCount() { return _entries.size(); }
    @Override
    public Object getItem(int pos) { return _entries.get(pos); }
    @Override
    public long getItemId(int pos) { return _entries.get(pos).hashCode(); }

    @Override
    public View getView(final int pos, View v, ViewGroup _parent)
    {
      if (v == null)
        v = View.inflate(getContext(), R.layout.clipboard_pin_entry, null);
      ((TextView)v.findViewById(R.id.clipboard_pin_text))
        .setText(_entries.get(pos));
      v.findViewById(R.id.clipboard_pin_paste).setOnClickListener(
          new View.OnClickListener()
          {
            @Override
            public void onClick(View v) { paste_entry(pos); }
          });
      v.findViewById(R.id.clipboard_pin_remove).setOnClickListener(
          new View.OnClickListener()
          {
            @Override
            public void onClick(View v)
            {
              AlertDialog d = new AlertDialog.Builder(getContext())
                .setTitle(R.string.clipboard_remove_confirm)
                .setPositiveButton(R.string.clipboard_remove_confirmed,
                    new DialogInterface.OnClickListener(){
                      public void onClick(DialogInterface _dialog, int _which)
                      {
                        remove_entry(pos);
                      }
                    })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
              Utils.show_dialog_on_ime(d, v.getWindowToken());
            }
          });
      return v;
    }
  }
}
