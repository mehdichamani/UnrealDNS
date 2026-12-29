package io.github.mehdichamani.unrealdns;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Stores the DNS provider list inside the app (SharedPreferences). */
public final class ProviderStore {

    private static final String DEFAULT_JSON =
            "{\"providers\":["
                    + "{\"name\":\"alpha\",\"host\":\"alpha-dns.quad9.net\"},"
                    + "{\"name\":\"mullvad\",\"host\":\"doh-mullvad.quad9.net\"},"
                    + "{\"name\":\"umbrella\",\"host\":\"dns.umbrella.com\"},"
                    + "{\"name\":\"digitalcourage\",\"host\":\"dns2.digitalcourage.de\"},"
                    + "{\"name\":\"wikimedia\",\"host\":\"wikimedia-dns.org\"},"
                    + "{\"name\":\"dot-sb\",\"host\":\"dot.sb\"}"
                    + "]}";

    public static final class Provider {
        public String name;
        public String host;

        public Provider(String name, String host) {
            this.name = name;
            this.host = host;
        }
    }

    private ProviderStore() {
    }

    public static List<Provider> loadProviders(Context context) {
        String json = DnsState.prefs(context).getString(DnsState.KEY_PROVIDERS, null);
        if (json == null) {
            try {
                List<Provider> defaults = parseJson(context, DEFAULT_JSON);
                saveProviders(context, defaults);
                return defaults;
            } catch (Exception e) {
                throw new RuntimeException("default provider list is invalid", e);
            }
        }
        try {
            return parseJson(context, json);
        } catch (Exception e) {
            try {
                return parseJson(context, DEFAULT_JSON);
            } catch (Exception ignored) {
                return new ArrayList<Provider>();
            }
        }
    }

    public static void saveProviders(Context context, List<Provider> providers) {
        try {
            String json = toJson(providers);
            DnsState.prefs(context).edit().putString(DnsState.KEY_PROVIDERS, json).apply();
        } catch (Exception e) {
            throw new RuntimeException("could not save provider list", e);
        }
    }

    public static Provider firstProvider(Context context) {
        List<Provider> list = loadProviders(context);
        return list.isEmpty() ? null : list.get(0);
    }

    public static Provider providerByHost(Context context, String host) {
        if (host == null) {
            return null;
        }
        for (Provider p : loadProviders(context)) {
            if (p.host.equalsIgnoreCase(host)) {
                return p;
            }
        }
        return null;
    }

    public static String toJson(List<Provider> providers) {
        try {
            JSONArray array = new JSONArray();
            for (Provider p : providers) {
                JSONObject obj = new JSONObject();
                obj.put("name", p.name);
                obj.put("host", p.host);
                array.put(obj);
            }
            JSONObject root = new JSONObject();
            root.put("providers", array);
            return root.toString(2);
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    public static List<Provider> parseJson(Context context, String text) throws LocalizedException {
        if (text == null) {
            throw new LocalizedException(R.string.err_file_empty);
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            throw new LocalizedException(R.string.err_file_empty);
        }

        JSONArray array;
        try {
            if (trimmed.startsWith("[")) {
                array = new JSONArray(trimmed);
            } else {
                JSONObject root = new JSONObject(trimmed);
                array = root.optJSONArray("providers");
                if (array == null) {
                    throw new LocalizedException(R.string.err_missing_providers);
                }
            }
        } catch (LocalizedException e) {
            throw e;
        } catch (JSONException e) {
            throw new LocalizedException(R.string.err_invalid_json, String.valueOf(e.getMessage()));
        }

        if (array.length() == 0) {
            throw new LocalizedException(R.string.err_provider_list_empty);
        }

        List<Provider> result = new ArrayList<Provider>();
        Set<String> seenNames = new HashSet<String>();
        Set<String> seenHosts = new HashSet<String>();

        for (int i = 0; i < array.length(); i++) {
            Object item;
            try {
                item = array.get(i);
            } catch (JSONException e) {
                throw new LocalizedException(R.string.err_item_invalid, i + 1);
            }
            if (!(item instanceof JSONObject)) {
                throw new LocalizedException(R.string.err_item_not_object, i + 1);
            }
            JSONObject obj = (JSONObject) item;
            String name = obj.optString("name", "").trim();
            String host = obj.optString("host", "").trim();

            if (name.isEmpty()) {
                throw new LocalizedException(R.string.err_name_empty_item, i + 1);
            }
            if (host.isEmpty()) {
                throw new LocalizedException(R.string.err_host_empty_item, name);
            }
            if (!isValidHost(host)) {
                throw new LocalizedException(R.string.err_host_invalid_named, name, host);
            }

            String nameKey = name.toLowerCase(Locale.US);
            String hostKey = host.toLowerCase(Locale.US);
            if (seenNames.contains(nameKey)) {
                throw new LocalizedException(R.string.err_duplicate_name, name);
            }
            if (seenHosts.contains(hostKey)) {
                throw new LocalizedException(R.string.err_duplicate_host, host);
            }
            seenNames.add(nameKey);
            seenHosts.add(hostKey);
            result.add(new Provider(name, host));
        }
        return result;
    }

    public static boolean isValidHost(String host) {
        if (host == null || host.isEmpty()) {
            return false;
        }
        if (host.indexOf(' ') >= 0 || host.indexOf('\t') >= 0 || host.indexOf('\n') >= 0
                || host.indexOf('/') >= 0 || host.indexOf('\\') >= 0) {
            return false;
        }
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '-' || c == '_' || c == ':';
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
