package juloo.cdict;

import java.io.File;
import java.nio.file.Files;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class CdictMalformedInputTest {
  private static byte[] header(int nameOffset, int rootOffset, int frequencyOffset) {
    byte[] data = new byte[64];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, nameOffset);
    putInt(data, 9, rootOffset);
    putInt(data, 13, frequencyOffset);
    data[17] = 0;
    data[18] = data[19] = data[20] = 0;
    putInt(data, 21, 0); putInt(data, 25, 0);
    if (nameOffset >= 0 && nameOffset + 1 < data.length) {
      data[nameOffset] = 'x'; data[nameOffset + 1] = 0;
    }
    return data;
  }

  private static void putInt(byte[] data, int off, int value) {
    data[off] = (byte)(value >>> 24);
    data[off + 1] = (byte)(value >>> 16);
    data[off + 2] = (byte)(value >>> 8);
    data[off + 3] = (byte)value;
  }

  private static void assertRejected(byte[] input) {
    try { Cdict.of_bytes(input); fail("Malformed dictionary must be rejected"); }
    catch (Cdict.ConstructionError expected) { }
  }


  @Test public void acceptsValidTwentyFourBitTrieAndFindsWord() throws Exception {
    byte[] data = new byte[45];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, 43); // name
    putInt(data, 9, 32); // root branch node
    putInt(data, 13, 42); // one packed frequency byte
    data[30] = 0; data[31] = 0; // terminal leaf node
    data[32] = (byte)(6 << 4 | 6 << 1); // 24-bit branch pointers and word indexes
    data[33] = 1;
    data[34] = 'a';
    data[35] = (byte)0xFF; data[36] = (byte)0xFF; data[37] = (byte)0xFF; // relative -2, final
    data[38] = 0; data[39] = 0; data[40] = 0; data[41] = 0;
    data[42] = 1;
    data[43] = 'm'; data[44] = 0;

    Cdict dict = Cdict.of_bytes(data)[0];
    assertTrue(dict.find("a").found);
    assertEquals("a", dict.word(0));
    assertEquals(1, dict.freq(0));
  }

  @Test public void readsSinhalaWordsLongerThan512Utf8Bytes() throws Exception {
    String expected = "අ".repeat(180); // 540 UTF-8 bytes
    byte[] word = expected.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    int root = 32;
    int nodeCount = (word.length + 126) / 127;
    int[] starts = new int[nodeCount];
    int cursor = root;
    int consumed = 0;
    for (int i = 0; i < nodeCount; i++) {
      starts[i] = cursor;
      int chunkLength = Math.min(127, word.length - consumed);
      cursor += (4 + chunkLength + 1) & ~1;
      consumed += chunkLength;
    }
    int leaf = cursor;
    int frequency = leaf + 2;
    int name = frequency + 1;
    byte[] data = new byte[name + 2];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, name);
    putInt(data, 9, root);
    putInt(data, 13, frequency);
    data[leaf] = 0; data[leaf + 1] = 0;
    data[frequency] = 1;
    data[name] = 'm'; data[name + 1] = 0;

    consumed = 0;
    for (int i = 0; i < nodeCount; i++) {
      int start = starts[i];
      int chunkLength = Math.min(127, word.length - consumed);
      int next = (i + 1 < nodeCount) ? starts[i + 1] : leaf;
      int relative = next - start;
      data[start] = (byte)((chunkLength << 1) | 1);
      data[start + 1] = (byte)(relative >>> 16);
      data[start + 2] = (byte)(relative >>> 8);
      data[start + 3] = (byte)(relative | ((i + 1 == nodeCount) ? 1 : 0));
      System.arraycopy(word, consumed, data, start + 4, chunkLength);
      consumed += chunkLength;
    }

    Cdict dict = Cdict.of_bytes(data)[0];
    assertEquals(expected, dict.word(0));
  }

  @Test public void rejectsTruncatedAndInvalidHeaders() {
    assertRejected(new byte[0]);
    assertRejected(new byte[] {'D', 'i', 'c', 1});
    assertRejected(new byte[] {'D', 'i', 'c', 2, 1});
    assertRejected(header(-1, 32, 60));
    assertRejected(header(62, 1000, 60));
    assertRejected(header(62, 32, 1000));
  }

  @Test public void rejectsUnterminatedDictionaryName() {
    byte[] data = header(63, 32, 60);
    data[63] = 'x';
    assertRejected(data);
  }

  @Test public void rejectsOutOfBoundsTrieChildPointer() {
    byte[] data = header(62, 32, 60);
    data[32] = (byte)((2 << 1) | (2 << 4));
    data[33] = 1;
    data[34] = 'a';
    data[35] = 100;
    data[36] = 0;
    assertRejected(data);
  }

  @Test public void deterministicMalformedHeaderFuzzIsRejected() {
    Random random = new Random(0x51A6A);
    for (int i = 0; i < 500; i++) {
      byte[] data = header(29, 32, 60);
      random.nextBytes(data);
      data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
      putInt(data, 5, -1);
      putInt(data, 9, 32);
      putInt(data, 13, 60);
      assertRejected(data);
    }
  }

  @Test public void rejectsBranchWordIndexExceedingWordCount() {
    byte[] data = new byte[45];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, 43); // name at 43
    putInt(data, 9, 32); // root branch node at 32
    putInt(data, 13, 42); // freq at 42 -> maxWords = (43 - 42) * 2 = 2 words
    data[30] = 0; data[31] = 0; // leaf
    data[32] = (byte)(6 << 4 | 6 << 1); // 24-bit branch ptrs and numbers
    data[33] = 1;
    data[34] = 'a';
    data[35] = (byte)0xFF; data[36] = (byte)0xFF; data[37] = (byte)0xFF; // relative -2, final
    // Branch number is 99 (exceeds maxWords = 2)
    data[38] = 0; data[39] = 0; data[40] = 99;
    data[42] = 1;
    data[43] = 'm'; data[44] = 0;

    assertRejected(data);
  }

  @Test public void rejectsAliasKeyOrTargetExceedingWordCount() {
    byte[] data = new byte[60];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, 43); // name at 43
    putInt(data, 9, 32); // root node at 32
    putInt(data, 13, 42); // freq at 42 -> maxWords = 2
    // alias header: 1 alias, format 2 (8-bit)
    data[17] = (byte)(2 | (2 << 3));
    data[18] = 0; data[19] = 0; data[20] = 1; // aliases_length = 1
    putInt(data, 21, 46); // aliases_keys offset
    putInt(data, 25, 47); // aliases_values offset
    data[30] = 0; data[31] = 0;
    data[32] = 0; data[33] = 0; // leaf node
    data[42] = 1;
    data[43] = 'm'; data[44] = 0;
    // aliases_keys at 46 has key = 50 (exceeds maxWords = 2)
    data[46] = 50;
    data[47] = 0;

    assertRejected(data);
  }

  @Test public void mutationFuzzingAgainstRealDictionary() throws Exception {
    File dictFile = new File("assets/dict/si.dict");
    if (!dictFile.exists()) return;
    byte[] validBytes = Files.readAllBytes(dictFile.toPath());
    Random random = new Random(0x434449);
    for (int i = 0; i < 200; i++) {
      byte[] mutated = validBytes.clone();
      int mutations = 1 + random.nextInt(5);
      for (int m = 0; m < mutations; m++) {
        int pos = random.nextInt(mutated.length);
        mutated[pos] = (byte) random.nextInt(256);
      }
      try {
        Cdict.of_bytes(mutated);
      } catch (Cdict.ConstructionError expected) {
        // Expected parser rejection of malformed or corrupted data
      }
    }
  }

  @Test public void rejectsSelfLoopBranchPointerWithFinalBit() {
    byte[] data = new byte[45];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, 43); // name
    putInt(data, 9, 32); // root branch node
    putInt(data, 13, 42); // freq
    data[32] = (byte)(6 << 4 | 6 << 1); // 24-bit branch ptrs and numbers
    data[33] = 1;
    data[34] = 'a';
    // rawPointer = 1 -> relative = 0 with final bit set (self-loop DoS)
    data[35] = 0; data[36] = 0; data[37] = 1;
    data[38] = 0; data[39] = 0; data[40] = 0;
    data[42] = 1;
    data[43] = 'm'; data[44] = 0;

    assertRejected(data);
  }

  @Test public void rejectsSelfLoopPrefixPointerWithFinalBit() {
    byte[] data = new byte[45];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, 43);
    putInt(data, 9, 32);
    putInt(data, 13, 42);
    // Prefix node of length 1 ('a'), next pointer = 1 (relative 0, final bit set)
    data[32] = (byte)((1 << 1) | 1);
    data[33] = 0; data[34] = 0; data[35] = 1;
    data[36] = 'a';
    data[42] = 1;
    data[43] = 'm'; data[44] = 0;

    assertRejected(data);
  }

  @Test public void rejectsEmptyPrefixNode() {
    byte[] data = new byte[45];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, 43);
    putInt(data, 9, 32);
    putInt(data, 13, 42);
    data[30] = 0; data[31] = 0; // leaf
    // Prefix node with prefixLength == 0 (header == 0x01)
    data[32] = 0x01;
    data[33] = (byte)0xFF; data[34] = (byte)0xFF; data[35] = (byte)0xFF; // relative -2, final
    data[42] = 1;
    data[43] = 'm'; data[44] = 0;

    assertRejected(data);
  }

  @Test public void rejectsTrieExceedingMaxDepth() {
    int chainNodes = 260;
    int root = 32;
    int nodeSize = 6; // 4-byte header + 1-byte prefix + 1 pad for even alignment
    int leaf = root + chainNodes * nodeSize;
    int freq = leaf + 2;
    int name = freq + 1;
    byte[] data = new byte[name + 2];
    data[0] = 'D'; data[1] = 'i'; data[2] = 'c'; data[3] = 1; data[4] = 1;
    putInt(data, 5, name);
    putInt(data, 9, root);
    putInt(data, 13, freq);
    data[leaf] = 0; data[leaf + 1] = 0;
    data[freq] = 1;
    data[name] = 'm'; data[name + 1] = 0;
    for (int i = 0; i < chainNodes; i++) {
      int pos = root + i * nodeSize;
      int next = (i + 1 < chainNodes) ? (pos + nodeSize) : leaf;
      int rel = next - pos;
      int ptr = rel | ((i + 1 == chainNodes) ? 1 : 0);
      data[pos] = (byte)((1 << 1) | 1);
      data[pos + 1] = (byte)(ptr >>> 16);
      data[pos + 2] = (byte)(ptr >>> 8);
      data[pos + 3] = (byte)ptr;
      data[pos + 4] = 'a';
    }

    assertRejected(data);
  }

  @Test public void acceptsBundledEnUsAndSiDictionariesWithHardenedValidator() throws Exception {
    for (String path : new String[] { "assets/dict/en_US.dict", "assets/dict/si.dict" }) {
      File dictFile = new File(path);
      assertTrue("Missing bundled dictionary: " + path, dictFile.exists());
      Cdict[] parsed = Cdict.of_bytes(Files.readAllBytes(dictFile.toPath()));
      assertNotNull(parsed);
      assertTrue(parsed.length > 0);
    }
  }
}
