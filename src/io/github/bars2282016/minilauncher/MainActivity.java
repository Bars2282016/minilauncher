package io.github.bars2282016.minilauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Минимальный домашний экран: часы, поиск, сетка приложений.
 * Никаких сторонних библиотек — только фреймворк, поэтому APK крошечный.
 */
public class MainActivity extends Activity {

    /** С какой длины запроса начинаем искать ещё и по имени пакета. */
    private static final int PACKAGE_SEARCH_MIN_LENGTH = 3;

    private static final long MINUTE_MS = 60000L;

    private GridView grid;
    private EditText search;
    private TextView clockView;
    private TextView emptyView;

    private Prefs settings;
    private SettingsData data = new SettingsData();
    private int appliedThemeRes;

    private final List<AppEntry> allApps = new ArrayList<AppEntry>();
    private final List<AppEntry> visibleApps = new ArrayList<AppEntry>();
    private AppAdapter adapter;
    private String lastFilter = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    // Пересоздаётся в applyClockFormat(): для 12-часового формата нужна английская
    // локаль, иначе русская система покажет «3:05 ДП» вместо «3:05 AM».
    private SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private boolean receiverRegistered = false;
    private boolean scanning = false;
    private boolean rescanQueued = false;

    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            scheduleClockTick();
        }
    };

    private final BroadcastReceiver packagesReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            // ADDED, REMOVED, CHANGED и REPLACED (обновление приложения) меняют список.
            // Повторные вызовы схлопнутся в один скан благодаря rescanQueued.
            loadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        settings = new Prefs(this);
        data = settings.load();
        appliedThemeRes = Prefs.themeRes(this, data);
        setTheme(appliedThemeRes);

        setContentView(R.layout.main);

        grid = (GridView) findViewById(R.id.grid);
        search = (EditText) findViewById(R.id.search);
        clockView = (TextView) findViewById(R.id.clock);
        emptyView = (TextView) findViewById(R.id.empty);

        adapter = new AppAdapter();
        grid.setAdapter(adapter);

        applyGridColumns();
        applyClockFormat();

        View settingsButton = findViewById(R.id.settings);
        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        clockView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openClock();
            }
        });

        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < visibleApps.size()) {
                    launch(visibleApps.get(position));
                }
            }
        });

        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < visibleApps.size()) {
                    showAppMenu(visibleApps.get(position));
                    return true;
                }
                return false;
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter(s == null ? "" : s.toString());
            }
        });

        // «Поиск» на клавиатуре просто убирает её, не закрывая лаунчер.
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    hideKeyboard();
                    return true;
                }
                return false;
            }
        });

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        registerReceiver(packagesReceiver, filter);
        receiverRegistered = true;

        updateClock();
        loadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();

        // Возвращаемся из настроек: применяем то, что могло измениться.
        SettingsData fresh = settings.load();
        if (Prefs.themeRes(this, fresh) != appliedThemeRes) {
            recreate();
            return;
        }
        boolean clockChanged = fresh.clock24 != data.clock24;
        boolean columnsChanged = fresh.columns != data.columns;
        boolean hiddenChanged = !fresh.hidden.equals(data.hidden) || fresh.showHidden != data.showHidden;
        data = fresh;
        if (columnsChanged) {
            applyGridColumns();
        }
        if (clockChanged) {
            applyClockFormat();
            updateClock();
        }
        if (hiddenChanged) {
            applyFilter(search.getText().toString());
        }

        handler.removeCallbacks(clockTick);
        updateClock();
        scheduleClockTick();
        // Возврат с другого приложения не должен оставлять клавиатуру на домашнем экране:
        // при пустом поиске снимаем фокус и прячем IME.
        if (search.getText().length() == 0) {
            search.clearFocus();
            hideKeyboard();
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // uiMode перечислен в configChanges, поэтому активность не пересоздаётся сама.
        // Если тема «как в системе» — перекрашиваем вручную.
        if (SettingsData.THEME_SYSTEM.equals(data.theme)
                && Prefs.themeRes(this, data) != appliedThemeRes) {
            recreate();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(clockTick);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (receiverRegistered) {
            unregisterReceiver(packagesReceiver);
            receiverRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Повторное «Домой» на уже открытом лаунчере: показываем полный список.
        if (search.getText().length() > 0) {
            search.setText("");
            hideKeyboard();
        }
    }

    @Override
    public void onBackPressed() {
        if (search.getText().length() > 0) {
            search.setText("");
            hideKeyboard();
            return;
        }
        hideKeyboard();
        // На домашнем экране «назад» ничего не делает.
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && search.getWindowToken() != null) {
            imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        }
    }

    private void updateClock() {
        if (clockView != null) {
            clockView.setText(clockFormat.format(new Date()));
        }
    }

    /** Колонки: либо автоматически по ширине экрана, либо фиксированное число из настроек. */
    private void applyGridColumns() {
        if (data.columns >= SettingsData.COLUMNS_MIN) {
            grid.setNumColumns(data.columns);
        } else {
            grid.setNumColumns(GridView.AUTO_FIT);
        }
    }

    private void applyClockFormat() {
        // 24 часа — локаль системы, 12 часов — английская: AM/PM понятнее, чем «ДП/ПП».
        clockFormat = new SimpleDateFormat(
                data.clock24 ? "HH:mm" : "h:mm a",
                data.clock24 ? Locale.getDefault() : Locale.ENGLISH);
    }

    /**
     * Будит часы ровно на границе минуты, а не раз в 20 секунд:
     * и время не отстаёт, и батарею не тратит зря.
     */
    private void scheduleClockTick() {
        handler.removeCallbacks(clockTick);
        long now = System.currentTimeMillis();
        long delay = MINUTE_MS - (now % MINUTE_MS);
        handler.postDelayed(clockTick, delay + 50L);
    }

    /**
     * Перечитывает список в фоне. Одновременно работает только один скан:
     * повторный вызов ставит задачу в очередь, а не запускает второй поток.
     */
    private void loadApps() {
        if (scanning) {
            rescanQueued = true;
            return;
        }
        scanning = true;

        new Thread(new Runnable() {
            @Override
            public void run() {
                List<AppEntry> loaded = null;
                try {
                    loaded = queryApps();
                } catch (Throwable ignored) {
                    // Ниже сообщим пользователю, что список прочитать не удалось.
                }
                final List<AppEntry> result = loaded;

                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        scanning = false;
                        // Пока шёл скан, экран могли закрыть: не трогаем уже мёртвую активити.
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (result != null) {
                            allApps.clear();
                            allApps.addAll(result);
                            pruneHiddenApps();
                            applyFilter(search.getText().toString());
                        } else {
                            Toast.makeText(MainActivity.this, R.string.cannot_load, Toast.LENGTH_SHORT).show();
                        }
                        if (rescanQueued) {
                            rescanQueued = false;
                            loadApps();
                        }
                    }
                });
            }
        }, "app-scan").start();
    }

    private List<AppEntry> queryApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
        List<AppEntry> result = new ArrayList<AppEntry>(resolved.size());
        String self = getPackageName();

        for (int i = 0; i < resolved.size(); i++) {
            ResolveInfo info = resolved.get(i);
            if (info == null || info.activityInfo == null) {
                continue;
            }
            String pkg = info.activityInfo.packageName;
            if (pkg == null || self.equals(pkg)) {
                continue;
            }
            try {
                CharSequence rawLabel = info.loadLabel(pm);
                String label = rawLabel == null ? pkg : rawLabel.toString().trim();
                if (label.length() == 0) {
                    label = pkg;
                }
                ComponentName component = new ComponentName(pkg, info.activityInfo.name);
                result.add(new AppEntry(label, pkg, component, info.loadIcon(pm)));
            } catch (Throwable ignored) {
                // Битый пакет или иконка: пропускаем только его, остальные остаются.
            }
        }

        // Сортировка по правилам русской локали: «Ё» идёт после «Е», а не перед «А».
        final Collator collator = Collator.getInstance(new Locale("ru", "RU"));
        Collections.sort(result, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry left, AppEntry right) {
                int byLabel = collator.compare(left.label, right.label);
                if (byLabel != 0) {
                    return byLabel;
                }
                return left.packageName.compareToIgnoreCase(right.packageName);
            }
        });
        return result;
    }

    /**
     * Убирает из скрытых пакеты, которых больше нет на телефоне.
     * Иначе счётчик в настройках врёт: приложение удалили, а запись осталась.
     */
    private void pruneHiddenApps() {
        Set<String> installed = new HashSet<String>(allApps.size());
        for (int i = 0; i < allApps.size(); i++) {
            installed.add(allApps.get(i).packageName);
        }
        boolean changed = false;
        for (String pkg : new ArrayList<String>(data.hidden)) {
            if (!installed.contains(pkg)) {
                data.hidden.remove(pkg);
                changed = true;
            }
        }
        if (changed) {
            settings.save(data);
        }
    }

    private void applyFilter(String query) {
        // Locale.ROOT, а не Locale.getDefault(): иначе в турецкой локали
        // «I» превращается в «ı» и поиск по латинице перестаёт работать.
        // «ё» и «е» считаем одной буквой — так ищут по-русски.
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
        // На 1–2 буквах ищем только по названию. Иначе «r» найдётся в имени
        // пакета почти у каждого приложения и список вообще не сузится.
        boolean searchPackage = needle.length() >= PACKAGE_SEARCH_MIN_LENGTH;
        visibleApps.clear();
        for (int i = 0; i < allApps.size(); i++) {
            AppEntry entry = allApps.get(i);
            if (!data.showHidden && data.hidden.contains(entry.packageName)) {
                continue;
            }
            if (needle.length() == 0
                    || entry.labelLower.contains(needle)
                    || (searchPackage && entry.packageLower.contains(needle))) {
                visibleApps.add(entry);
            }
        }
        // Новый запрос — показываем результаты с начала, а не с середины списка.
        boolean filterChanged = !needle.equals(lastFilter);
        lastFilter = needle;
        adapter.notifyDataSetChanged();
        if (filterChanged) {
            grid.setSelection(0);
        }
        if (visibleApps.isEmpty()) {
            emptyView.setText(allApps.isEmpty() ? R.string.empty_all : R.string.empty_filter);
            emptyView.setVisibility(View.VISIBLE);
        } else {
            emptyView.setVisibility(View.GONE);
        }
    }

    private void openClock() {
        Intent showAlarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        showAlarms.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (showAlarms.resolveActivity(getPackageManager()) != null) {
            try {
                startActivity(showAlarms);
                return;
            } catch (SecurityException ignored) {
                // Some vendor clock apps demand SET_ALARM even for SHOW_ALARMS.
            } catch (ActivityNotFoundException ignored) {
                // Пробуем следующий вариант.
            }
        }

        Intent setAlarm = new Intent(AlarmClock.ACTION_SET_ALARM);
        setAlarm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(setAlarm);
        } catch (SecurityException ignored) {
            Toast.makeText(this, R.string.cannot_open_clock, Toast.LENGTH_SHORT).show();
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, R.string.cannot_open_clock, Toast.LENGTH_SHORT).show();
        }
    }

    private void launch(AppEntry entry) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setComponent(entry.componentName);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException first) {
            Intent fallback = getPackageManager().getLaunchIntentForPackage(entry.packageName);
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    startActivity(fallback);
                    return;
                } catch (ActivityNotFoundException | SecurityException ignored) {
                    // ниже покажем сообщение
                }
            }
            Toast.makeText(this, R.string.cannot_launch, Toast.LENGTH_SHORT).show();
        }
    }

    private void showAppMenu(final AppEntry entry) {
        final boolean hidden = settings.isHidden(entry.packageName);
        String[] items = new String[]{
                getString(R.string.action_open),
                getString(R.string.action_info),
                getString(hidden ? R.string.action_unhide : R.string.action_hide),
                getString(R.string.action_uninstall)
        };
        new AlertDialog.Builder(this)
                .setTitle(entry.label)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            launch(entry);
                        } else if (which == 1) {
                            openAppInfo(entry.packageName);
                        } else if (which == 2) {
                            settings.setHidden(entry.packageName, !hidden);
                            data = settings.load();
                            applyFilter(search.getText().toString());
                        } else {
                            uninstall(entry.packageName);
                        }
                    }
                })
                .show();
    }

    private void openAppInfo(String packageName) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", packageName, null));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException ignored) {
            Toast.makeText(this, R.string.cannot_launch, Toast.LENGTH_SHORT).show();
        }
    }

    private void uninstall(String packageName) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException ignored) {
            Toast.makeText(this, R.string.cannot_uninstall, Toast.LENGTH_SHORT).show();
        }
    }

    private static final class ViewHolder {
        ImageView icon;
        TextView label;
    }

    private final class AppAdapter extends BaseAdapter {

        private final LayoutInflater inflater = LayoutInflater.from(MainActivity.this);

        @Override
        public int getCount() {
            return visibleApps.size();
        }

        @Override
        public Object getItem(int position) {
            return visibleApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View view = convertView;
            ViewHolder holder;
            if (view == null) {
                view = inflater.inflate(R.layout.item_app, parent, false);
                holder = new ViewHolder();
                holder.icon = (ImageView) view.findViewById(R.id.item_icon);
                holder.label = (TextView) view.findViewById(R.id.item_label);
                view.setTag(holder);
            } else {
                holder = (ViewHolder) view.getTag();
            }
            AppEntry entry = visibleApps.get(position);
            holder.icon.setImageDrawable(entry.icon);
            holder.label.setText(entry.label);
            return view;
        }
    }
}

