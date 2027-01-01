package com.lakmal.keycraftsinhala;

import com.lakmal.keycraftsinhala.transliteration.PhoneticParser;
import com.lakmal.keycraftsinhala.transliteration.SinglishLexicon;
import com.lakmal.keycraftsinhala.transliteration.SinglishNormalizer;
import com.lakmal.keycraftsinhala.transliteration.TransliterationCandidate;
import com.lakmal.keycraftsinhala.transliteration.TransliterationConfig;
import com.lakmal.keycraftsinhala.transliteration.TransliterationResult;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Production-grade phonetic transliteration engine for Sinhala.
 * Delegates canonical lexicon & prefix trie lookups to [SinglishLexicon] and
 * phonetic rule parsing to [PhoneticParser].
 */
public final class SinhalaTransliterator
{
  // In casual Singlish, lowercase dh between vowels often spells dental ද.
  private static final Pattern INTERVOCALIC_DH =
      Pattern.compile("(?<=[aeiouAEIOU])dh(?=[aeiouAEIOU])");

  private SinhalaTransliterator() {}

  public static String transliterate(String text)
  {
    if (text == null || text.isEmpty())
      return text;

    String working = text;
    String lowerWorking = working.toLowerCase(Locale.ROOT);
    for (Map.Entry<String, String> entry : SinglishLexicon.phrases().entrySet())
    {
      String phrase = entry.getKey();
      if (lowerWorking.contains(phrase))
      {
        int idx = lowerWorking.indexOf(phrase);
        while (idx != -1)
        {
          working = working.substring(0, idx) + entry.getValue() + working.substring(idx + phrase.length());
          lowerWorking = working.toLowerCase(Locale.ROOT);
          idx = lowerWorking.indexOf(phrase);
        }
      }
    }

    StringBuilder result = new StringBuilder();
    StringBuilder wordBuffer = new StringBuilder();

    for (int i = 0; i < working.length(); i++)
    {
      char c = working.charAt(i);
      if (Character.isLetter(c))
      {
        wordBuffer.append(c);
      }
      else
      {
        if (wordBuffer.length() > 0)
        {
          result.append(transliterateWord(wordBuffer.toString()));
          wordBuffer.setLength(0);
        }
        result.append(c);
      }
    }

    if (wordBuffer.length() > 0)
    {
      result.append(transliterateWord(wordBuffer.toString()));
    }

    return result.toString();
  }

  public static String transliterateWord(String word)
  {
    return transliterateWord(word, null);
  }

  public static String transliterateWord(String word, SinhalaLearner learner)
  {
    if (word == null || word.isEmpty())
      return "";

    // Explicit D/T/N capitalization is phonemic for short CV tokens; dictionary
    // entries still take precedence for longer lexical words such as Dawasak.
    if (TransliterationConfig.STRICT_CAPITALIZATION
        && word.length() == 2
        && (word.charAt(0) == 'D' || word.charAt(0) == 'T' || word.charAt(0) == 'N')
        && Character.isLowerCase(word.charAt(1)))
    {
      return parsePhonetic(word);
    }

    String lower = SinglishNormalizer.dictionaryKey(word);
    String dictionaryValue = SinglishLexicon.lookupWord(lower);
    if (dictionaryValue != null)
      return dictionaryValue;

    // Learned corrections are a fallback for unknown words only. They must not
    // override an exact canonical dictionary entry.
    if (learner != null)
    {
      String learned = learner.getLearnedCorrection(word);
      if (learned != null && !learned.isEmpty())
        return learned;
    }

    String phoneticInput = SinglishNormalizer.normalizeForPhonetic(
        SinglishNormalizer.preserveCase(word));
    String variant = SinglishLexicon.lookupSpellingVariant(phoneticInput);
    if (variant != null)
      return variant;
    if (phoneticInput.contains("dh"))
    {
      String dental = INTERVOCALIC_DH.matcher(phoneticInput).replaceAll("d");
      if (!dental.equals(phoneticInput))
      {
        String known = SinglishLexicon.lookupWord(dental.toLowerCase(Locale.ROOT));
        return known != null ? known : parsePhonetic(dental);
      }
    }
    return parsePhonetic(phoneticInput);
  }

  /** Returns bounded, internally ranked candidates without changing keyboard suggestion UI. */
  public static TransliterationResult analyze(String input)
  {
    return analyze(input, null, null);
  }

  /** Analyzes candidates using learned corrections while keeping all learning on-device. */
  public static TransliterationResult analyze(String input, SinhalaLearner learner)
  {
    return analyze(input, null, learner);
  }

  /** Ranks candidates using lexical certainty, user corrections, and an optional previous word. */
  public static TransliterationResult analyze(
      String input, String previousSinhalaWord, SinhalaLearner learner)
  {
    if (input == null || input.trim().isEmpty())
      return new TransliterationResult(input, Collections.emptyList());

    String trimmed = input.trim();
    boolean strictPhonemicToken =
        TransliterationConfig.STRICT_CAPITALIZATION
        && trimmed.length() == 2
        && (trimmed.charAt(0) == 'D' || trimmed.charAt(0) == 'T' || trimmed.charAt(0) == 'N')
        && Character.isLowerCase(trimmed.charAt(1));
    String dictionaryKey = SinglishNormalizer.dictionaryKey(trimmed);
    String dictionaryValue = strictPhonemicToken ? null : SinglishLexicon.lookupWord(dictionaryKey);
    boolean dictionaryMatch = dictionaryValue != null;
    String learned = dictionaryMatch || learner == null
        ? null : learner.getLearnedCorrection(trimmed);
    String primary = dictionaryMatch ? dictionaryValue
        : (learned != null ? learned : transliterateWord(trimmed, learner));

    List<String> contextPredictions = learner == null || previousSinhalaWord == null
        ? Collections.emptyList() : learner.getLearnedPredictions(previousSinhalaWord);
    List<String> suggestions = getSuggestions(trimmed, learner);
    List<TransliterationCandidate> candidates = new ArrayList<>();
    Set<String> seen = new HashSet<>();

    addRankedCandidate(candidates, seen, primary,
        learned != null ? 1200 : (dictionaryMatch && primary.equals(dictionaryValue) ? 1000 : 800),
        learned != null ? "learned-correction" :
            (dictionaryMatch && primary.equals(dictionaryValue) ? "dictionary-exact" : "phonetic-primary"),
        contextPredictions);

    int variationScore = 700;
    for (String suggestion : suggestions)
    {
      if (suggestion == null || suggestion.isEmpty() || suggestion.equals(trimmed))
        continue;
      addRankedCandidate(candidates, seen, suggestion, variationScore,
          "suggestion-variation", contextPredictions);
      variationScore -= 25;
    }

    Collections.sort(candidates, (left, right) -> {
      int scoreOrder = Integer.compare(right.score, left.score);
      return scoreOrder != 0 ? scoreOrder : left.text.compareTo(right.text);
    });
    if (candidates.size() > TransliterationConfig.MAX_CANDIDATES)
      candidates = new ArrayList<>(candidates.subList(0, TransliterationConfig.MAX_CANDIDATES));
    return new TransliterationResult(input, candidates);
  }

  private static void addRankedCandidate(
      List<TransliterationCandidate> candidates,
      Set<String> seen, String text, int baseScore, String ruleId,
      List<String> contextPredictions)
  {
    if (text == null || text.isEmpty() || !seen.add(text))
      return;
    int score = baseScore;
    int contextIndex = contextPredictions.indexOf(text);
    if (contextIndex >= 0)
      score += Math.max(30, 250 - (contextIndex * 30));
    candidates.add(new TransliterationCandidate(
        text, score, contextIndex >= 0 ? ruleId + "+context" : ruleId));
  }

  public static List<String> getSuggestions(String word)
  {
    return getSuggestions(word, null);
  }

  public static List<String> getSuggestions(String word, SinhalaLearner learner)
  {
    List<String> list = new ArrayList<>();
    if (word == null || word.isEmpty())
      return list;

    String trimmed = word.trim();
    String lower = trimmed.toLowerCase(Locale.ROOT);

    String primary = transliterateWord(trimmed, learner);
    list.add(primary);

    String dictionaryValue = SinglishLexicon.lookupWord(lower);
    if (dictionaryValue != null && !dictionaryValue.equals(primary))
      list.add(dictionaryValue);

    if ("ka".equals(lower))
    {
      list.clear();
      list.add("කළා");
      list.add("ක");
      list.add("කෑම");
      list.add("කලින්");
      if (!list.contains(trimmed))
        list.add(trimmed);
      return list;
    }

    // Keep the aspirated spelling available alongside the everyday spelling.
    if (dictionaryValue == null && trimmed.contains("dh") && INTERVOCALIC_DH.matcher(trimmed).find())
    {
      String aspirated = parsePhonetic(trimmed);
      if (!list.contains(aspirated))
        list.add(aspirated);
    }

    // An unmarked "str" can mean either ස්ට්‍ර or ස්ත්‍ර in an unfamiliar word.
    if (dictionaryValue == null && lower.contains("str") && primary.contains("ස්ට්‍ර"))
      list.add(primary.replace("ස්ට්‍ර", "ස්ත්‍ර"));

    // Prefix completions use the prebuilt trie instead of scanning the full lexicon.
    if (lower.length() >= 2)
      SinglishLexicon.addPrefixSuggestions(lower, list);

    // Single "nd" is ambiguous: ඳ (primary) vs ඬ or න්ද alternatives
    if (lower.contains("nd") && !lower.contains("ndh")
        && !SinglishLexicon.containsWord(lower) && primary.contains("\u0DB3"))
    {
      String altDda = primary.replace("\u0DB3", "\u0DAC");
      String altNda = primary.replace("\u0DB3", "\u0DB1\u0DCA\u0DAF");
      if (!list.contains(altDda)) list.add(altDda);
      if (!list.contains(altNda)) list.add(altNda);
    }

    // Phonetic alternatives
    String phonetic = parsePhonetic(trimmed);
    if (!phonetic.isEmpty() && !list.contains(phonetic))
      list.add(phonetic);

    // Phonetic variations: vowel length and consonant alternatives
    if (primary.contains("\u0DD0"))
    {
      String altAe = primary.replace("\u0DD0", "\u0DD1");
      if (!list.contains(altAe)) list.add(altAe);
    }
    else if (primary.contains("\u0DD9"))
    {
      String altE = primary.replace("\u0DD9", "\u0DD0");
      if (!list.contains(altE)) list.add(altE);
    }
    else if (primary.contains("\u0DD2"))
    {
      String altI = primary.replace("\u0DD2", "\u0DD3");
      if (!list.contains(altI)) list.add(altI);
    }
    else if (primary.contains("\u0DD4"))
    {
      String altU = primary.replace("\u0DD4", "\u0DD6");
      if (!list.contains(altU)) list.add(altU);
    }

    if (primary.contains("්‍ම"))
    {
      String altHal = primary.replace("්‍ම", "්ම");
      if (!list.contains(altHal)) list.add(altHal);
    }
    if (primary.contains("්‍ර"))
    {
      String altR = primary.replace("්‍ර", "්ර");
      if (!list.contains(altR)) list.add(altR);
    }
    if (primary.contains("්‍ය"))
    {
      String altY = primary.replace("්‍ය", "්ය");
      if (!list.contains(altY)) list.add(altY);
    }
    if (primary.endsWith("ය") && primary.length() > 1)
    {
      String altStem = primary.substring(0, primary.length() - 1);
      if (!list.contains(altStem)) list.add(altStem);
    }
    if (primary.length() > 0 && !primary.endsWith("ක්"))
    {
      String altK = primary + "ක්";
      if (!list.contains(altK) && list.size() < 3) list.add(altK);
    }
    // Always include original typed English text if not present
    if (!list.contains(trimmed))
      list.add(trimmed);

    return list;
  }

  public static List<String> getNextWordPredictions(String word)
  {
    if (word == null || word.trim().isEmpty())
      return Collections.emptyList();

    String trimmed = word.trim();
    int start = 0;
    int end = trimmed.length();
    while (start < end && isBoundaryPunctuation(trimmed.charAt(start)))
      start++;
    while (end > start && isBoundaryPunctuation(trimmed.charAt(end - 1)))
      end--;
    if (start == end)
      return Collections.emptyList();

    String normalized = trimmed.substring(start, end);
    String transliterated = transliterateWord(normalized.toLowerCase(Locale.ROOT));
    return SinhalaPredictionEngine.getPredictions(transliterated, null);
  }

  public static List<String> getPredictionsForContext(String precedingText, SinhalaLearner learner)
  {
    return SinhalaPredictionEngine.getPredictions(precedingText, learner);
  }

  private static boolean isBoundaryPunctuation(char c)
  {
    int type = Character.getType(c);
    return Character.isWhitespace(c)
        || type == Character.CONNECTOR_PUNCTUATION
        || type == Character.DASH_PUNCTUATION
        || type == Character.START_PUNCTUATION
        || type == Character.END_PUNCTUATION
        || type == Character.INITIAL_QUOTE_PUNCTUATION
        || type == Character.FINAL_QUOTE_PUNCTUATION
        || type == Character.OTHER_PUNCTUATION;
  }

  public static String parsePhonetic(String word)
  {
    return PhoneticParser.parse(word);
  }
}
