# Мини-лаунчер

[English version](README.en.md)

От создателя: йоу возможно скоро буду на 4pda и кста на 5 скачиваний делаю тг канал!!!

Домашний экран для Android без единой сторонней библиотеки. Только `android.*` из фреймворка,
поэтому APK весит ~33 КБ вместо десятков мегабайт.

<p align="center">
  <img src="docs/screenshot-home.png" width="330" alt="Главный экран">
</p>

| Поиск | Тап по часам открывает «Часы» |
|:---:|:---:|
| <img src="docs/screenshot-search.png" width="300" alt="Поиск"> | <img src="docs/screenshot-clock.png" width="300" alt="Часы"> |

<p align="center">
  <img src="docs/screenshot-tablet.png" width="300" alt="Samsung Galaxy Tab A7 Lite, Android 14">
</p>

- Пакет: `io.github.bars2282016.minilauncher`
- minSdk 23 (Android 6+), targetSdk 34
- Язык: Java 8, сборка без Gradle

## Совместимость

- **Минимум: Android 6.0** (API 23, Marshmallow).
- **Целевая версия:** Android 14 (`targetSdk 34`).
- **Проверено на телефоне: Android 11** — OnePlus Nord N10 (BE2029), реальное устройство:
  установка, домашний экран, поиск, запуск приложений, удаление через долгое нажатие,
  тап по часам.
- **Проверено на планшете: Android 14** — Samsung Galaxy Tab A7 Lite (SM-T220):
  установка, домашний экран, поиск (1–2 буквы — по названию, от 3 — ещё и по пакету),
  запуск приложений, «О приложении», диалог удаления, тап по часам, прокрутка и поворот экрана.
  Сетка подстраивается: 6 колонок в портрете, 11 в альбоме.
- На Android 6–10 код тоже рассчитан, но вживую не тестировался: всё, что появилось
  позже API 23, либо обёрнуто в проверку, либо просто игнорируется системой.
- **1.1 проверена на телефоне: Android 11** — OnePlus Nord N10 5G (BE2029): установка,
  работа как домашний экран, тёмная и светлая тема, колонки 4 → 6, часы 24 → 12,
  скрытие и возврат приложений, экспорт и импорт JSON, сохранение настроек после
  перезапуска. Разрешения: только `REQUEST_DELETE_PACKAGES` и `SET_ALARM`, `INTERNET` нет.
  Формат JSON и валидация настроек дополнительно прогнаны 34 автотестами на обычной JVM
  (`SettingsJson`, `SettingsData` не зависят от Android).

## Скриншоты

OnePlus Nord N10 (Android 11):

- [Главный экран](docs/screenshot-home.png) — часы, поиск, сетка приложений
- [Поиск](docs/screenshot-search.png) — запрос «you» оставляет только YouTube и YT Music
- [Тап по часам](docs/screenshot-clock.png) — открывается системное приложение «Часы»

Samsung Galaxy Tab A7 Lite (Android 14):

- [Главный экран](docs/screenshot-tablet.png) — часы, поиск, 6 колонок в портрете
- [Альбомная ориентация](docs/screenshot-tablet-landscape.png) — 11 колонок, сетка на всю ширину

## Ссылки

- [Скачать последнюю версию](https://github.com/Bars2282016/minilauncher/releases/latest)
- [YouTube-канал Bars Studio](https://www.youtube.com/@bars22820)
- [Telegram-канал Bars Studio](https://t.me/BarsStudio2282016)
- [Исходный код и issues](https://github.com/Bars2282016/minilauncher)

## Что умеет

- Сетка всех установленных приложений, число колонок подстраивается под ширину экрана.
- Сортировка по алфавиту с учётом правил локали: «Ё» идёт после «Е», а не перед «А».
- Поиск по названию и по имени пакета — сразу под часами. Кнопка «Домой» сбрасывает фильтр.
- Тап по иконке — запуск; долгое нажатие — «Открыть / О приложении / Скрыть / Удалить».
- Часы в шапке, обновление раз в 20 секунд. Тап по часам открывает системное приложение «Часы».
- Шестерёнка справа от часов — настройки: тема (тёмная / светлая / как в системе), число
  колонок (авто или 4–7), формат часов (24 или 12), «показывать скрытые приложения».
- Долгое нажатие → «Скрыть»: приложение пропадает из сетки, но остаётся установленным.
  Вернуть — включить «Показывать скрытые» в настройках и выбрать «Показать».
- Экспорт и импорт настроек в JSON через системный выбор файла. Без разрешений на хранилище
  и без `INTERNET`: файл создаётся там, куда его положит пользователь.
- Список обновляется сам при установке/удалении приложений — без пересканирования при каждом
  возврате на домашний экран.
- Работает как домашний экран (`CATEGORY_HOME`), поэтому Android предложит выбрать его
  вместо штатного лаунчера. Штатный лаунчер при этом не удаляется — переключиться можно в любой момент.

## Настройки и перенос

Настройки хранятся в `SharedPreferences` и применяются сразу. Экспорт пишет файл
`minilauncher-settings.json` такого вида:

```json
{
  "app": "io.github.bars2282016.minilauncher",
  "format": 1,
  "exported_at": "2026-11-14T18:40:12Z",
  "settings": {
    "columns": 5,
    "clock24": false,
    "theme": "light",
    "show_hidden": false
  },
  "hidden": [
    "com.android.chrome"
  ]
}
```

Импорт проверяет:

- `app` — чужой файл не применяется («Это файл настроек другого приложения»);
- `format` — если файл новее, настройки читаются, но пользователь получает предупреждение;
- `columns` — только `0` (авто) или 4–7, иначе авто;
- `theme` — только `dark`, `light`, `system`, иначе тёмная;
- `hidden` — только строки с корректными именами пакетов; числа, `null` и мусор отбрасываются.

Битый JSON, пустой файл и файл без блока `settings` не ломают приложение: настройки
остаются прежними, показывается сообщение об ошибке.

## Состав

```
AndroidManifest.xml                          манифест, minSdk 23, targetSdk 34
res/layout/main.xml                          часы + поиск + GridView
res/layout/settings.xml                      экран настроек
res/layout/item_app.xml                      иконка + подпись
res/drawable/ic_launcher.xml                 иконка приложения (vector)
res/drawable/ic_settings.xml                 шестерёнка (vector)
res/values/attrs.xml, styles.xml, colors.xml тема: тёмная и светлая
src/io/github/bars2282016/minilauncher/      MainActivity, SettingsActivity,
                                             AppEntry, Prefs, SettingsData, SettingsJson
docs/screenshot-home.png                     главный экран
docs/screenshot-search.png                   поиск
docs/screenshot-clock.png                    тап по часам
build.ps1                                    сборка без Gradle
CHANGELOG.md                                 история версий
```

## Требования для сборки

- JDK 17 (ищется в `C:\Program Files\Eclipse Adoptium\jdk-17*`, можно указать `-Jdk`).
- Android SDK: `platforms;android-34`, `build-tools;35.0.0` (путь задаётся через `-Sdk`).

## Сборка

Важно: `aapt2` падает на путях с кириллицей, поэтому проект нужно скопировать в путь
из латинских букв (например, `C:\ml`) и запускать скрипт оттуда.

```powershell
robocopy . C:\ml /E /XD build dist
cd C:\ml
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

Шаги внутри: `aapt2 compile` → `aapt2 link` → `javac --release 8` → `d8` → вставка
`classes.dex` в APK → `zipalign -f 4` → `apksigner` (создаёт `debug.keystore` при первом запуске).

С ключом `-Minify` вместо `d8` работает R8 в режиме сжатия: выкидывает неиспользуемый код,
но **не** переименовывает классы, поэтому стектрейсы остаются читаемыми. Это даёт около 4 КБ
(37,7 → 33,6 КБ). Дальше резать почти нечего: подпись v1 занимает ~2 КБ, а `resources.arsc`
сжимать нельзя — Android 11+ требует его несжатым.

Результат: `dist\minilauncher-debug.apk`, подписан отладочным ключом (`debug.keystore` создаётся
при первом запуске и в git не попадает).

### Release-сборка

Для публикации нужен отдельный ключ подписи (лежит вне репозитория, например
`C:\Users\<ник>\.android-keys\minilauncher-release.jks`):

```powershell
$env:MINILAUNCHER_KEYSTORE_PASS = "пароль от ключа"
powershell -File .\build.ps1 -Release -Keystore C:\Users\<ник>\.android-keys\minilauncher-release.jks `
    -VersionCode 2 -VersionName "1.0.1"
```

Результат: `dist\minilauncher-release.apk`.

Ключ и пароль храни отдельно от репозитория и не теряй: без них нельзя выпустить обновление,
которое Android поставит поверх старой версии.

Параметры: `-Sdk <путь>`, `-BuildTools <версия>`, `-Platform <android-XX>`, `-Jdk <путь>`,
`-VersionCode <N>`, `-VersionName <x.y.z>`, `-Release`, `-Minify`, `-Keystore <путь>`,
`-StorePass <пароль>`, `-KeyAlias <алиас>`.

## Установка

```powershell
adb install -r dist\minilauncher-debug.apk
adb shell cmd package set-home-activity io.github.bars2282016.minilauncher/.MainActivity
```

Вторая команда сразу делает его домашним экраном (Android 10+). Без неё система сама спросит
при нажатии «Домой».

Если `adb install` падает с пустой ошибкой, помогает отключить инкрементальную установку:

```powershell
adb install -r --no-incremental dist\minilauncher-release.apk
```

На Android 6–7 перед установкой нужно включить «Неизвестные источники» в настройках
безопасности, на Android 8+ — разрешение для конкретного приложения.

## Обновление и удаление

- Пересобрать и `adb install -r` — данные сохраняются.
- Удалить: `adb uninstall io.github.bars2282016.minilauncher`.
- Вернуть штатный лаунчер:
  ```powershell
  adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME
  adb shell cmd package set-home-activity <пакет штатного лаунчера>/.<Activity>
  ```

## Разрешения и приватность

Разрешения:

- `REQUEST_DELETE_PACKAGES` — системный диалог удаления приложения (Android 11+).
- `com.android.alarm.permission.SET_ALARM` — нужно, чтобы открыть системные «Часы» по тапу
  на часы в шапке. На части прошивок (например, OnePlus) без него `SHOW_ALARMS` падает
  с `SecurityException`. Разрешение ни на что больше не влияет: лаунчер не создаёт будильники.

Разрешения `INTERNET` нет: лаунчер не имеет доступа к сети и ничего никуда не отправляет.
Данные не собираются, аналитики нет.

## Лицензия

MIT — см. [LICENSE](LICENSE).

Автор: Bars2282016
