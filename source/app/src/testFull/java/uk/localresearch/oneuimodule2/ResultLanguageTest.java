package uk.localresearch.oneuimodule2;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.os.LocaleList;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, application = Application.class)
public class ResultLanguageTest {
    private static Context language(String tag) {
        Context app = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(app.getResources().getConfiguration());
        config.setLocales(new LocaleList(Locale.forLanguageTag(tag)));
        return app.createConfigurationContext(config);
    }

    @Test public void headlineExplainsFailuresInTheSelectedLanguage() {
        Context english = language("en-GB");
        for (String tag : new String[] {"en-GB", "ar-EG", "bn-IN", "fa-IR", "hi-IN", "mr-IN", "ta-IN", "te-IN"}) {
            Context context = language(tag);
            String app = context.getString(R.string.app_label);
            Set<String> messages = new HashSet<>();
            for (PermanentOption.Result result : PermanentOption.Result.values()) {
                String message = GalaxyHeadlineFragment.changeFeedback(context, result);
                String label = tag + " " + result;
                assertTrue(label, messages.add(message));
                assertFalse(label, message.isEmpty() || message.contains("%") || message.contains("null"));
                if (!tag.startsWith("en")) {
                    assertNotEquals(label, GalaxyHeadlineFragment.changeFeedback(english, result), message);
                    assertFalse(label, message.contains(result.message));
                }
            }
            assertEquals(tag, context.getString(R.string.headline_success),
                    GalaxyHeadlineFragment.changeFeedback(context, PermanentOption.Result.VERIFIED));
            assertEquals(tag, context.getString(R.string.headline_stale),
                    GalaxyHeadlineFragment.changeFeedback(context, PermanentOption.Result.STALE));
            assertEquals(tag, context.getString(R.string.headline_retry, context.getString(R.string.headline_error_backup_failed)),
                    GalaxyHeadlineFragment.changeFeedback(context, PermanentOption.Result.BACKUP_FAILED));
            assertEquals(tag, context.getString(R.string.headline_retry, context.getString(R.string.headline_error_unverified)),
                    GalaxyHeadlineFragment.changeFeedback(context, PermanentOption.Result.UNVERIFIED));
            assertTrue(tag, GalaxyHeadlineFragment.changeFeedback(context, PermanentOption.Result.UNAVAILABLE).contains(app));
            for (int id : new int[] {R.string.headline_timeout, R.string.headline_access, R.string.headline_trust}) {
                assertTrue(tag, context.getString(id, app).contains(app));
            }
            if (!tag.startsWith("en")) {
                for (int id : new int[] {R.string.headline_error_backup_failed, R.string.headline_error_unverified,
                        R.string.headline_error_unavailable, R.string.headline_retry}) {
                    assertNotEquals(tag, english.getString(id), context.getString(id));
                }
            }
        }
    }
}
