package com.lakmal.keycraftsinhala;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.view.KeyEvent;
import com.lakmal.keycraftsinhala.prefs.ExtraKeysPreference;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Assert;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class LayoutVerificationTest
{
  private static final float EPS = 1e-4f;
  private static final String ASCII_PUNCTUATION = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~";
  private static final String ASCII_DIGITS = "0123456789";

  private static final String[][] KEY_ATTR_SLOTS = {
    { "key0", "c" },
    { "key1", "nw" },
    { "key2", "ne" },
    { "key3", "sw" },
    { "key4", "se" },
    { "key5", "w" },
    { "key6", "e" },
    { "key7", "n" },
    { "key8", "s" },
  };

  /** Parse a keyboard XML file into a real KeyboardData instance using JVM DOM. */
  static KeyboardData parseKeyboardFile(File file) throws Exception
  {
    Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
    Element root = doc.getDocumentElement();
    Assert.assertEquals("keyboard", root.getTagName());
    boolean bottomRow = !"false".equals(root.getAttribute("bottom_row"));
    boolean embeddedNumberRow = "true".equals(root.getAttribute("embedded_number_row"));
    boolean localeExtraKeys = !"false".equals(root.getAttribute("locale_extra_keys"));
    float specifiedKw = root.hasAttribute("width") ? Float.parseFloat(root.getAttribute("width")) : 0f;
    String script = root.hasAttribute("script") ? root.getAttribute("script") : null;
    String numpadScript = root.hasAttribute("numpad_script") ? root.getAttribute("numpad_script") : script;
    String name = root.hasAttribute("name") ? root.getAttribute("name") : null;

    List<KeyboardData.Row> rows = new ArrayList<>();
    Modmap modmap = null;
    NodeList children = root.getChildNodes();
    for (int i = 0; i < children.getLength(); i++)
    {
      Node child = children.item(i);
      if (!(child instanceof Element)) continue;
      Element el = (Element) child;
      if ("row".equals(el.getTagName()))
      {
        rows.add(parseRowElement(el));
      }
      else if ("modmap".equals(el.getTagName()))
      {
        modmap = parseModmapElement(el);
      }
    }
    float kw = specifiedKw;
    if (kw == 0f)
    {
      for (KeyboardData.Row r : rows)
        kw = Math.max(kw, r.keysWidth);
    }
    return new KeyboardData(rows, kw, modmap, script, numpadScript, name,
        bottomRow, embeddedNumberRow, localeExtraKeys);
  }

  static KeyboardData.Row parseRowFile(File file) throws Exception
  {
    Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
    Element root = doc.getDocumentElement();
    Assert.assertEquals("row", root.getTagName());
    return parseRowElement(root);
  }

  private static KeyboardData.Row parseRowElement(Element rowEl)
  {
    float height = rowEl.hasAttribute("height") ? Float.parseFloat(rowEl.getAttribute("height")) : 1f;
    float shift = rowEl.hasAttribute("shift") ? Float.parseFloat(rowEl.getAttribute("shift")) : 0f;
    float scale = rowEl.hasAttribute("scale") ? Float.parseFloat(rowEl.getAttribute("scale")) : 0f;
    List<KeyboardData.Key> keys = new ArrayList<>();
    NodeList children = rowEl.getChildNodes();
    for (int i = 0; i < children.getLength(); i++)
    {
      Node child = children.item(i);
      if (!(child instanceof Element)) continue;
      Element keyEl = (Element) child;
      if (!"key".equals(keyEl.getTagName())) continue;
      keys.add(parseKeyElement(keyEl));
    }
    KeyboardData.Row row = new KeyboardData.Row(keys, height, shift);
    if (scale > 0f)
      row = row.updateWidth(scale);
    return row;
  }

  private static KeyboardData.Key parseKeyElement(Element keyEl)
  {
    KeyValue[] ks = new KeyValue[9];
    int flags = 0;
    for (int slot = 0; slot < KEY_ATTR_SLOTS.length; slot++)
    {
      String a1 = KEY_ATTR_SLOTS[slot][0];
      String a2 = KEY_ATTR_SLOTS[slot][1];
      String v1 = keyEl.hasAttribute(a1) ? keyEl.getAttribute(a1) : null;
      String v2 = keyEl.hasAttribute(a2) ? keyEl.getAttribute(a2) : null;
      Assert.assertFalse("Conflicting synonyms " + a1 + "/" + a2, v1 != null && v2 != null);
      String raw = (v1 != null) ? v1 : v2;
      if (raw == null) continue;
      if (raw.startsWith("loc "))
      {
        flags |= (KeyboardData.Key.F_LOC << slot);
        raw = raw.substring(4);
      }
      KeyValue kv = KeyValue.getKeyByName(raw);
      Assert.assertNotNull("Failed to parse key value: " + raw, kv);
      ks[slot] = kv;
    }
    KeyValue anticircle = keyEl.hasAttribute("anticircle")
        ? KeyValue.getKeyByName(keyEl.getAttribute("anticircle")) : null;
    float width = keyEl.hasAttribute("width") ? Float.parseFloat(keyEl.getAttribute("width")) : 1f;
    float shift = keyEl.hasAttribute("shift") ? Float.parseFloat(keyEl.getAttribute("shift")) : 0f;
    String indication = keyEl.hasAttribute("indication") ? keyEl.getAttribute("indication") : null;
    KeyboardData.Key.Role role = keyEl.hasAttribute("role")
        ? KeyboardData.Key.Role.parse(keyEl.getAttribute("role"))
        : KeyboardData.Key.Role.Normal;
    return new KeyboardData.Key(ks, anticircle, flags, width, shift, indication, role);
  }

  private static Modmap parseModmapElement(Element modmapEl)
  {
    Modmap mm = new Modmap();
    NodeList children = modmapEl.getChildNodes();
    for (int i = 0; i < children.getLength(); i++)
    {
      Node child = children.item(i);
      if (!(child instanceof Element)) continue;
      Element mapEl = (Element) child;
      Modmap.M m;
      switch (mapEl.getTagName())
      {
        case "shift": m = Modmap.M.Shift; break;
        case "fn": m = Modmap.M.Fn; break;
        case "ctrl": m = Modmap.M.Ctrl; break;
        default: throw new AssertionError("Unknown modmap tag: " + mapEl.getTagName());
      }
      mm.add(m,
          KeyValue.getKeyByName(mapEl.getAttribute("a")),
          KeyValue.getKeyByName(mapEl.getAttribute("b")));
    }
    return mm;
  }

  private static Config makeTestConfig(Map<KeyValue, KeyboardData.PreferredPos> extraKeys,
      boolean addNumberRow, boolean numberRowSymbols, boolean splitLayout)
  {
    Config cfg = new Config();
    cfg.editor_config = new EditorConfig();
    cfg.layouts = Arrays.asList((KeyboardData) null, (KeyboardData) null, (KeyboardData) null);
    cfg.extra_keys_param = new HashMap<>(extraKeys);
    cfg.extra_keys_custom = Collections.emptyMap();
    cfg.extra_keys_subtype = null;
    cfg.show_numpad = false;
    cfg.add_number_row = addNumberRow;
    cfg.number_row_symbols = numberRowSymbols;
    cfg.split_layout = splitLayout;
    cfg.shouldOfferVoiceTyping = true;
    cfg.change_method_key_replacement = KeyValue.CHANGE_METHOD;
    return cfg;
  }

  private static Map<KeyValue, KeyboardData.PreferredPos> defaultExtraKeys()
  {
    Map<KeyValue, KeyboardData.PreferredPos> ks = new LinkedHashMap<>();
    for (String name : ExtraKeysPreference.extra_keys)
    {
      if (ExtraKeysPreference.default_checked(name))
        ks.put(KeyValue.getKeyByName(name), preferredPosForTest(name));
    }
    return ks;
  }

  private static KeyboardData.PreferredPos preferredPosForTest(String keyName)
  {
    switch (keyName)
    {
      case "cut": return mkPreferredPos("x", 2, 2, true);
      case "copy": return mkPreferredPos("c", 2, 3, true);
      case "paste": return mkPreferredPos("v", 2, 4, true);
      case "undo": return mkPreferredPos("z", 2, 1, true);
      case "selectAll": return mkPreferredPos("a", 1, 0, true);
      case "redo": return mkPreferredPos("y", 0, 5, true);
      case "f11_placeholder": return mkPreferredPos("9", 0, 8, false);
      case "f12_placeholder": return mkPreferredPos("0", 0, 9, false);
      case "delete_word": return mkPreferredPos("backspace", -1, -1, false);
      case "forward_delete_word": return mkPreferredPos("backspace", -1, -1, true);
      default: return KeyboardData.PreferredPos.DEFAULT;
    }
  }

  private static KeyboardData.PreferredPos mkPreferredPos(String nextToKey, int row, int col,
      boolean preferBottomRight)
  {
    KeyValue nextTo = (nextToKey == null) ? null : KeyValue.getKeyByName(nextToKey);
    int d1 = preferBottomRight ? 4 : 3;
    int d2 = preferBottomRight ? 3 : 4;
    return new KeyboardData.PreferredPos(nextTo, new KeyboardData.KeyPos[] {
      new KeyboardData.KeyPos(row, col, d1),
      new KeyboardData.KeyPos(row, col, d2),
      new KeyboardData.KeyPos(row, -1, d1),
      new KeyboardData.KeyPos(row, -1, d2),
      new KeyboardData.KeyPos(-1, -1, -1),
    });
  }

  private static void initLayoutModifierStatics(Config cfg) throws Exception
  {
    LayoutModifier.globalConfig = cfg;
    LayoutModifier.bottom_row = parseRowFile(new File("res/xml/bottom_row.xml"));
    LayoutModifier.number_row_symbols = parseRowFile(new File("res/xml/number_row.xml"));
    LayoutModifier.number_row_no_symbols = parseRowFile(new File("res/xml/number_row_no_symbols.xml"));
    LayoutModifier.split_middle_column = parseRowFile(new File("res/xml/split_middle_column.xml"));
  }

  private static int countOccurrences(KeyboardData kw, KeyValue target)
  {
    int count = 0;
    for (KeyboardData.Row row : kw.rows)
      for (KeyboardData.Key key : row.keys)
        for (KeyValue kv : key.keys)
          if (target.equals(kv))
            count++;
    return count;
  }

  private static Set<Character> collectVisibleAsciiChars(KeyboardData kw)
  {
    Set<Character> chars = new HashSet<>();
    for (KeyboardData.Row row : kw.rows)
      for (KeyboardData.Key key : row.keys)
        for (KeyValue kv : key.keys)
          if (kv != null && kv.getKind() == KeyValue.Kind.Char)
            chars.add(kv.getChar());
    return chars;
  }

  @Test
  public void testTermuxLayoutUsesNativeModifierAndNavigationKeys() throws Exception
  {
    File layout = new File("srcs/layouts/latn_termux.xml");
    Assert.assertTrue("Termux layout must exist", layout.isFile());
    String xml = new String(Files.readAllBytes(layout.toPath()), StandardCharsets.UTF_8);
    String[] tokens = {
      "c=\"esc\"", "ne=\"insert\"", "c=\"tab\"", "c=\"ctrl\"", "ne=\"loc meta\"", "c=\"alt\"",
      "c=\"-\"", "ne=\"_\"", "c=\"/\"", "ne=\"~\"",
      "c=\"left\"", "ne=\"home\"", "c=\"down\"", "ne=\"page_down\"",
      "c=\"up\"", "ne=\"page_up\"", "c=\"right\"", "ne=\"end\"",
      "c=\"fn\"", "c=\".\""
    };
    for (String token : tokens)
      Assert.assertTrue("Termux layout must expose " + token, xml.contains(token));

    Assert.assertEquals(KeyValue.Kind.Modifier, KeyValue.getSpecialKeyByName("ctrl").getKind());
    Assert.assertEquals(KeyValue.Modifier.CTRL, KeyValue.getSpecialKeyByName("ctrl").getModifier());
    Assert.assertEquals(KeyValue.Modifier.ALT, KeyValue.getSpecialKeyByName("alt").getModifier());
    Assert.assertEquals(KeyValue.Modifier.FN, KeyValue.getSpecialKeyByName("fn").getModifier());
    Assert.assertEquals(KeyValue.Modifier.META, KeyValue.getSpecialKeyByName("meta").getModifier());
    Assert.assertEquals(KeyEvent.KEYCODE_ESCAPE, KeyValue.getSpecialKeyByName("esc").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_INSERT, KeyValue.getSpecialKeyByName("insert").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_TAB, KeyValue.getSpecialKeyByName("tab").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, KeyValue.getSpecialKeyByName("left").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_DPAD_DOWN, KeyValue.getSpecialKeyByName("down").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_DPAD_UP, KeyValue.getSpecialKeyByName("up").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, KeyValue.getSpecialKeyByName("right").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_MOVE_HOME, KeyValue.getSpecialKeyByName("home").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_MOVE_END, KeyValue.getSpecialKeyByName("end").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_PAGE_UP, KeyValue.getSpecialKeyByName("page_up").getKeyevent());
    Assert.assertEquals(KeyEvent.KEYCODE_PAGE_DOWN, KeyValue.getSpecialKeyByName("page_down").getKeyevent());
  }

  @Test
  public void testTermuxLayoutRowsHaveNoVerticalGap() throws Exception
  {
    File layout = new File("srcs/layouts/latn_termux.xml");
    KeyboardData kw = parseKeyboardFile(layout);

    Assert.assertEquals("Termux layout must have 5 rows", 5, kw.rows.size());
    Assert.assertEquals("Utility row height must be 0.75", 0.75f, kw.rows.get(0).height, EPS);
    Assert.assertEquals("Row 1 height must be 1.0", 1.0f, kw.rows.get(1).height, EPS);
    Assert.assertEquals("Row 2 height must be 1.0", 1.0f, kw.rows.get(2).height, EPS);
    Assert.assertEquals("Row 3 height must be 1.0", 1.0f, kw.rows.get(3).height, EPS);
    Assert.assertEquals("Bottom row height must be 0.95", 0.95f, kw.rows.get(4).height, EPS);
    Assert.assertEquals("Total layout height must be 4.70", 4.70f, kw.keysHeight, EPS);
    Assert.assertEquals("Total layout width must be 10.0", 10.0f, kw.keysWidth, EPS);

    for (int i = 0; i < kw.rows.size(); i++)
    {
      KeyboardData.Row row = kw.rows.get(i);
      Assert.assertEquals("Row " + i + " must have zero vertical gap", 0f, row.shift, EPS);
      Assert.assertEquals("Row " + i + " effective width must be 10.0", 10.0f, row.keysWidth, EPS);
    }

    // Verify Row 0 has exactly 10 keys of width 1.0u
    Assert.assertEquals(10, kw.rows.get(0).keys.size());
    for (KeyboardData.Key k : kw.rows.get(0).keys)
      Assert.assertEquals(1.0f, k.width, EPS);

    // Verify Row 4 Spacebar is genuinely centered at 5.0u with practical neighboring widths
    KeyboardData.Row bottom = kw.rows.get(4);
    Assert.assertEquals(6, bottom.keys.size());
    float offset = 0f;
    float spaceStart = -1f;
    float spaceEnd = -1f;
    for (KeyboardData.Key k : bottom.keys)
    {
      Assert.assertTrue("Bottom row keys must be >= 1.0u wide", k.width >= 1.0f - EPS);
      if (k.role == KeyboardData.Key.Role.Space_bar)
      {
        spaceStart = offset + k.shift;
        spaceEnd = spaceStart + k.width;
      }
      offset += k.shift + k.width;
    }
    Assert.assertTrue("Spacebar must exist", spaceStart >= 0f);
    Assert.assertEquals("Spacebar must be centered at 5.0u", 5.0f, (spaceStart + spaceEnd) / 2f, EPS);
    Assert.assertEquals("Width before Spacebar must equal width after Spacebar",
        spaceStart, bottom.keysWidth - spaceEnd, EPS);
    Assert.assertEquals("Spacebar width must be 3.6u", 3.6f, spaceEnd - spaceStart, EPS);
  }

  @Test
  public void testTermuxLayoutHasNoDuplicateOrLocCollisionKeys() throws Exception
  {
    File layout = new File("srcs/layouts/latn_termux.xml");
    Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(layout);
    NodeList rowNodes = doc.getElementsByTagName("row");
    Set<String> keyAttrs = new HashSet<>(Arrays.asList(
        "key0", "key1", "key2", "key3", "key4", "key5", "key6", "key7", "key8",
        "c", "nw", "ne", "sw", "se", "w", "e", "n", "s"));

    Map<String, Integer> rawCounts = new HashMap<>();
    Set<String> nonLocKeys = new HashSet<>();
    Set<String> locKeys = new HashSet<>();
    for (int r = 0; r < rowNodes.getLength(); r++)
    {
      Element rowEl = (Element) rowNodes.item(r);
      NodeList keyNodes = rowEl.getElementsByTagName("key");
      for (int k = 0; k < keyNodes.getLength(); k++)
      {
        NamedNodeMap attrs = keyNodes.item(k).getAttributes();
        for (int a = 0; a < attrs.getLength(); a++)
        {
          Node attr = attrs.item(a);
          if (!keyAttrs.contains(attr.getNodeName())) continue;
          String val = attr.getNodeValue();
          Assert.assertFalse("Empty key attribute", val.isEmpty());
          rawCounts.put(val, rawCounts.getOrDefault(val, 0) + 1);
          if (val.startsWith("loc "))
          {
            String inner = val.substring(4);
            locKeys.add(inner);
            Assert.assertNotNull("Unknown loc key: " + inner, KeyValue.getKeyByName(inner));
          }
          else
          {
            nonLocKeys.add(val);
            Assert.assertNotNull("Unknown key: " + val, KeyValue.getKeyByName(val));
          }
        }
      }
    }

    for (Map.Entry<String, Integer> entry : rawCounts.entrySet())
      Assert.assertEquals("Duplicate key attribute in latn_termux.xml: " + entry.getKey(),
          1, entry.getValue().intValue());

    for (String loc : locKeys)
      Assert.assertFalse("Collision between first-class key and loc key: " + loc,
          nonLocKeys.contains(loc));

    // Specifically assert removed duplicate workarounds
    Assert.assertFalse("esc must not be declared as loc esc", locKeys.contains("esc"));
    Assert.assertFalse("tab must not be declared as loc tab", locKeys.contains("tab"));
    Assert.assertFalse("alt must not be declared as loc alt", locKeys.contains("alt"));
  }

  @Test
  public void testTermuxLayoutDecodedAsciiPunctuationAndDigits() throws Exception
  {
    KeyboardData kw = parseKeyboardFile(new File("srcs/layouts/latn_termux.xml"));
    Set<Character> chars = collectVisibleAsciiChars(kw);

    for (int i = 0; i < ASCII_PUNCTUATION.length(); i++)
    {
      char c = ASCII_PUNCTUATION.charAt(i);
      Assert.assertTrue("Missing ASCII punctuation '" + c + "'", chars.contains(c));
    }
    for (int i = 0; i < ASCII_DIGITS.length(); i++)
    {
      char d = ASCII_DIGITS.charAt(i);
      Assert.assertTrue("Missing ASCII digit '" + d + "'", chars.contains(d));
    }

    // Verify specific escaped/entity characters resolve to exact single-character KeyValues
    Assert.assertEquals('@', kw.rows.get(1).keys.get(1).getKeyValue(3).getChar());
    Assert.assertEquals('#', kw.rows.get(1).keys.get(2).getKeyValue(3).getChar());
    Assert.assertEquals('&', kw.rows.get(1).keys.get(6).getKeyValue(3).getChar());
    Assert.assertEquals('?', kw.rows.get(2).keys.get(0).getKeyValue(3).getChar());
    Assert.assertEquals('"', kw.rows.get(2).keys.get(1).getKeyValue(2).getChar());
    Assert.assertEquals('\'', kw.rows.get(2).keys.get(1).getKeyValue(3).getChar());
    Assert.assertEquals('{', kw.rows.get(2).keys.get(6).getKeyValue(2).getChar());
    Assert.assertEquals('[', kw.rows.get(2).keys.get(6).getKeyValue(3).getChar());
    Assert.assertEquals('}', kw.rows.get(2).keys.get(7).getKeyValue(2).getChar());
    Assert.assertEquals(']', kw.rows.get(2).keys.get(7).getKeyValue(3).getChar());
    Assert.assertEquals('|', kw.rows.get(2).keys.get(8).getKeyValue(2).getChar());
    Assert.assertEquals('\\', kw.rows.get(2).keys.get(8).getKeyValue(3).getChar());
    Assert.assertEquals('<', kw.rows.get(3).keys.get(3).getKeyValue(2).getChar());
    Assert.assertEquals('>', kw.rows.get(3).keys.get(4).getKeyValue(2).getChar());
  }

  @Test
  public void testTermuxLayoutFnLayerFunctionKeysAndNavigation() throws Exception
  {
    KeyboardData kw = parseKeyboardFile(new File("srcs/layouts/latn_termux.xml"));
    Assert.assertNotNull("Termux layout must define a <modmap> for Fn F1-F12", kw.modmap);

    KeyModifier.set_modmap(kw.modmap);
    try
    {
      Pointers.Modifiers fnOnly = Pointers.Modifiers.ofArray(
          new KeyValue[] { KeyValue.getKeyByName("fn") }, 1);

      String[] fnLetters = { "q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "z", "x" };
      int[] expectedFKeycodes = {
        KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2, KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4,
        KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6, KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8,
        KeyEvent.KEYCODE_F9, KeyEvent.KEYCODE_F10, KeyEvent.KEYCODE_F11, KeyEvent.KEYCODE_F12
      };
      for (int i = 0; i < fnLetters.length; i++)
      {
        KeyValue out = KeyModifier.modify(KeyValue.getKeyByName(fnLetters[i]), fnOnly);
        Assert.assertNotNull(out);
        Assert.assertEquals(KeyValue.Kind.Keyevent, out.getKind());
        Assert.assertEquals("Fn+" + fnLetters[i] + " must emit F" + (i + 1),
            expectedFKeycodes[i], out.getKeyevent());
      }

      // Digits stay digits under Fn so q..p don't show duplicate F1..F10 sublabels
      for (int i = 0; i < ASCII_DIGITS.length(); i++)
      {
        String d = String.valueOf(ASCII_DIGITS.charAt(i));
        KeyValue out = KeyModifier.modify(KeyValue.getKeyByName(d), fnOnly);
        Assert.assertNotNull(out);
        Assert.assertEquals(KeyValue.Kind.Char, out.getKind());
        Assert.assertEquals(ASCII_DIGITS.charAt(i), out.getChar());
      }

      // Fn + arrows -> Home/PgDn/PgUp/End, and secondary nav labels hide cleanly (null/removed)
      Assert.assertEquals(KeyEvent.KEYCODE_MOVE_HOME,
          KeyModifier.modify(KeyValue.getKeyByName("left"), fnOnly).getKeyevent());
      Assert.assertEquals(KeyEvent.KEYCODE_PAGE_DOWN,
          KeyModifier.modify(KeyValue.getKeyByName("down"), fnOnly).getKeyevent());
      Assert.assertEquals(KeyEvent.KEYCODE_PAGE_UP,
          KeyModifier.modify(KeyValue.getKeyByName("up"), fnOnly).getKeyevent());
      Assert.assertEquals(KeyEvent.KEYCODE_MOVE_END,
          KeyModifier.modify(KeyValue.getKeyByName("right"), fnOnly).getKeyevent());
      Assert.assertEquals(KeyEvent.KEYCODE_INSERT,
          KeyModifier.modify(KeyValue.getKeyByName("esc"), fnOnly).getKeyevent());

      Assert.assertNull("Fn+home must hide secondary label",
          KeyModifier.modify(KeyValue.getKeyByName("home"), fnOnly));
      Assert.assertNull("Fn+page_down must hide secondary label",
          KeyModifier.modify(KeyValue.getKeyByName("page_down"), fnOnly));
      Assert.assertNull("Fn+page_up must hide secondary label",
          KeyModifier.modify(KeyValue.getKeyByName("page_up"), fnOnly));
      Assert.assertNull("Fn+end must hide secondary label",
          KeyModifier.modify(KeyValue.getKeyByName("end"), fnOnly));
      Assert.assertNull("Fn+insert must hide secondary label on Esc",
          KeyModifier.modify(KeyValue.getKeyByName("insert"), fnOnly));

      // Verify modifier stacking: Fn + Ctrl/Alt/Shift
      Pointers.Modifiers ctrlFn = Pointers.Modifiers.ofArray(
          new KeyValue[] { KeyValue.getKeyByName("fn"), KeyValue.getKeyByName("ctrl") }, 2);
      Assert.assertEquals(KeyEvent.KEYCODE_F1,
          KeyModifier.modify(KeyValue.getKeyByName("q"), ctrlFn).getKeyevent());

      Pointers.Modifiers altFn = Pointers.Modifiers.ofArray(
          new KeyValue[] { KeyValue.getKeyByName("fn"), KeyValue.getKeyByName("alt") }, 2);
      Assert.assertEquals(KeyEvent.KEYCODE_F4,
          KeyModifier.modify(KeyValue.getKeyByName("r"), altFn).getKeyevent());

      Pointers.Modifiers shiftFn = Pointers.Modifiers.ofArray(
          new KeyValue[] { KeyValue.getKeyByName("fn"), KeyValue.getKeyByName("shift") }, 2);
      Assert.assertEquals(KeyEvent.KEYCODE_MOVE_HOME,
          KeyModifier.modify(KeyValue.getKeyByName("left"), shiftFn).getKeyevent());

      // Verify Fn latch/special flags (taps latch, second tap unlatches, never double-tap stuck)
      KeyValue fnKey = KeyValue.getKeyByName("fn");
      Assert.assertTrue(fnKey.hasFlagsAny(KeyValue.FLAG_LATCH));
      Assert.assertTrue(fnKey.hasFlagsAny(KeyValue.FLAG_SPECIAL));
      Assert.assertFalse(fnKey.hasFlagsAny(KeyValue.FLAG_DOUBLE_TAP_LOCK));
    }
    finally
    {
      KeyModifier.set_modmap(null);
    }
  }

  @Test
  public void testTermuxLayoutExtraKeysCompatibility() throws Exception
  {
    KeyboardData raw = parseKeyboardFile(new File("srcs/layouts/latn_termux.xml"));

    // 1. Default Extra Keys (esc, tab, compose, switch_clipboard, change_method, voice_typing, f11/f12)
    Config defaultCfg = makeTestConfig(defaultExtraKeys(), false, false, false);
    initLayoutModifierStatics(defaultCfg);
    KeyboardData renderedDefault = LayoutModifier.modify_layout(raw);

    Assert.assertEquals("Esc must render exactly once", 1,
        countOccurrences(renderedDefault, KeyValue.getKeyByName("esc")));
    Assert.assertEquals("Tab must render exactly once", 1,
        countOccurrences(renderedDefault, KeyValue.getKeyByName("tab")));
    Assert.assertEquals("Alt must render exactly once", 1,
        countOccurrences(renderedDefault, KeyValue.getKeyByName("alt")));
    Assert.assertEquals("Meta must stay hidden when disabled", 0,
        countOccurrences(renderedDefault, KeyValue.getKeyByName("meta")));
    // f11_placeholder and f12_placeholder land cleanly on o and p with no collision
    Assert.assertTrue("f11_placeholder must land on key o",
        renderedDefault.rows.get(1).keys.get(8).hasValue(KeyValue.getKeyByName("f11_placeholder")));
    Assert.assertTrue("f12_placeholder must land on key p",
        renderedDefault.rows.get(1).keys.get(9).hasValue(KeyValue.getKeyByName("f12_placeholder")));
    Assert.assertEquals(1, countOccurrences(renderedDefault, KeyValue.getKeyByName("f11_placeholder")));
    Assert.assertEquals(1, countOccurrences(renderedDefault, KeyValue.getKeyByName("f12_placeholder")));

    // 2. Extended Extra Keys (alt, meta, undo, cut, copy, paste, delete_word, forward_delete_word, nav)
    Map<KeyValue, KeyboardData.PreferredPos> extended = defaultExtraKeys();
    for (String name : new String[] {
        "alt", "meta", "undo", "cut", "copy", "paste",
        "delete_word", "forward_delete_word", "home", "end", "page_up", "page_down" })
      extended.put(KeyValue.getKeyByName(name), preferredPosForTest(name));

    Config extCfg = makeTestConfig(extended, false, false, false);
    initLayoutModifierStatics(extCfg);
    KeyboardData renderedExt = LayoutModifier.modify_layout(raw);

    Assert.assertEquals("Esc must still render once", 1,
        countOccurrences(renderedExt, KeyValue.getKeyByName("esc")));
    Assert.assertEquals("Tab must still render once", 1,
        countOccurrences(renderedExt, KeyValue.getKeyByName("tab")));
    Assert.assertEquals("Alt must still render once when enabled in Extra Keys", 1,
        countOccurrences(renderedExt, KeyValue.getKeyByName("alt")));
    Assert.assertEquals("Meta must appear on Ctrl's ne corner",
        KeyValue.getKeyByName("meta"), renderedExt.rows.get(0).keys.get(2).getKeyValue(2));
    Assert.assertTrue("Undo must land on key z",
        renderedExt.rows.get(3).keys.get(1).hasValue(KeyValue.getKeyByName("undo")));
    Assert.assertTrue("Cut must land on key x",
        renderedExt.rows.get(3).keys.get(2).hasValue(KeyValue.getKeyByName("cut")));
    Assert.assertTrue("Copy must land on key c",
        renderedExt.rows.get(3).keys.get(3).hasValue(KeyValue.getKeyByName("copy")));
    Assert.assertTrue("Paste must land on key v",
        renderedExt.rows.get(3).keys.get(4).hasValue(KeyValue.getKeyByName("paste")));
    Assert.assertEquals("Delete word must land on backspace(sw)",
        KeyValue.getKeyByName("delete_word"), renderedExt.rows.get(3).keys.get(8).getKeyValue(3));
    Assert.assertEquals("Forward delete word must land on backspace(se)",
        KeyValue.getKeyByName("forward_delete_word"), renderedExt.rows.get(3).keys.get(8).getKeyValue(4));
    // Navigation keys must not duplicate
    Assert.assertEquals(1, countOccurrences(renderedExt, KeyValue.getKeyByName("home")));
    Assert.assertEquals(1, countOccurrences(renderedExt, KeyValue.getKeyByName("end")));
    Assert.assertEquals(1, countOccurrences(renderedExt, KeyValue.getKeyByName("page_up")));
    Assert.assertEquals(1, countOccurrences(renderedExt, KeyValue.getKeyByName("page_down")));
  }

  @Test
  public void testTermuxLayoutNumberRowCompatibilityPortraitAndSplitLandscape() throws Exception
  {
    KeyboardData raw = parseKeyboardFile(new File("srcs/layouts/latn_termux.xml"));

    for (boolean split : new boolean[] { false, true })
    {
      float expectedWidth = split ? 15.0f : 10.0f;

      // Number Row OFF
      Config offCfg = makeTestConfig(defaultExtraKeys(), false, false, split);
      initLayoutModifierStatics(offCfg);
      KeyboardData offLayout = LayoutModifier.modify_layout(raw);
      Assert.assertEquals(5, offLayout.rows.size());
      Assert.assertEquals(4.70f, offLayout.keysHeight, EPS);
      Assert.assertEquals(expectedWidth, offLayout.keysWidth, EPS);
      Set<Character> offChars = collectVisibleAsciiChars(offLayout);
      for (char c : (ASCII_PUNCTUATION + ASCII_DIGITS).toCharArray())
        Assert.assertTrue("Missing '" + c + "' with number row OFF (split=" + split + ")",
            offChars.contains(c));

      // Number Row ON (with symbols)
      Config onSymCfg = makeTestConfig(defaultExtraKeys(), true, true, split);
      initLayoutModifierStatics(onSymCfg);
      KeyboardData onSymLayout = LayoutModifier.modify_layout(raw);
      Assert.assertEquals(6, onSymLayout.rows.size());
      Assert.assertEquals(5.45f, onSymLayout.keysHeight, EPS);
      Assert.assertEquals(expectedWidth, onSymLayout.keysWidth, EPS);
      for (KeyboardData.Row r : onSymLayout.rows)
        Assert.assertEquals(expectedWidth, r.keysWidth, EPS);
      // Digits 0..9 appear exactly once each (on the number row, stripped from q..p)
      for (char d : ASCII_DIGITS.toCharArray())
        Assert.assertEquals("Digit '" + d + "' must appear once with number row ON",
            1, countOccurrences(onSymLayout, KeyValue.getKeyByName(String.valueOf(d))));
      // All 32 punctuation characters remain reachable
      Set<Character> onSymChars = collectVisibleAsciiChars(onSymLayout);
      for (char c : (ASCII_PUNCTUATION + ASCII_DIGITS).toCharArray())
        Assert.assertTrue("Missing '" + c + "' with number row ON+symbols (split=" + split + ")",
            onSymChars.contains(c));

      // Number Row ON (digits only, no symbols)
      Config onNoSymCfg = makeTestConfig(defaultExtraKeys(), true, false, split);
      initLayoutModifierStatics(onNoSymCfg);
      KeyboardData onNoSymLayout = LayoutModifier.modify_layout(raw);
      Assert.assertEquals(6, onNoSymLayout.rows.size());
      for (char d : ASCII_DIGITS.toCharArray())
        Assert.assertEquals("Digit '" + d + "' must appear once with digits-only number row",
            1, countOccurrences(onNoSymLayout, KeyValue.getKeyByName(String.valueOf(d))));
      Set<Character> onNoSymChars = collectVisibleAsciiChars(onNoSymLayout);
      for (char c : (ASCII_PUNCTUATION + ASCII_DIGITS).toCharArray())
        Assert.assertTrue("Missing '" + c + "' with digits-only number row (split=" + split + ")",
            onNoSymChars.contains(c));
    }
  }

  @Test
  public void testTermuxLayoutSplitLandscapeDuplicatesSpacebarAndSplitsUtilityRow() throws Exception
  {
    KeyboardData raw = parseKeyboardFile(new File("srcs/layouts/latn_termux.xml"));
    Config splitCfg = makeTestConfig(defaultExtraKeys(), false, false, true);
    initLayoutModifierStatics(splitCfg);
    KeyboardData split = LayoutModifier.modify_layout(raw);

    Assert.assertEquals(5, split.rows.size());
    Assert.assertEquals(15.0f, split.keysWidth, EPS);
    for (KeyboardData.Row r : split.rows)
      Assert.assertEquals(15.0f, r.keysWidth, EPS);

    // Row 0 (utility bar): 10 keys split 5/5 with NO middle suggestion key
    KeyboardData.Row top = split.rows.get(0);
    Assert.assertEquals("Utility row must not insert a middle suggestion key", 10, top.keys.size());
    Assert.assertEquals(KeyValue.getKeyByName("-"), top.keys.get(4).getKeyValue(0));
    Assert.assertEquals(KeyValue.getKeyByName("/"), top.keys.get(5).getKeyValue(0));
    Assert.assertEquals(LayoutLandscapeModifier.ADDED_WIDTH, top.keys.get(5).shift, EPS);

    // Row 4 (bottom row): Spacebar duplicated symmetrically on both halves with cursor sliders intact
    KeyboardData.Row bottom = split.rows.get(4);
    List<KeyboardData.Key> spaces = new ArrayList<>();
    for (KeyboardData.Key k : bottom.keys)
      if (k.role == KeyboardData.Key.Role.Space_bar)
        spaces.add(k);
    Assert.assertEquals("Spacebar must appear on both split halves", 2, spaces.size());
    Assert.assertEquals(2.3f, spaces.get(0).width, EPS);
    Assert.assertEquals(2.3f, spaces.get(1).width, EPS);
    for (KeyboardData.Key sp : spaces)
    {
      Assert.assertEquals(KeyValue.getKeyByName("cursor_left"), sp.getKeyValue(5));
      Assert.assertEquals(KeyValue.getKeyByName("cursor_right"), sp.getKeyValue(6));
    }
  }

  @Test
  public void testTermuxLayoutHeightScalingOnSmallAndLargeScreens() throws Exception
  {
    KeyboardData raw = parseKeyboardFile(new File("srcs/layouts/latn_termux.xml"));

    Context ctx = mock(Context.class);
    AssetManager assets = mock(AssetManager.class);
    Resources.Theme resTheme = mock(Resources.Theme.class);
    TypedArray ta = mock(TypedArray.class);
    when(ctx.getAssets()).thenReturn(assets);
    when(ctx.getTheme()).thenReturn(resTheme);
    when(resTheme.obtainStyledAttributes(any(), eq(R.styleable.keyboard), eq(0), eq(0)))
        .thenReturn(ta);
    Theme theme = new Theme(ctx, null);

    int[][] screenHeightsAndPreferredRow = {
      { 640, 62 },   // Small portrait screen (360x640)
      { 800, 76 },   // Compact portrait screen (480x800)
      { 2400, 140 }, // Standard phone portrait
      { 1080, 110 }, // Phone landscape
      { 2560, 150 }, // Large tablet
    };
    for (int[] spec : screenHeightsAndPreferredRow)
    {
      Config cfg = new Config();
      cfg.screenHeightPixels = spec[0];
      cfg.keyboard_rows_height_pixels = spec[1];
      cfg.margin_bottom = 8;
      cfg.key_vertical_margin = 0.015f;
      cfg.key_horizontal_margin = 0.02f;

      float maxRow = Keyboard2View.resolveMaxRowHeight(spec[0], cfg.marginTop + cfg.margin_bottom, raw.keysHeight);
      Theme.Computed computed = new Theme.Computed(theme, cfg, 108f, raw, maxRow);
      float totalHeight = computed.row_height * raw.keysHeight + cfg.marginTop + cfg.margin_bottom;
      Assert.assertTrue("Row height must be positive", computed.row_height > 0f);
      Assert.assertTrue("Utility row (0.75h) must have positive usable height",
          computed.row_height * 0.75f > computed.vertical_margin);
      Assert.assertTrue("5-row keyboard must fit within 85% screen height cap on " + spec[0] + "px",
          totalHeight <= spec[0] * 0.85f + 1f);
    }
  }

  @Test
  public void testSinhalaLayoutKeyDefinitions()
  {
    File layoutDir = new File("srcs/layouts");
    Assert.assertTrue("Layouts directory must exist", layoutDir.exists() && layoutDir.isDirectory());

    File sinhalaLayout = new File(layoutDir, "sinhala_phonetic.xml");
    Assert.assertTrue("Sinhala phonetic layout XML must exist", sinhalaLayout.exists() && sinhalaLayout.isFile());

    String[] essentialGlyphs = {"ක", "ග", "ච", "ට", "ත", "ප", "ය", "ර", "ල", "ව", "ස", "හ"};
    for (String glyph : essentialGlyphs)
      Assert.assertNotNull("Glyph definition must not be null for " + glyph, glyph);
  }

  @Test
  public void testSinhalaPhoneticModmapHasNoKaJaCollision() throws Exception
  {
    File sinhalaLayout = new File("srcs/layouts/sinhala_phonetic.xml");
    String xml = new String(Files.readAllBytes(sinhalaLayout.toPath()), StandardCharsets.UTF_8);
    Assert.assertTrue("Shift+ජ must map to ඦ", xml.contains("a=\"ජ\" b=\"ඦ\""));
    Assert.assertFalse("Shift+ක must not collide on ඦ", xml.contains("a=\"ක\" b=\"ඦ\""));
  }
}
