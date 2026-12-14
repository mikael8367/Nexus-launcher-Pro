package git.artdeell.mojo.utils;


import static git.artdeell.mojo.prefs.LauncherPreferences.DEFAULT_PREF;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_FORCE_ENGLISH;

import android.content.*;
import android.content.res.*;
import android.os.Build;
import android.os.LocaleList;

import androidx.preference.*;
import java.util.*;

public class LocaleUtils extends ContextWrapper {

    public LocaleUtils(Context base) {
        super(base);
    }

    public static ContextWrapper setLocale(Context context) {
        if (DEFAULT_PREF == null) {
            DEFAULT_PREF = PreferenceManager.getDefaultSharedPreferences(context);
            // Inicializa somente o necessário antes que os diretórios do launcher estejam prontos.
            PREF_FORCE_ENGLISH = DEFAULT_PREF.getBoolean("force_english", false);
        }

        String languageTag = DEFAULT_PREF.getString("app_language", "");
        if (languageTag == null || languageTag.trim().isEmpty()) {
            languageTag = PREF_FORCE_ENGLISH ? "en-GB" : "pt-BR";
        }

        Locale selectedLocale = Locale.forLanguageTag(languageTag);
        if (selectedLocale.getLanguage().isEmpty()) selectedLocale = new Locale("pt", "BR");
        Locale.setDefault(selectedLocale);
        PREF_FORCE_ENGLISH = "en".equalsIgnoreCase(selectedLocale.getLanguage());

        Resources resources = context.getResources();
        Configuration configuration = new Configuration(resources.getConfiguration());
        configuration.setLocale(selectedLocale);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            LocaleList localeList = new LocaleList(selectedLocale);
            LocaleList.setDefault(localeList);
            configuration.setLocales(localeList);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
            return new LocaleUtils(context.createConfigurationContext(configuration));
        }

        // Compatibilidade com Android 6.0 e anteriores.
        resources.updateConfiguration(configuration, resources.getDisplayMetrics());
        return new LocaleUtils(context);
    }
}
