package uz.dayleft;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.ZonedDateTime;

public class MainActivity extends Activity {
    private static final int REQ_VIDEO = 1;

    private SharedPreferences sp;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateInfo();
            handler.postDelayed(this, 100);
        }
    };

    private TextView bigInfo, allInfo, status;
    private final Button[] scopeBtns = new Button[3];
    private final Button[] unitBtns = new Button[5];
    private Button btnBuiltin, btnPick, btnVideo, btnRings, btnMute;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = Prefs.get(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(36), dp(18), dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.addView(root);
        setContentView(scroll);

        root.addView(title("DayLeft"));

        root.addView(button("Установить как обои (экран + блокировка)", v -> setWallpaper()));
        status = text(13, 0xFF9AA0A6);
        root.addView(status);

        root.addView(label("Источник видео"));
        btnBuiltin = button("Встроенное", v -> {
            sp.edit().putString(Prefs.KEY_SOURCE, Prefs.SRC_BUILTIN).putString(Prefs.KEY_MODE, Prefs.MODE_VIDEO).apply();
            refresh();
        });
        btnPick = button("Своё видео…", v -> pickVideo());
        root.addView(row(btnBuiltin, btnPick));

        root.addView(label("Режим обоев"));
        btnVideo = button("Видео", v -> { sp.edit().putString(Prefs.KEY_MODE, Prefs.MODE_VIDEO).apply(); refresh(); });
        btnRings = button("Кольца", v -> { sp.edit().putString(Prefs.KEY_MODE, Prefs.MODE_RINGS).apply(); refresh(); });
        root.addView(row(btnVideo, btnRings));

        btnMute = button("", v -> {
            sp.edit().putBoolean(Prefs.KEY_MUTE, !sp.getBoolean(Prefs.KEY_MUTE, true)).apply();
            refresh();
        });
        root.addView(btnMute);

        root.addView(label("Точное время — период"));
        Button[] sr = new Button[3];
        for (int i = 0; i < 3; i++) {
            final int s = i;
            scopeBtns[i] = button(TimeInfo.SCOPES[i], v -> { sp.edit().putInt(Prefs.KEY_SCOPE, s).apply(); refresh(); });
            sr[i] = scopeBtns[i];
        }
        root.addView(row(sr));

        root.addView(label("Точное время — единицы"));
        Button[] ur = new Button[5];
        for (int i = 0; i < 5; i++) {
            final int u = i;
            unitBtns[i] = button(TimeInfo.UNITS[i], v -> { sp.edit().putInt(Prefs.KEY_UNIT, u).apply(); refresh(); });
            unitBtns[i].setTextSize(11);
            ur[i] = unitBtns[i];
        }
        root.addView(row(ur));

        bigInfo = text(22, Color.WHITE);
        bigInfo.setPadding(0, dp(18), 0, dp(10));
        root.addView(bigInfo);
        allInfo = text(14, 0xFFB5BAC0);
        root.addView(allInfo);

        root.addView(label("В режиме «Кольца» нажатие по обоям переключает единицы времени."));
        refresh();
    }

    @Override protected void onResume() { super.onResume(); handler.post(tick); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(tick); }

    private void setWallpaper() {
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        new ComponentName(this, DayLeftWallpaperService.class));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER));
        }
    }

    private void pickVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("video/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_VIDEO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VIDEO && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            sp.edit().putString(Prefs.KEY_URI, u.toString())
                    .putString(Prefs.KEY_SOURCE, Prefs.SRC_CUSTOM)
                    .putString(Prefs.KEY_MODE, Prefs.MODE_VIDEO).apply();
            refresh();
        }
    }

    private void refresh() {
        boolean video = Prefs.MODE_VIDEO.equals(sp.getString(Prefs.KEY_MODE, Prefs.MODE_VIDEO));
        boolean custom = Prefs.SRC_CUSTOM.equals(sp.getString(Prefs.KEY_SOURCE, Prefs.SRC_BUILTIN));
        boolean mute = sp.getBoolean(Prefs.KEY_MUTE, true);
        int scope = sp.getInt(Prefs.KEY_SCOPE, TimeInfo.DAY);
        int unit = sp.getInt(Prefs.KEY_UNIT, TimeInfo.U_EXACT);

        select(btnBuiltin, !custom);
        select(btnPick, custom);
        select(btnVideo, video);
        select(btnRings, !video);
        btnMute.setText(mute ? "Звук видео: выключен" : "Звук видео: включён");
        for (int i = 0; i < 3; i++) select(scopeBtns[i], i == scope);
        for (int i = 0; i < 5; i++) select(unitBtns[i], i == unit);
        status.setText("Сейчас: " + (video ? (custom ? "ваше видео" : "встроенное видео") : "кольца прогресса"));
        updateInfo();
    }

    private void updateInfo() {
        ZonedDateTime now = ZonedDateTime.now();
        int scope = sp.getInt(Prefs.KEY_SCOPE, TimeInfo.DAY);
        int unit = sp.getInt(Prefs.KEY_UNIT, TimeInfo.U_EXACT);
        bigInfo.setText(TimeInfo.SCOPES[scope] + ": осталось\n"
                + TimeInfo.remaining(scope, unit, now) + "\nПрошло "
                + TimeInfo.percent(TimeInfo.fraction(scope, now), 5));
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s < 3; s++) {
            sb.append(TimeInfo.SCOPES[s]).append(": ")
              .append(TimeInfo.percent(TimeInfo.fraction(s, now), 3)).append("  ·  ")
              .append(TimeInfo.remaining(s, unit, now)).append('\n');
        }
        allInfo.setText(sb.toString().trim());
    }

    // ---- tiny UI helpers ----
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView title(String s) {
        TextView t = text(28, Color.WHITE);
        t.setPadding(0, 0, 0, dp(12));
        t.setText(s);
        return t;
    }

    private TextView label(String s) {
        TextView t = text(13, 0xFF9AA0A6);
        t.setPadding(0, dp(16), 0, dp(4));
        t.setText(s);
        return t;
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout row(Button... bs) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (Button b : bs) {
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            r.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return r;
    }

    private void select(Button b, boolean on) { b.setAlpha(on ? 1f : 0.45f); }
}
