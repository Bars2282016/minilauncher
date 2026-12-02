package io.github.bars2282016.minilauncher;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Чтение и запись настроек в JSON.
 * <p>
 * Без Android-зависимостей: только {@code org.json}, который есть и в android.jar,
 * и в обычной JVM (если подключить json.jar). Благодаря этому формат можно
 * проверить на компьютере, не собирая APK и не подключая телефон.
 */
final class SettingsJson {

    static final String APP_ID = "io.github.bars2282016.minilauncher";
    static final int FORMAT = 1;

    private SettingsJson() {
    }

    /** Результат разбора: настройки плюс версия формата из файла. */
    static final class Result {
        final SettingsData data;
        final int format;

        Result(SettingsData data, int format) {
            this.data = data;
            this.format = format;
        }
    }

    static String toJson(SettingsData data) throws JSONException {
        JSONObject settings = new JSONObject();
        settings.put("columns", SettingsData.clampColumns(data.columns));
        settings.put("clock24", data.clock24);
        settings.put("theme", SettingsData.safeTheme(data.theme));
        settings.put("show_hidden", data.showHidden);

        JSONArray hidden = new JSONArray();
        for (String pkg : data.hidden) {
            if (isValidPackage(pkg)) {
                hidden.put(pkg);
            }
        }

        JSONObject root = new JSONObject();
        root.put("app", APP_ID);
        root.put("format", FORMAT);
        root.put("exported_at", timestamp());
        root.put("settings", settings);
        root.put("hidden", hidden);
        return root.toString(2);
    }

    /**
     * @throws JSONException             файл не JSON или структура не та
     * @throws IllegalArgumentException  файл от другого приложения или без версии формата
     */
    static Result fromJson(String text) throws JSONException {
        if (text == null || text.trim().length() == 0) {
            throw new IllegalArgumentException("empty");
        }
        JSONObject root = new JSONObject(text);

        String app = root.optString("app", "");
        if (!APP_ID.equals(app)) {
            throw new IllegalArgumentException("wrong_app");
        }

        int format = root.optInt("format", 0);
        if (format < 1) {
            throw new IllegalArgumentException("bad_format");
        }

        SettingsData data = new SettingsData();

        JSONObject settings = root.optJSONObject("settings");
        if (settings != null) {
            data.columns = SettingsData.clampColumns(settings.optInt("columns", SettingsData.COLUMNS_AUTO));
            data.clock24 = settings.optBoolean("clock24", true);
            data.theme = SettingsData.safeTheme(settings.optString("theme", SettingsData.THEME_DARK));
            data.showHidden = settings.optBoolean("show_hidden", false);
        }

        JSONArray hidden = root.optJSONArray("hidden");
        if (hidden != null) {
            for (int i = 0; i < hidden.length(); i++) {
                // optString превратил бы число или null в "42"/"null" — берём только настоящие строки.
                Object value = hidden.opt(i);
                if (value instanceof String && isValidPackage((String) value)) {
                    data.hidden.add((String) value);
                }
            }
        }

        return new Result(data, format);
    }

    /** Имя пакета: латиница, цифры, подчёркивания и точка; без пустых сегментов. */
    static boolean isValidPackage(String pkg) {
        if (pkg == null || pkg.length() == 0 || pkg.length() > 255) {
            return false;
        }
        boolean hasDot = false;
        boolean segmentEmpty = true;
        for (int i = 0; i < pkg.length(); i++) {
            char c = pkg.charAt(i);
            if (c == '.') {
                if (segmentEmpty) {
                    return false;
                }
                segmentEmpty = true;
                hasDot = true;
                continue;
            }
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '_';
            if (!ok) {
                return false;
            }
            segmentEmpty = false;
        }
        return hasDot && !segmentEmpty;
    }

    private static String timestamp() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }
}
