package io.github.bars2282016.minilauncher;

import java.util.Set;
import java.util.TreeSet;

/**
 * Снимок настроек: то, что уходит в JSON и приходит обратно.
 * <p>
 * Класс намеренно не зависит от Android — его можно скомпилировать и прогнать
 * на обычной JVM, чтобы проверить экспорт/импорт без телефона.
 */
final class SettingsData {

    /** 0 — колонки считаются автоматически по ширине экрана. */
    static final int COLUMNS_AUTO = 0;
    static final int COLUMNS_MIN = 4;
    static final int COLUMNS_MAX = 7;

    static final String THEME_DARK = "dark";
    static final String THEME_LIGHT = "light";
    static final String THEME_SYSTEM = "system";

    int columns = COLUMNS_AUTO;
    boolean clock24 = true;
    String theme = THEME_DARK;
    boolean showHidden = false;
    final Set<String> hidden = new TreeSet<String>();

    SettingsData copy() {
        SettingsData other = new SettingsData();
        other.columns = columns;
        other.clock24 = clock24;
        other.theme = theme;
        other.showHidden = showHidden;
        other.hidden.addAll(hidden);
        return other;
    }

    static boolean isValidColumns(int value) {
        return value == COLUMNS_AUTO || (value >= COLUMNS_MIN && value <= COLUMNS_MAX);
    }

    static boolean isValidTheme(String value) {
        return THEME_DARK.equals(value) || THEME_LIGHT.equals(value) || THEME_SYSTEM.equals(value);
    }

    static int clampColumns(int value) {
        return isValidColumns(value) ? value : COLUMNS_AUTO;
    }

    static String safeTheme(String value) {
        return isValidTheme(value) ? value : THEME_DARK;
    }
}
