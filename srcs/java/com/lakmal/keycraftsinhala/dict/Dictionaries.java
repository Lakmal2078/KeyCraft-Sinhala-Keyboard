package com.lakmal.keycraftsinhala.dict;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import juloo.cdict.Cdict;
import com.lakmal.keycraftsinhala.Config;
import com.lakmal.keycraftsinhala.DirectBootAwarePreferences;
import com.lakmal.keycraftsinhala.Logs;

/** Manage and load installed dictionaries. */
public final class Dictionaries
{
  public static Dictionaries instance(Context ctx)
  {
    if (_instance == null)
    {
      // Device protected storage so the installed dictionaries are known during
      // direct boot, when credential protected storage is locked.
      SharedPreferences prefs =
        DirectBootAwarePreferences.get_protected_prefs(ctx, "dictionaries");
      _instance = new Dictionaries(ctx, prefs);
    }
    return _instance;
  }

  /** Immutable bundle returned by [loadDictionary(String)] without mutating Config. */
  public static final class LoadedDictionary
  {
    public final String name;
    public final Cdict main;
    public final Cdict emoji;

    public LoadedDictionary(String name, Cdict main, Cdict emoji)
    {
      this.name = name;
      this.main = main;
      this.emoji = emoji;
    }
  }

  /** Load a dictionary by name and return an immutable [LoadedDictionary], or [null] on failure. */
  public LoadedDictionary loadDictionary(String name)
  {
    if (name == null)
      return null;
    try
    {
      Cdict[] dicts = load(name);
      if (dicts == null)
        return null;
      return new LoadedDictionary(name, find_by_name(dicts, "main"), find_by_name(dicts, "emoji"));
    }
    catch (Throwable t)
    {
      Logs.exn("Dictionaries: failed to load " + name, t);
      return null;
    }
  }

  /** Load the given dictionary and set it as the current dictionary in
      [config]. If [name] is null, unset the current dictionary. */
  public void set_current_dictionary(Config config, String name)
  {
    LoadedDictionary loaded = loadDictionary(name);
    if (loaded == null)
    {
      config.current_dictionary_name = null;
      config.current_dictionary = null;
      config.emoji_dictionary = null;
      return;
    }
    config.current_dictionary_name = loaded.name;
    config.current_dictionary = loaded.main;
    config.emoji_dictionary = loaded.emoji;
  }

  /** Util for finding a dictionary by name. Returns [null] if not found. */
  public static Cdict find_by_name(Cdict[] dicts, String name)
  {
    for (Cdict d : dicts)
      if (d.name.equals(name))
        return d;
    return null;
  }

  /** Load an installed dictionary. Return [null] if the requested dictionary
      is not installed or the dictionary couldn't be loaded. */
  public synchronized Cdict[] load(String dict_name)
  {
    try
    {
      if (_loaded_dictionaries.containsKey(dict_name))
        return _loaded_dictionaries.get(dict_name);
      Cdict[] dict = load_uncached(dict_name);
      if (dict != null)
        _loaded_dictionaries.put(dict_name, dict);
      return dict;
    }
    catch (Throwable t)
    {
      Logs.exn("Dictionaries: load failed for " + dict_name, t);
      return null;
    }
  }

  public synchronized Set<String> get_installed()
  {
    Set<String> set = new HashSet<String>(_installed_dictionaries);
    set.add("en_US");
    set.add("si");
    return set;
  }

  /** The selected dictionary for the current layout. */
  public String get_selected(Config config)
  {
    return _shared_prefs.getString(dict_selection_pref_name(config), null);
  }

  /** Set the dictionary returned by [get_selected()] for the current layout. */
  public void set_selected(Config config, String dict_name)
  {
    _shared_prefs.edit()
      .putString(dict_selection_pref_name(config), dict_name)
      .apply();
  }

  public synchronized void install(String dict_name, byte[] data) throws IOException
  {
    String fileName = dict_file_name(dict_name);
    File filesDir = _context.getFilesDir();
    if (filesDir == null)
      throw new IOException("Internal storage directory unavailable");
    File target = new File(filesDir, fileName);
    File tmp = new File(filesDir, fileName + ".tmp");
    boolean renamed = false;
    try
    {
      try (FileOutputStream outp = new FileOutputStream(tmp))
      {
        outp.write(data);
        outp.getFD().sync();
      }
      if (!tmp.renameTo(target))
      {
        if (!target.delete() || !tmp.renameTo(target))
          throw new IOException("Failed to atomically replace dictionary file: " + fileName);
      }
      renamed = true;
    }
    finally
    {
      if (!renamed && tmp.exists())
        tmp.delete();
    }
    set_installed(dict_name);
  }

  /** Evict cached parsed dictionaries under OS memory pressure. */
  public synchronized void trimMemory()
  {
    _loaded_dictionaries.clear();
  }

  /** Declare a dictionary as installed. */
  public synchronized void set_installed(String dict_name)
  {
    _installed_dictionaries.add(dict_name);
    _loaded_dictionaries.remove(dict_name);
    save();
  }

  public synchronized void uninstall(String dict_name)
  {
    _context.deleteFile(dict_file_name(dict_name));
    _installed_dictionaries.remove(dict_name);
    _loaded_dictionaries.remove(dict_name);
    save();
  }

  /** Private */

  Context _context;
  Set<String> _installed_dictionaries;
  SharedPreferences _shared_prefs;
  Map<String, Cdict[]> _loaded_dictionaries;

  // The singleton retains the application context (the fallback is only for unusual Context implementations).
  @SuppressLint("StaticFieldLeak")
  static Dictionaries _instance = null;

  static final String PREF_INSTALLED_DICTS = "installed";
  static final int MAX_DICTIONARY_BYTES = 64 * 1024 * 1024;
  private static final Pattern VALID_DICT_NAME = Pattern.compile("^[a-zA-Z]{2,3}(_[a-zA-Z]{2,4})?$");

  Dictionaries(Context ctx, SharedPreferences prefs)
  {
    Context appCtx = ctx.getApplicationContext();
    _context = (appCtx != null) ? appCtx : ctx;
    _installed_dictionaries = new HashSet();
    _shared_prefs = prefs;
    _loaded_dictionaries = new TreeMap<String, Cdict[]>();
    Set<String> installed = prefs.getStringSet(PREF_INSTALLED_DICTS, null);
    if (installed != null)
      _installed_dictionaries.addAll(installed);
  }

  Cdict[] load_uncached(String dict_name)
  {
    String fileName;
    try
    {
      fileName = dict_file_name(dict_name);
    }
    catch (IllegalArgumentException e)
    {
      Logs.exn("Dictionaries: rejected invalid dictionary name", e);
      return null;
    }
    if (_installed_dictionaries.contains(dict_name))
    {
      try (FileInputStream inp = _context.openFileInput(fileName))
      {
        byte[] data = DictionaryDownloader.readBounded(inp, MAX_DICTIONARY_BYTES);
        return Cdict.of_bytes(data);
      }
      catch (Throwable t)
      {
        Logs.exn("Dictionaries: load_uncached from internal storage failed for " + dict_name, t);
      }
    }
    try (InputStream inp = _context.getAssets().open("dict/" + fileName))
    {
      byte[] data = DictionaryDownloader.readBounded(inp, MAX_DICTIONARY_BYTES);
      return Cdict.of_bytes(data);
    }
    catch (Throwable t)
    {
      Logs.exn("Dictionaries: load_uncached from assets failed for " + dict_name, t);
      return null;
    }
  }

  synchronized void save()
  {
    _shared_prefs.edit()
      .putStringSet(PREF_INSTALLED_DICTS, new HashSet<>(_installed_dictionaries))
      .apply();
  }

  static String validate_dict_name(String dict_name)
  {
    if (dict_name == null || !VALID_DICT_NAME.matcher(dict_name).matches())
      throw new IllegalArgumentException("Invalid dictionary name: " + dict_name);
    return dict_name;
  }

  static String dict_file_name(String dict_name)
  {
    return validate_dict_name(dict_name) + ".dict";
  }

  static String dict_selection_pref_name(Config config)
  {
    String lang_tag = (config.device_locales.default_ != null) ?
      config.device_locales.default_.lang_tag : "";
    return "selection:" + lang_tag + "-" + config.get_current_layout();
  }
}
