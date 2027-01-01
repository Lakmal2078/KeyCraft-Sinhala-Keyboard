package com.lakmal.keycraftsinhala.transliteration;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Externalized Singlish common-word & phrase lexicon with prefix trie and
 * spelling-variant lookup, loaded from classpath TSV resources.
 */
public final class SinglishLexicon
{
  private static final String WORDS_RESOURCE =
      "/com/lakmal/keycraftsinhala/transliteration/si_common_words.tsv";
  private static final String PHRASES_RESOURCE =
      "/com/lakmal/keycraftsinhala/transliteration/si_common_phrases.tsv";
  private static final Pattern DOUBLE_VOWEL = Pattern.compile("([aeiou])\\1");

  private static final Map<String, String> COMMON_WORDS;
  private static final Map<String, String> COMMON_PHRASES;
  private static final Map<String, String> SPELLING_VARIANTS = new HashMap<>();
  private static final PrefixTrieNode PREFIX_TRIE = new PrefixTrieNode();

  static
  {
    COMMON_PHRASES = Collections.unmodifiableMap(loadTsv(PHRASES_RESOURCE));
    COMMON_WORDS = Collections.unmodifiableMap(loadTsv(WORDS_RESOURCE));
    for (Map.Entry<String, String> entry : COMMON_WORDS.entrySet())
    {
      addPrefixWord(entry.getKey(), entry.getValue());
      String key = spellingVariantKey(entry.getKey());
      String existing = SPELLING_VARIANTS.get(key);
      // An empty value marks competing words. Never guess between them.
      if (existing == null || existing.equals(entry.getValue()))
        SPELLING_VARIANTS.put(key, entry.getValue());
      else
        SPELLING_VARIANTS.put(key, "");
    }
  }

  private SinglishLexicon() {}

  private static Map<String, String> loadTsv(String resourceName)
  {
    Map<String, String> map = new LinkedHashMap<>();
    InputStream in = SinglishLexicon.class.getResourceAsStream(resourceName);
    if (in == null)
      throw new IllegalStateException("Missing classpath lexicon resource: " + resourceName);
    try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
    {
      String line;
      while ((line = reader.readLine()) != null)
      {
        if (line.isEmpty())
          continue;
        int tab = line.indexOf('\t');
        if (tab <= 0 || tab >= line.length() - 1)
          continue;
        map.put(line.substring(0, tab), line.substring(tab + 1));
      }
    }
    catch (IOException e)
    {
      throw new IllegalStateException("Failed to load classpath lexicon resource: " + resourceName, e);
    }
    return map;
  }

  public static String lookupWord(String key)
  {
    return key == null ? null : COMMON_WORDS.get(key);
  }

  public static boolean containsWord(String key)
  {
    return key != null && COMMON_WORDS.containsKey(key);
  }

  public static int wordCount()
  {
    return COMMON_WORDS.size();
  }

  public static Map<String, String> phrases()
  {
    return COMMON_PHRASES;
  }

  public static String lookupSpellingVariant(String word)
  {
    // Short syllables and explicit capital letters carry phonetic information.
    if (word == null || word.length() < 4 || !word.equals(word.toLowerCase(Locale.ROOT)))
      return null;
    String value = SPELLING_VARIANTS.get(spellingVariantKey(word));
    return value == null || value.isEmpty() || value.charAt(0) < 0x0D80
        || value.charAt(0) > 0x0DFF ? null : value;
  }

  /** Finds the prefix node in O(prefix length), then visits only its completions (BFS). */
  public static void addPrefixSuggestions(String prefix, List<String> suggestions)
  {
    PrefixTrieNode node = PREFIX_TRIE;
    for (int i = 0; i < prefix.length(); i++)
    {
      node = node.children.get(prefix.charAt(i));
      if (node == null)
        return;
    }

    ArrayDeque<PrefixTrieNode> pending = new ArrayDeque<>();
    pending.addLast(node);
    while (!pending.isEmpty())
    {
      PrefixTrieNode current = pending.removeFirst();
      if (current.key != null && current.key.length() > prefix.length())
      {
        String candidate = current.value;
        if (!suggestions.contains(candidate))
        {
          if (suggestions.size() == 1 && !containsWord(prefix)
              && lookupSpellingVariant(prefix) == null)
            suggestions.add(0, candidate);
          else
            suggestions.add(candidate);
        }
        if (suggestions.size() >= 4)
          return;
      }
      for (PrefixTrieNode child : current.children.values())
        pending.addLast(child);
    }
  }

  private static String spellingVariantKey(String word)
  {
    return DOUBLE_VOWEL.matcher(word.replace('v', 'w')).replaceAll("$1");
  }

  private static final class PrefixTrieNode
  {
    final Map<Character, PrefixTrieNode> children = new TreeMap<>();
    String key;
    String value;
  }

  private static void addPrefixWord(String key, String value)
  {
    PrefixTrieNode node = PREFIX_TRIE;
    for (int i = 0; i < key.length(); i++)
    {
      Character character = key.charAt(i);
      PrefixTrieNode child = node.children.get(character);
      if (child == null)
      {
        child = new PrefixTrieNode();
        node.children.put(character, child);
      }
      node = child;
    }
    node.key = key;
    node.value = value;
  }
}
