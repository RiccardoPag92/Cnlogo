package it.cnlogo.app;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;

import java.nio.ByteBuffer;
import java.util.Random;

/** Logo CN sopra tutto (HD o normale), animato all'apertura, con shader e "Coming up next".
 *  Posizione e dimensione si ricalcolano quando giri il telefono (verticale / orizzontale). */
public class LogoService extends Service {
    static boolean running = false;
    static final int FPS = 25;
    static final int HD_N = 31, HD_COLS = 8, HD_W = 480, HD_H = 193;
    static final int NM_N = 15, NM_COLS = 5, NM_W = 480, NM_H = 240;

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private Cfg c;
    private Bitmap atlasHD, atlasNM;
    private Bitmap[] nmFull;           // frame del logo normale, grandezza originale (per il "coming up next")
    private Typeface tf;
    private ImageView logo;
    private WindowManager.LayoutParams logoLp;
    private Bitmap[] disp = new Bitmap[0];
    private int dw, dh, lx, ly, scrW, scrH;
    private boolean playing, openBump = true;
    private long playT0;

    // shader
    private byte[] glBase; private int glW, glH, pad;
    private Bitmap glOut;
    private boolean glActive, glClean;
    private long glUntil;
    private final long glStart = SystemClock.uptimeMillis();
    private final Random rnd = new Random();

    // coming up next
    private BumpView bump; private WindowManager.LayoutParams bumpLp;
    private long bumpT0, lastBump = SystemClock.uptimeMillis();
    private int nextIdx = 0, bumpX, bumpY;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        String a = i == null ? null : i.getAction();
        if (a == null) a = "START";
        if (a.equals("STOP")) { stopSelf(); return START_NOT_STICKY; }
        if (a.equals("START")) {
            startForeground(1, notification());
            if (logo == null) init();
            return START_STICKY;
        }
        if (logo == null) return START_STICKY;
        switch (a) {
            case "UPDATE":
                h.removeCallbacks(update);
                h.postDelayed(update, 120);
                break;
            case "REPLAY": startIntro(); break;
            case "BUMP": showBump(); break;
            case "GLITCH":
                if (glBase != null) { glActive = true; glClean = false; glUntil = SystemClock.uptimeMillis() + 1200; kick(); }
                break;
        }
        return START_STICKY;
    }

    private final Runnable update = new Runnable() {
        @Override public void run() { c = Cfg.load(LogoService.this); rebuild(); showStatic(); }
    };

    private void init() {
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        c = Cfg.load(this);
        try {
            atlasHD = BitmapFactory.decodeStream(getAssets().open("hd_atlas.png"));
            atlasNM = BitmapFactory.decodeStream(getAssets().open("nm_atlas.png"));
            tf = Typeface.createFromAsset(getAssets(), "cnfont.ttf");
        } catch (Exception e) { stopSelf(); return; }
        if (tf == null) tf = Typeface.DEFAULT_BOLD;
        nmFull = new Bitmap[NM_N];
        for (int i = 0; i < NM_N; i++) nmFull[i] = Bitmap.createBitmap(atlasNM, (i % NM_COLS) * NM_W, (i / NM_COLS) * NM_H, NM_W, NM_H);
        logo = new ImageView(this);
        logo.setScaleType(ImageView.ScaleType.FIT_XY);
        logoLp = lp(1, 1);
        try { wm.addView(logo, logoLp); } catch (Exception e) { stopSelf(); return; }
        running = true;
        rebuild();
        startIntro();
        h.postDelayed(periodic, 1000);
    }

    private WindowManager.LayoutParams lp(int w, int hh) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, hh, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    static Bitmap scaleTo(Bitmap b, int w, int hh) {
        w = Math.max(1, w); hh = Math.max(1, hh);
        while (b.getWidth() >= 2 * w && b.getHeight() >= 2 * hh) b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
        return Bitmap.createScaledBitmap(b, w, hh, true);
    }

    /** ricalcola grandezza e posizione (anche dopo la rotazione dello schermo) */
    private void rebuild() {
        DisplayMetrics m = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(m);
        scrW = m.widthPixels; scrH = m.heightPixels;
        int longSide = Math.max(scrW, scrH);
        float sqw = c.size * longSide;
        dw = (int) (c.hd ? sqw * 960 / 644 : sqw);
        dw = Math.max(16, Math.min(dw, scrW));
        int n = c.hd ? HD_N : NM_N, cols = c.hd ? HD_COLS : NM_COLS, fw = c.hd ? HD_W : NM_W, fh = c.hd ? HD_H : NM_H;
        Bitmap atlas = c.hd ? atlasHD : atlasNM;
        dh = dw * fh / fw;
        disp = new Bitmap[n];
        for (int i = 0; i < n; i++) disp[i] = scaleTo(Bitmap.createBitmap(atlas, (i % cols) * fw, (i / cols) * fh, fw, fh), dw, dh);
        lx = (int) (c.x * (scrW - dw)); ly = (int) (c.y * (scrH - dh));
        logo.setAlpha(c.opacity);
    }

    private void layout(int p) {
        pad = p;
        logoLp.width = dw + 2 * p; logoLp.height = dh + 2 * p;
        logoLp.x = lx - p; logoLp.y = ly - p;
        try { wm.updateViewLayout(logo, logoLp); } catch (Exception ignored) { }
    }

    private void startIntro() {
        h.removeCallbacks(ticker);
        glBase = null;
        if (!c.intro) { showStatic(); return; }
        playing = true;
        playT0 = SystemClock.uptimeMillis();
        layout(0);
        tick();
    }

    private void showStatic() {
        playing = false;
        h.removeCallbacks(ticker);
        Bitmap last = disp[disp.length - 1];
        if (c.shader == 0) {
            glBase = null;
            layout(0);
            logo.setImageBitmap(last);
        } else {
            int p = dw * 15 / 100 + 2;
            glW = dw + 2 * p; glH = dh + 2 * p;
            Bitmap padded = Bitmap.createBitmap(glW, glH, Bitmap.Config.ARGB_8888);
            new android.graphics.Canvas(padded).drawBitmap(last, p, p, null);
            ByteBuffer bb = ByteBuffer.allocate(glW * glH * 4);
            padded.copyPixelsToBuffer(bb);
            glBase = bb.array();
            glOut = Bitmap.createBitmap(glW, glH, Bitmap.Config.ARGB_8888);
            layout(p);
            logo.setImageBitmap(padded);
            glActive = false; glClean = false;
            glUntil = SystemClock.uptimeMillis() + 400;
            kick();
        }
        if (openBump) {
            openBump = false;
            if (c.nextOpen) h.postDelayed(new Runnable() { @Override public void run() { showBump(); } }, 1800);
        }
    }

    private void kick() { h.removeCallbacks(ticker); h.post(ticker); }

    private final Runnable ticker = new Runnable() { @Override public void run() { tick(); } };

    private void tick() {
        if (playing) {
            int i = (int) ((SystemClock.uptimeMillis() - playT0) * FPS / 1000);
            if (i >= disp.length - 1) { showStatic(); return; }
            logo.setImageBitmap(disp[i]);
            h.postDelayed(ticker, 40);
            return;
        }
        glTick();
        if (glBase != null) h.postDelayed(ticker, 50);
    }

    private void glTick() {
        if (glBase == null) return;
        long now = SystemClock.uptimeMillis();
        double t = (now - glStart) / 1000.0 * 1.5;
        if (c.burst >= 0.97f) glActive = true;
        else if (now > glUntil) {
            if (glActive) {
                glActive = false;
                double idle = (0.4 + 8 * (1 - c.burst)) * (0.5 + rnd.nextDouble());
                glUntil = now + (long) (idle * 1000);
            } else {
                glActive = true;
                glUntil = now + (long) ((0.25 + rnd.nextDouble() * 0.6) * 1000);
            }
        }
        if (!glActive && glClean) return;
        byte[] out = glBase;
        if (glActive) { out = Shaders.apply(glBase, glW, glH, c.shader, c.amount, t); glClean = false; } else glClean = true;
        glOut.copyPixelsFromBuffer(ByteBuffer.wrap(out));
        logo.setImageBitmap(glOut);
        logo.invalidate();
    }

    // ------------------------------------------------------------ Coming up next
    private void showBump() {
        if (logo == null) return;
        removeBump();
        String[] lines = c.titles.split("\n");
        java.util.ArrayList<String> ok = new java.util.ArrayList<>();
        for (String l : lines) { l = l.trim(); if (!l.isEmpty() && !l.startsWith("#")) ok.add(l); }
        String title = "CARTOON NETWORK", at = "";
        if (!ok.isEmpty()) {
            String ln = ok.get(nextIdx++ % ok.size());
            int bar = ln.indexOf('|');
            title = (bar >= 0 ? ln.substring(0, bar) : ln).trim().toUpperCase();
            at = bar >= 0 ? ln.substring(bar + 1).trim().toUpperCase() : "";
        }
        float u = Math.min(scrW, scrH) / 1080f * 1.1f;
        bump = new BumpView(this, nmFull, tf, title, at, u);
        bumpLp = lp(bump.w, bump.h);
        bumpX = scrW * 3 / 100; bumpY = scrH - bump.h - scrH * 8 / 100;
        bumpLp.x = -bump.w; bumpLp.y = bumpY;
        try { wm.addView(bump, bumpLp); } catch (Exception e) { bump = null; return; }
        bumpT0 = SystemClock.uptimeMillis();
        lastBump = bumpT0;
        h.post(bumpTick);
    }

    private final Runnable bumpTick = new Runnable() {
        @Override public void run() {
            if (bump == null) return;
            double t = (SystemClock.uptimeMillis() - bumpT0) / 1000.0;
            if (t > BumpView.TOTAL) { removeBump(); return; }
            bump.t = (float) t;
            bumpLp.x = bumpX - (int) ((bump.w + bumpX) * (1 - bump.slide()));
            try { wm.updateViewLayout(bump, bumpLp); } catch (Exception ignored) { }
            bump.invalidate();
            h.postDelayed(this, 33);
        }
    };

    private void removeBump() {
        h.removeCallbacks(bumpTick);
        if (bump != null) { try { wm.removeView(bump); } catch (Exception ignored) { } bump = null; }
    }

    private final Runnable periodic = new Runnable() {
        @Override public void run() {
            if (c.nextEvery > 0 && bump == null && SystemClock.uptimeMillis() - lastBump >= c.nextEvery * 60000L) showBump();
            h.postDelayed(this, 1000);
        }
    };

    /** girando il telefono cambia la grandezza dello schermo: si ricalcola tutto */
    @Override public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (logo == null) return;
        removeBump();
        h.removeCallbacks(update);
        h.postDelayed(update, 250);
    }

    private Notification notification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("cn", "CN Logo", NotificationManager.IMPORTANCE_MIN));
        PendingIntent stop = PendingIntent.getService(this, 0, new Intent(this, LogoService.class).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open = PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, "cn")
                .setSmallIcon(android.R.drawable.ic_menu_gallery)
                .setContentTitle("CN Logo attivo")
                .setContentText("Tocca per le impostazioni. Usa SPEGNI per fermarlo.")
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "SPEGNI", stop).build())
                .build();
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        removeBump();
        if (logo != null) { try { wm.removeView(logo); } catch (Exception ignored) { } logo = null; }
        running = false;
        super.onDestroy();
    }
}
