package it.cnlogo.app;

import java.util.Random;

/** Shader del logo su CPU (porting di fwGlitch, Glitchy, NewGlitch2, Pibbified + RGB, Mix, VHS, Mosaico).
 *  Lavora su pixel RGBA premoltiplicati (l'ordine dei byte di un Bitmap ARGB_8888). */
final class Shaders {
    static final String[] NAMES = {"Spento", "FW Glitch", "Glitchy", "New Glitch", "Pibbified", "RGB Split", "Mix (tutti)", "VHS Wobble", "Mosaico"};
    private static final Random RND = new Random();

    static final class Buf {
        final byte[] p; final int w, h;
        Buf(byte[] p, int w, int h) { this.p = p; this.w = w; this.h = h; }
        void at(double u, double v, double[] s) {
            int x = (int) (u * w), y = (int) (v * h);
            if (x < 0) x = 0; else if (x >= w) x = w - 1;
            if (y < 0) y = 0; else if (y >= h) y = h - 1;
            int o = (y * w + x) * 4;
            s[0] = p[o] & 255; s[1] = p[o + 1] & 255; s[2] = p[o + 2] & 255; s[3] = p[o + 3] & 255;
        }
    }

    static double fract(double x) { return x - Math.floor(x); }
    static double clamp01(double x) { return x < 0 ? 0 : (x > 1 ? 1 : x); }
    static double smooth(double e0, double e1, double x) { double t = clamp01((x - e0) / (e1 - e0)); return t * t * (3 - 2 * t); }
    static double max3(double a, double b, double c) { return Math.max(a, Math.max(b, c)); }

    static void putPx(byte[] out, int o, double r, double g, double b, double a) {
        if (a < 0) a = 0; if (a > 255) a = 255;
        out[o] = (byte) (int) cl(r, a); out[o + 1] = (byte) (int) cl(g, a); out[o + 2] = (byte) (int) cl(b, a); out[o + 3] = (byte) (int) a;
    }
    private static double cl(double c, double a) { return c < 0 ? 0 : (c > a ? a : c); }

    static byte[] apply(byte[] base, int w, int h, int mode, double amt, double t) {
        Buf src = new Buf(base, w, h);
        switch (mode) {
            case 1: return fw(src, t, amt, 0, h);
            case 2: return glitchy(src, t, amt, 0, h);
            case 3: return neu(src, amt, 0, h);
            case 4: return pib(src, t, amt, 0, h);
            case 5: return rgb(src, t, amt);
            case 6: return mix(src, t, amt);
            case 7: return vhs(src, t, amt);
            case 8: return mosaic(src, t, amt);
        }
        return base;
    }

    // ---------------------------------------------------------------- fwGlitch
    private static double fwRnd(double x, double y, double tt) { return fract(Math.sin(x * tt * 12.9898 + y * tt * 78.233) * 43758.5453); }
    private static double fwNoise(double ux, double uy, double blk, double tt) {
        double lx = fract(ux), ly = fract(uy), ix = Math.floor(ux), iy = Math.floor(uy);
        double n1 = fwRnd(ix, iy, tt), n2 = fwRnd(ix + 1, iy, tt), n3 = fwRnd(ix, iy + 1, tt), n4 = fwRnd(ix + 1, iy + 1, tt);
        double sx = smooth(0, 1 + blk, lx), sy = smooth(0, 1 + blk, ly);
        double a = n1 + (n2 - n1) * sx, b = n3 + (n4 - n3) * sx;
        return a + (b - a) * sy;
    }
    private static double fwFbm(double ux, double uy, int count, double blk, double cx, double tt) {
        double val = 0, amp = 0.5;
        for (; count != 0; count--) { val += amp * fwNoise(ux, uy, blk, tt); amp *= 0.5; ux *= cx; uy *= cx; }
        return val;
    }
    static byte[] fw(Buf src, double t, double amount, int y0, int y1) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        double tt = Math.floor(t * 20) / 10;
        double amp = 0.1 + 0.4 * amount, minim = 5 - 2.5 * amount, aspect = (double) W / H;
        double[] shifts = new double[H * 8];
        for (int y = y0; y < y1; y++) {
            double uvy = (y + 0.5) / H;
            for (int xb = 0; xb < 8; xb++) {
                double uvx = (xb + 0.5) / 8, u2x = uvx * aspect / W, u2y = Math.exp(uvy);
                int cnt = (int) (fwRnd(xb, Math.floor(uvy * 8), tt) * 6);
                double s = amp * Math.pow(fwFbm(u2x, u2y, cnt, 2.0, 4.0, tt), minim);
                shifts[y * 8 + xb] = smooth(0.00001, 0.2, s);
            }
        }
        double[] a = new double[4], b = new double[4], c = new double[4];
        for (int y = y0; y < y1; y++) {
            double uvy = (y + 0.5) / H, scan = smooth(0, 2, Math.abs(Math.cos(uvy * 400)));
            for (int x = 0; x < W; x++) {
                double uvx = (x + 0.5) / W; int xb = (int) (uvx * 8); if (xb > 7) xb = 7;
                double sh = shifts[y * 8 + xb];
                src.at(uvx + sh, uvy, a); src.at(uvx - sh, uvy, b); src.at(uvx - sh, uvy, c);
                double al = max3(a[3], b[3], c[3]);
                double idr = fwRnd(xb, Math.floor(uvy * 8), tt);
                double R = a[0] * (1 - sh), G = b[1] * (1 - sh) + idr * sh * al, B = c[2] * (1 - sh), d = 0.1 * scan * al;
                putPx(out, (y * W + x) * 4, R - d, G - d, B - d, al);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- Glitchy
    private static double rand2(double x, double y) { return fract(Math.sin(x * 12.9898 + y * 4.1414) * 43758.5453); }
    private static double rr(double x, double y, double lo, double hi) { return lo + rand2(x, y) * (hi - lo); }
    static byte[] glitchy(Buf src, double t, double amount, int y0, int y1) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        double AMT = 0.08 + 0.35 * amount, tm = Math.floor(t * 8);
        double[] rowOff = new double[H]; boolean[] rowHas = new boolean[H];
        for (double i = 0; i < 10 * AMT; i++) {
            double sy = rand2(tm, 2345 + i), sh = rand2(tm, 9035 + i) * 0.25, off = rr(tm, 9625 + i, -AMT / 2, AMT / 2), top = fract(sy + sh);
            for (int y = 0; y < H; y++) { double v = (y + 0.5) / H; if (v >= sy && v < top) { rowOff[y] = off; rowHas[y] = true; } }
        }
        double rnd = rand2(tm, 9545), maxC = AMT / 6, cox = rr(tm, 9545, -maxC, maxC), coy = rr(tm, 7205, -maxC, maxC);
        int ch = 2; if (rnd < 0.33) ch = 0; else if (rnd < 0.66) ch = 1;
        double[] p = new double[4], q = new double[4];
        for (int y = y0; y < y1; y++) {
            double v = (y + 0.5) / H;
            for (int x = 0; x < W; x++) {
                double u = (x + 0.5) / W, su = u; if (rowHas[y]) su += rowOff[y];
                src.at(su, v, p); src.at(u + cox, v + coy, q);
                double r = p[0], g = p[1], b = p[2];
                if (ch == 0) r = q[0]; else if (ch == 1) g = q[1]; else b = q[2];
                putPx(out, (y * W + x) * 4, r, g, b, Math.max(p[3], q[3]));
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- NewGlitch2
    static byte[] neu(Buf src, double amount, int y0, int y1) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        double bi = (0.4 + 2.0 * amount) * (0.6 + 0.8 * RND.nextDouble());
        boolean neg = RND.nextDouble() < 0.3 * amount + 0.05;
        double psize = 0.04 * bi, psq = 1 / psize;
        double[] s = new double[4], z = new double[4];
        for (int y = y0; y < y1; y++) {
            double uvy = (y + 0.5) / H, py = Math.floor(uvy * psq + 0.5) * psize;
            for (int x = 0; x < W; x++) {
                double uvx = (x + 0.5) / W, px = Math.floor(uvx * psq + 0.5) * psize;
                src.at(px, py, s);
                double avg = s[3] > 0 ? (s[0] + s[1] + s[2]) / (3 * s[3]) : 0;
                double lum = Math.pow(1 - clamp01(avg), bi), rx = uvx, ry = uvy, qsize = psize * lum;
                if (qsize > 1e-4) {
                    double qsq = 1 / qsize, qx = Math.floor(uvx * qsq + 0.5) * qsize, qy = Math.floor(uvy * qsq + 0.5) * qsize;
                    rx = (px - qx) * lum + uvx; ry = (py - qy) * lum + uvy;
                }
                src.at(rx, ry, z);
                double r = z[0], g = z[1], b = z[2], a = z[3];
                if (neg) { r = a - r; g = a - g; b = a - b; }
                putPx(out, (y * W + x) * 4, r, g, b, a);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- Pibbified
    private static double rand1(double x, double y) { return fract(Math.sin(x * 12.9898 + y * 78.233) * 43758.5453); }
    private static double trunc(double x, double n) { return n < 1e-6 ? 0 : Math.floor(x * n) / n; }
    static byte[] pib(Buf src, double t, double amount, int y0, int y1) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        double GLITCH = (0.1 + 500.0 / 1280.0) * amount * 2, tm = (t * 2) % 32;
        double gnm = clamp01(GLITCH), tr = trunc(tm, 6), rnd0 = rand1(tr, tr), r0 = clamp01((1 - gnm) * 0.7 + rnd0), dir = rnd0 <= 0.5 ? -1 : 1;
        double[] r1 = new double[W];
        for (int x = 0; x < W; x++) {
            double ux = (x + 0.5) / W, rnd1 = rand1(trunc(ux, 10 * r0), tm), v = 0.5 - 0.5 * gnm + rnd1;
            if (v >= 1) v = 0.9999999;
            r1[x] = 1 - Math.max(0, v);
        }
        double[] s = new double[4];
        for (int y = y0; y < y1; y++) {
            double uvy = (y + 0.5) / H, rnd3 = rand1(trunc(uvy, 10 * r0), tm), r3 = (1 - clamp01(rnd3 + 0.8)) - 0.1, vy = uvy + 0.1 * r3 * GLITCH;
            for (int x = 0; x < W; x++) {
                double uvx = (x + 0.5) / W, r2 = clamp01(rand1(trunc(uvy, 40 * r1[x]), tm)), pxrnd = rand1(uvx + tm, uvy + tm);
                double ofs = 0.05 * r2 * GLITCH * dir; ofs += 0.5 * pxrnd * ofs;
                double ux = uvx, sr = 0, sg = 0, sb = 0, wr = 0, wg = 0, wb = 0, am = 0;
                for (int i = 0; i < 3; i++) {
                    double tt = i / 3.0; ux = clamp01(ux + ofs * tt);
                    src.at(ux, vy, s);
                    double t0 = 3 * tt - 1.5, s0 = clamp01(-t0), s1 = clamp01(1 - Math.abs(t0)), s2 = clamp01(t0);
                    sr += s[0] * s0; sg += s[1] * s1; sb += s[2] * s2; wr += s0; wg += s1; wb += s2;
                    if (s[3] > am) am = s[3];
                }
                putPx(out, (y * W + x) * 4, sr / wr, sg / wg, sb / wb, am);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- RGB split
    static byte[] rgb(Buf src, double t, double amount) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        Random rng = new Random((long) Math.floor(t * 8));
        double d = 0.008 + 0.04 * amount, dx = d * (0.7 + 0.6 * rng.nextDouble()), dy = 0.12 * d * (rng.nextDouble() * 2 - 1);
        double[] rowOff = new double[H];
        int nsl = 1 + (int) (amount * 3);
        for (int i = 0; i < nsl; i++) {
            double sy = rng.nextDouble(), sh = 0.04 + rng.nextDouble() * 0.12, off = (rng.nextDouble() * 2 - 1) * d * 2.5;
            for (int y = (int) (sy * H); y < (int) ((sy + sh) * H) && y < H; y++) rowOff[y] += off;
        }
        double[] a = new double[4], b = new double[4], c = new double[4];
        for (int y = 0; y < H; y++) {
            double v = (y + 0.5) / H;
            for (int x = 0; x < W; x++) {
                double u = (x + 0.5) / W + rowOff[y];
                src.at(u - dx, v - dy, a); src.at(u, v, b); src.at(u + dx, v + dy, c);
                putPx(out, (y * W + x) * 4, a[0], b[1], c[2], max3(a[3], b[3], c[3]));
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- Mix
    static byte[] mix(Buf src, double t, double amount) {
        int W = src.w, H = src.h; byte[] out = rgb(src, t, amount);
        Random rng = new Random((long) Math.floor(t * 10) + 77);
        int nb = 1 + rng.nextInt(2 + (int) (amount * 2));
        for (int i = 0; i < nb; i++) {
            int bh = H / 12 + rng.nextInt(H / 4 + 1), y0 = rng.nextInt(H - bh + 1), y1 = y0 + bh;
            byte[] tmp;
            switch (rng.nextInt(4)) {
                case 0: tmp = fw(src, t, amount, y0, y1); break;
                case 1: tmp = glitchy(src, t, amount, y0, y1); break;
                case 2: tmp = neu(src, amount, y0, y1); break;
                default: tmp = pib(src, t, amount, y0, y1);
            }
            System.arraycopy(tmp, y0 * W * 4, out, y0 * W * 4, (y1 - y0) * W * 4);
        }
        return out;
    }

    // ---------------------------------------------------------------- VHS wobble
    static byte[] vhs(Buf src, double t, double amount) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        long step = (long) Math.floor(t * 9);
        Random rng = new Random(step + 5);
        double d = 0.012 + 0.04 * amount, by = rng.nextDouble(), bh = 0.10 + 0.14 * rng.nextDouble();
        double[] rowJit = new double[H];
        for (int y = 0; y < H; y++) rowJit[y] = rng.nextDouble() * 2 - 1;
        double[] s = new double[4], g = new double[4], bl = new double[4];
        for (int y = 0; y < H; y++) {
            double v = (y + 0.5) / H, wob = Math.sin(v * 36 + t * 13) * d * 0.22 + Math.sin(v * 9 - t * 5) * d * 0.2;
            boolean in = v > by && v < by + bh;
            if (in) wob += Math.sin((v - by) / bh * Math.PI) * d * 3 * rowJit[y];
            double smear = d * 0.32; if (in) smear *= 1.8;
            for (int x = 0; x < W; x++) {
                double u = (x + 0.5) / W + wob, rs = 0, ra = 0;
                for (int k = 0; k < 3; k++) { src.at(u - smear * (0.4 + 0.5 * k), v, s); rs += s[0]; ra += s[3]; }
                rs /= 3; ra /= 3;
                src.at(u, v, g); src.at(u + smear, v, bl);
                putPx(out, (y * W + x) * 4, rs, g[1], bl[2], max3(ra, g[3], bl[3]));
            }
        }
        int nl = 1 + (int) (amount * 4);
        for (int i = 0; i < nl; i++) {
            int y = rng.nextInt(H), x0 = rng.nextInt(Math.max(1, W / 2)), l = W / 5 + rng.nextInt(Math.max(1, W / 2));
            double a = 150 + rng.nextDouble() * 100;
            for (int x = x0; x < x0 + l && x < W; x++) { int o = (y * W + x) * 4; putPx(out, o, 255, 255, 255, Math.max(out[o + 3] & 255, a)); }
        }
        return out;
    }

    // ---------------------------------------------------------------- Mosaico
    static byte[] mosaic(Buf src, double t, double amount) {
        int W = src.w, H = src.h; byte[] out = new byte[src.p.length];
        long step = (long) Math.floor(t * 8);
        Random rng = new Random(step * 31 + 9);
        int bs = (int) (W * (0.025 + 0.07 * rng.nextDouble())); if (bs < 3) bs = 3;
        double pChange = 0.2 + 0.55 * amount;
        double[] s = new double[4];
        for (int by = 0; by < H; by += bs) for (int bx = 0; bx < W; bx += bs) {
            int kind = 0; if (rng.nextDouble() < pChange) kind = 1 + rng.nextInt(4);
            int offX = (rng.nextInt(3) - 1) * bs, offY = (rng.nextInt(3) - 1) * bs / 2;
            for (int y = by; y < by + bs && y < H; y++) for (int x = bx; x < bx + bs && x < W; x++) {
                int o = (y * W + x) * 4; double r, g, b, a;
                switch (kind) {
                    case 1: src.at((bx + bs / 2.0) / W, (by + bs / 2.0) / H, s); r = s[0]; g = s[1]; b = s[2]; a = s[3]; break;
                    case 2: src.at((x + offX + 0.5) / W, (y + offY + 0.5) / H, s); r = s[0]; g = s[1]; b = s[2]; a = s[3]; break;
                    case 3: src.at((x + 0.5) / W, (y + 0.5) / H, s); r = s[2]; g = s[0]; b = s[1]; a = s[3]; break;
                    case 4: src.at((x + 0.5) / W, (y + 0.5) / H, s); r = s[3] - s[0]; g = s[3] - s[1]; b = s[3] - s[2]; a = s[3]; break;
                    default: src.at((x + 0.5) / W, (y + 0.5) / H, s); r = s[0]; g = s[1]; b = s[2]; a = s[3];
                }
                putPx(out, o, r, g, b, a);
            }
        }
        return out;
    }
}
