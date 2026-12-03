package it.cnlogo.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/** "Coming up next": riquadro nero col bordo bianco, striscia a scacchi, logo CN animato, titolo e i tre quadratini colorati. */
final class BumpView extends View {
    static final double HOLD = 6.5, TOTAL = 6.9;
    float t;
    final int w, h, bd, strip, pad, tx, lw, lh, lx, ly, sq, sx, sy, bodyH, lineL, lineT;
    final Bitmap[] frames;
    final String title, at, label = "COMING UP NEXT";
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float titleSize, labelSize;

    BumpView(Context c, Bitmap[] nmFrames, Typeface tf, String title, String at, float u) {
        super(c);
        this.title = title; this.at = at;
        int titleH = (int) (46 * u), labelH = (int) (22 * u);
        pad = (int) (20 * u); strip = (int) (24 * u); bd = Math.max(2, (int) (4 * u));
        lh = (int) (76 * u); lw = lh * 2; sq = (int) (15 * u);
        titleSize = titleH * 0.85f; labelSize = labelH * 0.85f;
        p.setTypeface(tf);
        p.setTextSize(titleSize);
        float titleW = p.measureText(title);
        p.setTextSize(labelSize);
        float labelW = p.measureText(label);
        if (at.length() > 0) labelW += pad * 2 + p.measureText(at);
        int inner = (int) Math.max(titleW, labelW) + 2;
        lineL = labelH * 13 / 10; lineT = titleH * 13 / 10;
        int bh = lineL + lineT + pad;
        if (lh + pad > bh) bh = lh + pad;
        bodyH = bh;
        tx = bd + strip + pad + lw + pad;
        w = tx + inner + pad + sq * 2 + pad + bd;
        h = bd * 2 + bodyH;
        lx = bd + strip + pad; ly = bd + (bodyH - lh) / 2;
        sx = w - bd - pad - sq * 2; sy = h / 2 - sq * 3 / 2;
        frames = new Bitmap[nmFrames.length];
        for (int i = 0; i < frames.length; i++) frames[i] = LogoService.scaleTo(nmFrames[i], lw, lh);
    }

    /** posizione orizzontale dello scorrimento: 0 = fuori a sinistra, 1 = a posto */
    float slide() { return (float) (eo3(seg(t, 0, 0.5)) - eo3(seg(t, HOLD, HOLD + 0.4))); }

    static double clamp(double x) { return x < 0 ? 0 : (x > 1 ? 1 : x); }
    static double eo3(double x) { x = clamp(x); return 1 - Math.pow(1 - x, 3); }
    static double ob(double x) { x = clamp(x); double c = 1.70158; return 1 + (c + 1) * Math.pow(x - 1, 3) + c * Math.pow(x - 1, 2); }
    static double seg(double x, double a, double b) { return (x - a) / (b - a); }

    @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(w, h); }

    private void text(Canvas c, String s, float size, int color, float x, float lineTop, float lineH, boolean right) {
        p.setTextSize(size); p.setColor(color);
        Paint.FontMetrics fm = p.getFontMetrics();
        float base = lineTop + lineH / 2f - (fm.ascent + fm.descent) / 2f;
        p.setTextAlign(right ? Paint.Align.RIGHT : Paint.Align.LEFT);
        c.drawText(s, x, base, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    @Override protected void onDraw(Canvas c) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE); c.drawRect(0, 0, w, h, p);
        p.setColor(Color.BLACK); c.drawRect(bd, bd, w - bd, h - bd, p);
        // striscia a scacchi
        float cell = strip / 2f; p.setColor(Color.WHITE);
        for (int j = 0; bd + j * cell < h - bd; j++)
            for (int i = 0; i < 2; i++)
                if ((i + j) % 2 == 0) c.drawRect(bd + i * cell, bd + j * cell, bd + (i + 1) * cell, Math.min(bd + (j + 1) * cell, h - bd), p);
        // logo CN animato
        int fi = (int) (clamp(seg(t, 0.1, 0.7)) * (frames.length - 1));
        c.drawBitmap(frames[fi], lx, ly, null);
        // testo scoperto da sinistra a destra
        int rx = tx + (int) ((w - bd - tx) * eo3(seg(t, 0.3, 0.8)));
        c.save(); c.clipRect(tx, 0, rx, h);
        float top = bd + (bodyH - (lineL + lineT)) / 2f;
        text(c, label, labelSize, Color.rgb(255, 204, 0), tx, top, lineL, false);
        if (at.length() > 0) text(c, at, labelSize, Color.WHITE, w - bd - pad - sq * 2 - pad, top, lineL, true);
        text(c, title, titleSize, Color.WHITE, tx, top + lineL, lineT, false);
        c.restore();
        // quadratini rosa, azzurro, giallo
        int[] col = {Color.rgb(250, 45, 170), Color.rgb(0, 140, 255), Color.rgb(255, 225, 0)};
        int[] dx = {0, 1, 0}, dy = {0, 1, 2};
        double[] st = {0.85, 0.95, 1.05};
        for (int k = 0; k < 3; k++) {
            float s = (float) (sq * ob(seg(t, st[k], st[k] + 0.2)));
            if (s < 1) continue;
            float cx = sx + dx[k] * sq + sq / 2f, cy = sy + dy[k] * sq + sq / 2f;
            p.setColor(col[k]); c.drawRect(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, p);
        }
    }
}
