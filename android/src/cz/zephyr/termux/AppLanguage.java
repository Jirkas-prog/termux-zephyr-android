package cz.zephyr.termux;

import android.content.Context;
import android.content.res.Configuration;
import java.io.IOException;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** App-only locale; protocol messages and user data are never translated. */
final class AppLanguage {
    static String code(Context context) {
        String fallback = context.getResources().getConfiguration().getLocales().get(0).getLanguage();
        String saved = context.getSharedPreferences("bridge", 0).getString("language", fallback);
        return "cs".equals(saved) ? "cs" : "en";
    }

    static String text(Context context, int id, Object... args) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(code(context)));
        return context.createConfigurationContext(config).getString(id, args);
    }

    // Resource names survive rebuilding the APK; numeric resource IDs need not.
    static JSONObject message(Context context, int id, Object... args) {
        try {
            return new JSONObject().put("key", context.getResources().getResourceEntryName(id))
                .put("args", new JSONArray(args));
        } catch (Exception error) { throw new IllegalArgumentException(error); }
    }

    static JSONObject error(Context context, Exception error) {
        if (error instanceof Updates.Failure) {
            Updates.Failure failure = (Updates.Failure) error;
            return message(context, failure.messageId, failure.args);
        }
        if (error instanceof IOException) return message(context, R.string.network_error);
        return message(context, R.string.unexpected_error,
            error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage());
    }

    static String render(Context context, JSONObject record) throws Exception {
        int id = context.getResources().getIdentifier(record.getString("key"), "string", context.getPackageName());
        JSONArray values = record.getJSONArray("args");
        Object[] args = new Object[values.length()];
        for (int i = 0; i < args.length; i++) {
            Object value = values.get(i);
            args[i] = value instanceof JSONObject ? render(context, (JSONObject) value) : value;
        }
        return text(context, id, args);
    }

    static String notice(Context context) {
        try {
            String saved = context.getSharedPreferences("bridge", 0).getString("notice_record", "");
            if (!saved.isEmpty()) return render(context, new JSONObject(saved));
        } catch (Exception ignored) { /* Stale UI notices are not user data. */ }
        return text(context, R.string.first_run);
    }
}
