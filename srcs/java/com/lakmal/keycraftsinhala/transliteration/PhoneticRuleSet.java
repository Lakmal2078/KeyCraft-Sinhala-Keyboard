package com.lakmal.keycraftsinhala.transliteration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/** Ordered phonetic rules with deterministic O(1)-bucket longest-match selection. */
public final class PhoneticRuleSet
{
  private static final int ASCII_BUCKETS = 128;
  private static final ConcurrentHashMap<String[][], IndexedRules> INDEX_CACHE =
      new ConcurrentHashMap<>();

  private PhoneticRuleSet() {}

  private static final class IndexedRules
  {
    final PhoneticRule[][] byFirstChar;
    final PhoneticRule[] other;

    IndexedRules(String[][] rules)
    {
      @SuppressWarnings("unchecked")
      List<PhoneticRule>[] buckets = new List[ASCII_BUCKETS];
      List<PhoneticRule> fallback = new ArrayList<>();
      for (String[] rule : rules)
      {
        if (rule == null || rule.length < 2 || rule[0] == null || rule[0].isEmpty())
          continue;
        PhoneticRule compiled = new PhoneticRule(rule[0], rule[1], rule[0].length());
        char first = rule[0].charAt(0);
        if (first < ASCII_BUCKETS)
        {
          if (buckets[first] == null)
            buckets[first] = new ArrayList<>();
          buckets[first].add(compiled);
        }
        else
        {
          fallback.add(compiled);
        }
      }
      byFirstChar = new PhoneticRule[ASCII_BUCKETS][];
      for (int i = 0; i < ASCII_BUCKETS; i++)
      {
        if (buckets[i] != null)
        {
          PhoneticRule[] arr = buckets[i].toArray(new PhoneticRule[0]);
          // Stable sort descending by input length so the first match is deterministic longest match.
          Arrays.sort(arr, (a, b) -> Integer.compare(b.input.length(), a.input.length()));
          byFirstChar[i] = arr;
        }
      }
      PhoneticRule[] otherArr = fallback.toArray(new PhoneticRule[0]);
      Arrays.sort(otherArr, (a, b) -> Integer.compare(b.input.length(), a.input.length()));
      other = otherArr;
    }
  }

  public static PhoneticRule findLongestMatch(String input, int offset, String[][] rules)
  {
    if (input == null || offset < 0 || offset >= input.length() || rules == null)
      return null;
    IndexedRules indexed = INDEX_CACHE.get(rules);
    if (indexed == null)
    {
      indexed = new IndexedRules(rules);
      INDEX_CACHE.putIfAbsent(rules, indexed);
    }
    char first = input.charAt(offset);
    PhoneticRule[] candidates = first < ASCII_BUCKETS ? indexed.byFirstChar[first] : indexed.other;
    if (candidates == null)
      return null;
    for (PhoneticRule rule : candidates)
    {
      if ("nd".equals(rule.input) && input.startsWith("ndh", offset))
        continue;
      if (input.startsWith(rule.input, offset))
        return rule;
    }
    return null;
  }
}
