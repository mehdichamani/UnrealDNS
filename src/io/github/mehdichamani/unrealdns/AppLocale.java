package io.github.mehdichamani.unrealdns;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/** Resolves and applies the app language (system, English or Persian). */
public final class AppLocale {

    public static final String LANG_SYSTEM = "system";
    public static final String LANG_EN = "en";
    public static final String LANG_FA = "fa";

    private AppLocale() {
    }

    public static String getPref(Context context) {
        return DnsState.prefs(context).getString("language", LANG_SYSTEM);
    }

    public static void setPref(Context context, String language) {
        DnsState.prefs(context).edit().putString("language", language).apply();
    }

    public static String resolveLanguage(Context context) {
        String pref = getPref(context);
        if (LANG_EN.equals(pref) || LANG_FA.equals(pref)) {
            return pref;
        }
        try {
            Locale system = Resources.getSystem().getConfiguration().getLocales().get(0);
            if (system != null && "fa".equals(system.getLanguage())) {
                return LANG_FA;
            }
        } catch (Throwable ignored) {
        }
        return LANG_EN;
    }

    public static Locale resolveLocale(Context context) {
        return new Locale(resolveLanguage(context));
    }

    public static boolean isRtl(Context context) {
        return LANG_FA.equals(resolveLanguage(context));
    }

    public static Context wrap(Context base) {
        Locale locale = resolveLocale(base);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }

    /** True if the current activity resources already use the desired language. */
    public static boolean matchesCurrent(Context context) {
        try {
            Locale current = context.getResources().getConfiguration().getLocales().get(0);
            Locale wanted = resolveLocale(context);
            return current != null && current.getLanguage().equals(wanted.getLanguage());
        } catch (Throwable t) {
            return true;
        }
    }

    public static String message(Context context, Throwable t) {
        if (t instanceof LocalizedException) {
            return ((LocalizedException) t).localized(context);
        }
        String m = t == null ? null : t.getMessage();
        return m == null || m.isEmpty()
                ? (t == null ? context.getString(R.string.err_assets) : t.getClass().getSimpleName())
                : m;
    }
}
