package io.github.bars2282016.minilauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import java.util.HashSet;
import java.util.Set;

/** Хранилище настроек поверх SharedPreferences — ничего, кроме фреймворка. */
final class Prefs {

    private static final String PREFS = "minilauncher";

    private static final String KEY_COLUMNS = "columns";
    private static final String KEY_CLOCK24 = "clock24";
    private static final String KEY_THEME = "theme";
    private static final String KEY_SHOW_HIDDEN = "show_hidden";
    private static final String KEY_HIDDEN = "hidden";

    private final SharedPreferences prefs;

    Prefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    SettingsData load() {
        SettingsData data = new SettingsData();
        data.columns = SettingsData.clampColumns(prefs.getInt(KEY_COLUMNS, SettingsData.COLUMNS_AUTO));
        data.clock24 = prefs.getBoolean(KEY_CLOCK24, true);
        data.theme = SettingsData.safeTheme(prefs.getString(KEY_THEME, SettingsData.THEME_DARK));
        data.showHidden = prefs.getBoolean(KEY_SHOW_HIDDEN, false);
        Set<String> hidden = prefs.getStringSet(KEY_HIDDEN, null);
        if (hidden != null) {
            for (String pkg : hidden) {
                if (SettingsJson.isValidPackage(pkg)) {
                    data.hidden.add(pkg);
                }
            }
        }
        return data;
    }

    void save(SettingsData data) {
        // getStringSet возвращает живую ссылку: копируем, иначе Android ругается.
        Set<String> hidden = new HashSet<String>(data.hidden);
        prefs.edit()
                .putInt(KEY_COLUMNS, SettingsData.clampColumns(data.columns))
                .putBoolean(KEY_CLOCK24, data.clock24)
                .putString(KEY_THEME, SettingsData.safeTheme(data.theme))
                .putBoolean(KEY_SHOW_HIDDEN, data.showHidden)
                .putStringSet(KEY_HIDDEN, hidden)
                .apply();
    }

    boolean isHidden(String packageName) {
        Set<String> hidden = prefs.getStringSet(KEY_HIDDEN, null);
        return hidden != null && hidden.contains(packageName);
    }

    void setHidden(String packageName, boolean hidden) {
        Set<String> current = prefs.getStringSet(KEY_HIDDEN, null);
        Set<String> copy = current == null ? new HashSet<String>() : new HashSet<String>(current);
        if (hidden) {
            copy.add(packageName);
        } else {
            copy.remove(packageName);
        }
        prefs.edit().putStringSet(KEY_HIDDEN, copy).apply();
    }

    /** Тёмная или светлая тема — с учётом режима «как в системе». */
    static int themeRes(Context context, SettingsData data) {
        boolean night;
        if (SettingsData.THEME_LIGHT.equals(data.theme)) {
            night = false;
        } else if (SettingsData.THEME_DARK.equals(data.theme)) {
            night = true;
        } else {
            int mode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            night = mode == Configuration.UI_MODE_NIGHT_YES;
        }
        return night ? R.style.Theme_Mini : R.style.Theme_Mini_Light;
    }
}

