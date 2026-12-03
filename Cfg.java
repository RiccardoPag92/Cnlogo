package it.cnlogo.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Impostazioni (SharedPreferences "cn"). Stessi valori di partenza dell'exe: 93% / 13% / 7% / 80%. */
final class Cfg {
    boolean hd = true, intro = true, nextOpen = true;
    float x = 0.93f, y = 0.13f, size = 0.07f, opacity = 0.80f, amount = 0.5f, burst = 0.35f;
    int shader = 0, nextEvery = 0;
    String titles = "LA TUA SERIE PREFERITA | ALLE 20:30\nIL TUO PROSSIMO PROGRAMMA";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("cn", Context.MODE_PRIVATE); }

    static Cfg load(Context c) {
        SharedPreferences p = prefs(c);
        Cfg f = new Cfg();
        f.hd = p.getBoolean("hd", f.hd); f.intro = p.getBoolean("intro", f.intro); f.nextOpen = p.getBoolean("nextOpen", f.nextOpen);
        f.x = p.getFloat("x", f.x); f.y = p.getFloat("y", f.y); f.size = p.getFloat("size", f.size);
        f.opacity = p.getFloat("opacity", f.opacity); f.amount = p.getFloat("amount", f.amount); f.burst = p.getFloat("burst", f.burst);
        f.shader = p.getInt("shader", f.shader); f.nextEvery = p.getInt("nextEvery", f.nextEvery);
        f.titles = p.getString("titles", f.titles);
        return f;
    }
}
