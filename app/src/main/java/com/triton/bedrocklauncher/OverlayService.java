package com.triton.bedrocklauncher;

import android.app.*;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.util.HashSet;
import java.util.Set;

public class OverlayService extends Service {

    private WindowManager wm;
    private LinearLayout panel;
    private boolean shieldActive = false;
    private boolean clickerActive = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannel ch = new NotificationChannel("triton_ov", "Triton Overlay", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        Notification n = new Notification.Builder(this, "triton_ov")
                .setContentTitle("Triton Bedrock Overlay")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .build();
        startForeground(101, n);

        SharedPreferences prefs = getSharedPreferences("triton_prefs", MODE_PRIVATE);
        int accent = Color.parseColor(prefs.getString("accent_hex", "#00E5FF"));
        float alpha = prefs.getInt("overlay_alpha", 85) / 100f;

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Color.parseColor("#CC0A0E17"));
        panel.setAlpha(alpha);
        panel.setPadding(16, 16, 16, 16);

        TextView header = new TextView(this);
        header.setText("TRITON");
        header.setTextColor(accent);
        header.setTextSize(12);
        panel.addView(header);

        addOverlayBtn("ЩИТ", accent, v -> {
            shieldActive = !shieldActive;
            if (MacroAccessibilityService.instance != null) {
                MacroAccessibilityService.instance.performTap(260, 820, shieldActive ? 2500 : 100);
            }
            Toast.makeText(this, shieldActive ? "Щит поднят" : "Щит опущен", Toast.LENGTH_SHORT).show();
        });

        addOverlayBtn("КЛИКЕР", Color.parseColor("#1E293B"), v -> {
            clickerActive = !clickerActive;
            if (clickerActive) startClicker();
            Toast.makeText(this, clickerActive ? "Кликер ВКЛ" : "Кликер ВЫКЛ", Toast.LENGTH_SHORT).show();
        });

        Set<String> custom = prefs.getStringSet("custom_buttons", new HashSet<>());
        for (String item : custom) {
            String[] parts = item.split("\\|");
            if (parts.length == 2) {
                addOverlayBtn(parts[0], accent, v -> {
                    if (MacroAccessibilityService.instance != null) {
                        MacroAccessibilityService.instance.performTap(540, 540, 120);
                    }
                });
            }
        }

        addOverlayBtn("ЗАКРЫТЬ", Color.parseColor("#7F1D1D"), v -> stopSelf());

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 40;
        params.y = 200;

        header.setOnTouchListener(new View.OnTouchListener() {
            int initX, initY;
            float touchX, touchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    initX = params.x; initY = params.y;
                    touchX = event.getRawX(); touchY = event.getRawY();
                    return true;
                } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    params.x = initX + (int) (event.getRawX() - touchX);
                    params.y = initY + (int) (event.getRawY() - touchY);
                    wm.updateViewLayout(panel, params);
                    return true;
                }
                return false;
            }
        });

        wm.addView(panel, params);
    }

    private void addOverlayBtn(String text, int bgColor, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(bgColor);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(220, 84);
        lp.setMargins(0, 6, 0, 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(listener);
        panel.addView(b);
    }

    private void startClicker() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!clickerActive) return;
                if (MacroAccessibilityService.instance != null) {
                    MacroAccessibilityService.instance.performTap(900, 540, 40);
                }
                handler.postDelayed(this, 85);
            }
        }, 85);
    }

    @Override
    public void onDestroy() {
        clickerActive = false;
        if (panel != null) wm.removeView(panel);
        super.onDestroy();
    }
}
