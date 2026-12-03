package it.cnlogo.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import java.util.ArrayList;

public class MainActivity extends Activity {
    static final int YEL = Color.rgb(255, 204, 0);
    private SharedPreferences sp;
    private Cfg c;
    private Button power, bHD, bNM;
    private TextView info;
    private SeekBar sX, sY, sSize, sOp;
    private TextView vX, vY, vSize, vOp;
    private boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = Cfg.prefs(this);
        c = Cfg.load(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Color.BLACK);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(32));
        sv.addView(root);

        TextView t = text("CN LOGO", 30, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        info = text("", 14, YEL, true);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, dp(8), 0, dp(12));
        root.addView(info);
        power = btn("ACCENDI", true);
        power.setOnClickListener(v -> toggle());
        root.addView(power, lp(dp(64)));

        // ---- logo
        root.addView(section("LOGO"));
        LinearLayout row = new LinearLayout(this);
        bHD = btn("HD", false); bNM = btn("NORMALE", false);
        bHD.setOnClickListener(v -> { c.hd = true; save(); ping("REPLAY"); styleType(); });
        bNM.setOnClickListener(v -> { c.hd = false; save(); ping("REPLAY"); styleType(); });
        row.addView(bHD, w1()); row.addView(bNM, w1());
        root.addView(row, lp(dp(48)));
        styleType();

        vX = valueLabel(); sX = slider(root, "POSIZIONE ORIZZONTALE", vX, 100, v -> { c.x = v / 100f; });
        vY = valueLabel(); sY = slider(root, "POSIZIONE VERTICALE", vY, 100, v -> { c.y = v / 100f; });
        vSize = valueLabel(); sSize = slider(root, "DIMENSIONE", vSize, 30, v -> { c.size = Math.max(2, v) / 100f; });
        vOp = valueLabel(); sOp = slider(root, "VISIBILITA'", vOp, 100, v -> { c.opacity = Math.max(10, v) / 100f; });
        LinearLayout corners = new LinearLayout(this);
        corners.addView(corner("ALTO SX", .02f, .04f), w1());
        corners.addView(corner("ALTO DX", .98f, .04f), w1());
        corners.addView(corner("BASSO SX", .02f, .96f), w1());
        corners.addView(corner("BASSO DX", .98f, .96f), w1());
        root.addView(corners, lp(dp(44)));
        Button reset = btn("RIPRISTINA (93% / 13% / 7% / 80%)", false);
        reset.setOnClickListener(v -> { c.x = .93f; c.y = .13f; c.size = .07f; c.opacity = .8f; save(); sync(); ping("UPDATE"); });
        root.addView(reset, lp(dp(44)));

        // ---- shader
        root.addView(section("SHADER LOGO"));
        Spinner sh = new Spinner(this);
        sh.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Shaders.NAMES));
        sh.setSelection(c.shader);
        sh.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (pos == c.shader) return;
                c.shader = pos; save(); ping("UPDATE");
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(sh, lp(dp(48)));
        TextView va = valueLabel();
        slider(root, "INTENSITA'", va, 100, v -> { c.amount = v / 100f; }).setProgress(Math.round(c.amount * 100));
        TextView vb = valueLabel();
        slider(root, "QUANTO SPESSO", vb, 100, v -> { c.burst = v / 100f; }).setProgress(Math.round(c.burst * 100));
        Button prova = btn("PROVA ADESSO", false);
        prova.setOnClickListener(v -> ping("GLITCH"));
        root.addView(prova, lp(dp(44)));

        // ---- animazione
        root.addView(section("ANIMAZIONE"));
        Switch intro = sw("Animazione all'apertura", c.intro, on -> { c.intro = on; save(); });
        root.addView(intro);
        Button replay = btn("RIVEDI ANIMAZIONE", false);
        replay.setOnClickListener(v -> ping("REPLAY"));
        root.addView(replay, lp(dp(44)));

        // ---- coming up next
        root.addView(section("COMING UP NEXT"));
        root.addView(sw("Mostralo all'apertura", c.nextOpen, on -> { c.nextOpen = on; save(); }));
        Spinner ev = new Spinner(this);
        String[] evN = {"Non ripetere", "Ripeti ogni 10 minuti", "Ripeti ogni 20 minuti", "Ripeti ogni 30 minuti"};
        int[] evV = {0, 10, 20, 30};
        ev.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, evN));
        for (int i = 0; i < evV.length; i++) if (evV[i] == c.nextEvery) ev.setSelection(i);
        ev.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (c.nextEvery == evV[pos]) return;
                c.nextEvery = evV[pos]; save(); ping("UPDATE");
            }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        root.addView(ev, lp(dp(48)));
        root.addView(text("Titoli (uno per riga, con orario: TITOLO | ALLE 20:30)", 12, Color.LTGRAY, false));
        EditText ed = new EditText(this);
        ed.setText(c.titles);
        ed.setTextColor(Color.WHITE);
        ed.setBackgroundColor(Color.rgb(30, 30, 30));
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        ed.setMinLines(3);
        ed.setGravity(Gravity.TOP);
        ed.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b2, int c2) { }
            public void onTextChanged(CharSequence s, int a, int b2, int c2) { }
            public void afterTextChanged(Editable s) { c.titles = s.toString(); save(); ping("UPDATE"); }
        });
        root.addView(ed, lp(ViewGroup_WRAP()));
        Button show = btn("MOSTRA ADESSO", false);
        show.setOnClickListener(v -> ping("BUMP"));
        root.addView(show, lp(dp(44)));

        setContentView(sv);
        sync();
    }

    private static int ViewGroup_WRAP() { return LinearLayout.LayoutParams.WRAP_CONTENT; }

    @Override protected void onResume() { super.onResume(); refresh(); }

    // ------------------------------------------------------------ azioni
    private void toggle() {
        if (LogoService.running) {
            startService(new Intent(this, LogoService.class).setAction("STOP"));
            power.postDelayed(this::refresh, 400);
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        startForegroundService(new Intent(this, LogoService.class).setAction("START"));
        power.postDelayed(this::refresh, 500);
    }

    private void refresh() {
        if (!Settings.canDrawOverlays(this)) { info.setText("Prima devi dare il permesso\n\"Mostra sopra altre app\""); power.setText("DAI IL PERMESSO"); }
        else if (LogoService.running) { info.setText("Logo acceso (verticale e orizzontale)"); power.setText("SPEGNI"); }
        else { info.setText("Logo spento"); power.setText("ACCENDI"); }
    }

    private void save() {
        sp.edit().putBoolean("hd", c.hd).putBoolean("intro", c.intro).putBoolean("nextOpen", c.nextOpen)
                .putFloat("x", c.x).putFloat("y", c.y).putFloat("size", c.size).putFloat("opacity", c.opacity)
                .putFloat("amount", c.amount).putFloat("burst", c.burst).putInt("shader", c.shader)
                .putInt("nextEvery", c.nextEvery).putString("titles", c.titles).apply();
    }

    private void ping(String action) {
        if (LogoService.running) startService(new Intent(this, LogoService.class).setAction(action));
    }

    private void sync() {
        busy = true;
        sX.setProgress(Math.round(c.x * 100)); sY.setProgress(Math.round(c.y * 100));
        sSize.setProgress(Math.round(c.size * 100)); sOp.setProgress(Math.round(c.opacity * 100));
        vX.setText(Math.round(c.x * 100) + "%"); vY.setText(Math.round(c.y * 100) + "%");
        vSize.setText(Math.round(c.size * 100) + "%"); vOp.setText(Math.round(c.opacity * 100) + "%");
        busy = false;
    }

    private void styleType() {
        bHD.setBackgroundColor(c.hd ? YEL : Color.WHITE);
        bNM.setBackgroundColor(c.hd ? Color.WHITE : YEL);
    }

    // ------------------------------------------------------------ pezzi di interfaccia
    private interface IntCb { void on(int v); }
    private interface BoolCb { void on(boolean b); }

    private SeekBar slider(LinearLayout root, String name, TextView value, int max, IntCb cb) {
        LinearLayout r = new LinearLayout(this);
        TextView l = text(name, 12, Color.WHITE, true);
        r.addView(l, w1());
        value.setGravity(Gravity.END);
        r.addView(value);
        r.setPadding(0, dp(12), 0, 0);
        root.addView(r);
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setProgress(max / 2);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) {
                if (busy || !user) return;
                cb.on(p);
                value.setText(p + "%");
                save();
                ping("UPDATE");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        root.addView(s);
        return s;
    }

    private Button corner(String name, float x, float y) {
        Button b = btn(name, false);
        b.setTextSize(11);
        b.setOnClickListener(v -> { c.x = x; c.y = y; save(); sync(); ping("UPDATE"); });
        return b;
    }

    private Switch sw(String label, boolean on, BoolCb cb) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(Color.WHITE);
        s.setChecked(on);
        s.setPadding(0, dp(10), 0, dp(10));
        s.setOnCheckedChangeListener((b, v) -> cb.on(v));
        return s;
    }

    private TextView section(String s) {
        TextView t = text(s, 16, YEL, true);
        t.setPadding(0, dp(26), 0, dp(4));
        return t;
    }

    private TextView valueLabel() { return text("", 12, YEL, true); }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button btn(String s, boolean yellow) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(Color.BLACK); b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundColor(yellow ? YEL : Color.WHITE);
        b.setTextSize(13);
        return b;
    }

    private LinearLayout.LayoutParams lp(int h) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, h);
        p.topMargin = dp(8);
        return p;
    }

    private LinearLayout.LayoutParams w1() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.setMargins(dp(2), 0, dp(2), 0);
        return p;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
