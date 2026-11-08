package io.github.bars2282016.minilauncher;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

import java.util.Locale;

/** Одно приложение в списке лаунчера. */
final class AppEntry {

    final String label;
    final String packageName;
    final ComponentName componentName;
    final Drawable icon;

    /** Заранее посчитанные строки для поиска: не пересчитываем их на каждую букву. */
    final String labelLower;
    final String packageLower;

    AppEntry(String label, String packageName, ComponentName componentName, Drawable icon) {
        this.label = label;
        this.packageName = packageName;
        this.componentName = componentName;
        this.icon = icon;
        this.labelLower = normalize(label);
        this.packageLower = normalize(packageName);
    }

    /**
     * Приводит строку к виду, удобному для поиска: нижний регистр и «ё» → «е».
     * Locale.ROOT, а не Locale.getDefault(): в турецкой локали «I» стало бы «ı».
     */
    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }
}
