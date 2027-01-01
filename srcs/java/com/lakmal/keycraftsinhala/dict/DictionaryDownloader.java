package com.lakmal.keycraftsinhala.dict;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.HttpsURLConnection;
import juloo.cdict.Cdict;
import com.lakmal.keycraftsinhala.Logs;

/**
 * Pure dictionary download, bounded decompression, SHA-256 verification, and
 * Cdict structural validation service decoupled from Android View classes.
 */
public final class DictionaryDownloader
{
  static final String DICT_REPO_URL =
      "https://raw.githubusercontent.com/Julow/Unexpected-Keyboard-dictionaries/refs/heads/main";
  static final int MAX_DICTIONARY_BYTES = 64 * 1024 * 1024;
  static final int MAX_COMPRESSED_DICTIONARY_BYTES = 32 * 1024 * 1024;

  private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
    Thread t = new Thread(r, "KeyCraft-DictDL");
    t.setDaemon(true);
    return t;
  });

  public enum DownloadStatus
  {
    SUCCESS,
    UNVERIFIED,
    NETWORK_ERROR
  }

  public interface DictionaryBytesSupplier
  {
    byte[] fetch(String dictName) throws IOException;
  }

  private DictionaryDownloader() {}

  public static void executeAsync(Runnable task)
  {
    EXECUTOR.execute(task);
  }

  public static URL urlOfDictionary(String dictName) throws MalformedURLException
  {
    String safeName = Dictionaries.validate_dict_name(dictName);
    int formatVersion = 1;
    try
    {
      formatVersion = Cdict.format_version();
    }
    catch (Throwable _t) {}
    return new URL(DICT_REPO_URL + "/v" + formatVersion + "/" + safeName + ".dict");
  }

  public static DownloadStatus installWithStatus(Context context, Dictionaries dictionaries, String dictName)
  {
    final Context appCtx = (context != null && context.getApplicationContext() != null)
        ? context.getApplicationContext() : context;
    return installWithStatus(
        dictionaries,
        dictName,
        DictionaryDownloader::fetchRemoteDictionary,
        name -> readBundledAssetDictionary(appCtx, name));
  }

  public static DownloadStatus installWithStatus(
      Dictionaries dictionaries,
      String dictName,
      DictionaryBytesSupplier remoteFetcher,
      DictionaryBytesSupplier assetFetcher)
  {
    String safeName;
    try
    {
      safeName = Dictionaries.validate_dict_name(dictName);
    }
    catch (IllegalArgumentException e)
    {
      Logs.exn("", e);
      return DownloadStatus.UNVERIFIED;
    }
    String expectedSha256 = SupportedDictionaries.getPinnedSha256(safeName);
    if (expectedSha256 == null || expectedSha256.isEmpty())
    {
      Logs.exn("", new SecurityException("No pinned SHA-256 digest configured for dictionary: " + safeName));
      return DownloadStatus.UNVERIFIED;
    }
    try
    {
      byte[] data = remoteFetcher.fetch(safeName);
      installVerified(dictionaries, safeName, data, expectedSha256);
      return DownloadStatus.SUCCESS;
    }
    catch (SecurityException e)
    {
      // Fail closed on digest tampering, non-HTTPS transport, or security violations; never hide behind assets.
      Logs.exn("", e);
      return DownloadStatus.UNVERIFIED;
    }
    catch (IOException e)
    {
      // If remote download is unavailable due to network/IO error, check bundled offline assets.
      try
      {
        byte[] data = assetFetcher.fetch(safeName);
        installVerified(dictionaries, safeName, data, expectedSha256);
        return DownloadStatus.SUCCESS;
      }
      catch (SecurityException se)
      {
        Logs.exn("", se);
        return DownloadStatus.UNVERIFIED;
      }
      catch (Exception ignored) {}
      Logs.exn("", e);
      return DownloadStatus.NETWORK_ERROR;
    }
    catch (Exception e)
    {
      Logs.exn("", e);
      return DownloadStatus.NETWORK_ERROR;
    }
  }

  private static byte[] fetchRemoteDictionary(String dictName) throws IOException
  {
    URLConnection con = urlOfDictionary(dictName).openConnection();
    if (!(con instanceof HttpsURLConnection))
      throw new SecurityException("Dictionary download requires HTTPS");
    HttpsURLConnection https = (HttpsURLConnection) con;
    try
    {
      https.setInstanceFollowRedirects(false);
      https.setConnectTimeout(15000);
      https.setReadTimeout(30000);
      https.setRequestProperty("Accept-Encoding", "identity");
      requireCompleteResponse(https.getResponseCode());
      try (InputStream response = https.getInputStream();
           InputStream bounded = new BoundedInputStream(response, MAX_COMPRESSED_DICTIONARY_BYTES);
           InputStream stream = new GZIPInputStream(bounded))
      {
        return readBounded(stream, MAX_DICTIONARY_BYTES);
      }
    }
    finally
    {
      https.disconnect();
    }
  }

  private static byte[] readBundledAssetDictionary(Context context, String dictName) throws IOException
  {
    if (context == null)
      throw new IOException("Context unavailable for bundled dictionary fallback");
    try (InputStream inp = context.getAssets().open("dict/" + dictName + ".dict"))
    {
      return readBounded(inp, MAX_DICTIONARY_BYTES);
    }
  }

  public static void requireCompleteResponse(int status) throws IOException
  {
    if (status != HttpsURLConnection.HTTP_OK)
      throw new IOException("Unexpected dictionary response: " + status);
  }

  private static void installVerified(Dictionaries dictionaries, String name, byte[] data, String digest)
      throws Exception
  {
    verifyDictionaryIntegrity(name, data, digest);
    Cdict.of_bytes(data); // Validate structure before persisting either source.
    dictionaries.install(name, data);
  }

  /**
   * Verifies [data] against a pinned 64-character SHA-256 hex digest using a
   * constant-time comparison. Throws [SecurityException] if the digest is missing,
   * malformed, or does not match.
   */
  public static void verifyDictionaryIntegrity(String dictName, byte[] data, String expectedSha256Hex)
  {
    if (data == null)
      throw new SecurityException("Dictionary payload is null for: " + dictName);
    if (expectedSha256Hex == null || expectedSha256Hex.trim().isEmpty())
      throw new SecurityException("No trusted SHA-256 digest pinned for dictionary: " + dictName);
    byte[] expectedBytes = decodeHexSha256(expectedSha256Hex.trim());
    if (expectedBytes == null)
      throw new SecurityException("Malformed pinned SHA-256 digest for dictionary: " + dictName);
    try
    {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] actualBytes = md.digest(data);
      if (!MessageDigest.isEqual(actualBytes, expectedBytes))
        throw new SecurityException("SHA-256 checksum mismatch for dictionary: " + dictName);
    }
    catch (NoSuchAlgorithmException e)
    {
      throw new SecurityException("SHA-256 unavailable for dictionary verification", e);
    }
  }

  private static byte[] decodeHexSha256(String hex)
  {
    if (hex == null || hex.length() != 64)
      return null;
    byte[] out = new byte[32];
    for (int i = 0; i < 32; i++)
    {
      int hi = Character.digit(hex.charAt(i * 2), 16);
      int lo = Character.digit(hex.charAt(i * 2 + 1), 16);
      if (hi < 0 || lo < 0)
        return null;
      out[i] = (byte) ((hi << 4) | lo);
    }
    return out;
  }

  /** Read a dictionary with a caller-supplied hard byte limit. Does not close [input]. */
  public static byte[] readBounded(InputStream input, int maxBytes) throws IOException
  {
    if (maxBytes < 0)
      throw new IllegalArgumentException("maxBytes must not be negative");
    ByteArrayOutputStream output = new ByteArrayOutputStream(Math.min(maxBytes, 8192));
    byte[] buffer = new byte[8192];
    int total = 0;
    int read;
    while ((read = input.read(buffer)) != -1)
    {
      if (read > maxBytes - total)
        throw new IOException("Dictionary exceeds maximum size of " + maxBytes + " bytes");
      output.write(buffer, 0, read);
      total += read;
    }
    return output.toByteArray();
  }
}
