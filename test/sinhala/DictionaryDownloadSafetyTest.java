package com.lakmal.keycraftsinhala.dict;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class DictionaryDownloadSafetyTest
{
  @Test
  public void acceptsDictionaryBytesWithinLimit() throws Exception
  {
    byte[] expected = "dict".getBytes(StandardCharsets.UTF_8);
    assertArrayEquals(expected, DictionaryListView.read_bounded(
        new ByteArrayInputStream(expected), expected.length));
  }

  @Test
  public void rejectsDictionaryBytesOverLimit()
  {
    byte[] input = "1234".getBytes(StandardCharsets.UTF_8);
    try
    {
      DictionaryListView.read_bounded(new ByteArrayInputStream(input), 3);
      fail("Expected a dictionary-size IOException");
    }
    catch (IOException expected)
    {
      assertTrue(expected.getMessage().contains("maximum size"));
    }
  }

  @Test
  public void bundledDictionariesMatchPinnedSha256Digests() throws Exception
  {
    for (String dictName : new String[] { "en_US", "si" })
    {
      String expectedSha256 = SupportedDictionaries.getPinnedSha256(dictName);
      assertNotNull("Expected pinned SHA-256 for " + dictName, expectedSha256);
      byte[] data = Files.readAllBytes(new File("assets/dict/" + dictName + ".dict").toPath());
      DictionaryListView.verifyDictionaryIntegrity(dictName, data, expectedSha256);
    }
  }

  @Test
  public void tamperedDictionaryBytesFailVerification()
  {
    byte[] original = "sample-dictionary-payload".getBytes(StandardCharsets.UTF_8);
    // SHA-256("sample-dictionary-payload")
    String sha256 = "65d63195461489356e9896815c4527481122e963d551e451e95cb168d9b8f8c4";
    try
    {
      byte[] tampered = original.clone();
      tampered[0] ^= 0x01;
      DictionaryListView.verifyDictionaryIntegrity("sample", tampered, sha256);
      fail("Expected SecurityException for tampered dictionary payload");
    }
    catch (SecurityException expected)
    {
      assertTrue(expected.getMessage().contains("mismatch"));
    }
  }

  @Test
  public void missingOrMalformedPinnedDigestFailsClosed()
  {
    byte[] payload = "abc".getBytes(StandardCharsets.UTF_8);
    for (String badDigest : new String[] { null, "", "   ", "deadbeef", "zz".repeat(32) })
    {
      try
      {
        DictionaryListView.verifyDictionaryIntegrity("fr", payload, badDigest);
        fail("Expected SecurityException for digest: " + badDigest);
      }
      catch (SecurityException expected)
      {
        assertNotNull(expected.getMessage());
      }
    }
  }

  @Test
  public void hasPinnedSha256MatchesSupportedLocales()
  {
    assertTrue(SupportedDictionaries.hasPinnedSha256("en_US"));
    assertTrue(SupportedDictionaries.hasPinnedSha256("si"));
    assertFalse(SupportedDictionaries.hasPinnedSha256("fr"));
    assertFalse(SupportedDictionaries.hasPinnedSha256(""));
    assertFalse(SupportedDictionaries.hasPinnedSha256(null));
  }

  @Test
  public void onlyFullDictionaryResponsesAreAccepted() throws IOException
  {
    DictionaryListView.requireCompleteResponse(200);
    for (int status : new int[] { -1, 204, 206, 301, 302, 403, 404, 500 })
    {
      try
      {
        DictionaryListView.requireCompleteResponse(status);
        fail("Unexpectedly accepted HTTP " + status);
      }
      catch (IOException expected)
      {
        assertTrue(expected.getMessage().contains(Integer.toString(status)));
      }
    }
  }

  @Test
  public void boundedInputStreamEnforcesCompressedByteCap() throws Exception
  {
    byte[] data = "0123456789".getBytes(StandardCharsets.UTF_8);
    try (BoundedInputStream ok = new BoundedInputStream(new ByteArrayInputStream(data), 10))
    {
      byte[] buf = new byte[16];
      assertEquals(10, ok.read(buf, 0, buf.length));
      assertEquals(-1, ok.read());
    }
    try (BoundedInputStream tooLarge = new BoundedInputStream(new ByteArrayInputStream(data), 5))
    {
      byte[] buf = new byte[16];
      tooLarge.read(buf, 0, buf.length);
      fail("Expected IOException when compressed stream exceeds bound");
    }
    catch (IOException expected)
    {
      assertTrue(expected.getMessage().contains("maximum size"));
    }
  }

  @Test
  public void invalidDictionaryNamesAreRejectedForFileAndUrl()
  {
    String[] badNames = { null, "", "../en_US", "en/US", "en_US.dict", "en_US?x=1", "en_US#frag", "toolonglocale" };
    for (String bad : badNames)
    {
      try
      {
        Dictionaries.dict_file_name(bad);
        fail("Expected IllegalArgumentException for dict_file_name: " + bad);
      }
      catch (IllegalArgumentException expected) {}
      try
      {
        DictionaryListView.url_of_dictionary(bad);
        fail("Expected IllegalArgumentException for url_of_dictionary: " + bad);
      }
      catch (IllegalArgumentException expected) {}
      catch (Exception e)
      {
        fail("Unexpected exception type: " + e);
      }
    }
    assertEquals("si.dict", Dictionaries.dict_file_name("si"));
    assertEquals("en_US.dict", Dictionaries.dict_file_name("en_US"));
  }

  @Test
  public void securityExceptionFailsClosedWithoutAssetFallback() throws Exception
  {
    DictionaryListView view = mock(DictionaryListView.class, CALLS_REAL_METHODS);
    AtomicBoolean assetCalled = new AtomicBoolean(false);
    DictionaryListView.DownloadStatus status = view.install_dictionary_with_status(
        "si",
        name -> "tampered-payload".getBytes(StandardCharsets.UTF_8),
        name -> {
          assetCalled.set(true);
          return Files.readAllBytes(new File("assets/dict/si.dict").toPath());
        });
    assertEquals(DictionaryListView.DownloadStatus.UNVERIFIED, status);
    assertFalse("Asset fallback must never mask a remote SHA-256 tamper", assetCalled.get());
  }

  @Test
  public void ioExceptionFallsBackToVerifiedBundledAsset() throws Exception
  {
    File tempDir = Files.createTempDirectory("keycraft-dict-fallback").toFile();
    try
    {
      Dictionaries dicts = createTestDictionaries(tempDir);
      DictionaryListView view = mock(DictionaryListView.class, CALLS_REAL_METHODS);
      view._dictionaries = dicts;
      AtomicBoolean assetCalled = new AtomicBoolean(false);
      DictionaryListView.DownloadStatus status = view.install_dictionary_with_status(
          "si",
          name -> { throw new IOException("offline"); },
          name -> {
            assetCalled.set(true);
            return Files.readAllBytes(new File("assets/dict/si.dict").toPath());
          });
      assertEquals(DictionaryListView.DownloadStatus.SUCCESS, status);
      assertTrue(assetCalled.get());
      assertTrue(new File(tempDir, "si.dict").exists());
      assertFalse(new File(tempDir, "si.dict.tmp").exists());
    }
    finally
    {
      deleteRecursively(tempDir);
    }
  }

  @Test
  public void atomicInstallReplacesFileWithoutLeavingTmpArtifact() throws Exception
  {
    File tempDir = Files.createTempDirectory("keycraft-dict-atomic").toFile();
    try
    {
      Dictionaries dicts = createTestDictionaries(tempDir);
      byte[] first = "first-payload".getBytes(StandardCharsets.UTF_8);
      byte[] second = "second-payload".getBytes(StandardCharsets.UTF_8);
      dicts.install("en_US", first);
      assertArrayEquals(first, Files.readAllBytes(new File(tempDir, "en_US.dict").toPath()));
      assertFalse(new File(tempDir, "en_US.dict.tmp").exists());

      dicts.install("en_US", second);
      assertArrayEquals(second, Files.readAllBytes(new File(tempDir, "en_US.dict").toPath()));
      assertFalse(new File(tempDir, "en_US.dict.tmp").exists());
    }
    finally
    {
      deleteRecursively(tempDir);
    }
  }

  private static Dictionaries createTestDictionaries(File filesDir)
  {
    Context ctx = mock(Context.class);
    when(ctx.getApplicationContext()).thenReturn(ctx);
    when(ctx.getFilesDir()).thenReturn(filesDir);
    SharedPreferences prefs = mock(SharedPreferences.class);
    SharedPreferences.Editor editor = mock(SharedPreferences.Editor.class);
    when(prefs.edit()).thenReturn(editor);
    when(editor.putStringSet(anyString(), any())).thenReturn(editor);
    return new Dictionaries(ctx, prefs);
  }

  private static void deleteRecursively(File file)
  {
    if (file == null || !file.exists()) return;
    File[] children = file.listFiles();
    if (children != null)
      for (File child : children)
        deleteRecursively(child);
    file.delete();
  }
}
