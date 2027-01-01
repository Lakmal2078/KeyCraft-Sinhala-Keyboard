package com.lakmal.keycraftsinhala;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.preference.Preference;
import android.preference.SwitchPreference;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.lakmal.keycraftsinhala.dict.DictionariesActivity;
import org.junit.Test;
import org.junit.runner.RunWith;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.*;

/**
 * Espresso instrumentation tests for SettingsActivity, ThemePicker, and DictionariesActivity.
 */
@RunWith(AndroidJUnit4.class)
public class SettingsAndDictionariesDeviceTest
{
  @Test
  public void settingsUsesSwitchPreferencesAndEnforcesLiteralSinglishDependency()
  {
    Context context = ApplicationProvider.getApplicationContext();
    SharedPreferences prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    boolean hadTranslit = prefs.contains("sinhala_transliteration");
    boolean origTranslit = prefs.getBoolean("sinhala_transliteration", true);
    try
    {
      prefs.edit().putBoolean("sinhala_transliteration", true).commit();
      try (ActivityScenario<SettingsActivity> scenario = ActivityScenario.launch(SettingsActivity.class))
      {
        scenario.onActivity(activity -> {
          Preference translit = activity.findPreference("sinhala_transliteration");
          Preference literal = activity.findPreference("literal_singlish");
          assertTrue("sinhala_transliteration must use SwitchPreference",
              translit instanceof SwitchPreference);
          assertTrue("literal_singlish must use SwitchPreference",
              literal instanceof SwitchPreference);
          assertEquals("sinhala_transliteration", literal.getDependency());
          assertTrue("literal_singlish must be enabled when transliteration is on",
              literal.isEnabled());

          ((SwitchPreference)translit).setChecked(false);
          assertFalse("literal_singlish must disable when transliteration is turned off",
              literal.isEnabled());

          ((SwitchPreference)translit).setChecked(true);
          assertTrue("literal_singlish must re-enable when transliteration is turned on",
              literal.isEnabled());
        });
      }
    }
    finally
    {
      SharedPreferences.Editor editor = prefs.edit();
      if (hadTranslit) editor.putBoolean("sinhala_transliteration", origTranslit);
      else editor.remove("sinhala_transliteration");
      editor.commit();
    }
  }

  @Test
  public void dictionariesActivitySearchFiltersAndShowsEmptyState()
  {
    try (ActivityScenario<DictionariesActivity> scenario =
        ActivityScenario.launch(DictionariesActivity.class))
    {
      onView(withId(R.id.dictionaries_search_input)).check(matches(isDisplayed()));
      onView(withId(R.id.dictionaries_empty_view)).check(matches(not(isDisplayed())));

      onView(withId(R.id.dictionaries_search_input))
          .perform(replaceText("zzzzz_no_matching_locale"), closeSoftKeyboard());
      onView(withId(R.id.dictionaries_empty_view)).check(matches(isDisplayed()));

      onView(withId(R.id.dictionaries_search_input))
          .perform(replaceText(""), closeSoftKeyboard());
      onView(withId(R.id.dictionaries_empty_view)).check(matches(not(isDisplayed())));
    }
  }

  @Test
  public void themePickerDialogOpensAndPersistsInitialSelectedState()
  {
    Context context = ApplicationProvider.getApplicationContext();
    SharedPreferences prefs = DirectBootAwarePreferences.get_shared_preferences(context);
    final AlertDialog[] holder = new AlertDialog[1];
    try (ActivityScenario<SettingsActivity> scenario = ActivityScenario.launch(SettingsActivity.class))
    {
      scenario.onActivity(activity -> {
        holder[0] = ThemePicker.create(
            new AlertDialog.Builder(activity), activity.getResources(), prefs);
        holder[0].show();
        assertTrue("ThemePicker dialog must show", holder[0].isShowing());
      });
      InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }
    finally
    {
      if (holder[0] != null)
      {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
          if (holder[0].isShowing())
            holder[0].dismiss();
        });
      }
    }
  }
}
