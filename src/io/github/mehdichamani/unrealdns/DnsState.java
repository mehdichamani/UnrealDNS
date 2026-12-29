package io.github.mehdichamani.unrealdns;

import android.content.Context;
import android.content.SharedPreferences;

/** Tile state, default provider and last-known DNS state stored inside the app. */
public final class DnsState {

    public static final String PREFS = "unrealdns";
    public static final String KEY_STATE = "state";
    public static final String KEY_PROVIDER = "provider";
    public static final String KEY_PROVIDERS = "providers";
    public static final String KEY_DEFAULT_PROVIDER = "default_provider";

    public static final String STATE_OFF = "off";
    public static final String STATE_ON = "on";
    public static final String STATE_APPLYING = "applying";
    public static final String STATE_ERROR = "error";
    public static final String STATE_UNKNOWN = "unknown";

    private DnsState() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String state(Context context) {
        return prefs(context).getString(KEY_STATE, STATE_UNKNOWN);
    }

    public static String provider(Context context) {
        return prefs(context).getString(KEY_PROVIDER, "");
    }

    public static void setState(Context context, String state, String provider) {
        prefs(context).edit()
                .putString(KEY_STATE, state)
                .putString(KEY_PROVIDER, provider == null ? "" : provider)
                .apply();
    }

    /** Returns the saved default provider host, or null if none was ever stored. */
    public static String defaultHostRaw(Context context) {
        return prefs(context).getString(KEY_DEFAULT_PROVIDER, null);
    }

    /** Returns the saved default provider host, or null if empty/none. */
    public static String defaultHost(Context context) {
        String host = defaultHostRaw(context);
        return host == null || host.isEmpty() ? null : host;
    }

    public static void setDefaultHost(Context context, String host) {
        prefs(context).edit().putString(KEY_DEFAULT_PROVIDER, host == null ? "" : host).apply();
    }

    public static String providerNameForHost(Context context, String host) {
        if (host == null) {
            return "";
        }
        for (ProviderStore.Provider p : ProviderStore.loadProviders(context)) {
            if (p.host.equalsIgnoreCase(host)) {
                return p.name;
            }
        }
        return host;
    }

    public static ProviderStore.Provider providerForHost(Context context, String host) {
        if (host == null) {
            return null;
        }
        for (ProviderStore.Provider p : ProviderStore.loadProviders(context)) {
            if (p.host.equalsIgnoreCase(host)) {
                return p;
            }
        }
        return null;
    }

    /** Sync the saved tile state from the live Android Private DNS settings. */
    public static void syncFromDevice(Context context, String mode, String specifier) {
        String m = mode == null ? "" : mode.trim();
        String s = specifier == null ? "" : specifier.trim();

        if (m.isEmpty() || "null".equals(m) || "off".equals(m)) {
            setState(context, STATE_OFF, "off");
        } else if ("hostname".equals(m)) {
            String label = providerNameForHost(context, s);
            ProviderStore.Provider match = providerForHost(context, s);
            if (match != null) {
                // Follow the phone's current default and remember it as the selected default.
                setDefaultHost(context, match.host);
            }
            setState(context, STATE_ON, label);
        } else if ("opportunistic".equals(m)) {
            setState(context, STATE_ON, m);
        } else {
            setState(context, STATE_ON, m);
        }
    }
}
