package com.triton.bedrocklauncher;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.documentfile.provider.DocumentFile;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private int accentColor = Color.parseColor("#00E5FF");
    private final ArrayList<Uri> addonUris = new ArrayList<>();
    private TextView tvTitle, tvAddonList, tvOverlayButtons;
    private Button btnPlay, btnImportAddons;

    private final ActivityResultLauncher<Intent> pickSafFolder = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getData() != null && result.getData().getData() != null) {
                    Uri treeUri = result.getData().getData();
                    getContentResolver().takePersistableUriPermission(treeUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    prefs.edit().putString("mc_dir_uri", treeUri.toString()).apply();
                    applyFpsBoost(treeUri);
                }
            });

    private final ActivityResultLauncher<String[]> pickAddons = registerForActivityResult(
            new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    addonUris.addAll(uris);
                    tvAddonList.setText("Выбрано аддонов в сборке: " + addonUris.size());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("triton_prefs", MODE_PRIVATE);

        tvTitle = findViewById(R.id.tvTitle);
        tvAddonList = findViewById(R.id.tvAddonList);
        tvOverlayButtons = findViewById(R.id.tvOverlayButtons);
        btnPlay = findViewById(R.id.btnPlay);
        btnImportAddons = findViewById(R.id.btnImportAddons);
        Button btnOptimize = findViewById(R.id.btnOptimize);
        Button btnAddAddon = findViewById(R.id.btnAddAddon);
        Button btnCreateOverlayBtn = findViewById(R.id.btnCreateOverlayBtn);
        Button btnPermissions = findViewById(R.id.btnPermissions);
        EditText etBtnName = findViewById(R.id.etBtnName);
        Spinner spBtnAction = findViewById(R.id.spBtnAction);
        SeekBar seekAlpha = findViewById(R.id.seekAlpha);

        String[] actions = {"Щит (Удержание)", "Щит (Переключатель)", "Автокликер 12 CPS", "Таймер", "Переложить щит во 2-ю руку"};
        spBtnAction.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, actions));

        findViewById(R.id.btnColorCyan).setOnClickListener(v -> updateTheme("#00E5FF"));
        findViewById(R.id.btnColorPurple).setOnClickListener(v -> updateTheme("#BB86FC"));
        findViewById(R.id.btnColorGreen).setOnClickListener(v -> updateTheme("#00E676"));

        seekAlpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                prefs.edit().putInt("overlay_alpha", Math.max(25, progress)).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnPermissions.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } else {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                Toast.makeText(this, "Включите Triton Bedrock в спец. возможностях", Toast.LENGTH_LONG).show();
            }
        });

        btnOptimize.setOnClickListener(v -> {
            String savedUri = prefs.getString("mc_dir_uri", null);
            if (savedUri == null) {
                Toast.makeText(this, "Выберите папку com.mojang.minecraftpe", Toast.LENGTH_LONG).show();
                pickSafFolder.launch(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE));
            } else {
                applyFpsBoost(Uri.parse(savedUri));
            }
        });

        btnAddAddon.setOnClickListener(v -> pickAddons.launch(new String[]{"*/*"}));

        btnImportAddons.setOnClickListener(v -> {
            if (addonUris.isEmpty()) {
                Toast.makeText(this, "Сначала добавьте .mcpack или .mcaddon", Toast.LENGTH_SHORT).show();
                return;
            }
            for (Uri uri : addonUris) {
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri, "application/octet-stream");
                intent.setPackage("com.mojang.minecraftpe");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(this, "Не удалось открыть Minecraft", Toast.LENGTH_SHORT).show();
                }
            }
        });

        btnCreateOverlayBtn.setOnClickListener(v -> {
            String name = etBtnName.getText().toString().trim();
            if (name.isEmpty()) name = "Кнопка";
            String action = spBtnAction.getSelectedItem().toString();
            Set<String> list = new HashSet<>(prefs.getStringSet("custom_buttons", new HashSet<>()));
            list.add(name + "|" + action);
            prefs.edit().putStringSet("custom_buttons", list).apply();
            etBtnName.setText("");
            tvOverlayButtons.setText("Добавлена кнопка: " + name + " (" + action + ")");
        });

        btnPlay.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Сначала выдайте разрешение на оверлей!", Toast.LENGTH_SHORT).show();
                return;
            }
            startForegroundService(new Intent(this, OverlayService.class));
            Intent mc = getPackageManager().getLaunchIntentForPackage("com.mojang.minecraftpe");
            if (mc != null) startActivity(mc);
            else Toast.makeText(this, "Minecraft Bedrock не найден, оверлей запущен!", Toast.LENGTH_SHORT).show();
        });
    }

    private void updateTheme(String hex) {
        accentColor = Color.parseColor(hex);
        prefs.edit().putString("accent_hex", hex).apply();
        tvTitle.setTextColor(accentColor);
        btnPlay.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accentColor));
        btnImportAddons.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accentColor));
    }

    private void applyFpsBoost(Uri treeUri) {
        try {
            DocumentFile dir = DocumentFile.fromTreeUri(this, treeUri);
            if (dir == null) return;
            DocumentFile opt = dir.findFile("options.txt");
            if (opt == null) opt = dir.createFile("text/plain", "options.txt");
            if (opt != null) {
                OutputStream os = getContentResolver().openOutputStream(opt.getUri(), "wa");
                String fpsConfig = "\ngfx_viewdistance:96\ngfx_fancygraphics:0\ngfx_fancyskies:0\ngfx_smoothlighting:0\ngfx_renderclouds:0\ngfx_particleviewdistance:16\n";
                if (os != null) {
                    os.write(fpsConfig.getBytes());
                    os.close();
                }
            }
            Toast.makeText(this, "FPS-оптимизация Triton применена!", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Ошибка доступа к папке игры", Toast.LENGTH_SHORT).show();
        }
    }
}
