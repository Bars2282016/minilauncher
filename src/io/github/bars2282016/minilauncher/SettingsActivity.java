package io.github.bars2282016.minilauncher;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Настройки лаунчера: тема, колонки, часы, скрытые приложения и перенос
 * настроек в JSON через системный выбор файла (без разрешений на хранилище).
 */
public class SettingsActivity extends Activity {

    private static final int REQUEST_EXPORT = 1001;
    private static final int REQUEST_IMPORT = 1002;

    private static final int[] COLUMN_VALUES = {
            SettingsData.COLUMNS_AUTO, 4, 5, 6, 7
    };

    private Prefs settings;
    private SettingsData data;

    private Spinner columnsSpinner;
    private Spinner clockSpinner;
    private Spinner themeSpinner;
    private CheckBox showHidden;
    private TextView hiddenCount;

    private boolean initializing = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = new Prefs(this);
        data = settings.load();
        setTheme(Prefs.themeRes(this, data));
        setContentView(R.layout.settings);

        columnsSpinner = (Spinner) findViewById(R.id.columns);
        clockSpinner = (Spinner) findViewById(R.id.clock);
        themeSpinner = (Spinner) findViewById(R.id.theme);
        showHidden = (CheckBox) findViewById(R.id.show_hidden);
        hiddenCount = (TextView) findViewById(R.id.hidden_count);

        bind(columnsSpinner, new String[]{
                getString(R.string.columns_auto),
                String.valueOf(COLUMN_VALUES[1]),
                String.valueOf(COLUMN_VALUES[2]),
                String.valueOf(COLUMN_VALUES[3]),
                String.valueOf(COLUMN_VALUES[4])
        });
        bind(clockSpinner, new String[]{
                getString(R.string.clock_24),
                getString(R.string.clock_12)
        });
        bind(themeSpinner, new String[]{
                getString(R.string.theme_dark),
                getString(R.string.theme_light),
                getString(R.string.theme_system)
        });

        columnsSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (initializing) {
                    return;
                }
                data.columns = COLUMN_VALUES[position];
                settings.save(data);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        clockSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (initializing) {
                    return;
                }
                data.clock24 = position == 0;
                settings.save(data);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        themeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (initializing) {
                    return;
                }
                String theme = position == 1 ? SettingsData.THEME_LIGHT
                        : position == 2 ? SettingsData.THEME_SYSTEM
                        : SettingsData.THEME_DARK;
                if (theme.equals(data.theme)) {
                    return;
                }
                data.theme = theme;
                settings.save(data);
                recreate();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        showHidden.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (initializing) {
                    return;
                }
                data.showHidden = showHidden.isChecked();
                settings.save(data);
            }
        });

        Button export = (Button) findViewById(R.id.export);
        export.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startExport();
            }
        });

        Button importButton = (Button) findViewById(R.id.import_button);
        importButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startImport();
            }
        });

        bindValues();
        initializing = false;
    }

    private void bind(Spinner spinner, String[] labels) {
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    /** Раскладывает текущие настройки по элементам интерфейса. */
    private void bindValues() {
        initializing = true;

        int columnIndex = 0;
        for (int i = 0; i < COLUMN_VALUES.length; i++) {
            if (COLUMN_VALUES[i] == data.columns) {
                columnIndex = i;
                break;
            }
        }
        columnsSpinner.setSelection(columnIndex);
        clockSpinner.setSelection(data.clock24 ? 0 : 1);
        themeSpinner.setSelection(SettingsData.THEME_LIGHT.equals(data.theme) ? 1
                : SettingsData.THEME_SYSTEM.equals(data.theme) ? 2 : 0);
        showHidden.setChecked(data.showHidden);
        hiddenCount.setText(getString(R.string.settings_hidden_count, data.hidden.size()));

        initializing = false;
    }

    private void startExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, getString(R.string.export_title));
        try {
            startActivityForResult(intent, REQUEST_EXPORT);
        } catch (Exception ignored) {
            Toast.makeText(this, R.string.export_fail, Toast.LENGTH_SHORT).show();
        }
    }

    private void startImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // Часть файловых менеджеров отдаёт JSON как octet-stream, поэтому не сужаем до application/json.
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQUEST_IMPORT);
        } catch (Exception ignored) {
            Toast.makeText(this, R.string.import_fail, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent result) {
        super.onActivityResult(requestCode, resultCode, result);
        if (resultCode != RESULT_OK || result == null || result.getData() == null) {
            return;
        }
        Uri uri = result.getData();
        if (requestCode == REQUEST_EXPORT) {
            exportTo(uri);
        } else if (requestCode == REQUEST_IMPORT) {
            importFrom(uri);
        }
    }

    private void exportTo(Uri uri) {
        OutputStream stream = null;
        try {
            String json = SettingsJson.toJson(settings.load());
            stream = getContentResolver().openOutputStream(uri);
            if (stream == null) {
                throw new IOException("no stream");
            }
            stream.write(json.getBytes("UTF-8"));
            stream.flush();
            Toast.makeText(this, R.string.export_ok, Toast.LENGTH_SHORT).show();
        } catch (JSONException | IOException | SecurityException ignored) {
            Toast.makeText(this, R.string.export_fail, Toast.LENGTH_SHORT).show();
        } finally {
            closeQuietly(stream);
        }
    }

    private void importFrom(Uri uri) {
        InputStream stream = null;
        try {
            stream = getContentResolver().openInputStream(uri);
            if (stream == null) {
                throw new IOException("no stream");
            }
            String text = readFully(stream);
            SettingsJson.Result result = SettingsJson.fromJson(text);

            int oldTheme = Prefs.themeRes(this, data);
            settings.save(result.data);
            data = result.data;
            bindValues();

            if (result.format > SettingsJson.FORMAT) {
                Toast.makeText(this, R.string.import_newer, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, R.string.import_ok, Toast.LENGTH_SHORT).show();
            }
            // Тема могла поменяться: пересоздаём, чтобы применить цвета.
            if (oldTheme != Prefs.themeRes(this, data)) {
                recreate();
            }
        } catch (IllegalArgumentException e) {
            String message = String.valueOf(e.getMessage());
            int text = "wrong_app".equals(message) ? R.string.import_wrong_app
                    : "empty".equals(message) ? R.string.import_empty
                    : R.string.import_fail;
            Toast.makeText(this, text, Toast.LENGTH_LONG).show();
        } catch (JSONException | IOException | SecurityException ignored) {
            Toast.makeText(this, R.string.import_fail, Toast.LENGTH_LONG).show();
        } finally {
            closeQuietly(stream);
        }
    }

    private static String readFully(InputStream stream) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = stream.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return buffer.toString("UTF-8");
    }

    private static void closeQuietly(java.io.Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException ignored) {
            }
        }
    }
}

