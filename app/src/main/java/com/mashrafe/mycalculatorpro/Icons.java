package com.mashrafe.mycalculatorpro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import java.util.Locale;

/**
 * Hand-drawn, gradient-shaded icons for My Calculator Pro — no emoji.
 *
 *   View v = Icons.make(ctx, Icons.keyForTool(tool.id), 44, dark);
 *   View p = Icons.make(ctx, Icons.keyForPlanet("শনি Saturn"), 40, dark);
 *            // keyForPlanet accepts Bangla, English or "বাংলা English"
 *            // names: সূর্য/Sun চাঁদ/Moon বুধ/Mercury শুক্র/Venus
 *            // পৃথিবী/Earth মঙ্গল/Mars বৃহস্পতি/Jupiter শনি/Saturn
 *            // ইউরেনাস/Uranus নেপচুন/Neptune প্লুটো/Pluto. Unknown names
 *            // give "planet:unknown" (grey sphere + ?), never Pluto.
 *   View c = Icons.make(ctx, Icons.keyForCoin("BTC"), 40, dark);
 *            // btc eth bnb usdt sol xrp doge ada trx ton drawn as
 *            // themselves; any other crypto symbol is a coin bearing
 *            // that symbol's letters (never a ৳ coin). Fiat codes
 *            // (BDT USD EUR GBP INR JPY CNY) draw their own symbol;
 *            // Icons.keyForCurrency(code) is the same via "currency:".
 *   View k = Icons.make(ctx, Icons.keyForCategory("weight"), 40, dark);
 *   Drawable d = Icons.drawable("land", dark); // tool id, not category
 *
 * Category icon keys (14, in this order — CATEGORY_KEYS_14 /
 * CATEGORY_ICON_KEYS_14, keyForCategory14(i), keyForCategory(name)):
 *   money    -> cat_money       ৳ coin
 *   land     -> cat_land        green hills, fence, sun
 *   study    -> cat_study       graduation cap
 *   body     -> cat_body        heart + ECG line
 *   weight   -> cat_weight      bathroom scale with dial
 *   length   -> cat_length      yellow tape measure
 *   temperature -> cat_temperature thermometer + sun/snowflake
 *   size     -> cat_size        parcel with dimension arrows
 *   math     -> cat_math        board with pi / root / x-squared
 *   time     -> cat_time        hourglass
 *   ledger   -> cat_ledger      green ledger book with ৳
 *   science  -> cat_science     atom
 *   digital  -> cat_digital     circuit chip
 *   liveprices -> cat_liveprices price tag + rising chart + live dot
 * Legacy keys still draw: cat_home (house), cat_converter (swap
 * arrows), cat_notebook (purple notebook). keyForCategory(int) keeps
 * the OLD 8-category MainActivity.CATS order for existing callers;
 * new code should use keyForCategory(name) / keyForCategory14(i).
 * Note "land" and "liveprices" as raw drawIcon keys are TOOL ids;
 * their categories are only reachable as cat_land / cat_liveprices
 * (or via the keyForCategory helpers above).
 *
 * Every one of the 63 tool ids has its own distinct drawing (no tool
 * reuses a category, planet or coin drawing unchanged). Icons are
 * drawn in a 100x100 unit space, scaled to the view, with cached paints.
 * The dark flag only adjusts outlines/shadows so pale icons stay visible
 * on both themes; the artwork itself is full colour in both.
 */
public final class Icons {

    private Icons() {}

    // ------------------------------------------------------------------ API

    /** Square IconView of sizeDp, ready to add to a layout. */
    public static View make(Context ctx, String key, int sizeDp, boolean dark) {
        IconView v = new IconView(ctx, key, dark);
        int px = Math.round(sizeDp * ctx.getResources().getDisplayMetrics().density);
        v.setLayoutParams(new ViewGroup.LayoutParams(px, px));
        return v;
    }

    public static View make(Context ctx, String key, int sizeDp) {
        return make(ctx, key, sizeDp, true);
    }

    /** Icon key for a tool id (each of the 63 tools draws distinctly). */
    public static String keyForTool(String toolId) {
        String id = lower(toolId);
        if (id.isEmpty()) return "calculator";
        if (id.equals("conv")) return "cat_converter"; // bare converter
        return id;
    }

    /** The 14 category names, in display order. */
    public static final String[] CATEGORY_KEYS_14 = {
        "money", "land", "study", "body", "weight", "length",
        "temperature", "size", "math", "time", "ledger", "science",
        "digital", "liveprices"};

    /** Icon key for CATEGORY_KEYS_14[i] (same order). */
    public static final String[] CATEGORY_ICON_KEYS_14 = {
        "cat_money", "cat_land", "cat_study", "cat_body", "cat_weight",
        "cat_length", "cat_temperature", "cat_size", "cat_math",
        "cat_time", "cat_ledger", "cat_science", "cat_digital",
        "cat_liveprices"};

    public static int categoryCount14() { return CATEGORY_KEYS_14.length; }

    /** Icon key for a 14-category index 0-13 (CATEGORY_KEYS_14 order). */
    public static String keyForCategory14(int index) {
        return (index >= 0 && index < CATEGORY_ICON_KEYS_14.length)
            ? CATEGORY_ICON_KEYS_14[index] : "tools";
    }

    /**
     * Icon key for a category index 0-7 in the OLD MainActivity.CATS
     * order (money, land&construction, study, body, converter, math,
     * time, notebook) — kept so existing callers keep working. The
     * land&construction slot now draws cat_land and the notebook slot
     * cat_ledger, matching their names. New code: keyForCategory14 /
     * keyForCategory(String).
     */
    public static String keyForCategory(int index) {
        String[] k = {"cat_money", "cat_land", "cat_study", "cat_body",
                      "cat_converter", "cat_math", "cat_time", "cat_ledger"};
        return (index >= 0 && index < k.length) ? k[index] : "tools";
    }

    /**
     * Icon key for a category by name: any of the 14 names above, a
     * legacy name (home/converter/notebook), a "cat_…" key, an English
     * or Bangla category title, or a raw MainActivity.CATS string with
     * emoji. Unknown names give the generic "tools" icon, never some
     * other category's drawing.
     */
    public static String keyForCategory(String name) {
        String k = lower(name);
        if (k.startsWith("cat_")) k = k.substring(4);
        for (int i = 0; i < CATEGORY_KEYS_14.length; i++)
            if (k.equals(CATEGORY_KEYS_14[i])) return CATEGORY_ICON_KEYS_14[i];
        if (k.equals("home") || k.equals("house")) return "cat_home";
        if (k.equals("converter") || k.equals("convert")) return "cat_converter";
        if (k.equals("notebook")) return "cat_notebook";
        if (k.equals("live prices") || k.equals("live price")) return "cat_liveprices";
        // Bangla / English titles and raw CATS strings (emoji included).
        if (k.contains("লাইভ দাম")) return "cat_liveprices";
        if (k.contains("টাকা") || k.contains("money")) return "cat_money";
        if (k.contains("জমি") || k.contains("নির্মাণ") || k.contains("land"))
            return "cat_land";
        if (k.contains("পড়াশোনা") || k.contains("study")) return "cat_study";
        if (k.contains("শরীর") || k.contains("body") || k.contains("health"))
            return "cat_body";
        if (k.contains("ওজন") || k.contains("weight")) return "cat_weight";
        if (k.contains("দৈর্ঘ্য") || k.contains("length")) return "cat_length";
        if (k.contains("তাপমাত্রা") || k.contains("temperature"))
            return "cat_temperature";
        if (k.contains("সাইজ") || k.contains("size")) return "cat_size";
        if (k.contains("গণিত") || k.contains("math")) return "cat_math";
        if (k.contains("সময়") || k.contains("time")) return "cat_time";
        if (k.contains("হিসাবের খাতা") || k.contains("খাতা")
                || k.contains("ledger") || k.contains("notebook"))
            return "cat_ledger";
        if (k.contains("বিজ্ঞান") || k.contains("science")) return "cat_science";
        if (k.contains("ডিজিটাল") || k.contains("digital")) return "cat_digital";
        if (k.contains("কনভার্টার") || k.contains("converter"))
            return "cat_converter";
        return "tools";
    }

    /**
     * Canonical planet key for a Bangla, English or mixed
     * "বাংলা English" name (e.g. "পৃথিবী Earth", "Pluto (বামন গ্রহ)"):
     * sun moon mercury venus earth mars jupiter saturn uranus neptune
     * pluto, or "unknown" when nothing matches.
     */
    public static String planetKey(String name) {
        String k = lower(name);
        if (k.isEmpty()) return "unknown";
        // Bangla names first: they are unambiguous substrings.
        if (k.contains("সূর্য") || k.contains("রবি")) return "sun";
        if (k.contains("চাঁদ") || k.contains("চন্দ্র")) return "moon";
        if (k.contains("বুধ")) return "mercury";
        if (k.contains("শুক্র")) return "venus";
        if (k.contains("পৃথিবী")) return "earth";
        if (k.contains("মঙ্গল")) return "mars";
        if (k.contains("বৃহস্পতি")) return "jupiter";
        if (k.contains("শনি")) return "saturn";
        if (k.contains("ইউরেনাস")) return "uranus";
        if (k.contains("নেপচুন")) return "neptune";
        if (k.contains("প্লুটো")) return "pluto";
        // English: whole-token match so "earthquake" is not Earth.
        for (String tok : k.split("[^a-z]+"))
            for (String pl : PLANETS)
                if (tok.equals(pl)) return pl;
        return "unknown";
    }

    /** "planet:earth" etc. — see planetKey for accepted names. */
    public static String keyForPlanet(String name) {
        return "planet:" + planetKey(name);
    }

    /** Canonical coin symbol: aliases folded (bitcoin -> btc, …). */
    public static String coinKey(String symbol) {
        String k = lower(symbol).replaceAll("[^a-z0-9]", "");
        if (k.isEmpty()) return "coin";
        if (k.equals("bitcoin")) return "btc";
        if (k.equals("ethereum")) return "eth";
        if (k.equals("tether")) return "usdt";
        if (k.equals("solana")) return "sol";
        if (k.equals("ripple")) return "xrp";
        if (k.equals("dogecoin")) return "doge";
        if (k.equals("cardano")) return "ada";
        if (k.equals("tron")) return "trx";
        if (k.equals("toncoin")) return "ton";
        if (k.equals("taka")) return "bdt";
        if (k.equals("dollar")) return "usd";
        return k;
    }

    /**
     * Icon key for a crypto (or fiat) symbol. Known coins draw as
     * themselves; an unknown symbol draws a coin bearing its own
     * letters — never another coin's logo and never a ৳.
     */
    public static String keyForCoin(String symbol) {
        return "coin:" + coinKey(symbol);
    }

    /** Same as keyForCoin, for callers that mean crypto specifically. */
    public static String keyForCrypto(String symbol) { return keyForCoin(symbol); }

    /** Icon key for a fiat currency code (BDT, USD, EUR, …). */
    public static String keyForCurrency(String code) {
        return "currency:" + coinKey(code);
    }

    /**
     * Icon key for a unit name/symbol, matched to what the unit
     * measures: kg/g/lb -> weight kettlebell, km/inch -> ruler,
     * °C/°F -> thermometer, acre/কাঠা -> land plot, litre -> jug,
     * km/h -> speed gauge, MB/GB -> database, cup/tbsp -> cooking pot,
     * watt/kWh -> energy, psi/bar -> pressure gauge, ভরি/আনা/রতি ->
     * gold. Anything unrecognised gets the generic converter arrows,
     * not a wrong specific unit.
     */
    public static String keyForUnit(String unit) {
        String k = lower(unit).replace(" ", "");
        if (k.contains("ভরি") || k.contains("আনা") || k.contains("রতি")
                || k.contains("karat") || k.contains("ক্যারাট")) return "gold";
        if (k.contains("কাঠা") || k.contains("শতাংশ") || k.contains("বিঘা")
                || k.contains("acre") || k.contains("hectare")
                || k.contains("decimal") || k.contains("sqft")
                || k.contains("sqm")) return "land";
        if (k.equals("kg") || k.equals("g") || k.contains("gram")
                || k.contains("pound") || k.equals("lb") || k.contains("ounce")
                || k.equals("oz") || k.contains("ton") || k.contains("কেজি")
                || k.contains("ওজন")) return "conv1";
        if (k.contains("celsius") || k.contains("fahrenheit")
                || k.contains("kelvin") || k.contains("°c") || k.contains("°f")
                || k.contains("তাপমাত্রা")) return "conv2";
        if (k.contains("litre") || k.contains("liter") || k.equals("ml")
                || k.equals("l") || k.contains("gallon") || k.contains("লিটার"))
            return "conv4";
        if (k.contains("km/h") || k.contains("kmh") || k.contains("mph")
                || k.contains("speed") || k.contains("গতি")) return "conv5";
        if (k.equals("mb") || k.equals("gb") || k.equals("tb")
                || k.equals("kb") || k.contains("byte") || k.contains("data")
                || k.contains("ডেটা")) return "data";
        if (k.contains("cup") || k.contains("tbsp") || k.contains("tsp")
                || k.contains("spoon")) return "cooking";
        if (k.contains("watt") || k.contains("kwh") || k.contains("joule")
                || k.contains("calorie") || k.contains("energy")) return "energy";
        if (k.contains("psi") || k.contains("bar") || k.contains("pascal")
                || k.contains("pressure") || k.contains("চাপ")) return "pressure";
        if (k.equals("km") || k.equals("m") || k.equals("cm") || k.equals("mm")
                || k.contains("inch") || k.contains("feet") || k.equals("ft")
                || k.contains("mile") || k.contains("গজ") || k.contains("হাত")
                || k.contains("length") || k.contains("দৈর্ঘ্য")) return "conv0";
        if (k.contains("second") || k.contains("minute") || k.contains("hour")
                || k.equals("sec") || k.equals("min") || k.contains("সময়"))
            return "conv6";
        return "cat_converter";
    }

    /**
     * Icon key for a size kind: shoe/foot -> sneaker, clothing/shirt/
     * chest -> shirt, ring/finger -> ring, screen/display/tv ->
     * monitor; anything else the generic size parcel (cat_size).
     */
    public static String keyForSize(String kind) {
        String k = lower(kind);
        if (k.contains("shoe") || k.contains("foot") || k.contains("জুতা"))
            return "shoe";
        if (k.contains("cloth") || k.contains("shirt") || k.contains("chest")
                || k.contains("জামা") || k.contains("পোশাক")) return "clothing";
        if (k.contains("ring") || k.contains("finger") || k.contains("আংটি"))
            return "ring";
        if (k.contains("screen") || k.contains("display") || k.contains("tv")
                || k.contains("স্ক্রিন")) return "screen";
        return "cat_size";
    }

    /** Same artwork as a Drawable (for compound drawables, menus, …). */
    public static Drawable drawable(final String key, final boolean dark) {
        return new Drawable() {
            @Override public void draw(Canvas canvas) {
                Rect b = getBounds();
                drawIcon(canvas, key, new RectF(b), dark);
            }
            @Override public void setAlpha(int alpha) {}
            @Override public void setColorFilter(ColorFilter cf) {}
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
            @Override public int getIntrinsicWidth() { return 96; }
            @Override public int getIntrinsicHeight() { return 96; }
        };
    }

    public static class IconView extends View {
        private String key;
        private boolean dark;
        public IconView(Context ctx, String key, boolean dark) {
            super(ctx);
            this.key = key;
            this.dark = dark;
            setContentDescription(key);
        }
        public void setKey(String k) { key = k; setContentDescription(k); invalidate(); }
        public void setDark(boolean d) { dark = d; invalidate(); }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
            int s = (w > 0 && h > 0) ? Math.min(w, h) : Math.max(w, h);
            if (s <= 0) s = Math.round(44 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(s, s);
        }
        @Override protected void onDraw(Canvas canvas) {
            int s = Math.min(getWidth(), getHeight());
            if (s <= 0) return;
            float ox = (getWidth() - s) / 2f, oy = (getHeight() - s) / 2f;
            drawIcon(canvas, key, new RectF(ox, oy, ox + s, oy + s), dark);
        }
    }

    // ------------------------------------------------------- cached paints

    private static final Paint F = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint S = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint T = new Paint(Paint.ANTI_ALIAS_FLAG);
    static {
        F.setStyle(Paint.Style.FILL);
        S.setStyle(Paint.Style.STROKE);
        S.setStrokeCap(Paint.Cap.ROUND);
        S.setStrokeJoin(Paint.Join.ROUND);
        T.setTextAlign(Paint.Align.CENTER);
        T.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    // ------------------------------------------------------------- helpers
    // All coordinates are in a 100x100 box; drawIcon scales the canvas.

    private static String lower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.US);
    }

    private static int shade(int color, float f) {
        return Color.rgb(
            Math.min(255, Math.round(Color.red(color) * f)),
            Math.min(255, Math.round(Color.green(color) * f)),
            Math.min(255, Math.round(Color.blue(color) * f)));
    }

    private static int alpha(int color, int a) {
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private static void c(Canvas g, float cx, float cy, float r, int color) {
        F.setShader(null); F.setColor(color);
        g.drawCircle(cx, cy, r, F);
    }

    /** Sphere-ish radial gradient circle: highlight top-left, dark rim. */
    private static void gc(Canvas g, float cx, float cy, float r, int light, int base) {
        F.setShader(new RadialGradient(cx - r * 0.38f, cy - r * 0.42f, r * 1.55f,
            new int[]{light, base, shade(base, 0.55f)},
            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        g.drawCircle(cx, cy, r, F);
        F.setShader(null);
    }

    private static void e(Canvas g, float cx, float cy, float rx, float ry, int color) {
        F.setShader(null); F.setColor(color);
        g.drawOval(new RectF(cx - rx, cy - ry, cx + rx, cy + ry), F);
    }

    private static void rr(Canvas g, float l, float t, float r, float b, float rad, int color) {
        F.setShader(null); F.setColor(color);
        g.drawRoundRect(new RectF(l, t, r, b), rad, rad, F);
    }

    /** Vertical-gradient rounded rect (light top -> base bottom). */
    private static void grr(Canvas g, float l, float t, float r, float b, float rad,
                            int light, int base) {
        F.setShader(new LinearGradient(0, t, 0, b,
            new int[]{light, base, shade(base, 0.72f)},
            new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        g.drawRoundRect(new RectF(l, t, r, b), rad, rad, F);
        F.setShader(null);
    }

    private static void ln(Canvas g, float x1, float y1, float x2, float y2, float w, int color) {
        S.setShader(null); S.setColor(color); S.setStrokeWidth(w);
        g.drawLine(x1, y1, x2, y2, S);
    }

    private static void arc(Canvas g, float cx, float cy, float r,
                            float start, float sweep, float w, int color) {
        S.setShader(null); S.setColor(color); S.setStrokeWidth(w);
        g.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), start, sweep, false, S);
    }

    private static void ring(Canvas g, float cx, float cy, float r, float w, int color) {
        S.setShader(null); S.setColor(color); S.setStrokeWidth(w);
        g.drawCircle(cx, cy, r, S);
    }

    private static void pl(Canvas g, int color, float... pts) {
        Path p = new Path();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < pts.length; i += 2) p.lineTo(pts[i], pts[i + 1]);
        p.close();
        F.setShader(null); F.setColor(color);
        g.drawPath(p, F);
    }

    private static void tx(Canvas g, String s, float cx, float cy, float size, int color) {
        T.setShader(null); T.setColor(color); T.setTextSize(size);
        Paint.FontMetrics fm = T.getFontMetrics();
        g.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2f, T);
    }

    private static void shadow(Canvas g, boolean dark) {
        e(g, 50, 90, 30, 5.5f, dark ? 0x55000000 : 0x380A3D28);
    }

    private static void star(Canvas g, float cx, float cy, float r, int color) {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rad = (i % 2 == 0) ? r : r * 0.45f;
            float x = cx + (float) (rad * Math.cos(a)), y = cy + (float) (rad * Math.sin(a));
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.close();
        F.setShader(null); F.setColor(color);
        g.drawPath(p, F);
    }

    private static void heart(Canvas g, float cx, float cy, float s, int light, int base) {
        Path p = new Path();
        p.moveTo(cx, cy + s * 0.85f);
        p.cubicTo(cx - s * 1.25f, cy + s * 0.1f, cx - s * 0.85f, cy - s * 0.95f, cx, cy - s * 0.3f);
        p.cubicTo(cx + s * 0.85f, cy - s * 0.95f, cx + s * 1.25f, cy + s * 0.1f, cx, cy + s * 0.85f);
        p.close();
        F.setShader(new LinearGradient(0, cy - s, 0, cy + s, light, base, Shader.TileMode.CLAMP));
        g.drawPath(p, F);
        F.setShader(null);
        e(g, cx - s * 0.38f, cy - s * 0.38f, s * 0.2f, s * 0.13f, 0x66FFFFFF);
    }

    private static void drop(Canvas g, float cx, float cy, float s, int light, int base) {
        Path p = new Path();
        p.moveTo(cx, cy - s);
        p.cubicTo(cx + s * 0.75f, cy - s * 0.1f, cx + s * 0.72f, cy + s * 0.45f, cx, cy + s * 0.85f);
        p.cubicTo(cx - s * 0.72f, cy + s * 0.45f, cx - s * 0.75f, cy - s * 0.1f, cx, cy - s);
        p.close();
        F.setShader(new LinearGradient(0, cy - s, 0, cy + s, light, base, Shader.TileMode.CLAMP));
        g.drawPath(p, F);
        F.setShader(null);
        e(g, cx - s * 0.3f, cy + s * 0.25f, s * 0.16f, s * 0.26f, 0x77FFFFFF);
    }

    private static void flame(Canvas g, float cx, float cy, float s) {
        Path p = new Path();
        p.moveTo(cx + s * 0.15f, cy - s);
        p.cubicTo(cx + s * 0.85f, cy - s * 0.25f, cx + s * 0.8f, cy + s * 0.55f, cx, cy + s * 0.9f);
        p.cubicTo(cx - s * 0.8f, cy + s * 0.55f, cx - s * 0.75f, cy - s * 0.15f, cx - s * 0.25f, cy - s * 0.55f);
        p.cubicTo(cx - s * 0.1f, cy - s * 0.3f, cx + s * 0.05f, cy - s * 0.6f, cx + s * 0.15f, cy - s);
        p.close();
        F.setShader(new LinearGradient(0, cy - s, 0, cy + s,
            new int[]{0xFFFFC93C, 0xFFFF7A1A, 0xFFE63B12}, null, Shader.TileMode.CLAMP));
        g.drawPath(p, F);
        F.setShader(null);
        Path q = new Path();
        q.moveTo(cx, cy - s * 0.15f);
        q.cubicTo(cx + s * 0.42f, cy + s * 0.3f, cx + s * 0.35f, cy + s * 0.75f, cx, cy + s * 0.88f);
        q.cubicTo(cx - s * 0.35f, cy + s * 0.75f, cx - s * 0.42f, cy + s * 0.3f, cx, cy - s * 0.15f);
        q.close();
        F.setColor(0xFFFFE082); g.drawPath(q, F);
    }

    private static void bolt(Canvas g, float cx, float cy, float s, int color) {
        pl(g, color,
            cx + s * 0.28f, cy - s, cx - s * 0.55f, cy + s * 0.22f,
            cx - s * 0.02f, cy + s * 0.22f, cx - s * 0.3f, cy + s,
            cx + s * 0.58f, cy - s * 0.25f, cx + s * 0.05f, cy - s * 0.25f);
    }

    private static void cloud(Canvas g, float cx, float cy, float s, int light, int base) {
        gc(g, cx - s * 0.55f, cy + s * 0.12f, s * 0.5f, light, base);
        gc(g, cx + s * 0.05f, cy - s * 0.25f, s * 0.68f, light, base);
        gc(g, cx + s * 0.62f, cy + s * 0.15f, s * 0.45f, light, base);
        rr(g, cx - s * 1.02f, cy, cx + s * 1.05f, cy + s * 0.55f, s * 0.28f, base);
    }

    private static void doc(Canvas g, float l, float t, float r, float b, boolean dark) {
        grr(g, l, t, r, b, 5, 0xFFFFFFFF, dark ? 0xFFD8DEE8 : 0xFFEFF2F7);
        pl(g, 0xFFB9C4D6, r - 13, t, r, t + 13, r - 13, t + 13); // folded corner
    }

    private static void calendar(Canvas g, boolean dark, int head, String glyph) {
        shadow(g, dark);
        grr(g, 16, 20, 84, 86, 8, 0xFFFFFFFF, dark ? 0xFFDCE3EE : 0xFFF0F3F8);
        grr(g, 16, 20, 84, 40, 8, shade(head, 1.25f), head);
        rr(g, 16, 34, 84, 42, 2, head);
        ln(g, 32, 13, 32, 27, 6, 0xFF8A93A6);
        ln(g, 68, 13, 68, 27, 6, 0xFF8A93A6);
        if (glyph != null) tx(g, glyph, 50, 64, 34, shade(head, 0.85f));
    }

    private static void clockFace(Canvas g, float cx, float cy, float r, int rim, boolean dark) {
        gc(g, cx, cy, r, shade(rim, 1.3f), rim);
        gc(g, cx, cy, r * 0.82f, 0xFFFFFFFF, dark ? 0xFFDCE3EE : 0xFFF2F5FA);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            float x1 = cx + (float) (r * 0.68f * Math.sin(a));
            float y1 = cy - (float) (r * 0.68f * Math.cos(a));
            float x2 = cx + (float) (r * 0.76f * Math.sin(a));
            float y2 = cy - (float) (r * 0.76f * Math.cos(a));
            ln(g, x1, y1, x2, y2, r * 0.05f, 0xFF5B6577);
        }
        ln(g, cx, cy, cx, cy - r * 0.55f, r * 0.09f, 0xFF2B3242);
        ln(g, cx, cy, cx + r * 0.42f, cy + r * 0.18f, r * 0.09f, 0xFF2B3242);
        c(g, cx, cy, r * 0.1f, 0xFFE63B12);
    }

    private static void cake(Canvas g, boolean dark) {
        shadow(g, dark);
        grr(g, 20, 56, 80, 84, 5, 0xFFFFB3C7, 0xFFF06292);
        grr(g, 27, 38, 73, 58, 5, 0xFFFFF3E0, 0xFFFFCC80);
        for (int i = 0; i < 5; i++) c(g, 27 + i * 11.5f, 58, 4.5f, 0xFFFFF3E0); // icing drips
        float[] xs = {38, 50, 62};
        int[] cols = {0xFF42A5F5, 0xFFEF5350, 0xFF66BB6A};
        for (int i = 0; i < 3; i++) {
            rr(g, xs[i] - 2.5f, 22, xs[i] + 2.5f, 38, 2, cols[i]);
            e(g, xs[i], 17, 3.4f, 5.5f, 0xFFFFC93C);
            e(g, xs[i], 18, 1.6f, 2.8f, 0xFFFF8F00);
        }
        rr(g, 14, 84, 86, 89, 2.5f, dark ? 0xFF9AA7BC : 0xFFB9C4D6);
    }

    private static void car(Canvas g, int body) {
        shadow(g, true);
        pl(g, shade(body, 0.8f), 14, 66, 20, 50, 34, 48, 42, 34, 64, 34, 74, 48, 84, 52, 88, 66);
        grr(g, 12, 58, 88, 74, 7, shade(body, 1.25f), body);
        pl(g, 0xFFB3E5FC, 45, 38, 61, 38, 69, 48, 45, 48);
        pl(g, 0xFF81D4FA, 36, 48, 42, 38, 42, 48);
        c(g, 30, 74, 10, 0xFF263238); c(g, 30, 74, 4.5f, 0xFFCFD8DC);
        c(g, 70, 74, 10, 0xFF263238); c(g, 70, 74, 4.5f, 0xFFCFD8DC);
        e(g, 86, 63, 4, 3, 0xFFFFF59D);
        rr(g, 12, 62, 17, 68, 2, 0xFFEF5350);
    }

    /** Generic fallback: grey disc + "?" — never another icon's drawing. */
    private static void genericIcon(Canvas g, boolean dark) {
        shadow(g, dark);
        gc(g, 50, 50, 36, 0xFFB0BEC5, 0xFF607D8B);
        tx(g, "?", 50, 51, 44, 0xFFFFFFFF);
    }

    /** The calculator itself (UI "calculator" key; cat_math is a board). */
    private static void calculatorIcon(Canvas g, boolean dark) {
        shadow(g, dark);
        grr(g, 18, 14, 82, 88, 9, 0xFF37474F, 0xFF1C262C);
        grr(g, 27, 23, 73, 40, 4, 0xFFDFF5D2, 0xFFAED581);
        tx(g, "123", 50, 32, 15, 0xFF33691E);
        int[] cols = {0xFFECEFF1, 0xFFECEFF1, 0xFFFFCA28, 0xFFECEFF1,
                      0xFFECEFF1, 0xFFEF5350, 0xFFECEFF1, 0xFFECEFF1, 0xFF66BB6A};
        for (int i = 0; i < 9; i++)
            rr(g, 27 + (i % 3) * 17, 47 + (i / 3) * 13, 41 + (i % 3) * 17, 57 + (i / 3) * 13, 3, cols[i]);
    }

    // --------------------------------------------------------------- planets


    /** Terminator shadow + rim light so spheres look 3D, not flat circles. */
    private static void shadeSphere(Canvas g, float r) {
        g.save();
        Path clip = new Path(); clip.addCircle(50, 50, r, Path.Direction.CW);
        g.clipPath(clip);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(50 - r * 0.2f, 50, 50 + r, 50,
                new int[]{0x00000000, 0x18000000, 0x66000000},
                new float[]{0.45f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        g.drawCircle(50, 50, r, p);
        p.setShader(new RadialGradient(50 - r * 0.45f, 50 - r * 0.5f, r * 0.9f,
                0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        g.drawCircle(50, 50, r, p);
        g.restore();
        arc(g, 50, 50, r - 0.8f, 140, 90, 1.6f, 0x66FFFFFF); // rim light
    }
    private static void planet(Canvas g, String name, boolean dark) {
        shadow(g, dark);
        if (name.equals("sun")) {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                float x1 = 50 + (float) (36 * Math.cos(a)), y1 = 50 + (float) (36 * Math.sin(a));
                float x2 = 50 + (float) (45 * Math.cos(a)), y2 = 50 + (float) (45 * Math.sin(a));
                ln(g, x1, y1, x2, y2, 5.5f, i % 2 == 0 ? 0xFFFFA726 : 0xFFFFCA28);
            }
            gc(g, 50, 50, 31, 0xFFFFF59D, 0xFFFFB300);
            c(g, 40, 42, 5, 0x55FF8F00); c(g, 60, 58, 6.5f, 0x44FF8F00); c(g, 58, 38, 3.5f, 0x55FF8F00);
        } else if (name.equals("moon")) {
            gc(g, 50, 50, 34, 0xFFF5F7FA, 0xFFB8C0CC);
            int cr = 0xFF98A2B3;
            c(g, 38, 40, 7, cr); c(g, 38, 40, 5, 0xFFC7CEDA);
            c(g, 60, 56, 9, cr); c(g, 60, 56, 6.5f, 0xFFC7CEDA);
            c(g, 56, 32, 4.5f, cr); c(g, 34, 62, 5, cr); c(g, 68, 40, 3.5f, cr);
            star(g, 84, 18, 6, 0xFFFFD54F); star(g, 14, 26, 4.5f, 0xFFFFD54F);
        } else if (name.equals("mercury")) {
            gc(g, 50, 50, 32, 0xFFD7CCC8, 0xFF8D7B72);
            c(g, 40, 42, 6, 0xFF6D5B53); c(g, 61, 58, 7.5f, 0xFF6D5B53);
            c(g, 58, 36, 4, 0xFF6D5B53); c(g, 36, 63, 4.5f, 0xFF6D5B53);
        } else if (name.equals("venus")) {
            gc(g, 50, 50, 33, 0xFFFFE0B2, 0xFFD98E4A);
            arc(g, 50, 44, 24, 15, 150, 6, 0x66FFF3E0);
            arc(g, 50, 58, 27, 200, 130, 6, 0x55B26A2E);
            arc(g, 50, 50, 17, 300, 120, 5, 0x66FFF3E0);
        } else if (name.equals("earth")) {
            // Deep ocean sphere with recognisable continent shapes
            // (Africa/Europe/Asia side), not cartoon green spots.
            gc(g, 50, 50, 34, 0xFF4FA3E0, 0xFF0B3D91);
            g.save();
            Path eclip = new Path(); eclip.addCircle(50, 50, 34, Path.Direction.CW);
            g.clipPath(eclip);
            int land = 0xFF2E7D32, land2 = 0xFF558B2F, dry = 0xFFC2A15C;
            // Africa
            pl(g, land, 42,38, 56,36, 60,44, 56,52, 52,66, 47,72, 43,60, 40,48);
            pl(g, dry, 43,40, 55,38, 58,44, 48,47, 42,45); // Sahara
            // Europe + Asia
            pl(g, land2, 36,30, 48,24, 66,26, 78,34, 70,42, 58,38, 46,36, 38,36);
            pl(g, land, 60,42, 72,44, 68,54, 62,50); // SE Asia
            e(g, 30, 52, 5, 8, land2); // South America edge
            // cloud swirls
            arc(g, 50, 44, 28, 195, 75, 3.5f, 0x99FFFFFF);
            arc(g, 50, 62, 25, 15, 85, 3.5f, 0x88FFFFFF);
            arc(g, 50, 54, 30, 300, 55, 3, 0x77FFFFFF);
            e(g, 50, 18, 10, 3.5f, 0xFFFFFFFF); // polar ice
            g.restore();
            ring(g, 50, 50, 34.5f, 1.6f, 0x665FB4E8); // atmosphere rim
        } else if (name.equals("mars")) {
            gc(g, 50, 50, 33, 0xFFFFAB91, 0xFFC1440E);
            e(g, 50, 20, 11, 5.5f, 0xFFFFF3E0); // polar cap
            e(g, 40, 55, 13, 8, 0xFF8E2F08); e(g, 63, 42, 8, 6, 0xFF9E3B10);
            c(g, 58, 66, 4.5f, 0xFF8E2F08); c(g, 34, 38, 3.5f, 0xFF8E2F08);
        } else if (name.equals("jupiter")) {
            gc(g, 50, 50, 34, 0xFFFFE0B2, 0xFFC89B6A);
            g.save();
            Path clip = new Path(); clip.addCircle(50, 50, 34, Path.Direction.CW);
            g.clipPath(clip);
            int[] bands = {0xFFE8C39A, 0xFFB07B4F, 0xFFF3D9B8, 0xFFC98A5A, 0xFFE8C39A, 0xFFA9713F};
            for (int i = 0; i < bands.length; i++)
                rr(g, 14, 16 + i * 11.5f, 86, 27.5f + i * 11.5f, 0, bands[i]);
            e(g, 62, 62, 11, 6.5f, 0xFFD84315); // Great Red Spot
            e(g, 62, 62, 6.5f, 3.6f, 0xFFFF7043);
            g.restore();
            gc(g, 38, 34, 12, 0x33FFFFFF, 0x00FFFFFF);
        } else if (name.equals("saturn")) {
            // back half of rings
            S.setShader(null); S.setColor(0xFFC9A86A); S.setStrokeWidth(7);
            g.drawArc(new RectF(6, 34, 94, 68), 180, 180, false, S);
            gc(g, 50, 50, 27, 0xFFFFE9C4, 0xFFD9B878);
            arc(g, 50, 46, 20, 20, 140, 5, 0x55B8934F);
            arc(g, 50, 56, 22, 25, 130, 5, 0x44B8934F);
            // front half of rings
            S.setColor(0xFFE3C98F); S.setStrokeWidth(7);
            g.drawArc(new RectF(6, 34, 94, 68), 0, 180, false, S);
            S.setColor(0xFFB8934F); S.setStrokeWidth(2.5f);
            g.drawArc(new RectF(2, 30, 98, 72), 5, 170, false, S);
        } else if (name.equals("uranus")) {
            S.setShader(null); S.setColor(0xFF9ADBE8); S.setStrokeWidth(4);
            g.drawArc(new RectF(12, 36, 88, 66), 0, 180, false, S);
            gc(g, 50, 50, 30, 0xFFC8F4F7, 0xFF4FB3BF);
            arc(g, 50, 48, 21, 25, 130, 5, 0x55FFFFFF);
            S.setColor(0xFFBDEFF5); S.setStrokeWidth(4);
            g.drawArc(new RectF(12, 36, 88, 66), 180, 180, false, S);
        } else if (name.equals("neptune")) {
            gc(g, 50, 50, 33, 0xFF82B1FF, 0xFF1A3FA0);
            arc(g, 50, 42, 23, 15, 140, 6, 0x66448AFF);
            arc(g, 50, 60, 25, 210, 120, 5, 0x88BBDEFB);
            e(g, 60, 44, 8, 4.5f, 0xFF0D2B73); // dark storm
            e(g, 38, 64, 7, 3, 0xCCFFFFFF);
        } else if (name.equals("pluto")) {
            gc(g, 50, 50, 29, 0xFFFFE3C2, 0xFFB08968);
            heart(g, 50, 52, 13, 0xFFFFF3E0, 0xFFE8C39A); // heart-shaped plain
            c(g, 34, 34, 4, 0xFF8A6A4F); c(g, 66, 68, 5, 0xFF8A6A4F);
            star(g, 82, 20, 5, 0xFFFFD54F);
        } else { // unknown body: plain grey sphere + ?, never Pluto
            gc(g, 50, 50, 32, 0xFFCFD8DC, 0xFF78909C);
            c(g, 38, 42, 5, 0xFF607D8B); c(g, 62, 60, 6, 0xFF607D8B);
            tx(g, "?", 50, 51, 36, 0xFFFFFFFF);
        }

        // ---- realism pass: surface detail + terminator shading ----
        if (name.equals("sun")) {
            ring(g, 50, 50, 36, 3, 0x55FFB300); ring(g, 50, 50, 41, 2, 0x33FF8F00);
            float[][] gr={{38,38,2.2f},{52,34,1.8f},{64,46,2.4f},{44,58,2f},{58,64,1.7f},{34,52,1.6f},{68,60,1.5f},{48,46,1.4f}};
            for (float[] d : gr) c(g, d[0], d[1], d[2], 0x66E65100);
        } else if (name.equals("moon")) {
            e(g, 40, 42, 12, 10, 0x44909AA8); e(g, 60, 58, 10, 8, 0x44909AA8); // maria
            float[][] cr={{30,50,2.6f},{48,66,2.2f},{70,52,2.4f},{52,26,2f},{66,70,1.8f}};
            for (float[] d : cr) { c(g, d[0], d[1], d[2], 0xFF8B95A5); c(g, d[0]-0.6f, d[1]-0.6f, d[2]*0.6f, 0xFFD5DBE4); }
            shadeSphere(g, 34);
        } else if (name.equals("mercury")) {
            float[][] cr={{32,44,2.4f},{52,68,2.8f},{68,44,2.2f},{46,30,2f},{62,62,1.8f},{38,66,1.7f}};
            for (float[] d : cr) { c(g, d[0], d[1], d[2], 0xFF5D4A42); c(g, d[0]-0.5f, d[1]-0.5f, d[2]*0.55f, 0xFFCBB9AE); }
            shadeSphere(g, 32);
        } else if (name.equals("venus")) {
            arc(g, 50, 38, 26, 160, 120, 4, 0x55FFFFFF);
            arc(g, 50, 66, 24, 30, 110, 4, 0x44A85E28);
            shadeSphere(g, 33);
        } else if (name.equals("earth")) {
            shadeSphere(g, 34);
        } else if (name.equals("mars")) {
            e(g, 52, 62, 14, 5, 0x668E2F08); // dark basalt band
            c(g, 44, 34, 2.6f, 0xFF7A2806); c(g, 66, 56, 2.2f, 0xFF7A2806);
            shadeSphere(g, 33);
        } else if (name.equals("jupiter")) {
            arc(g, 50, 34, 30, 195, 90, 3, 0x66FFF8E1);
            arc(g, 50, 72, 28, 20, 80, 3, 0x558D5A33);
            shadeSphere(g, 34);
        } else if (name.equals("saturn")) {
            shadeSphere(g, 27);
            S.setShader(null); S.setColor(0xFFE3C98F); S.setStrokeWidth(7);
            g.drawArc(new RectF(6, 34, 94, 68), 0, 180, false, S); // front ring over shadow
            S.setColor(0xFF8A6D3B); S.setStrokeWidth(1.8f);
            g.drawArc(new RectF(10, 37, 90, 65), 8, 164, false, S); // Cassini gap line
        } else if (name.equals("uranus")) {
            arc(g, 50, 58, 24, 25, 110, 3.5f, 0x44FFFFFF);
            shadeSphere(g, 30);
        } else if (name.equals("neptune")) {
            arc(g, 50, 52, 27, 180, 100, 3.5f, 0x88E3F2FD);
            e(g, 42, 36, 6, 2.4f, 0xDDFFFFFF);
            shadeSphere(g, 33);
        } else if (name.equals("pluto")) {
            e(g, 38, 62, 8, 6, 0x558A6A4F);
            shadeSphere(g, 29);
        } else {
            shadeSphere(g, 32);
        }
    }

    // ----------------------------------------------------------------- coins

    private static void coinBase(Canvas g, int light, int base, boolean dark) {
        shadow(g, dark);
        gc(g, 50, 50, 38, light, base);
        ring(g, 50, 50, 31, 2.5f, alpha(shade(base, 0.6f), 160));
        arc(g, 50, 50, 34, 200, 90, 4, 0x55FFFFFF);
    }

    private static void coin(Canvas g, String sym, boolean dark) {
        if (sym.equals("btc") || sym.equals("bitcoin")) {
            coinBase(g, 0xFFFFC46B, 0xFFF7931A, dark);
            tx(g, "B", 51, 51, 46, 0xFFFFFFFF);
            ln(g, 45, 24, 45, 76, 4.5f, 0xFFFFFFFF);
            ln(g, 53, 24, 53, 76, 4.5f, 0xFFFFFFFF);
        } else if (sym.equals("eth") || sym.equals("ethereum")) {
            coinBase(g, 0xFFB9C6F2, 0xFF627EEA, dark);
            pl(g, 0xFFFFFFFF, 50, 22, 66, 52, 50, 63, 34, 52);
            pl(g, 0xFFD6DEFA, 50, 68, 66, 57, 50, 80, 34, 57);
            pl(g, 0xFF9FB2EC, 50, 22, 50, 63, 34, 52);
        } else if (sym.equals("bnb")) {
            coinBase(g, 0xFF3A3F47, 0xFF1E2329, dark);
            int y = 0xFFF0B90B;
            pl(g, y, 50, 26, 60, 36, 50, 46, 40, 36);
            pl(g, y, 32, 44, 42, 54, 32, 64, 22, 54);
            pl(g, y, 68, 44, 78, 54, 68, 64, 58, 54);
            pl(g, y, 50, 54, 60, 64, 50, 74, 40, 64);
            pl(g, y, 50, 44, 56, 50, 50, 56, 44, 50);
        } else if (sym.equals("usdt") || sym.equals("tether")) {
            coinBase(g, 0xFF3EC6A7, 0xFF26A17B, dark);
            tx(g, "T", 50, 54, 46, 0xFFFFFFFF);
            ln(g, 32, 44, 68, 44, 5, 0xFFFFFFFF);
            ln(g, 32, 54, 68, 54, 5, 0xFFFFFFFF);
        } else if (sym.equals("sol") || sym.equals("solana")) {
            coinBase(g, 0xFF3B2E5E, 0xFF14101F, dark);
            int[] cols = {0xFF00FFA3, 0xFF03E1FF, 0xFFDC1FFF};
            for (int i = 0; i < 3; i++) {
                float y = 33 + i * 15;
                pl(g, cols[i], 36, y, 70, y, 64, y + 9, 30, y + 9);
            }
        } else if (sym.equals("xrp") || sym.equals("ripple")) {
            coinBase(g, 0xFF4A4A52, 0xFF232328, dark);
            tx(g, "X", 50, 51, 48, 0xFFFFFFFF);
            c(g, 50, 50, 5, 0xFF232328);
        } else if (sym.equals("doge") || sym.equals("dogecoin")) {
            coinBase(g, 0xFFF2D98C, 0xFFC2A633, dark);
            tx(g, "Ð", 50, 51, 46, 0xFFFFFFFF);
        } else if (sym.equals("ada") || sym.equals("cardano")) {
            coinBase(g, 0xFF2E5CFF, 0xFF0033AD, dark);
            c(g, 50, 50, 6, 0xFFFFFFFF);
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                c(g, 50 + (float) (15 * Math.cos(a)), 50 + (float) (15 * Math.sin(a)), 4.5f, 0xFFFFFFFF);
                double a2 = a + Math.PI / 6;
                c(g, 50 + (float) (25 * Math.cos(a2)), 50 + (float) (25 * Math.sin(a2)), 3, 0xFFB9CCFF);
            }
        } else if (sym.equals("trx") || sym.equals("tron")) {
            coinBase(g, 0xFFFF7A6B, 0xFFEB0029, dark);
            pl(g, 0xFFFFFFFF, 30, 32, 72, 40, 46, 74);
            pl(g, 0xFFFFC4BC, 30, 32, 46, 74, 42, 46);
        } else if (sym.equals("ton") || sym.equals("toncoin")) {
            coinBase(g, 0xFF5AC8FA, 0xFF0098EA, dark);
            pl(g, 0xFFFFFFFF, 30, 38, 70, 38, 50, 72);
            pl(g, 0xFFBDE9FF, 30, 38, 50, 50, 70, 38, 50, 72);
        } else if (sym.equals("bdt")) { // taka, green like the notes
            coinBase(g, 0xFFA5D6A7, 0xFF2E7D32, dark);
            tx(g, "৳", 50, 51, 44, 0xFFFFFFFF);
        } else if (sym.equals("usd")) {
            coinBase(g, 0xFF90CAF9, 0xFF1565C0, dark);
            tx(g, "$", 50, 51, 44, 0xFFFFFFFF);
        } else if (sym.equals("eur")) {
            coinBase(g, 0xFF9FA8DA, 0xFF283593, dark);
            tx(g, "€", 50, 51, 42, 0xFFFFFFFF);
        } else if (sym.equals("gbp")) {
            coinBase(g, 0xFFCE93D8, 0xFF6A1B9A, dark);
            tx(g, "£", 50, 51, 42, 0xFFFFFFFF);
        } else if (sym.equals("inr")) {
            coinBase(g, 0xFFFFCC80, 0xFFEF6C00, dark);
            tx(g, "₹", 50, 51, 42, 0xFFFFFFFF);
        } else if (sym.equals("jpy")) {
            coinBase(g, 0xFFFFAB91, 0xFFC62828, dark);
            tx(g, "¥", 50, 51, 42, 0xFFFFFFFF);
        } else if (sym.equals("cny")) {
            coinBase(g, 0xFFFFCDD2, 0xFFAD1457, dark);
            tx(g, "¥", 50, 51, 42, 0xFFFFFFFF);
        } else if (sym.equals("coin") || sym.equals("generic") || sym.isEmpty()) {
            // The plain money coin (cat_money). Only reached when the
            // caller asked for a generic coin, not for a real symbol.
            coinBase(g, 0xFFFFE082, 0xFFF9A825, dark);
            tx(g, "৳", 50, 51, 44, 0xFF7A4A00);
        } else {
            // Unknown crypto/fiat symbol: a coin bearing its own
            // letters, so 250 listed coins never all look like taka
            // or like each other.
            coinBase(g, 0xFFB39DDB, 0xFF5E35B1, dark);
            String label = sym.toUpperCase(Locale.US);
            if (label.length() > 4) label = label.substring(0, 4);
            tx(g, label, 50, 51, label.length() <= 2 ? 34
                    : label.length() == 3 ? 27 : 21, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------ categories

    private static void category(Canvas g, String key, boolean dark) {
        if (key.equals("cat_money")) {
            coin(g, "coin", dark);
        } else if (key.equals("cat_home")) {
            shadow(g, dark);
            pl(g, 0xFF8D4E2A, 50, 12, 90, 46, 78, 46, 78, 40, 22, 40, 22, 46, 10, 46);
            pl(g, 0xFFB5651D, 50, 12, 90, 46, 78, 46, 50, 22);
            grr(g, 26, 44, 74, 86, 3, 0xFFFFE9C4, 0xFFF2C879);
            grr(g, 43, 58, 57, 86, 6, 0xFF8D4E2A, 0xFF6D3B1E);
            c(g, 53, 72, 2.2f, 0xFFFFD54F);
            rr(g, 30, 52, 39, 61, 2, 0xFF81D4FA); rr(g, 61, 52, 70, 61, 2, 0xFF81D4FA);
        } else if (key.equals("cat_study")) {
            shadow(g, dark);
            pl(g, 0xFF37474F, 50, 26, 92, 44, 50, 62, 8, 44);
            pl(g, 0xFF546E7A, 50, 26, 92, 44, 50, 52, 8, 44);
            Path p = new Path();
            p.moveTo(30, 54); p.lineTo(30, 74);
            p.cubicTo(40, 82, 60, 82, 70, 74); p.lineTo(70, 54);
            p.cubicTo(60, 62, 40, 62, 30, 54); p.close();
            F.setShader(new LinearGradient(0, 52, 0, 84, 0xFF455A64, 0xFF263238, Shader.TileMode.CLAMP));
            g.drawPath(p, F); F.setShader(null);
            ln(g, 92, 44, 92, 68, 4, 0xFFFFC93C);
            c(g, 92, 72, 5, 0xFFFFA726);
        } else if (key.equals("cat_body")) {
            shadow(g, dark);
            heart(g, 50, 52, 32, 0xFFFF8A80, 0xFFE53935);
            Path p = new Path();
            p.moveTo(24, 54); p.lineTo(40, 54); p.lineTo(46, 40);
            p.lineTo(54, 66); p.lineTo(59, 54); p.lineTo(76, 54);
            S.setShader(null); S.setColor(0xFFFFFFFF); S.setStrokeWidth(4.5f);
            g.drawPath(p, S);
        } else if (key.equals("cat_converter")) {
            shadow(g, dark);
            arc(g, 50, 50, 30, -160, 190, 11, 0xFF26A69A);
            arc(g, 50, 50, 30, 20, 190, 11, 0xFF5E35B1);
            pl(g, 0xFF26A69A, 78, 22, 86, 40, 66, 38);
            pl(g, 0xFF5E35B1, 22, 78, 14, 60, 34, 62);
        } else if (key.equals("cat_math")) { // board: pi, root, x-squared
            shadow(g, dark);
            grr(g, 12, 16, 88, 80, 7, 0xFF2E5E4E, 0xFF17453A);
            S.setShader(null); S.setColor(0xFF8D5A2B); S.setStrokeWidth(6);
            g.drawRoundRect(new RectF(12, 16, 88, 80), 7, 7, S); // frame
            tx(g, "π", 34, 42, 34, 0xFFFFFFFF);
            tx(g, "√x", 66, 42, 26, 0xFFFFF59D);
            tx(g, "x²", 34, 68, 26, 0xFFA5D6A7);
            tx(g, "÷", 66, 68, 32, 0xFFFFAB91);
            ln(g, 30, 80, 24, 92, 6, 0xFF8D5A2B);
            ln(g, 70, 80, 76, 92, 6, 0xFF8D5A2B);
        } else if (key.equals("cat_time")) { // hourglass
            shadow(g, dark);
            rr(g, 28, 10, 72, 19, 4, 0xFF5E35B1);
            rr(g, 28, 81, 72, 90, 4, 0xFF5E35B1);
            Path glass = new Path();
            glass.moveTo(34, 19); glass.lineTo(66, 19);
            glass.cubicTo(66, 38, 54, 44, 50, 50);
            glass.cubicTo(54, 56, 66, 62, 66, 81);
            glass.lineTo(34, 81);
            glass.cubicTo(34, 62, 46, 56, 50, 50);
            glass.cubicTo(46, 44, 34, 38, 34, 19);
            glass.close();
            F.setShader(new LinearGradient(0, 18, 0, 82,
                0xFFE3F2FD, 0xFFBBDEFB, Shader.TileMode.CLAMP));
            g.drawPath(glass, F); F.setShader(null);
            pl(g, 0xFFFFB300, 40, 26, 60, 26, 50, 46); // top sand
            ln(g, 50, 48, 50, 70, 3.5f, 0xFFFFB300);   // falling stream
            pl(g, 0xFFFF8F00, 38, 81, 62, 81, 50, 66); // bottom sand
            ln(g, 32, 19, 32, 81, 5, 0xFF7E57C2);
            ln(g, 68, 19, 68, 81, 5, 0xFF7E57C2);
        } else if (key.equals("cat_land")) { // hills, fence, sun
            shadow(g, dark);
            gc(g, 76, 24, 11, 0xFFFFF59D, 0xFFFFB300);
            Path hill = new Path();
            hill.moveTo(6, 86); hill.cubicTo(20, 48, 44, 40, 60, 56);
            hill.cubicTo(74, 68, 86, 66, 94, 86); hill.close();
            F.setShader(new LinearGradient(0, 40, 0, 88,
                0xFF81C784, 0xFF2E7D32, Shader.TileMode.CLAMP));
            g.drawPath(hill, F); F.setShader(null);
            Path hill2 = new Path();
            hill2.moveTo(6, 86); hill2.cubicTo(26, 62, 52, 60, 70, 74);
            hill2.cubicTo(82, 82, 90, 82, 94, 86); hill2.close();
            F.setColor(0xFF43A047); g.drawPath(hill2, F);
            for (int i = 0; i < 4; i++) { // fence posts
                float x = 24 + i * 16;
                rr(g, x, 58 - (i % 2) * 4, x + 5, 76 - (i % 2) * 4, 2, 0xFF8D5A2B);
            }
            ln(g, 20, 64, 78, 60, 4, 0xFFA9713F);
            gc(g, 22, 34, 10, 0xFF66BB6A, 0xFF2E7D32); // tree
            rr(g, 20, 40, 25, 54, 2, 0xFF6D3B1E);
        } else if (key.equals("cat_weight")) { // bathroom scale + dial
            shadow(g, dark);
            grr(g, 18, 22, 82, 86, 12, 0xFFECEFF1, 0xFFB0BEC5);
            grr(g, 24, 28, 76, 80, 9, 0xFF4DB6AC, 0xFF00796B);
            gc(g, 50, 46, 15, 0xFFFFFFFF, 0xFFDCE3EE);
            arc(g, 50, 46, 10, 180, 180, 4, 0xFFEF5350);
            ln(g, 50, 46, 57, 39, 3.5f, 0xFF37474F);
            c(g, 50, 46, 3, 0xFF37474F);
            e(g, 38, 72, 8, 5, 0x66000000);
            e(g, 62, 72, 8, 5, 0x66000000);
            tx(g, "kg", 50, 66, 13, 0xFFFFFFFF);
        } else if (key.equals("cat_length")) { // tape measure
            shadow(g, dark);
            grr(g, 12, 34, 52, 82, 12, 0xFFFFCA28, 0xFFFF8F00);
            gc(g, 32, 58, 13, 0xFF37474F, 0xFF102027);
            gc(g, 32, 58, 6, 0xFFFFE082, 0xFFFFB300);
            grr(g, 48, 50, 94, 66, 3, 0xFFFFF8E1, 0xFFFFE082); // extended tape
            for (int i = 0; i < 5; i++) {
                float x = 56 + i * 8.5f;
                ln(g, x, 50, x, i % 2 == 0 ? 60 : 56, 2.5f, 0xFF6D4C00);
            }
            rr(g, 90, 46, 96, 70, 2, 0xFF546E7A); // end hook
        } else if (key.equals("cat_temperature")) { // thermometer, sun+snow
            shadow(g, dark);
            gc(g, 24, 26, 12, 0xFFFFF59D, 0xFFFFB300);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                ln(g, 24 + (float) (15 * Math.cos(a)), 26 + (float) (15 * Math.sin(a)),
                      24 + (float) (19 * Math.cos(a)), 26 + (float) (19 * Math.sin(a)),
                      3.5f, 0xFFFFA726);
            }
            grr(g, 52, 10, 68, 66, 8, 0xFFFFFFFF, dark ? 0xFFC9D2E0 : 0xFFDCE3EE);
            rr(g, 56, 34, 64, 66, 4, 0xFFEF5350);
            gc(g, 60, 76, 15, 0xFFFF8A80, 0xFFC62828);
            int snow = dark ? 0xFFBBDEFB : 0xFF42A5F5;
            for (int i = 0; i < 3; i++) {
                double a = i * Math.PI / 3;
                ln(g, 24 - (float) (11 * Math.cos(a)), 72 - (float) (11 * Math.sin(a)),
                      24 + (float) (11 * Math.cos(a)), 72 + (float) (11 * Math.sin(a)),
                      4, snow);
            }
            c(g, 24, 72, 3.5f, snow);
        } else if (key.equals("cat_size")) { // parcel + dimension arrows
            shadow(g, dark);
            grr(g, 26, 34, 78, 82, 5, 0xFFD7A86E, 0xFFB07B4F);
            rr(g, 26, 34, 78, 48, 5, 0xFFC08A52);
            ln(g, 52, 34, 52, 82, 5, 0xFF8D5A2B);
            ln(g, 26, 48, 78, 48, 4, 0xFF8D5A2B);
            int ar = 0xFF1565C0;
            ln(g, 26, 24, 78, 24, 5, ar);
            pl(g, ar, 26, 24, 36, 18, 36, 30);
            pl(g, ar, 78, 24, 68, 18, 68, 30);
            ln(g, 88, 34, 88, 82, 5, ar);
            pl(g, ar, 88, 34, 82, 44, 94, 44);
            pl(g, ar, 88, 82, 82, 72, 94, 72);
        } else if (key.equals("cat_ledger")) { // green ledger, ৳ + lines
            shadow(g, dark);
            grr(g, 24, 10, 82, 90, 6, 0xFF2E7D32, 0xFF1B5E20);
            rr(g, 24, 10, 35, 90, 5, 0xFF14401A);
            grr(g, 42, 20, 74, 46, 4, 0xFFFFF8E1, 0xFFFFECB3);
            tx(g, "৳", 58, 34, 22, 0xFF2E7D32);
            rr(g, 42, 56, 74, 61, 2.5f, 0xFFA5D6A7);
            rr(g, 42, 66, 68, 71, 2.5f, 0xFF81C784);
            rr(g, 42, 76, 72, 81, 2.5f, 0xFFA5D6A7);
            ln(g, 78, 62, 90, 50, 6, 0xFFFFB300); // pencil
            pl(g, 0xFFFFE0B2, 90, 50, 94, 44, 84, 46);
        } else if (key.equals("cat_science")) { // atom
            shadow(g, dark);
            int[] cols = {0xFF42A5F5, 0xFF66BB6A, 0xFFFFA726};
            for (int i = 0; i < 3; i++) {
                g.save(); g.rotate(i * 60, 50, 50);
                S.setShader(null); S.setColor(cols[i]); S.setStrokeWidth(5);
                g.drawOval(new RectF(10, 32, 90, 68), S);
                c(g, 90, 50, 6, cols[i]); // electron
                g.restore();
            }
            gc(g, 50, 50, 12, 0xFFFF8A80, 0xFFC62828); // nucleus
            c(g, 46, 46, 3.5f, 0x66FFFFFF);
        } else if (key.equals("cat_digital")) { // circuit chip
            shadow(g, dark);
            for (int i = 0; i < 4; i++) {
                float t = 30 + i * 13.5f;
                rr(g, t, 12, t + 6, 24, 2, 0xFF90A4AE);
                rr(g, t, 76, t + 6, 88, 2, 0xFF90A4AE);
                rr(g, 12, t, 24, t + 6, 2, 0xFF90A4AE);
                rr(g, 76, t, 88, t + 6, 2, 0xFF90A4AE);
            }
            grr(g, 24, 24, 76, 76, 8, 0xFF37474F, 0xFF102027);
            grr(g, 36, 36, 64, 64, 5, 0xFF26A69A, 0xFF00695C);
            tx(g, "01", 50, 51, 20, 0xFFFFFFFF);
            c(g, 31, 31, 3, 0xFFFFD54F);
        } else if (key.equals("cat_liveprices")) { // tag + chart + live dot
            shadow(g, dark);
            Path tag = new Path();
            tag.moveTo(14, 26); tag.lineTo(58, 12); tag.lineTo(88, 42);
            tag.lineTo(56, 88); tag.lineTo(14, 62); tag.close();
            F.setShader(new LinearGradient(0, 10, 0, 90,
                0xFF26A69A, 0xFF00695C, Shader.TileMode.CLAMP));
            g.drawPath(tag, F); F.setShader(null);
            c(g, 30, 32, 6, dark ? 0xFF20242C : 0xFFFFFFFF);
            ring(g, 30, 32, 6, 3, 0xFFB2DFDB);
            Path lp = new Path();
            lp.moveTo(30, 68); lp.lineTo(44, 54); lp.lineTo(54, 62);
            lp.lineTo(70, 42);
            S.setShader(null); S.setColor(0xFFFFFFFF); S.setStrokeWidth(5.5f);
            g.drawPath(lp, S);
            c(g, 70, 42, 6, 0xFFFF5252);
            ring(g, 70, 42, 11, 3.5f, 0xAAFF5252);
        } else if (key.equals("cat_notebook")) {
            shadow(g, dark);
            grr(g, 26, 12, 80, 88, 6, 0xFF7E57C2, 0xFF4527A0);
            rr(g, 26, 12, 36, 88, 5, 0xFF311B92);
            for (int i = 0; i < 5; i++) ring(g, 31, 24 + i * 14, 4, 3, 0xFFCFD8DC);
            rr(g, 44, 26, 72, 33, 3, 0xFFFFFFFF);
            rr(g, 44, 42, 72, 47, 2.5f, 0xFFB39DDB);
            rr(g, 44, 54, 66, 59, 2.5f, 0xFFB39DDB);
            rr(g, 44, 66, 70, 71, 2.5f, 0xFFB39DDB);
        } else {
            genericIcon(g, dark); // unknown category, not the notebook
        }
    }

    // ----------------------------------------------------------------- tools

    private static void tool(Canvas g, String id, boolean dark) {
        switch (id) {
        case "emi": // calendar + taka
            calendar(g, dark, 0xFF1565C0, null);
            gc(g, 62, 66, 17, 0xFFFFE082, 0xFFF9A825);
            tx(g, "৳", 62, 67, 22, 0xFF7A4A00);
            rr(g, 26, 50, 44, 56, 3, 0xFF90CAF9); rr(g, 26, 62, 40, 68, 3, 0xFFBBDEFB);
            break;
        case "sinterest": // coin + simple up arrow
            coin(g, "coin", dark);
            ln(g, 24, 76, 58, 42, 7, 0xFF2E7D32);
            pl(g, 0xFF2E7D32, 44, 38, 64, 36, 62, 56);
            break;
        case "cinterest": // rising chart
            shadow(g, dark);
            grr(g, 14, 16, 86, 86, 8, 0xFFFFFFFF, dark ? 0xFFD8DEE8 : 0xFFEFF2F7);
            ln(g, 24, 78, 24, 26, 4, 0xFFB0BEC5); ln(g, 24, 78, 78, 78, 4, 0xFFB0BEC5);
            rr(g, 30, 60, 40, 78, 2, 0xFF81C784); rr(g, 44, 48, 54, 78, 2, 0xFF66BB6A);
            rr(g, 58, 34, 68, 78, 2, 0xFF43A047);
            ln(g, 28, 62, 70, 28, 5, 0xFFE65100);
            pl(g, 0xFFE65100, 58, 24, 76, 24, 72, 40);
            break;
        case "discount": { // price tag
            shadow(g, dark);
            Path p = new Path();
            p.moveTo(18, 30); p.lineTo(56, 14); p.lineTo(86, 44); p.lineTo(52, 86); p.lineTo(18, 62);
            p.close();
            F.setShader(new LinearGradient(0, 12, 0, 88, 0xFFFF8A65, 0xFFE64A19, Shader.TileMode.CLAMP));
            g.drawPath(p, F); F.setShader(null);
            c(g, 34, 34, 6, dark ? 0xFF20242C : 0xFFFFFFFF);
            ring(g, 34, 34, 6, 3, 0xFFFFCCBC);
            tx(g, "%", 56, 58, 34, 0xFFFFFFFF);
            break; }
        case "profit": // balance scale
            shadow(g, dark);
            ln(g, 50, 22, 50, 76, 6, 0xFF8D6E00);
            ln(g, 18, 30, 82, 30, 6, 0xFFB8860B);
            c(g, 50, 24, 7, 0xFFFFC93C);
            ln(g, 26, 30, 16, 52, 3.5f, 0xFF8D6E00); ln(g, 26, 30, 36, 52, 3.5f, 0xFF8D6E00);
            ln(g, 74, 30, 64, 52, 3.5f, 0xFF8D6E00); ln(g, 74, 30, 84, 52, 3.5f, 0xFF8D6E00);
            arc(g, 26, 50, 14, 0, 180, 7, 0xFFFFB300);
            arc(g, 74, 50, 14, 0, 180, 7, 0xFFFFB300);
            gc(g, 26, 46, 8, 0xFFFFE082, 0xFFF9A825); tx(g, "৳", 26, 47, 11, 0xFF7A4A00);
            grr(g, 34, 76, 66, 86, 4, 0xFFFFC93C, 0xFFB8860B);
            break;
        case "zakat": // open hand giving a coin, crescent above
            shadow(g, dark);
            arc(g, 72, 24, 12, 60, 240, 7, 0xFF2E7D32);
            gc(g, 50, 34, 16, 0xFFFFE082, 0xFFF9A825);
            tx(g, "৳", 50, 35, 20, 0xFF7A4A00);
            Path hand = new Path();
            hand.moveTo(10, 66);
            hand.cubicTo(26, 56, 40, 60, 56, 62);
            hand.cubicTo(70, 64, 84, 58, 88, 66);
            hand.cubicTo(80, 80, 60, 86, 40, 84);
            hand.cubicTo(24, 82, 12, 76, 10, 66);
            hand.close();
            F.setShader(new LinearGradient(0, 54, 0, 88, 0xFFFFCC9E, 0xFFE8A56B, Shader.TileMode.CLAMP));
            g.drawPath(hand, F); F.setShader(null);
            ln(g, 22, 72, 62, 72, 3.5f, 0xFFC97E45);
            break;
        case "tax": // receipt with %
            shadow(g, dark);
            doc(g, 26, 12, 74, 88, dark);
            tx(g, "%", 50, 40, 32, 0xFFC62828);
            rr(g, 35, 56, 65, 61, 2.5f, 0xFFB0BEC5);
            rr(g, 35, 66, 58, 71, 2.5f, 0xFFCFD8DC);
            break;
        case "currency": // exchange arrows, taka <-> dollar
            shadow(g, dark);
            gc(g, 34, 36, 19, 0xFFA5D6A7, 0xFF2E7D32);
            tx(g, "৳", 34, 37, 24, 0xFFFFFFFF);
            gc(g, 66, 64, 19, 0xFF90CAF9, 0xFF1565C0);
            tx(g, "$", 66, 65, 24, 0xFFFFFFFF);
            arc(g, 50, 50, 34, -120, 110, 6, 0xFFFFA726);
            pl(g, 0xFFFFA726, 80, 26, 88, 44, 70, 42);
            arc(g, 50, 50, 34, 60, 110, 6, 0xFFAB47BC);
            pl(g, 0xFFAB47BC, 20, 74, 12, 56, 30, 58);
            break;
        case "split": // plate with %
            shadow(g, dark);
            gc(g, 50, 50, 36, 0xFFFFFFFF, dark ? 0xFFC9D2E0 : 0xFFDCE3EE);
            ring(g, 50, 50, 27, 3, 0xFFB0BEC5);
            tx(g, "%", 50, 51, 36, 0xFFE65100);
            ln(g, 12, 26, 12, 74, 5, 0xFF90A4AE);
            ln(g, 88, 26, 88, 74, 5, 0xFF90A4AE);
            break;
        case "bmi": // person + gauge
            shadow(g, dark);
            gc(g, 42, 26, 12, 0xFFFFCC9E, 0xFFE8A56B);
            Path body = new Path();
            body.moveTo(42, 40);
            body.cubicTo(28, 44, 26, 62, 30, 86); body.lineTo(54, 86);
            body.cubicTo(58, 62, 56, 44, 42, 40); body.close();
            F.setShader(new LinearGradient(0, 40, 0, 88, 0xFF4FC3F7, 0xFF0277BD, Shader.TileMode.CLAMP));
            g.drawPath(body, F); F.setShader(null);
            arc(g, 70, 66, 17, 180, 180, 8, 0xFF66BB6A);
            arc(g, 70, 66, 17, 240, 60, 8, 0xFFFFCA28);
            arc(g, 70, 66, 17, 300, 60, 8, 0xFFEF5350);
            ln(g, 70, 66, 79, 55, 4.5f, 0xFF37474F);
            c(g, 70, 66, 4, 0xFF37474F);
            break;
        case "bmr":
            shadow(g, dark);
            flame(g, 50, 52, 34);
            break;
        case "age":
            cake(g, dark);
            break;
        case "conv0": { // ruler
            shadow(g, dark);
            g.save(); g.rotate(-24, 50, 50);
            grr(g, 8, 38, 92, 64, 4, 0xFFFFE082, 0xFFFFB300);
            for (int i = 0; i < 9; i++) {
                float x = 16 + i * 8.5f;
                ln(g, x, 38, x, i % 2 == 0 ? 52 : 47, 2.5f, 0xFF6D4C00);
            }
            g.restore();
            break; }
        case "conv1": // kettlebell weight
            shadow(g, dark);
            arc(g, 50, 40, 20, 180, 180, 9, 0xFF546E7A);
            gc(g, 50, 62, 26, 0xFF78909C, 0xFF37474F);
            tx(g, "kg", 50, 63, 19, 0xFFFFFFFF);
            break;
        case "conv2": // thermometer
            shadow(g, dark);
            grr(g, 42, 10, 58, 68, 8, 0xFFFFFFFF, dark ? 0xFFC9D2E0 : 0xFFDCE3EE);
            rr(g, 46, 30, 54, 68, 4, 0xFFEF5350);
            gc(g, 50, 76, 15, 0xFFFF8A80, 0xFFC62828);
            for (int i = 0; i < 4; i++) ln(g, 60, 20 + i * 11, 68, 20 + i * 11, 3, dark ? 0xFFCFD8DC : 0xFF90A4AE);
            break;
        case "conv3": // area grid square
            shadow(g, dark);
            grr(g, 20, 20, 80, 80, 5, 0xFFA5D6A7, 0xFF43A047);
            for (int i = 1; i < 3; i++) {
                ln(g, 20 + i * 20, 20, 20 + i * 20, 80, 3, 0x88FFFFFF);
                ln(g, 20, 20 + i * 20, 80, 20 + i * 20, 3, 0x88FFFFFF);
            }
            ln(g, 20, 90, 80, 90, 4, 0xFF2E7D32);
            ln(g, 20, 85, 20, 95, 4, 0xFF2E7D32); ln(g, 80, 85, 80, 95, 4, 0xFF2E7D32);
            break;
        case "conv4": // volume jug
            shadow(g, dark);
            Path jug = new Path();
            jug.moveTo(36, 14); jug.lineTo(64, 14); jug.lineTo(66, 30);
            jug.cubicTo(76, 40, 78, 58, 74, 84); jug.lineTo(26, 84);
            jug.cubicTo(22, 58, 24, 40, 34, 30); jug.close();
            F.setShader(new LinearGradient(0, 12, 0, 86, 0xFFB3E5FC, 0xFF4FC3F7, Shader.TileMode.CLAMP));
            g.drawPath(jug, F); F.setShader(null);
            Path water = new Path();
            water.moveTo(27, 52); water.cubicTo(40, 44, 60, 60, 73, 52);
            water.lineTo(74, 84); water.lineTo(26, 84); water.close();
            F.setColor(0xFF0288D1); g.drawPath(water, F);
            rr(g, 34, 10, 66, 17, 3, 0xFF0277BD);
            for (int i = 0; i < 3; i++) ln(g, 62, 58 + i * 9, 70, 58 + i * 9, 3, 0xFFFFFFFF);
            break;
        case "conv5": // speed gauge
            shadow(g, dark);
            arc(g, 50, 58, 34, 180, 180, 12, 0xFFEF5350);
            arc(g, 50, 58, 34, 180, 70, 12, 0xFF66BB6A);
            arc(g, 50, 58, 34, 250, 55, 12, 0xFFFFCA28);
            ln(g, 50, 58, 70, 38, 6, 0xFF37474F);
            c(g, 50, 58, 7, 0xFF37474F); c(g, 50, 58, 3, 0xFFFFFFFF);
            tx(g, "km/h", 50, 80, 15, dark ? 0xFFCFD8DC : 0xFF546E7A);
            break;
        case "conv6": // time converter: clock + swap arrows
            shadow(g, dark);
            clockFace(g, 44, 48, 31, 0xFF00897B, dark);
            arc(g, 72, 72, 17, -150, 190, 7, 0xFFFFA726);
            pl(g, 0xFFFFA726, 88, 56, 92, 70, 78, 70);
            arc(g, 72, 72, 17, 30, 190, 7, 0xFF5E35B1);
            pl(g, 0xFF5E35B1, 56, 88, 52, 74, 66, 74);
            break;
        case "percent":
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFFFFAB91, 0xFFE64A19);
            tx(g, "%", 50, 51, 52, 0xFFFFFFFF);
            break;
        case "average": // bar chart with mean line
            shadow(g, dark);
            grr(g, 14, 16, 86, 86, 8, 0xFFFFFFFF, dark ? 0xFFD8DEE8 : 0xFFEFF2F7);
            rr(g, 26, 52, 38, 76, 3, 0xFF42A5F5); rr(g, 44, 32, 56, 76, 3, 0xFF1E88E5);
            rr(g, 62, 44, 74, 76, 3, 0xFF64B5F6);
            ln(g, 22, 48, 80, 48, 4, 0xFFE53935);
            tx(g, "x̄", 50, 27, 17, 0xFFC62828);
            break;
        case "ratio":
            shadow(g, dark);
            gc(g, 32, 50, 21, 0xFFBA68C8, 0xFF7B1FA2);
            gc(g, 68, 50, 21, 0xFFFFB74D, 0xFFEF6C00);
            tx(g, "3", 32, 51, 26, 0xFFFFFFFF);
            tx(g, ":", 50, 50, 30, dark ? 0xFFFFFFFF : 0xFF37474F);
            tx(g, "2", 68, 51, 26, 0xFFFFFFFF);
            break;
        case "gcdlcm": // overlapping circles
            shadow(g, dark);
            c(g, 38, 50, 26, alpha(0xFF42A5F5, 200));
            c(g, 62, 50, 26, alpha(0xFFFFA726, 200));
            tx(g, "6", 30, 51, 20, 0xFFFFFFFF);
            tx(g, "4", 70, 51, 20, 0xFFFFFFFF);
            tx(g, "2", 50, 51, 18, 0xFFFFFFFF);
            break;
        case "prime": // gem sparkle
            shadow(g, dark);
            pl(g, 0xFF4FC3F7, 28, 30, 72, 30, 86, 48, 50, 86, 14, 48);
            pl(g, 0xFFB3E5FC, 28, 30, 72, 30, 62, 48, 38, 48);
            pl(g, 0xFF0288D1, 38, 48, 62, 48, 50, 86);
            star(g, 80, 20, 9, 0xFFFFD54F); star(g, 18, 22, 6, 0xFFFFD54F);
            break;
        case "fraction":
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFF80CBC4, 0xFF00897B);
            tx(g, "½", 50, 51, 46, 0xFFFFFFFF);
            break;
        case "power":
            shadow(g, dark);
            grr(g, 14, 20, 86, 84, 10, 0xFF5E35B1, 0xFF311B92);
            tx(g, "x", 42, 58, 46, 0xFFFFFFFF);
            tx(g, "y", 66, 38, 30, 0xFFFFD54F);
            break;
        case "factorial":
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFFFFD54F, 0xFFFF8F00);
            tx(g, "n!", 50, 51, 42, 0xFF5D3A00);
            break;
        case "land": // green plot with boundary pins
            shadow(g, dark);
            pl(g, 0xFF66BB6A, 14, 34, 62, 16, 88, 40, 44, 84, 14, 66);
            pl(g, 0xFF43A047, 14, 34, 44, 84, 14, 66);
            pl(g, 0xFF81C784, 62, 16, 88, 40, 44, 84);
            ln(g, 30, 30, 58, 70, 3, 0x66FFFFFF); ln(g, 48, 24, 72, 54, 3, 0x66FFFFFF);
            float[][] pins = {{14,34},{62,16},{88,40},{44,84}};
            for (float[] p : pins) { ln(g, p[0], p[1], p[0], p[1] - 12, 4, 0xFF8D4E2A); c(g, p[0], p[1] - 14, 4.5f, 0xFFE53935); }
            break;
        case "gold": // gold bars
            shadow(g, dark);
            pl(g, 0xFFFFCA28, 22, 78, 34, 58, 62, 58, 74, 78);
            pl(g, 0xFFFFE082, 34, 58, 62, 58, 58, 50, 38, 50);
            pl(g, 0xFFFFB300, 30, 50, 42, 32, 66, 32, 76, 50);
            pl(g, 0xFFFFECB3, 42, 32, 66, 32, 62, 25, 46, 25);
            star(g, 82, 24, 8, 0xFFFFD54F);
            break;
        case "electricity": // bulb
            shadow(g, dark);
            gc(g, 50, 42, 27, 0xFFFFF9C4, 0xFFFFC93C);
            bolt(g, 50, 43, 15, 0xFFE65100);
            rr(g, 40, 66, 60, 74, 3, 0xFF90A4AE);
            rr(g, 42, 75, 58, 82, 3, 0xFF78909C);
            ln(g, 18, 26, 12, 20, 4.5f, 0xFFFFB300); ln(g, 82, 26, 88, 20, 4.5f, 0xFFFFB300);
            ln(g, 50, 8, 50, 13, 4.5f, 0xFFFFB300);
            break;
        case "fuel": // fuel pump
            shadow(g, dark);
            grr(g, 22, 14, 62, 86, 7, 0xFFEF5350, 0xFFB71C1C);
            grr(g, 30, 24, 54, 44, 4, 0xFFE3F2FD, 0xFFBBDEFB);
            drop(g, 42, 34, 8, 0xFFFFAB91, 0xFFE64A19);
            rr(g, 30, 54, 54, 62, 3, 0xFF7F1010);
            Path hose = new Path();
            hose.moveTo(62, 34); hose.cubicTo(82, 40, 84, 62, 76, 78);
            S.setShader(null); S.setColor(0xFF37474F); S.setStrokeWidth(7);
            g.drawPath(hose, S);
            pl(g, 0xFF546E7A, 70, 22, 82, 28, 78, 44, 68, 38);
            break;
        case "salary": // wallet
            shadow(g, dark);
            grr(g, 12, 28, 88, 78, 10, 0xFF8D6E63, 0xFF4E342E);
            rr(g, 12, 28, 88, 40, 6, 0xFF6D4C41);
            grr(g, 58, 46, 88, 64, 8, 0xFFA1887F, 0xFF795548);
            c(g, 70, 55, 5, 0xFFFFD54F);
            gc(g, 34, 58, 12, 0xFFA5D6A7, 0xFF2E7D32);
            tx(g, "৳", 34, 59, 15, 0xFFFFFFFF);
            break;
        case "gpa": // report card with GPA + stars (not the study cap)
            shadow(g, dark);
            doc(g, 22, 10, 78, 90, dark);
            tx(g, "GPA", 50, 34, 24, 0xFF4527A0);
            tx(g, "4.00", 50, 58, 26, 0xFF2E7D32);
            star(g, 36, 78, 8, 0xFFFFB300);
            star(g, 50, 78, 8, 0xFFFFB300);
            star(g, 64, 78, 8, 0xFFFFB300);
            break;
        case "marks": // paper A+
            shadow(g, dark);
            doc(g, 24, 10, 76, 90, dark);
            tx(g, "A+", 50, 42, 32, 0xFF2E7D32);
            rr(g, 34, 58, 66, 63, 2.5f, 0xFFB0BEC5);
            rr(g, 34, 68, 58, 73, 2.5f, 0xFFCFD8DC);
            star(g, 72, 78, 9, 0xFFFFC93C);
            break;
        case "datecalc":
            calendar(g, dark, 0xFF00897B, "31");
            break;
        case "timecalc": // clock + plus
            shadow(g, dark);
            clockFace(g, 44, 52, 33, 0xFFEF6C00, dark);
            gc(g, 76, 26, 15, 0xFF81C784, 0xFF2E7D32);
            tx(g, "+", 76, 27, 24, 0xFFFFFFFF);
            break;
        case "words": // speech bubble অ / A
            shadow(g, dark);
            grr(g, 12, 16, 88, 68, 14, 0xFF7E57C2, 0xFF4527A0);
            pl(g, 0xFF4527A0, 34, 66, 34, 86, 54, 66);
            tx(g, "অ", 36, 43, 30, 0xFFFFFFFF);
            tx(g, "A", 64, 43, 30, 0xFFFFD54F);
            break;
        case "roman": // columns
            shadow(g, dark);
            pl(g, 0xFFB0BEC5, 50, 10, 90, 30, 10, 30);
            pl(g, 0xFFECEFF1, 50, 15, 80, 29, 20, 29);
            rr(g, 12, 32, 88, 38, 2, 0xFF90A4AE);
            for (int i = 0; i < 4; i++) {
                float x = 20 + i * 17;
                grr(g, x, 40, x + 10, 76, 2, 0xFFFFFFFF, 0xFFCFD8DC);
            }
            rr(g, 10, 78, 90, 86, 3, 0xFF90A4AE);
            break;
        case "construction": // brick wall
            shadow(g, dark);
            grr(g, 12, 24, 88, 82, 5, 0xFFEF9A7A, 0xFFC65A35);
            int mortar = 0xFFF5E0D5;
            for (int r = 0; r < 4; r++) {
                float y = 38.5f + r * 14.5f;
                ln(g, 12, y, 88, y, 3.5f, mortar);
                float off = (r % 2 == 0) ? 0 : 12;
                for (int i = 0; i < 3; i++)
                    ln(g, 31 + off + i * 19, y - 14.5f, 31 + off + i * 19, y, 3.5f, mortar);
            }
            break;
        case "tape": // paper tape roll
            shadow(g, dark);
            Path tp = new Path();
            tp.moveTo(34, 12); tp.lineTo(68, 12); tp.lineTo(68, 84);
            tp.lineTo(58, 76); tp.lineTo(50, 84); tp.lineTo(42, 76); tp.lineTo(34, 84);
            tp.close();
            F.setShader(new LinearGradient(0, 10, 0, 86, 0xFFFFFFFF, dark ? 0xFFC9D2E0 : 0xFFDCE3EE, Shader.TileMode.CLAMP));
            g.drawPath(tp, F); F.setShader(null);
            for (int i = 0; i < 4; i++) {
                rr(g, 41, 22 + i * 14, 61, 27 + i * 14, 2.5f, i == 3 ? 0xFF2E7D32 : 0xFFB0BEC5);
            }
            break;
        case "voice": // microphone
            shadow(g, dark);
            grr(g, 38, 10, 62, 54, 12, 0xFF5E35B1, 0xFF311B92);
            ln(g, 42, 24, 58, 24, 3.5f, 0xFFB39DDB);
            ln(g, 42, 34, 58, 34, 3.5f, 0xFFB39DDB);
            arc(g, 50, 50, 24, 0, 180, 6, 0xFF78909C);
            ln(g, 50, 74, 50, 84, 6, 0xFF78909C);
            ln(g, 34, 86, 66, 86, 6, 0xFF546E7A);
            arc(g, 50, 34, 34, -50, 55, 5, 0xFFFFA726);
            arc(g, 50, 34, 34, 175, 55, 5, 0xFFFFA726);
            break;
        case "stopwatch":
            shadow(g, dark);
            rr(g, 42, 8, 58, 16, 3, 0xFF546E7A);
            ln(g, 50, 16, 50, 24, 6, 0xFF546E7A);
            clockFace(g, 50, 56, 33, 0xFFC62828, dark);
            ln(g, 72, 30, 79, 23, 6, 0xFF546E7A);
            break;
        case "unitprice": // basket + tag
            shadow(g, dark);
            pl(g, 0xFFFFA726, 18, 42, 82, 42, 74, 82, 26, 82);
            pl(g, 0xFFFFCC80, 18, 42, 82, 42, 79, 56, 21, 56);
            for (int i = 0; i < 4; i++) ln(g, 32 + i * 12, 46, 34 + i * 11, 78, 4, 0xFFEF6C00);
            arc(g, 50, 44, 24, 180, 180, 6, 0xFF8D6E63);
            gc(g, 76, 26, 15, 0xFFFF8A80, 0xFFC62828);
            tx(g, "৳", 76, 27, 17, 0xFFFFFFFF);
            break;
        case "data": // database cylinders
            shadow(g, dark);
            grr(g, 24, 22, 76, 80, 8, 0xFF42A5F5, 0xFF1565C0);
            e(g, 50, 24, 26, 10, 0xFF90CAF9);
            arc(g, 50, 44, 26, 0, 180, 4, 0xFFBBDEFB);
            arc(g, 50, 62, 26, 0, 180, 4, 0xFFBBDEFB);
            e(g, 50, 80, 26, 8, 0xFF0D47A1);
            break;
        case "cooking": // pot with steam
            shadow(g, dark);
            arc(g, 38, 26, 7, 270, 180, 4.5f, dark ? 0xFFCFD8DC : 0xFF90A4AE);
            arc(g, 58, 22, 7, 270, 180, 4.5f, dark ? 0xFFCFD8DC : 0xFF90A4AE);
            grr(g, 18, 42, 82, 84, 9, 0xFF78909C, 0xFF37474F);
            rr(g, 14, 36, 86, 46, 5, 0xFF546E7A);
            c(g, 50, 34, 5, 0xFF263238);
            ln(g, 12, 52, 20, 52, 6, 0xFF37474F); ln(g, 80, 52, 88, 52, 6, 0xFF37474F);
            e(g, 38, 60, 9, 13, 0x33FFFFFF);
            break;
        case "water":
            shadow(g, dark);
            drop(g, 50, 52, 36, 0xFF81D4FA, 0xFF0277BD);
            break;
        case "birthday": // gift box
            shadow(g, dark);
            grr(g, 22, 44, 78, 86, 5, 0xFFAB47BC, 0xFF6A1B9A);
            grr(g, 16, 32, 84, 48, 5, 0xFFCE93D8, 0xFF8E24AA);
            rr(g, 45, 32, 55, 86, 2, 0xFFFFD54F);
            e(g, 38, 24, 11, 7, 0xFFFFC93C);
            e(g, 62, 24, 11, 7, 0xFFFFC93C);
            c(g, 50, 28, 5, 0xFFFF8F00);
            break;
        case "sleep": // crescent + Z
            shadow(g, dark);
            gc(g, 44, 52, 32, 0xFFFFF59D, 0xFFFFB300);
            c(g, 60, 40, 27, dark ? 0xFF20242C : 0xFFF4F6FA);
            tx(g, "Z", 72, 34, 26, 0xFF5E35B1);
            tx(g, "z", 84, 20, 18, 0xFF7E57C2);
            star(g, 20, 20, 6, 0xFFFFD54F);
            break;
        case "bazar": // shopping basket with goods
            shadow(g, dark);
            gc(g, 36, 34, 11, 0xFFFF8A65, 0xFFE64A19);
            gc(g, 58, 30, 12, 0xFFAED581, 0xFF558B2F);
            pl(g, 0xFF26A69A, 14, 46, 86, 46, 76, 86, 24, 86);
            pl(g, 0xFF80CBC4, 14, 46, 86, 46, 83, 58, 17, 58);
            for (int i = 0; i < 4; i++) ln(g, 30 + i * 13, 50, 33 + i * 11, 82, 4, 0xFF00796B);
            break;
        case "planet": // planet weight: Earth + kg badge
            planet(g, "earth", dark);
            gc(g, 76, 76, 17, 0xFFFF8A65, 0xFFD84315);
            tx(g, "kg", 76, 77, 16, 0xFFFFFFFF);
            break;
        case "shoe": // sneaker
            shadow(g, dark);
            Path sh = new Path();
            sh.moveTo(14, 72); sh.lineTo(14, 52);
            sh.cubicTo(26, 50, 34, 38, 44, 34);
            sh.cubicTo(56, 46, 70, 54, 86, 58);
            sh.cubicTo(90, 64, 88, 72, 82, 72);
            sh.close();
            F.setShader(new LinearGradient(0, 32, 0, 74, 0xFF42A5F5, 0xFF1565C0, Shader.TileMode.CLAMP));
            g.drawPath(sh, F); F.setShader(null);
            rr(g, 12, 70, 88, 80, 5, 0xFFFFFFFF);
            rr(g, 12, 77, 88, 82, 2.5f, 0xFFEF5350);
            ln(g, 40, 44, 50, 52, 4, 0xFFFFFFFF);
            ln(g, 48, 40, 58, 48, 4, 0xFFFFFFFF);
            break;
        case "clothing": // shirt
            shadow(g, dark);
            Path shirt = new Path();
            shirt.moveTo(36, 18); shirt.lineTo(16, 30); shirt.lineTo(26, 48);
            shirt.lineTo(32, 44); shirt.lineTo(32, 84); shirt.lineTo(68, 84);
            shirt.lineTo(68, 44); shirt.lineTo(74, 48); shirt.lineTo(84, 30);
            shirt.lineTo(64, 18);
            shirt.cubicTo(58, 28, 42, 28, 36, 18);
            shirt.close();
            F.setShader(new LinearGradient(0, 16, 0, 86, 0xFF4DB6AC, 0xFF00695C, Shader.TileMode.CLAMP));
            g.drawPath(shirt, F); F.setShader(null);
            arc(g, 50, 20, 13, 15, 150, 4, 0xFF004D40);
            break;
        case "ring": // gold ring with diamond
            shadow(g, dark);
            ring(g, 50, 62, 24, 9, 0xFFFFB300);
            arc(g, 50, 62, 24, 190, 90, 9, 0xFFFFE082);
            pl(g, 0xFF81D4FA, 36, 22, 64, 22, 72, 34, 50, 52, 28, 34);
            pl(g, 0xFFE1F5FE, 36, 22, 64, 22, 58, 34, 42, 34);
            pl(g, 0xFF29B6F6, 42, 34, 58, 34, 50, 52);
            star(g, 78, 18, 7, 0xFFFFD54F);
            break;
        case "screen": // monitor
            shadow(g, dark);
            grr(g, 10, 20, 90, 72, 7, 0xFF37474F, 0xFF102027);
            grr(g, 16, 26, 84, 66, 4, 0xFF4FC3F7, 0xFF1565C0);
            pl(g, 0x44FFFFFF, 16, 66, 44, 26, 62, 26, 34, 66);
            rr(g, 44, 72, 56, 82, 2, 0xFF546E7A);
            rr(g, 30, 82, 70, 88, 3, 0xFF37474F);
            break;
        case "energy":
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFFFFF59D, 0xFFFFB300);
            bolt(g, 50, 50, 26, 0xFFE65100);
            break;
        case "pressure": // gauge with needle high
            shadow(g, dark);
            gc(g, 50, 54, 36, 0xFFFFFFFF, dark ? 0xFFC9D2E0 : 0xFFDCE3EE);
            ring(g, 50, 54, 36, 6, 0xFF546E7A);
            arc(g, 50, 54, 27, 180, 70, 8, 0xFF66BB6A);
            arc(g, 50, 54, 27, 250, 60, 8, 0xFFFFCA28);
            arc(g, 50, 54, 27, 310, 50, 8, 0xFFEF5350);
            ln(g, 50, 54, 68, 36, 5.5f, 0xFFC62828);
            c(g, 50, 54, 6, 0xFF37474F);
            rr(g, 42, 88, 58, 94, 3, 0xFF546E7A);
            break;
        case "thunder": // storm cloud + bolt
            shadow(g, dark);
            cloud(g, 50, 38, 30, 0xFFECEFF1, 0xFF78909C);
            bolt(g, 50, 70, 22, 0xFFFFC93C);
            ln(g, 26, 62, 22, 74, 4.5f, 0xFF42A5F5);
            ln(g, 74, 62, 70, 74, 4.5f, 0xFF42A5F5);
            break;
        case "quake": // volcano
            shadow(g, dark);
            pl(g, 0xFF6D4C41, 38, 34, 62, 34, 90, 86, 10, 86);
            pl(g, 0xFF8D6E63, 38, 34, 50, 34, 44, 86, 10, 86);
            e(g, 50, 34, 13, 6, 0xFF3E2723);
            e(g, 50, 33, 9, 4, 0xFFFF5722);
            Path lava = new Path();
            lava.moveTo(46, 36); lava.cubicTo(42, 52, 52, 60, 47, 86);
            lava.lineTo(58, 86); lava.cubicTo(56, 62, 62, 50, 56, 36); lava.close();
            F.setShader(new LinearGradient(0, 34, 0, 88, 0xFFFFC93C, 0xFFE64A19, Shader.TileMode.CLAMP));
            g.drawPath(lava, F); F.setShader(null);
            c(g, 36, 18, 4, 0xFFFF7043); c(g, 52, 10, 5, 0xFFFF5722); c(g, 66, 20, 3.5f, 0xFFFFA726);
            break;
        case "petage": // dog face
            shadow(g, dark);
            e(g, 26, 44, 13, 22, 0xFF8D5A2B);
            e(g, 74, 44, 13, 22, 0xFF8D5A2B);
            gc(g, 50, 52, 30, 0xFFF2C184, 0xFFD99A4E);
            e(g, 50, 66, 16, 12, 0xFFFFE9C4);
            e(g, 50, 58, 7, 5, 0xFF37474F);
            arc(g, 50, 62, 9, 20, 140, 3.5f, 0xFF8D5A2B);
            c(g, 38, 46, 4.5f, 0xFF263238); c(g, 62, 46, 4.5f, 0xFF263238);
            c(g, 39.5f, 44.5f, 1.5f, 0xFFFFFFFF); c(g, 63.5f, 44.5f, 1.5f, 0xFFFFFFFF);
            e(g, 50, 78, 6, 8, 0xFFF48FB1); // tongue
            break;
        case "planetage": // earth with orbit
            shadow(g, dark);
            S.setShader(null); S.setColor(0xFF90CAF9); S.setStrokeWidth(4);
            g.drawArc(new RectF(6, 32, 94, 70), 180, 180, false, S);
            planet(g, "earth", dark);
            S.setColor(0xFFBBDEFB); S.setStrokeWidth(4);
            g.drawArc(new RectF(6, 32, 94, 70), 0, 180, false, S);
            gc(g, 88, 58, 7, 0xFFFFE082, 0xFFFFB300);
            break;
        case "steps": // footprints
            shadow(g, dark);
            int sole = 0xFF26A69A;
            e(g, 36, 34, 11, 17, sole); e(g, 36, 60, 9, 9, shade(sole, 0.8f));
            e(g, 64, 56, 11, 17, 0xFF00897B); e(g, 64, 82, 9, 9, 0xFF00695C);
            for (int i = 0; i < 4; i++) {
                c(g, 27 + i * 6, 14 - (i == 1 || i == 2 ? 2 : 0), 3.2f, sole);
                c(g, 55 + i * 6, 36 - (i == 1 || i == 2 ? 2 : 0), 3.2f, 0xFF00897B);
            }
            break;
        case "speedtime": // car + clock badge
            car(g, 0xFFE53935);
            gc(g, 78, 26, 17, 0xFFFFFFFF, 0xFFDCE3EE);
            ring(g, 78, 26, 17, 4, 0xFF5E35B1);
            ln(g, 78, 26, 78, 16, 3.5f, 0xFF37474F);
            ln(g, 78, 26, 85, 30, 3.5f, 0xFF37474F);
            break;
        case "liveprices": // live price chart with pulsing dot + gold coin
            shadow(g, dark);
            grr(g, 12, 18, 88, 86, 8, 0xFF263238, 0xFF102027);
            ln(g, 22, 76, 78, 76, 3.5f, 0xFF546E7A);
            Path lp = new Path();
            lp.moveTo(22, 66); lp.lineTo(38, 52); lp.lineTo(50, 60);
            lp.lineTo(64, 38); lp.lineTo(78, 30);
            S.setShader(null); S.setColor(0xFF69F0AE); S.setStrokeWidth(5.5f);
            g.drawPath(lp, S);
            c(g, 78, 30, 6, 0xFFFF5252);
            ring(g, 78, 30, 11, 3.5f, 0x88FF5252);
            gc(g, 30, 34, 11, 0xFFFFE082, 0xFFF9A825);
            tx(g, "৳", 30, 35, 14, 0xFF7A4A00);
            break;
        default:
            genericIcon(g, dark); // unknown tool id
            break;
        }
    }

    // -------------------------------------------------------------------- UI

    private static void ui(Canvas g, String key, boolean dark) {
        int ink = dark ? 0xFFECEFF1 : 0xFF37474F;
        switch (key) {
        case "home":
            category(g, "cat_home", dark); break;
        case "tools":
            shadow(g, dark);
            grr(g, 14, 36, 86, 84, 8, 0xFFFFB74D, 0xFFEF6C00);
            arc(g, 50, 38, 20, 180, 180, 8, 0xFF8D6E63);
            rr(g, 14, 54, 86, 62, 3, 0xFFBF360C);
            grr(g, 42, 52, 58, 66, 4, 0xFFFFE082, 0xFFFFB300);
            break;
        case "history":
            shadow(g, dark);
            arc(g, 50, 50, 32, -60, 300, 9, 0xFF5E35B1);
            pl(g, 0xFF5E35B1, 76, 16, 88, 36, 66, 36);
            ln(g, 50, 50, 50, 32, 6, ink);
            ln(g, 50, 50, 63, 58, 6, ink);
            c(g, 50, 50, 5, 0xFF5E35B1);
            break;
        case "settings": { // gear
            shadow(g, dark);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                float x = 50 + (float) (32 * Math.cos(a)), y = 50 + (float) (32 * Math.sin(a));
                g.save(); g.rotate(i * 45, x, y);
                rr(g, x - 7, y - 9, x + 7, y + 9, 3, 0xFF78909C);
                g.restore();
            }
            gc(g, 50, 50, 27, 0xFFB0BEC5, 0xFF607D8B);
            c(g, 50, 50, 12, dark ? 0xFF20242C : 0xFFF4F6FA);
            ring(g, 50, 50, 12, 4, 0xFF455A64);
            break; }
        case "search":
            shadow(g, dark);
            ring(g, 42, 42, 24, 10, 0xFF42A5F5);
            c(g, 42, 42, 19, alpha(0xFFBBDEFB, 120));
            ln(g, 60, 60, 84, 84, 12, 0xFF1565C0);
            arc(g, 42, 42, 14, 200, 80, 5, 0xFFFFFFFF);
            break;
        case "star": case "favourite": case "favorite":
            shadow(g, dark);
            star(g, 50, 52, 36, 0xFFFFB300);
            star(g, 50, 50, 30, 0xFFFFCA28);
            break;
        case "recent": // clock + small back-arrow badge
            shadow(g, dark);
            clockFace(g, 46, 52, 34, 0xFF00897B, dark);
            gc(g, 78, 26, 16, 0xFFFFB74D, 0xFFEF6C00);
            arc(g, 78, 26, 8, -40, 260, 4, 0xFFFFFFFF);
            pl(g, 0xFFFFFFFF, 86, 14, 90, 24, 80, 24);
            break;
        case "menu":
            ln(g, 22, 32, 78, 32, 9, ink);
            ln(g, 22, 50, 78, 50, 9, ink);
            ln(g, 22, 68, 78, 68, 9, ink);
            break;
        case "back":
            ln(g, 66, 22, 36, 50, 11, ink);
            ln(g, 36, 50, 66, 78, 11, ink);
            break;
        case "calculator":
            calculatorIcon(g, dark); break;
        case "language": // globe with অ
            shadow(g, dark);
            gc(g, 50, 50, 36, 0xFF81D4FA, 0xFF1565C0);
            e(g, 50, 50, 17, 36, 0x00000000);
            S.setShader(null); S.setColor(0x88FFFFFF); S.setStrokeWidth(3.5f);
            g.drawOval(new RectF(33, 14, 67, 86), S);
            ln(g, 15, 38, 85, 38, 3.5f, 0x88FFFFFF);
            ln(g, 15, 62, 85, 62, 3.5f, 0x88FFFFFF);
            gc(g, 70, 72, 17, 0xFF7E57C2, 0xFF4527A0);
            tx(g, "অ", 70, 73, 20, 0xFFFFFFFF);
            break;
        case "theme": // half sun half moon
            shadow(g, dark);
            gc(g, 50, 50, 34, 0xFFFFF59D, 0xFFFFB300);
            Path half = new Path();
            half.addArc(new RectF(16, 16, 84, 84), -90, 180);
            half.close();
            F.setShader(new LinearGradient(50, 16, 50, 84, 0xFF3949AB, 0xFF141B4D, Shader.TileMode.CLAMP));
            g.drawPath(half, F); F.setShader(null);
            star(g, 66, 38, 6, 0xFFFFFFFF); star(g, 60, 62, 4.5f, 0xFFFFFFFF);
            break;
        case "developer": case "info": // person badge
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFF4DB6AC, 0xFF00695C);
            gc(g, 50, 40, 13, 0xFFFFCC9E, 0xFFE8A56B);
            Path p = new Path();
            p.moveTo(26, 82); p.cubicTo(30, 62, 70, 62, 74, 82); p.close();
            F.setShader(new LinearGradient(0, 60, 0, 84, 0xFF37474F, 0xFF102027, Shader.TileMode.CLAMP));
            g.drawPath(p, F); F.setShader(null);
            break;
        case "features": case "all_features":
            shadow(g, dark);
            grr(g, 16, 16, 46, 46, 7, 0xFFEF5350, 0xFFC62828);
            grr(g, 54, 16, 84, 46, 7, 0xFF42A5F5, 0xFF1565C0);
            grr(g, 16, 54, 46, 84, 7, 0xFFFFCA28, 0xFFFF8F00);
            grr(g, 54, 54, 84, 84, 7, 0xFF66BB6A, 0xFF2E7D32);
            break;
        case "refresh":
            shadow(g, dark);
            arc(g, 50, 50, 30, -90, 270, 10, 0xFF26A69A);
            pl(g, 0xFF26A69A, 50, 6, 68, 26, 42, 30);
            break;

        case "formula": { // formula sheet: triangle, pi and x-squared
            shadow(g, dark);
            doc(g, 18, 10, 82, 90, dark);
            Path tri = new Path();
            tri.moveTo(32, 68); tri.lineTo(52, 34); tri.lineTo(72, 68); tri.close();
            F.setShader(new LinearGradient(0, 34, 0, 68, 0xFF4FC3F7, 0xFF1565C0,
                    Shader.TileMode.CLAMP));
            g.drawPath(tri, F); F.setShader(null);
            ln(g, 41, 55, 63, 55, 4, 0xFFFFFFFF);
            tx(g, "π", 50, 27, 19, 0xFF6A1B9A);
            tx(g, "x²", 68, 82, 17, 0xFFC62828);
            break; }
        case "privacy": case "shield": { // shield with lock
            shadow(g, dark);
            Path sh = new Path();
            sh.moveTo(50, 8); sh.lineTo(82, 20); sh.lineTo(82, 48);
            sh.cubicTo(82, 72, 68, 86, 50, 94);
            sh.cubicTo(32, 86, 18, 72, 18, 48);
            sh.lineTo(18, 20); sh.close();
            F.setShader(new LinearGradient(0, 8, 0, 94, 0xFF66BB6A, 0xFF1B5E20,
                    Shader.TileMode.CLAMP));
            g.drawPath(sh, F); F.setShader(null);
            arc(g, 50, 42, 12, 180, 180, 6, 0xFFFFECB3);
            grr(g, 36, 42, 64, 72, 6, 0xFFFFD54F, 0xFFFF8F00);
            c(g, 50, 55, 5, 0xFF4E342E);
            ln(g, 50, 58, 50, 66, 5, 0xFF4E342E);
            break; }
        case "bug": { // beetle under a magnifier
            shadow(g, dark);
            ln(g, 34, 42, 16, 30, 6, 0xFF4E342E);
            ln(g, 34, 58, 15, 58, 6, 0xFF4E342E);
            ln(g, 36, 72, 20, 86, 6, 0xFF4E342E);
            ln(g, 58, 42, 72, 28, 6, 0xFF4E342E);
            e(g, 46, 58, 23, 30, 0xFF8E24AA);
            gc(g, 46, 30, 13, 0xFF4A148C, 0xFF311B92);
            ln(g, 46, 36, 46, 86, 4, 0xFF311B92);
            c(g, 36, 54, 5, 0xFFFFECB3); c(g, 57, 66, 6, 0xFFFFECB3);
            c(g, 39, 76, 4, 0xFFFFECB3);
            ln(g, 40, 20, 30, 8, 5, 0xFF4E342E);
            ln(g, 52, 20, 62, 8, 5, 0xFF4E342E);
            ring(g, 70, 68, 17, 7, 0xFF42A5F5);
            c(g, 70, 68, 13, alpha(0xFFBBDEFB, 90));
            ln(g, 82, 80, 94, 94, 9, 0xFF1565C0);
            break; }
        case "bell": case "notification": { // ringing bell
            shadow(g, dark);
            arc(g, 28, 34, 12, 200, 90, 5, 0xFF26A69A);
            arc(g, 72, 34, 12, 250, 90, 5, 0xFF26A69A);
            Path bell = new Path();
            bell.moveTo(50, 14);
            bell.cubicTo(34, 14, 28, 30, 28, 52);
            bell.lineTo(22, 70); bell.lineTo(78, 70); bell.lineTo(72, 52);
            bell.cubicTo(72, 30, 66, 14, 50, 14); bell.close();
            F.setShader(new LinearGradient(0, 14, 0, 72, 0xFFFFD54F, 0xFFFF8F00,
                    Shader.TileMode.CLAMP));
            g.drawPath(bell, F); F.setShader(null);
            c(g, 50, 14, 6, 0xFFEF6C00);
            gc(g, 50, 80, 9, 0xFFFFB74D, 0xFFEF6C00);
            break; }
        case "update": { // download arrow into a tray
            shadow(g, dark);
            grr(g, 24, 14, 76, 34, 8, 0xFF66BB6A, 0xFF2E7D32);
            ln(g, 50, 30, 50, 62, 11, 0xFF1565C0);
            pl(g, 0xFF1565C0, 32, 54, 68, 54, 50, 76);
            arc(g, 50, 72, 28, 20, 140, 8, 0xFF26A69A);
            break; }
        case "copy":
            shadow(g, dark);
            grr(g, 34, 26, 84, 88, 7, 0xFFB0BEC5, 0xFF78909C);
            doc(g, 16, 12, 66, 74, dark);
            rr(g, 26, 30, 56, 36, 3, 0xFF90CAF9);
            rr(g, 26, 44, 56, 49, 2.5f, 0xFFCFD8DC);
            rr(g, 26, 55, 48, 60, 2.5f, 0xFFCFD8DC);
            break;
        case "share":
            shadow(g, dark);
            ln(g, 36, 44, 64, 28, 6, 0xFF90A4AE);
            ln(g, 36, 56, 64, 72, 6, 0xFF90A4AE);
            gc(g, 28, 50, 13, 0xFF4FC3F7, 0xFF0277BD);
            gc(g, 72, 24, 13, 0xFF81C784, 0xFF2E7D32);
            gc(g, 72, 76, 13, 0xFFFFB74D, 0xFFEF6C00);
            break;
        case "clear": case "delete":
            shadow(g, dark);
            grr(g, 28, 30, 72, 86, 6, 0xFFEF5350, 0xFFB71C1C);
            rr(g, 20, 20, 80, 30, 4, 0xFF78909C);
            rr(g, 40, 12, 60, 20, 4, 0xFF546E7A);
            ln(g, 42, 42, 42, 74, 5, 0xFFFFFFFF);
            ln(g, 58, 42, 58, 74, 5, 0xFFFFFFFF);
            break;
        case "check":
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFF81C784, 0xFF2E7D32);
            Path ck = new Path();
            ck.moveTo(32, 52); ck.lineTo(45, 65); ck.lineTo(70, 36);
            S.setShader(null); S.setColor(0xFFFFFFFF); S.setStrokeWidth(9);
            g.drawPath(ck, S);
            break;
        case "close":
            shadow(g, dark);
            gc(g, 50, 50, 37, 0xFFFF8A80, 0xFFC62828);
            ln(g, 36, 36, 64, 64, 9, 0xFFFFFFFF);
            ln(g, 64, 36, 36, 64, 9, 0xFFFFFFFF);
            break;
        default:
            genericIcon(g, dark); // unknown UI key
            break;
        }
    }

    // -------------------------------------------------------------- dispatch

    private static final String[] PLANETS = {"sun","moon","mercury","venus","earth",
        "mars","jupiter","saturn","uranus","neptune","pluto"};
    private static final String[] COINS = {"btc","eth","bnb","usdt","sol","xrp",
        "doge","ada","trx","ton","coin","bitcoin","ethereum","tether","solana",
        "ripple","dogecoin","cardano","tron","toncoin",
        "bdt","usd","eur","gbp","inr","jpy","cny","taka","dollar"};
    private static final String[] TOOL_IDS = {
        "emi","sinterest","cinterest","discount","profit","zakat","tax","currency",
        "split","bmi","bmr","age","conv0","conv1","conv2","conv3","conv4","conv5",
        "conv6","percent","average","ratio","gcdlcm","prime","fraction","power",
        "factorial","land","gold","electricity","fuel","salary","gpa","marks",
        "datecalc","timecalc","words","roman","construction","tape","voice",
        "stopwatch","unitprice","data","cooking","water","birthday","sleep","bazar",
        "planet","shoe","clothing","ring","screen","energy","pressure","thunder",
        "quake","petage","planetage","steps","speedtime","liveprices"};

    public static int toolIconCount() { return TOOL_IDS.length; }
    public static int planetCount() { return PLANETS.length; }
    /** 10 named crypto + 7 fiat symbols + generic; unknown symbols
     *  additionally draw their own letters, so this is a floor. */
    public static int coinCount() { return 18; }

    private static boolean in(String[] arr, String v) {
        for (String s : arr) if (s.equals(v)) return true;
        return false;
    }

    /**
     * Draw any key into bounds (used by IconView and drawable()).
     * Accepted keys: tool ids, UI keys, "planet:<name>" / a planet name
     * in Bangla, English or "বাংলা English", "coin:<symbol>" /
     * "crypto:<symbol>" / "currency:<code>", "cat:<name>" / "cat_<name>"
     * / a category name or raw CATS title, "tool:<id>", "unit:<unit>",
     * "size:<kind>". Tool ids win over same-named categories ("land",
     * "liveprices", "currency", "planet" are tools as raw keys).
     */
    // Clarity pass for BOTH modes: a soft silhouette shadow under the
    // artwork plus saturation/contrast lift, so pale icons (Tax/VAT
    // receipt, Discount tag, Zakat hand, Salary) never wash out on
    // White, and nothing sinks into the Dark/Black background either.
    private static final Paint SIL_DARK = new Paint();
    private static final Paint SIL_LIGHT = new Paint();
    private static final Paint POP_DARK = new Paint();
    private static final Paint POP_LIGHT = new Paint();
    static {
        SIL_DARK.setColorFilter(new PorterDuffColorFilter(0x66000000,
                PorterDuff.Mode.SRC_IN));
        SIL_LIGHT.setColorFilter(new PorterDuffColorFilter(0x4D0A3D28,
                PorterDuff.Mode.SRC_IN));
        POP_DARK.setColorFilter(new ColorMatrixColorFilter(popMatrix(1.20f, 1.10f)));
        POP_LIGHT.setColorFilter(new ColorMatrixColorFilter(popMatrix(1.40f, 1.16f)));
    }
    private static ColorMatrix popMatrix(float saturation, float contrast) {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(saturation);
        float t = (1f - contrast) * 127.5f;
        ColorMatrix c = new ColorMatrix(new float[]{
                contrast, 0, 0, 0, t,
                0, contrast, 0, 0, t,
                0, 0, contrast, 0, t,
                0, 0, 0, 1, 0});
        m.postConcat(c);
        return m;
    }

    public static void drawIcon(Canvas canvas, String key, RectF bounds, boolean dark) {
        if (canvas == null || bounds == null || bounds.width() <= 0) return;
        int sc = canvas.saveLayer(bounds, dark ? SIL_DARK : SIL_LIGHT);
        canvas.translate(0, bounds.height() * 0.022f);
        drawIconRaw(canvas, key, bounds, dark);
        canvas.restoreToCount(sc);
        sc = canvas.saveLayer(bounds, dark ? POP_DARK : POP_LIGHT);
        drawIconRaw(canvas, key, bounds, dark);
        canvas.restoreToCount(sc);
    }

    private static void drawIconRaw(Canvas canvas, String key, RectF bounds, boolean dark) {
        if (canvas == null || bounds == null || bounds.width() <= 0) return;
        String k = lower(key);

        String prefix = null;
        int colon = k.indexOf(':');
        if (colon > 0) { prefix = k.substring(0, colon); k = k.substring(colon + 1); }

        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        float s = Math.min(bounds.width(), bounds.height()) / 100f;
        canvas.translate((bounds.width() - s * 100f) / 2f, (bounds.height() - s * 100f) / 2f);
        canvas.scale(s, s);

        if ("planet".equals(prefix)) {
            planet(canvas, planetKey(k), dark);
        } else if ("coin".equals(prefix) || "crypto".equals(prefix)
                || "currency".equals(prefix)) {
            coin(canvas, coinKey(k), dark);
        } else if ("cat".equals(prefix)) {
            category(canvas, keyForCategory(k), dark);
        } else if ("tool".equals(prefix)) {
            tool(canvas, k, dark);
        } else if ("unit".equals(prefix)) {
            drawIconRaw(canvas, keyForUnit(k), new RectF(0, 0, 100, 100), dark);
        } else if ("size".equals(prefix)) {
            drawIconRaw(canvas, keyForSize(k), new RectF(0, 0, 100, 100), dark);
        } else if (k.equals("conv")) {
            category(canvas, "cat_converter", dark);
        } else if (in(TOOL_IDS, k)) {
            tool(canvas, k, dark);
        } else if (k.startsWith("cat_")) {
            category(canvas, k, dark);
        } else if (!keyForCategory(k).equals("tools")
                && (k.contains(" ") || hasBangla(k) || isCategoryName(k))) {
            // Category title / raw CATS string / bare category name.
            // (Bare "land"/"liveprices" never reach here: tool ids above.)
            category(canvas, keyForCategory(k), dark);
        } else if (!planetKey(k).equals("unknown")) {
            planet(canvas, planetKey(k), dark);
        } else if (in(COINS, k)) {
            coin(canvas, coinKey(k), dark);
        } else {
            ui(canvas, k, dark);
        }
        canvas.restore();
    }

    private static boolean hasBangla(String k) {
        for (int i = 0; i < k.length(); i++) {
            char c = k.charAt(i);
            if (c >= '\u0980' && c <= '\u09ff') return true;
        }
        return false;
    }

    private static boolean isCategoryName(String k) {
        for (String n : CATEGORY_KEYS_14) if (n.equals(k)) return true;
        return k.equals("home") || k.equals("converter") || k.equals("notebook");
    }
}
