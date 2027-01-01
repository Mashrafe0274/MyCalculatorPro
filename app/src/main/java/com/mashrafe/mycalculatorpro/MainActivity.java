package com.mashrafe.mycalculatorpro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * My Calculator Pro — premium redesign (v1.1).
 * Rich gradient surfaces, glass display card, circular colour-coded
 * keypad, icon-card tool grid, floating bottom navigation.
 * All calculation logic lives in CalcEngine (unchanged).
 */
public class MainActivity extends Activity {
    static String VERSION = "2.4"; // set from PackageInfo in onCreate (single source)

    // ---------- theme ----------
    static class Th {
        int bg1, bg2, bg3;          // page gradient
        int card, card2;            // card gradient
        int text, muted, line;
        int accent, accent2, accentText;   // gold
        int op1, op2, opText;              // operator keys
        int eq1, eq2, eqText;              // equals key
        int util1, util2, utilText;        // utility keys
        int danger1, danger2;              // C key
        int disp1, disp2, dispText, dispMuted; // display card
        boolean dark;
    }
    /** Circular progress ring for the timer. */
    class ProgressRing extends View {
        float fraction = 1f; String centre = "";
        ProgressRing() { super(MainActivity.this); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            float r = Math.min(w, h) / 2f - dp(10);
            android.graphics.Paint track = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            track.setStyle(android.graphics.Paint.Style.STROKE);
            track.setStrokeWidth(dp(10)); track.setColor(th.line);
            android.graphics.Paint arc = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            arc.setStyle(android.graphics.Paint.Style.STROKE);
            arc.setStrokeWidth(dp(10)); arc.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            arc.setColor(th.accent2);
            android.graphics.RectF box = new android.graphics.RectF(
                    w/2f-r, h/2f-r, w/2f+r, h/2f+r);
            c.drawArc(box, 0, 360, false, track);
            c.drawArc(box, -90, 360 * Math.max(0, Math.min(1, fraction)), false, arc);
            android.graphics.Paint txt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            txt.setColor(th.text); txt.setTextAlign(android.graphics.Paint.Align.CENTER);
            txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            txt.setTextSize(dp(26));
            c.drawText(centre, w/2f, h/2f + dp(9), txt);
        }
    }
    Th th; String themeMode;
    SharedPreferences sp;
    FrameLayout root; LinearLayout content; LinearLayout navBar;
    String page = "home";
    // Pages visited before the current one, oldest first. System Back
    // pops this stack to the EXACT previous page (tabs, Home and tool
    // pages alike); the app exits only from Home with an empty stack.
    final java.util.ArrayDeque<String> backStack = new java.util.ArrayDeque<>();
    java.math.BigDecimal ans = java.math.BigDecimal.ZERO;
    String expr = ""; String lastExpr = ""; TextView display, preview, ansChip;
    // Tap-to-edit cursor inside the expression: cursorPos is an
    // index into expr; the blinking line shows only after a tap.
    int cursorPos = 0; boolean cursorActive = false, cursorOn = true;
    final Runnable cursorBlink = new Runnable() {
        public void run() {
            if (!page.equals("home") || display == null) return;
            cursorOn = !cursorOn;
            refreshDisplay();
            handler.postDelayed(this, "cursor", 530);
        }
    };
    static boolean splashShown = false; boolean splashShowing = false;
    final Handler handler = new Handler(Looper.getMainLooper());

    int basicKeyH=54;
    // Deterministic calculator sizing, computed in calculatorBody()
    // from the real screen height — never nested weights alone.
    boolean veryShort = false; int lcdDisplayH = 46;
    int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    /** Small screen / large font: shrink chrome so every screen fits
     *  one page without scrolling where possible. */
    boolean compact() {
        float h = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        return h < 740 || getResources().getConfiguration().fontScale > 1.15f;
    }
    // Tool state preserved across re-renders (selector taps, Male/
    // Female, theme, Back): inputs + result per tool id.
    final java.util.Map<String,String[]> toolInputs = new java.util.HashMap<>();
    final java.util.Map<String,String> toolResults = new java.util.HashMap<>();
    // Converter and currency selections are SEPARATE state: each
    // converter category remembers its own From/To, currency its own.
    final int[][] convSel = {{0,1},{0,1},{0,1},{0,1},{0,1},{0,1},{0,1}};
    final int[] currSel = {0,1};
    final double[] currencyRates = CalcEngine.RATES_PER_USD.clone();
    boolean mainBuilt = false; String builtPage = null;
    boolean justEvaluated = false;
    java.math.BigDecimal memory = java.math.BigDecimal.ZERO;
    final java.util.Set<String> staleResults = new HashSet<>();
    boolean focusToolSearch = false;
    int historyShown = 30;
    String historySearch = ""; boolean focusHistorySearch = false;
    String formulaSearch = ""; boolean focusFormulaSearch = false;
    ScrollView pageScroll;
    int savedScrollY = 0;
    long lastResumeCheck = 0;
    String pendingUpdVersion, pendingUpdLog, pendingUpdUrl;
    // Generic selector choices for the new tools (land/gold/data/…)
    final java.util.Map<String,int[]> extraSel = new java.util.HashMap<>();
    // Stopwatch state: elapsed is always derived from timestamps,
    // never from tick counts, so leaving/returning stays exact.
    long swStartAt = 0, swAccum = 0; boolean swRunning = false;
    final java.util.List<Long> swLaps = new java.util.ArrayList<>();
    TextView swDisplay; LinearLayout swLapBox;
    // Age page live ticking: recompute result card every second
    // while the page is open (stopped on page change / pause).
    Runnable ageTickRunnable;
    // Timer state: end timestamp based, survives page changes.
    long timerEndAt = 0, timerTotalMs = 0, timerPausedLeft = 0;
    boolean timerRunning = false, timerPaused = false;
    TextView timerDisplay; ProgressRing timerRing;
    boolean keepScreenOn = false;
    boolean inForeground = true;
    // Language: bn / en / system (Settings, restart-free)
    String langMode = "system";
    boolean isBn() {
        if (langMode.equals("en")) return false;
        if (langMode.equals("bn")) return true;
        return java.util.Locale.getDefault().getLanguage().equals("bn");
    }
    String L(String bn, String en) { return isBn() ? bn : en; }
    String tr(String s) {
        if (s == null) return null;
        Lang.setMode(langMode);
        // Tool names and categories translate by identity.
        for (Tool t : tools()) if (t.name.equals(s)) {
            String n = Lang.toolName(t.id);
            if (n != null && !n.equals(t.id)) return n;
        }
        for (String c : CATS) if (c.equals(s) || (c + " tool").equals(s)) {
            String n = Lang.catName(c);
            return s.endsWith(" tool") ? n + " tool" : n;
        }
        if (isBn()) {
            String[][] bnMap = {
                {"All Tools","সব Tool"},{"Search feature…","Feature খুঁজুন…"},
                {"Search history…","History খুঁজুন…"},{"History","History"},
                {"Settings","Settings"},{"Tools","Tools"},{"Home","Home"},
                {"Appearance","Appearance"},{"Dark","Dark"},{"White","White"},
                {"Light","Light"},{"System","System"},{"Selected","বাছাই করা"},
                {"Check update automatically","নিজে থেকে update check"},
                {"Look for a new version on open","App খুললেই নতুন version খুঁজবে"},
                {"Check for update now","এখনই update check করুন"},
                {"Developer Info","Developer Info"},{"Privacy","Privacy"},
                {"Update notifications","Update notification"},
                {"Bug Report","Bug Report"},{"Clear history","History মুছুন"},
                {"Clear favourites","Favourite মুছুন"},
                {"Calculate","Calculate"},{"Copy result","Copy result"},
                {"Share result","Share result"},{"Back to ","Back: "},
                {"No calculation yet","এখনো কোনো হিসাব নেই"},
                {"Tap to reuse result","চাপলে result আবার ব্যবহার হবে"},
                {"Tap to copy","চাপলে copy হবে"},{"saved","save করা"},
                {"Show more","আরো দেখুন"},{"Nothing found","কিছু পাওয়া যায়নি"},
                {"Add subject","Subject যোগ করুন"},{"Add item","জিনিস যোগ করুন"},
                {"Remove subject","Subject সরান"},{"Remove item","জিনিস সরান"},
                {"Grade point","Grade point"},{"Credit","Credit"},
                {"Subject","Subject"},{"Subjects","Subject"},
                {"Total credit","মোট credit"},{"Your result will appear here.","এখানে result দেখা যাবে।"},
                {"RESULT","RESULT"},{"TAPE TOTAL","TAPE মোট"},
                {"Clear tape","Tape মুছুন"},{"Copy laps","Lap copy করুন"},
                {"Share laps","Lap share করুন"},{"Copy list","List copy করুন"},
                {"Share list","List share করুন"},{"Clear list","List মুছুন"},
                {"Swap units","Unit বদলান"},{"Swap currencies","Currency বদলান"},
                {"Swap","বদলান"},{"From planet","From planet"},{"To planet","To planet"},
                {"From","From"},{"To","To"},{"Unit","Unit"},{"Karat","Karat"},
                {"Operation","Operation"},{"Pet","Pet"},{"Planet","Planet"},
                {"Aspect ratio","Aspect ratio"},{"Input","Input"},
                {"Male","পুরুষ (Male)"},{"Female","মহিলা (Female)"},
                {"Hour","ঘণ্টা"},{"Minute","মিনিট"},{"Second","সেকেন্ড"},
                {"Pause","Pause"},{"Resume","Resume"},{"Start","Start"},
                {"Reset","Reset"},{"Cancel","Cancel"},{"Close","বন্ধ করুন"},
                {"Copy","Copy"},{"Share","Share"},{"Save","Save"},
                {"Amount","Amount"},{"Search currency / crypto","Currency / crypto খুঁজুন"},
                {"Coin symbol","Coin symbol"},{"Manual rate","Manual rate"},
                {"Recent pair","Recent pair"},{"Rate list","Rate list"},
                {"Favourite","Favourite"},{"Recent","Recent"},{"Category","Category"},
                {"Menu — all features","Menu — সব Feature"},
                {"Search tools","Tool খুঁজুন"},{"Voice search","Voice search"},
                {"Clear search","Search মুছুন"},{"Refresh","Refresh"},
                {"Version ","Version "},{"installed","install করা আছে"},
                {"Offline • your data stays on your phone","Offline • আপনার তথ্য ফোনেই থাকে"},
                {"Tell the developer about a problem","সমস্যার কথা developer-কে জানান"},
                {"saved calculations","save করা হিসাব"},
                {"favourite tools","favourite tool"},
                {"Allowed — you will hear about new versions","চালু আছে — নতুন version এলে জানতে পারবেন"},
                {"Not allowed — tap to allow update notifications","বন্ধ আছে — চালু করতে চাপুন"},
                {"Updates & more","Update ও আরও"},
                {"Language / ভাষা","Language / ভাষা"},
            };
            String outBn = s;
            for (String[] m : bnMap) outBn = outBn.replace(m[0], m[1]);
            return outBn;
        }
        // English mode: translate common Bangla UI phrases.
        String[][] map = {
            {"সব Tool", "All Tools"}, {"সব Feature", "All Features"},
            {"টাকা ও বাজার", "Money & Market"}, {"জমি ও নির্মাণ", "Land & Construction"},
            {"পড়াশোনা", "Study"}, {"শরীর", "Health"}, {"গণিত", "Math"},
            {"সময়", "Time"}, {"হিসাবের খাতা", "Accounts Book"},
            {"টা tool", " tools"}, {"টা category-তে সাজানো", " categories"},
            {"আরো দেখুন", "Show more"}, {"খুঁজুন", "Search"},
            {"সর্বশেষ হালনাগাদ", "Last updated"}, {"সর্বশেষ হিসাব", "Last calculation"},
            {"এখনো ব্যবহার হয়নি", "not used yet"}, {"বাংলা", "Bangla"},
            {"আমার অন্য Appগুলো", "My other apps"}, {"জিনিস যোগ করুন", "Add item"},
            {"মোট হিসাব", "Calculate total"}, {"বাজারের মোট", "Bazar total"},
            {"হিসাব বসাও", "Use calculation"}, {"বর্তমান হিসাব যোগ", "Add current calculation"},
        };
        String out = s;
        for (String[] m : map) out = out.replace(m[0], m[1]);
        return out;
    }
    // Scroll restore everywhere (bug 96): per-page vertical + horizontal
    final java.util.Map<String,Integer> pageScrollMap = new java.util.HashMap<>();
    final java.util.Map<String,Integer> hScrollMap = new java.util.HashMap<>();
    final java.util.Map<String,Integer> dialogScrollMap = new java.util.HashMap<>();
    boolean refreshingAll = false;
    boolean fetchingGold = false; String goldStatus = "";
    void captureScroll() {
        if (pageScroll != null && content != null) {
            pageScrollMap.put(page, pageScroll.getScrollY());
            java.util.List<HorizontalScrollView> hs = new java.util.ArrayList<>();
            collectH(content, hs);
            for (int i = 0; i < hs.size(); i++)
                hScrollMap.put(page + "#" + i, hs.get(i).getScrollX());
        }
    }
    void collectH(View v, java.util.List<HorizontalScrollView> out) {
        if (v instanceof HorizontalScrollView) out.add((HorizontalScrollView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectH(g.getChildAt(i), out);
        }
    }
    void restoreScroll() {
        if (pageScroll == null) return;
        final int y = pageScrollMap.getOrDefault(page, 0);
        final String pg = page;
        pageScroll.post(() -> { if (pageScroll != null && pg.equals(page)) pageScroll.scrollTo(0, y); });
        java.util.List<HorizontalScrollView> hs = new java.util.ArrayList<>();
        if (content != null) collectH(content, hs);
        for (int i = 0; i < hs.size(); i++) {
            Integer x = hScrollMap.get(pg + "#" + i);
            if (x != null && x > 0) { final HorizontalScrollView h = hs.get(i); final int xx = x;
                h.postDelayed(() -> h.scrollTo(xx, 0), 130); }
        }
    }
    /** Dialog/list scroll restore: call before show + on dismiss. */
    void dialogScroll(String key, ScrollView sv) {
        int y = dialogScrollMap.getOrDefault(key, 0);
        if (y > 0) { sv.post(() -> sv.scrollTo(0, y));
            sv.postDelayed(() -> sv.scrollTo(0, y), 120); }
        sv.setOnScrollChangeListener((v, x, yy, ox, oy) -> dialogScrollMap.put(key, yy));
    }
    /** Professional wording everywhere: "সর্বশেষ হালনাগাদ: আজ, বিকেল ৫:১২"
     *  / "Last updated: Today, 5:12 pm" (yesterday/date when older). */
    String updatedLine(long t) {
        return Lang.lastUpdated(isBn() ? "bn" : "en", t);
    }
    String lastUsedLine(String toolId) {
        long t = sp.getLong("last_used_" + toolId, 0);
        if (t <= 0) return L("সর্বশেষ হালনাগাদ: এখনো ব্যবহার হয়নি", "Last updated: not used yet");
        return updatedLine(t);
    }
    void markUsed(String toolId) {
        sp.edit().putLong("last_used_" + toolId, System.currentTimeMillis()).apply();
    }
    /** Last-updated / last-calculation time: kept on every feature but
     *  much smaller and muted, tucked at the bottom corner — never
     *  prominent. Bangla numerals + am/pm via Lang.fmtDateTime. */
    TextView lastLine(String text) {
        TextView t = tv(text, 8, th.muted, false, Gravity.END);
        t.setAlpha(0.65f);
        t.setPadding(dp(4), dp(1), dp(4), dp(1));
        return t;
    }
    TextView tinyLastUsed(String toolId) {
        TextView t = tv(lastUsedLine(toolId), 8, th.dispMuted, false, Gravity.END);
        t.setAlpha(0.65f);
        t.setPadding(0, dp(4), 0, 0);
        return t;
    }
    void refreshAll() {
        if (refreshingAll) { toast(L("Refresh চলছে…", "Refreshing…")); return; }
        refreshingAll = true;
        captureScroll();
        final long started = System.currentTimeMillis();
        toast(L("🔄 Refresh হচ্ছে…", "🔄 Refreshing…"));
        refreshRates(); fetchGold(true); fetchSilver(true); checkUpdateNow();
        handler.postDelayed(() -> {
            refreshingAll = false;
            boolean anyFresh = sp.getLong("fiat_at",0) >= started - 1000
                || sp.getLong("coin_at",0) >= started - 1000
                || sp.getLong("gold_time",0) >= started - 1000
                || sp.getLong("silver_time",0) >= started - 1000;
            if (anyFresh) sp.edit().putLong("last_refresh_all", System.currentTimeMillis()).apply();
            if (mainBuilt) renderKeepScroll();
            toast(anyFresh
                ? L("✓ Refresh হয়েছে — ", "✓ Refreshed — ") + Lang.fmtTime(isBn() ? "bn" : "en", System.currentTimeMillis(), false)
                : L("Refresh হয়নি — internet দেখে আবার চেষ্টা করুন, আগের save করা দামই আছে।",
                    "Refresh failed — check internet; saved prices are still shown."));
        }, 4500);
    }
    final Runnable tickRunnable = this::tick;
    float pullDownY = -1, pullDownX = 0;
    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        if (mainBuilt && !splashShowing) {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                pullDownY = (page.equals("home") || (pageScroll != null && pageScroll.getScrollY() == 0))
                        ? ev.getY() : -1;
                pullDownX = ev.getX();
            } else if (ev.getAction() == MotionEvent.ACTION_UP && pullDownY >= 0) {
                float dy = ev.getY() - pullDownY;
                float dx = Math.abs(ev.getX() - pullDownX);
                boolean atTop = page.equals("home")
                        || (pageScroll != null && pageScroll.getScrollY() == 0);
                if (atTop && dy > dp(110) && dx < dp(60)) refreshAll();
                pullDownY = -1;
            } else if (ev.getAction() == MotionEvent.ACTION_CANCEL) pullDownY = -1;
        }
        return super.dispatchTouchEvent(ev);
    }
    static final int REQ_VOICE = 77;

    Th makeTheme(String mode) {
        boolean dark;
        if (mode.equals("dark") || mode.equals("mid")) dark = true;
        else if (mode.equals("light")) dark = false;
        else dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        Th t = new Th(); t.dark = dark;
        if (dark) {
            t.bg1 = 0xFF02140C; t.bg2 = 0xFF06301F; t.bg3 = 0xFF0A3D28;
            t.card = 0xFF0E3B27; t.card2 = 0xFF08291A;
            t.text = 0xFFFFF8E7; t.muted = 0xFFA9C4AE; t.line = 0xFF1E5B3B;
            t.accent = 0xFFF2D98C; t.accent2 = 0xFFD9A62E; t.accentText = 0xFF02140C;
            t.op1 = 0xFF1B7A4B; t.op2 = 0xFF14532D; t.opText = 0xFFD8F5E2;
            t.eq1 = 0xFFF6DE9C; t.eq2 = 0xFFE0AC33; t.eqText = 0xFF02140C;
            t.util1 = 0xFF124E63; t.util2 = 0xFF0B3444; t.utilText = 0xFFBDEFFF;
            t.danger1 = 0xFFF26D6D; t.danger2 = 0xFFC92F2F;
            t.disp1 = 0xFF041F13; t.disp2 = 0xFF0C4529;
            t.dispText = 0xFFFFF8E7; t.dispMuted = 0xFFE8C766;
        } else {
            t.bg1 = 0xFFF9F4E0; t.bg2 = 0xFFEDF5E2; t.bg3 = 0xFFDDF0DF;
            t.card = 0xFFFFFFFF; t.card2 = 0xFFF2F7EA;
            t.text = 0xFF103B26; t.muted = 0xFF5C7263; t.line = 0xFFD8E6CC;
            t.accent = 0xFF0E8A52; t.accent2 = 0xFF0A5C36; t.accentText = 0xFFFFFFFF;
            t.op1 = 0xFFFFE9A8; t.op2 = 0xFFFFCF5C; t.opText = 0xFF6B4E00;
            t.eq1 = 0xFF14A05C; t.eq2 = 0xFF0A5C36; t.eqText = 0xFFFFFFFF;
            t.util1 = 0xFFD9F0F7; t.util2 = 0xFFB4E0EE; t.utilText = 0xFF0B5A73;
            t.danger1 = 0xFFF26D6D; t.danger2 = 0xFFD93A3A;
            t.disp1 = 0xFF0A3D28; t.disp2 = 0xFF116B42;
            t.dispText = 0xFFFFF8E7; t.dispMuted = 0xFFF2D98C;
        }
        return t;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("calc", MODE_PRIVATE);
        VERSION = UpdateChecker.current(this);
        themeMode = sp.getString("theme", "dark");
        if (!themeMode.equals("light") && !themeMode.equals("dark")
                && !themeMode.equals("system")) {
            themeMode = "dark"; // Mid removed: migrate to Dark
            sp.edit().putString("theme", themeMode).apply();
        }
        langMode = sp.getString("lang", "system"); Lang.setMode(langMode);
        restoreState();
        th = makeTheme(themeMode);
        root = new FrameLayout(this);
        setContentView(root);
        // Predictive Back (Android 13+): with enableOnBackInvokedCallback
        // in the manifest the system no longer calls onBackPressed() by
        // itself, so route the callback into the same logic. Dialogs
        // keep their own window dispatcher and still dismiss first.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                () -> onBackPressed());
        }
        UpdateChecker.schedule(this);
        // Immediate update check on open (popup shows once main UI is up).
        if (getIntent() != null && getIntent().getBooleanExtra("open_update", false))
            checkUpdate(true);
        else checkUpdateNow();
        if (!splashShown && b == null) { splashShown = true; showSplash(); }
        else buildMain();
    }

    /** Fresh-start rule (user choice): calculation inputs/results
     *  live only in memory for this session. Exiting and reopening
     *  the app starts clean — Basic Calculator and every tool show
     *  example placeholders only. Only a RUNNING stopwatch/timer
     *  (functional, with its alarm) and manual currency rates are
     *  persisted here. History, tape, favourites, settings and
     *  manual live prices are records/settings kept in their own
     *  preference keys. */
    String lastSavedState = null;
    /** Debounced durable flush for typing paths that write prefs
     *  with apply() (GPA/bazar/timer/currency rows, session only). */
    void flushPrefsSoon() {
        handler.removeCallbacksAndMessages("persist");
        handler.postDelayed(() -> { if (sp != null) sp.edit().commit(); },
                "persist", 350);
    }
    void saveState() {
        if (sp == null) return;
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            org.json.JSONArray rates = new org.json.JSONArray();
            for (double r : currencyRates) rates.put(r);
            o.put("currencyRates", rates);
            o.put("swStartAt", swStartAt); o.put("swAccum", swAccum);
            o.put("swRunning", swRunning);
            org.json.JSONArray laps = new org.json.JSONArray();
            for (long v : swLaps) laps.put(v);
            o.put("swLaps", laps);
            o.put("timerEndAt", timerEndAt); o.put("timerTotalMs", timerTotalMs);
            o.put("timerPausedLeft", timerPausedLeft);
            o.put("timerRunning", timerRunning); o.put("timerPaused", timerPaused);
            o.put("keepScreenOn", keepScreenOn);
            String json = o.toString();
            if (!json.equals(lastSavedState)) {
                lastSavedState = json;
                sp.edit().putString("ui_state", json).commit();
            }
        } catch (Exception ignored) {}
    }
    /** Cold start: restore only running stopwatch/timer + manual
     *  rates, and purge every previously saved calculation input
     *  (including from older versions) so the app starts fresh.
     *  History, tape, favourites, settings, manual live prices,
     *  recent tools and search history are kept. */
    void restoreState() {
        try {
            String raw = sp.getString("ui_state", "");
            if (!raw.isEmpty()) {
                org.json.JSONObject o = new org.json.JSONObject(raw);
                org.json.JSONArray rates = o.optJSONArray("currencyRates");
                if (rates != null) for (int i = 0; i < Math.min(rates.length(), currencyRates.length); i++) {
                    double r = rates.optDouble(i, 0); if (r > 0) currencyRates[i] = r; }
                swRunning = o.optBoolean("swRunning", false);
                if (swRunning) {
                    swStartAt = o.optLong("swStartAt", 0);
                    swAccum = o.optLong("swAccum", 0);
                    org.json.JSONArray laps = o.optJSONArray("swLaps");
                    if (laps != null) for (int i = 0; i < laps.length(); i++)
                        swLaps.add(laps.optLong(i));
                }
                timerRunning = o.optBoolean("timerRunning", false);
                if (timerRunning) {
                    timerEndAt = o.optLong("timerEndAt", 0);
                    timerTotalMs = o.optLong("timerTotalMs", 0);
                    if (timerEndAt <= System.currentTimeMillis()) {
                        timerRunning = false; timerEndAt = 0; timerTotalMs = 0;
                    }
                }
                keepScreenOn = o.optBoolean("keepScreenOn", false);
            }
        } catch (Exception ignored) {}
        purgeSavedInputs();
        saveState();
    }
    /** Remove every persisted calculation input/result key.
     *  Manual live prices (lp_<key>), favourites, history, tape,
     *  settings and last-used times stay. */
    void purgeSavedInputs() {
        SharedPreferences.Editor ed = sp.edit();
        for (String k : new java.util.ArrayList<>(sp.getAll().keySet()))
            if (k.startsWith("any_") || k.endsWith("_draft"))
                ed.remove(k);
        ed.remove("gpa_rows").remove("bazar_rows").remove("bazar_paid")
          .remove("voice_manual").remove("picker_search")
          .remove("timer_h").remove("timer_m").remove("timer_s");
        ed.commit();
    }
    /** Rotation / system Dark-Light / font-scale / density change:
     *  rebuild the layout for the new configuration, keeping state. */
    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        th = makeTheme(themeMode);
        if (mainBuilt) { saveState(); buildMain(); }
    }
    @Override protected void onPause() {
        super.onPause(); inForeground = false; saveState();
    }

    void showSplash() {
        splashShowing = true;
        LinearLayout l = col(); l.setGravity(Gravity.CENTER);
        l.setBackground(th.dark ? grad3(0xFF02140C, 0xFF06301F, 0xFF0C4529, 0, 0) : grad3(0xFFF9F4E0, 0xFFEDF5E2, 0xFFDDF0DF, 0, 0));
        FrameLayout ring = new FrameLayout(this);
        ring.setBackground(ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
        ring.setElevation(dp(12));
        ImageView iv = new ImageView(this); iv.setImageResource(R.mipmap.ic_launcher);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(104), dp(104));
        ip.gravity = Gravity.CENTER; ring.addView(iv, ip);
        l.addView(ring, lp(dp(124), dp(124)));
        TextView title = tv("My Calculator Pro", 28, th.dark ? 0xFFFFF8E7 : 0xFF103B26, true, Gravity.CENTER);
        title.setPadding(0, dp(18), 0, 0); l.addView(title);
        TextView sub = tv("✦  WELCOME  ✦", 13, th.dark ? 0xFFF2D98C : 0xFF8A6D00, true, Gravity.CENTER);
        sub.setLetterSpacing(0.25f); l.addView(sub);
        l.addView(tv("Calculate everything, easily", 13, th.dark ? 0xFFA9C4AE : 0xFF3E5A34, false, Gravity.CENTER));
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgressTintList(ColorStateList.valueOf(0xFFE8C766));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF14532D));
        LinearLayout.LayoutParams pp = lp(dp(210), dp(8)); pp.topMargin = dp(22);
        l.addView(pb, pp);
        TextView skip = tv("Tap anywhere to skip", 11, th.dark ? 0xFF7FA58A : 0xFF4A6B4F, false, Gravity.CENTER);
        skip.setPadding(0, dp(10), 0, 0); l.addView(skip);
        TextView ver = tv("Version " + VERSION, 11, th.dark ? 0xFF7FA58A : 0xFF4A6B4F, false, Gravity.CENTER);
        ver.setPadding(0, dp(14), 0, 0); l.addView(ver);
        root.addView(l, fill());
        final int[] p = {0};
        Runnable r = new Runnable() { public void run() {
            p[0] += 10; pb.setProgress(p[0]);
            if (p[0] < 100) handler.postDelayed(this, "splash", 160);
            else { splashShowing = false; transitionDir = 2; buildMain(); }
        }};
        handler.postDelayed(r, "splash", 160);
        l.setOnClickListener(v -> { handler.removeCallbacksAndMessages("splash"); splashShowing = false; transitionDir = 2; buildMain(); });
    }

    // ---------- design-system helpers ----------
    LinearLayout col() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    FrameLayout.LayoutParams fill() { return new FrameLayout.LayoutParams(-1, -1); }
    LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    LinearLayout.LayoutParams lpw(float weight) { return new LinearLayout.LayoutParams(0, -2, weight); }
    /** Horizontal spacer with ZERO height. A plain View with
     *  WRAP_CONTENT height inside a wrap-height row measures itself
     *  as tall as the whole available height (View.getDefaultSize
     *  returns the AT_MOST spec size), so the row swallows the page
     *  and pushes everything below it off-screen — that was the
     *  empty-casing / empty-History bug. Spacers must be height 0. */
    View hSpacer() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 0, 1));
        return v;
    }

    TextView tv(String s, float size, int color, boolean bold, int grav) {
        TextView t = new TextView(this); t.setText(tr(s)); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif-medium", bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setGravity(grav); t.setPadding(dp(6), dp(3), dp(6), dp(3));
        return t;
    }
    GradientDrawable grad(int c1, int c2, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    GradientDrawable grad3(int c1, int c2, int c3, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2, c3});
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    GradientDrawable bg(int color, int radius, int stroke) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    GradientDrawable ovalGrad(int c1, int c2, int stroke) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setShape(GradientDrawable.OVAL);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }
    /** Wrap a drawable in a soft white ripple with a matching rounded mask. */
    RippleDrawable ripple(GradientDrawable base, int radius) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE); mask.setCornerRadius(dp(radius));
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), base, mask);
    }
    /** Subtle press-down scale so every key/card feels physical. */
    void pressFx(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            }
            return false;
        });
    }
    Button btn(String s, int bgc, int tc, float size) {
        Button b = new Button(this); b.setText(tr(s)); b.setTextColor(tc); b.setTextSize(size);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setBackground(ripple(grad(bgc, bgc, 18, th.line), 18));
        b.setPadding(dp(6), dp(4), dp(6), dp(4));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setElevation(dp(3)); b.setStateListAnimator(null);
        pressFx(b);
        return b;
    }
    /** Gradient pill button — the workhorse for actions and selections. */
    Button pillBtn(String s, int c1, int c2, int tc, float size, int radius) {
        Button b = new Button(this); b.setText(tr(s)); b.setTextColor(tc); b.setTextSize(size);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setBackground(ripple(grad(c1, c2, radius, 0), radius));
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setElevation(dp(4)); b.setStateListAnimator(null);
        pressFx(b);
        return b;
    }
    /** Small circular icon button. */
    Button circleBtn(String s, int c1, int c2, int tc, float size) {
        Button b = pillBtn(s, c1, c2, tc, size, 999);
        b.setPadding(0, 0, 0, 0);
        return b;
    }
    int shade(int color, float f) {
        return Color.rgb(Math.min(255, (int) (Color.red(color) * f)),
                Math.min(255, (int) (Color.green(color) * f)),
                Math.min(255, (int) (Color.blue(color) * f)));
    }
    /**
     * Raised physical key: a dark base slab showing at the bottom edge,
     * a domed gradient face above it, and a pale top highlight stroke —
     * so the key reads as moulded plastic, not a flat rectangle.
     */
    Drawable keyFace(int c1, int c2, int radius) {
        GradientDrawable base = grad(shade(c2, 0.38f), shade(c2, 0.22f), radius, 0);
        GradientDrawable bevel = grad(shade(c1, 0.82f), shade(c2, 0.55f), radius, 0);
        GradientDrawable face = grad(shade(c1, 1.28f), c2, radius, 0x66FFFFFF);
        face.setStroke(Math.max(1, dp(1)), 0x73FFFFFF);
        LayerDrawable layer = new LayerDrawable(new Drawable[]{base, bevel, face});
        layer.setLayerInset(1, dp(1), dp(1), dp(1), dp(4));
        layer.setLayerInset(2, dp(2), dp(2), dp(2), dp(7));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE); mask.setCornerRadius(dp(radius));
        return new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), layer, mask);
    }
    Button keyBtn(String label, int c1, int c2, int tc, float size) {
        Button b = new Button(this); b.setText(label); b.setTextColor(tc);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,
                compact() ? size - 2 : size);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setBackground(keyFace(c1, c2, 16));
        b.setPadding(dp(2), 0, dp(2), dp(5));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setElevation(dp(8)); b.setStateListAnimator(null);
        b.setShadowLayer(dp(1), 0, dp(1), 0x66000000);
        b.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.94f).scaleY(0.94f)
                        .translationY(dp(3)).setDuration(60).start();
                view.setElevation(dp(2));
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f)
                        .translationY(0).setDuration(130).start();
                view.setElevation(dp(8));
            }
            return false;
        });
        return b;
    }
    /** Elevated gradient card container. */
    LinearLayout card() {
        LinearLayout l = col();
        l.setBackground(grad(th.card, th.card2, 24, th.line));
        l.setElevation(dp(5));
        l.setPadding(dp(compact() ? 12 : 16), dp(compact() ? 10 : 14),
                dp(compact() ? 12 : 16), dp(compact() ? 10 : 14));
        return l;
    }
    TextView sectionTitle(String s) {
        TextView t = tv(s, 15, th.text, true, Gravity.START);
        t.setPadding(dp(4), dp(14), dp(4), dp(6));
        return t;
    }
    TextView chip(String s, int c1, int c2, int tc) {
        // Contrast guard: pale chip backgrounds always get dark text.
        double lum = (0.299 * Color.red(c1) + 0.587 * Color.green(c1)
                + 0.114 * Color.blue(c1)) / 255.0;
        if (lum > 0.62) tc = 0xFF123524;
        TextView t = tv(s, 11, tc, true, Gravity.CENTER);
        t.setBackground(grad(c1, c2, 999, 0));
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        return t;
    }
    void toast(String s) { Toast.makeText(this, tr(s), Toast.LENGTH_LONG).show(); }
    void copy(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm == null) { toast("Copy is not available on this phone"); return; }
        try { cm.setPrimaryClip(ClipData.newPlainText("result", s)); toast("Copied ✓"); }
        catch (Exception e) { toast("Copy failed"); }
    }
    void styleDialog(AlertDialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(grad(th.card, th.card2, 26, th.line));
            d.getWindow().setDimAmount(0.55f);
            // Smooth popup scale/fade (system dialog animation),
            // skipped when the user reduced motion.
            if (!reducedMotion())
                d.getWindow().setWindowAnimations(android.R.style.Animation_Dialog);
        }
        // Theme the default title/message/buttons too — custom views
        // inside keep their own intentional colours.
        TextView title = d.findViewById(android.R.id.title);
        if (title != null) { title.setTextColor(th.text); title.setTextSize(18); }
        TextView msg = d.findViewById(android.R.id.message);
        if (msg != null) { msg.setTextColor(th.text); msg.setTextSize(14); }
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        if (pos != null) { pos.setTextColor(th.accent); pos.setAllCaps(false); }
        Button neg = d.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (neg != null) { neg.setTextColor(th.muted); neg.setAllCaps(false); }
        Button neu = d.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (neu != null) { neu.setTextColor(th.muted); neu.setAllCaps(false); }
    }

    // Page transition direction: 1 forward slide, -1 Back slide,
    // 2 tab fade, 0 rebuild in place (selector/theme/refresh — no
    // animation, no flicker).
    int transitionDir = 0;
    boolean reducedMotion() {
        try {
            return android.provider.Settings.Global.getFloat(
                    getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Exception e) { return false; }
    }
    // ---------- shell: gradient page + banner header + floating nav ----------
    void buildMain() {
        // A pending auto-recalculate belongs to the old page's views;
        // the new page recomputes with its own inputs/selection.
        handler.removeCallbacksAndMessages("autocalc");
        handler.removeCallbacksAndMessages("agetick");
        handler.removeCallbacksAndMessages("backspace");
        handler.removeCallbacksAndMessages("cursor");
        if (mainBuilt && page.equals(builtPage)) captureScroll();
        // Flicker fix: the window/root always carry the theme
        // background, and the old page stays on screen until the new
        // page is fully built — never a black/white flash between.
        root.setBackground(grad3(th.bg1, th.bg2, th.bg3, 0, 0));
        getWindow().setBackgroundDrawable(grad3(th.bg1, th.bg2, th.bg3, 0, 0));
        getWindow().setStatusBarColor(th.bg1);
        getWindow().setNavigationBarColor(th.bg3);
        if (!th.dark) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(0);
        }
        LinearLayout main = col();
        main.setGravity(Gravity.TOP);
        main.setBackground(grad3(th.bg1, th.bg2, th.bg3, 0, 0));
        float scrW = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        float scrH = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        // Landscape Home: the calculator itself is the whole screen
        // (menu stays reachable from the mode row), so keys and LCD
        // always fit one page with no scroll.
        boolean landscapeHome = page.equals("home") && scrW > scrH;
        if (!landscapeHome) main.addView(header());
        content = col();
        content.setGravity(Gravity.TOP);
        if (page.equals("home")) {
            pageScroll = null;
            main.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            ScrollView sv = new ScrollView(this);
            pageScroll = sv;
            sv.setVerticalScrollBarEnabled(false);
            // No fillViewport: content keeps its natural height and
            // starts at the top — header first, items right below.
            sv.setFillViewport(false);
            sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
            main.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        if (!landscapeHome) main.addView(bottomNav());
        // Build the whole new page BEFORE swapping it in, so the old
        // page never disappears into a blank/flashing frame.
        View oldMain = root.getChildCount() > 0 ? root.getChildAt(0) : null;
        mainBuilt = true; builtPage = page;
        render();
        int dir = transitionDir; transitionDir = 0;
        boolean animate = dir != 0 && oldMain != null && !reducedMotion()
                && !splashShowing;
        if (animate) {
            // Smooth professional crossfade + gentle slide; forward
            // enters from the right, Back from the left, tabs fade.
            // Opaque slide (no alpha): old page never shows through
            // the new one — no duplicated text/overlap mid-transition.
            main.setAlpha(1f);
            main.setTranslationX(dir == 2 ? 0 : dp(36) * dir);
            main.setTranslationY(dir == 2 ? dp(10) : 0);
            root.addView(main, fill());
            main.animate().translationX(0f).translationY(0f).setDuration(190)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .withEndAction(() -> {
                        if (oldMain.getParent() == root) root.removeView(oldMain);
                        main.setAlpha(1f); main.setTranslationX(0f); main.setTranslationY(0f);
                    }).start();
            // Safety: never leave the old page stacked underneath.
            handler.postDelayed(() -> {
                if (oldMain.getParent() == root && root.getChildCount() > 1)
                    root.removeView(oldMain);
            }, 320);
        } else {
            root.removeAllViews();
            main.setAlpha(1f); main.setTranslationX(0f); main.setTranslationY(0f);
            root.addView(main, fill());
        }
        if (savedScrollY > 0) { pageScrollMap.put(page, savedScrollY); savedScrollY = 0; }
        restoreScroll();
        // Notification permission is asked once the main UI is up,
        // never over the splash screen.
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED
                && !sp.getBoolean("notif_asked", false)) {
            sp.edit().putBoolean("notif_asked", true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 3);
        }
        // An update found during the splash pops up immediately now
        // that the main UI is up (no artificial delay).
        if (pendingUpdVersion != null) {
            String v = pendingUpdVersion, l = pendingUpdLog, u = pendingUpdUrl;
            pendingUpdVersion = null;
            handler.post(() -> { if (!isFinishing()) showUpdatePopup(v, l, u); });
        }
    }

    /** Shrink a one-line label (in sp) until its measured width fits
     *  availDp, so the header name/subtitle never wrap or push the
     *  search button off screen — small screens and large system
     *  fonts included. */
    void fitOneLine(TextView t, float maxSp, float minSp, float availDp) {
        t.setSingleLine(true);
        t.setMaxLines(1);
        t.setEllipsize(null);
        t.setIncludeFontPadding(false);
        float density = getResources().getDisplayMetrics().density;
        float fontScale = getResources().getConfiguration().fontScale;
        float availPx = Math.max(dp(40), availDp * density);
        float sp = maxSp;
        android.graphics.Paint paint = new android.graphics.Paint(t.getPaint());
        while (sp > minSp) {
            paint.setTextSize(sp * density * fontScale);
            if (paint.measureText(t.getText().toString()) <= availPx) break;
            sp -= 0.5f;
        }
        t.setTextSize(Math.max(minSp, sp));
    }

    View header() {
        // Header geometry is computed from the real screen width:
        // menu + logo + title column + search always fit one row,
        // title/subtitle auto-size to the space that is left.
        float scrW = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        boolean homeHead = page.equals("home");
        boolean narrow = scrW < 350;
        int btn = narrow ? 42 : 44;          // menu / search circle size
        int logo = narrow ? 40 : 44;
        int wrapPad = narrow ? 10 : 14;
        int barPad = homeHead ? 0 : (narrow ? 8 : 12);
        int logoGapL = narrow ? 6 : 10, logoGapR = narrow ? 5 : 8;
        int searchGap = narrow ? 5 : 8;
        float titleAvail = scrW - 2 * wrapPad - 2 * barPad
                - btn - logoGapL - logo - logoGapR - searchGap - btn;
        LinearLayout wrap = col();
        wrap.setPadding(dp(wrapPad), dp(compact() ? 6 : 12), dp(wrapPad), dp(compact() ? 2 : 4));
        LinearLayout bar = row(); bar.setGravity(Gravity.CENTER_VERTICAL);
        if (homeHead) {
            // Design 1: plain header on the page background — no pill bar.
            bar.setPadding(0, dp(compact() ? 2 : 6), 0, dp(compact() ? 2 : 6));
        } else {
            bar.setBackground(grad3(0xFF0A3D28, 0xFF116B42, 0xFF0E5A63, 26, 0xFFD9A62E));
            bar.setElevation(dp(8));
            bar.setPadding(dp(barPad), dp(compact() ? 6 : 10), dp(barPad), dp(compact() ? 6 : 10));
        }
        Button menu = circleBtn("☰",
                homeHead && !th.dark ? 0xFFDCEBDD : 0xFF173D2B,
                homeHead && !th.dark ? 0xFFC9DFC9 : 0xFF102E20,
                homeHead && !th.dark ? 0xFF0A5C36 : 0xFFF2D98C, 17);
        menu.setContentDescription("Menu — all features");
        menu.setOnClickListener(v -> showMenu());
        bar.addView(menu, lp(dp(btn), dp(btn)));
        FrameLayout ring = new FrameLayout(this);
        ring.setBackground(homeHead ? grad(0xFFF2C94C, 0xFFD9A62E, 14, 0) : ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
        ImageView iv = new ImageView(this); iv.setImageResource(R.mipmap.ic_launcher);
        int icon = logo - 8;
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(icon), dp(icon));
        ip.gravity = Gravity.CENTER; ring.addView(iv, ip);
        LinearLayout.LayoutParams rp = lp(dp(logo), dp(logo));
        rp.setMargins(dp(logoGapL), 0, dp(logoGapR), 0); bar.addView(ring, rp);
        LinearLayout tt = col();
        tt.setGravity(Gravity.CENTER_VERTICAL);
        tt.setMinimumWidth(0);
        TextView name = tv("My Calculator Pro", homeHead ? 21 : 18,
                homeHead && !th.dark ? 0xFF0A3D28 : 0xFFFFF8E7, true, Gravity.START);
        name.setPadding(0, 0, 0, 0);
        fitOneLine(name, homeHead ? 21 : 18, 13, titleAvail);
        tt.addView(name, new LinearLayout.LayoutParams(-1, -2));
        TextView sub = tv(homeHead
                ? "Basic Calculator  •  " + tools().size() + " Tools"
                : "✦ Basic Calculator • " + tools().size() + " Tools   v" + VERSION,
                homeHead ? 12 : 11,
                homeHead && !th.dark ? 0xFF8A6D1F : 0xFFF2D98C, false, Gravity.START);
        sub.setPadding(0, dp(2), 0, 0);
        fitOneLine(sub, homeHead ? 12 : 11, 9, titleAvail);
        tt.addView(sub, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams tp = lpw(1);
        tp.width = 0;
        bar.addView(tt, tp);
        // Centred icon in a circle — never clipped by button padding.
        FrameLayout search = new FrameLayout(this);
        search.setBackground(ovalGrad(
                homeHead && !th.dark ? 0xFFDCEBDD : 0xFF173D2B,
                homeHead && !th.dark ? 0xFFC9DFC9 : 0xFF102E20, 0));
        ImageView sIv = new ImageView(this);
        sIv.setImageDrawable(Icons.drawable("search", homeHead && !th.dark ? false : true));
        int sIcon = narrow ? 20 : 22;
        FrameLayout.LayoutParams sIp = new FrameLayout.LayoutParams(dp(sIcon), dp(sIcon));
        sIp.gravity = Gravity.CENTER; search.addView(sIv, sIp);
        search.setContentDescription("Search tools");
        search.setClickable(true); search.setFocusable(true);
        search.setOnClickListener(v -> { focusToolSearch = true; if (page.equals("tools")) renderKeepScroll(); else showPage("tools"); });
        LinearLayout.LayoutParams sp2 = lp(dp(btn), dp(btn));
        sp2.setMargins(dp(searchGap), 0, 0, 0);
        bar.addView(search, sp2);
        wrap.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        return wrap;
    }

    View bottomNav() {
        LinearLayout wrap = col();
        wrap.setPadding(dp(16), dp(compact() ? 3 : 6), dp(16), dp(compact() ? 7 : 14));
        navBar = row(); navBar.setGravity(Gravity.CENTER_VERTICAL);
        boolean homeNav = page.equals("home");
        GradientDrawable navBg = homeNav
                ? grad3(0xFF0A3524, 0xFF062419, 0xFF041A10, 30, 0)
                : grad(th.card, th.card2, 30, th.line);
        if (homeNav) navBg.setStroke(dp(1), 0xFFD9A62E);
        navBar.setBackground(navBg);
        navBar.setElevation(dp(14));
        navBar.setPadding(dp(8), dp(compact() ? 4 : 8), dp(8), dp(compact() ? 4 : 8));
        String[][] nav = {{"home", "🧮", "Home"}, {"tools", "🧰", "Tools"},
                {"history", "🕘", "History"}, {"settings", "⚙️", "Settings"}};
        for (String[] n : nav) {
            boolean sel = page.equals(n[0]) || (n[0].equals("tools") && (page.startsWith("tool:") || page.startsWith("cat:")));
            LinearLayout item = col(); item.setGravity(Gravity.CENTER);
            if (sel) {
                item.setBackground(ripple(homeNav
                        ? grad(0xFFF2C94C, 0xFFD9A62E, 24, 0)
                        : grad(th.eq1, th.eq2, 24, 0), 24));
                item.setElevation(dp(5));
            }
            View icon = Icons.make(this, n[0], 26, th.dark);
            icon.setContentDescription(n[2] + " icon");
            TextView label = tv(n[2], 11,
                    homeNav ? (sel ? 0xFF0A3D28 : 0xFFD7E8D8)
                            : (sel ? th.eqText : th.muted), true, Gravity.CENTER);
            label.setPadding(0, 0, 0, dp(2));
            item.addView(icon); item.addView(label);
            item.setContentDescription(n[2]);
            item.setMinimumHeight(dp(48));
            item.setOnClickListener(v -> showPage(n[0]));
            pressFx(item);
            LinearLayout.LayoutParams p = lpw(1);
            p.setMargins(dp(3), 0, dp(3), 0);
            navBar.addView(item, p);
        }
        wrap.addView(navBar);
        return wrap;
    }

    /** Forward navigation: remember the exact page we came from, for
     *  EVERY destination — Home and the bottom tabs included. Arriving
     *  on Home must NOT clear the trail: Back from that Home returns to
     *  the page before it, and only an empty-stack Home exits. */
    void showPage(String p) {
        if (p.equals(page)) return; // same tab: keep scroll exactly
        captureScroll();
        if (backStack.isEmpty() || !backStack.peekLast().equals(page))
            backStack.addLast(page);
        while (backStack.size() > 50) backStack.removeFirst();
        boolean tabSwitch = isTabPage(page) && isTabPage(p);
        page = p; saveState();
        transitionDir = tabSwitch ? 2 : 1;
        buildMain();
    }
    boolean isTabPage(String p) {
        return p.equals("home") || p.equals("tools")
                || p.equals("history") || p.equals("settings");
    }
    /** One Back step. Pops the exact previous page (even when the
     *  current page is Home); with an empty trail a non-Home page goes
     *  straight Home. Returns false only on empty-stack Home — the one
     *  place Back may exit the app. */
    boolean goBack() {
        captureScroll();
        String prev = null;
        while (!backStack.isEmpty()) {
            String candidate = backStack.removeLast();
            if (!candidate.equals(page)) { prev = candidate; break; }
        }
        if (prev != null) { page = prev; transitionDir = -1; buildMain(); return true; }
        if (!page.equals("home")) { page = "home"; transitionDir = -1; buildMain(); return true; }
        return false;
    }
    String previousPageLabel() {
        String prev = null;
        java.util.Iterator<String> it = backStack.descendingIterator();
        while (it.hasNext()) {
            String candidate = it.next();
            if (!candidate.equals(page)) { prev = candidate; break; }
        }
        if (prev == null || prev.equals("home")) return "Home";
        if (prev.equals("tools")) return "Tools";
        if (prev.startsWith("cat:")) return prev.substring(4);
        if (prev.startsWith("tool:")) return toolById(prev.substring(5)).name;
        if (prev.equals("history")) return "History";
        if (prev.equals("settings")) return "Settings";
        return "previous page";
    }
    /** Re-render without losing scroll position (selector taps,
     *  favourite stars, Male/Female, theme). */
    void renderKeepScroll() {
        captureScroll();
        buildMain();
    }
    void render() {
        content.removeAllViews();
        content.setPadding(dp(14), dp(compact() ? 3 : 6), dp(14), dp(30));
        if (page.equals("home")) renderHome();
        else if (page.equals("tools")) renderTools();
        else if (page.equals("history")) renderHistory();
        else if (page.equals("settings")) renderSettings();
        else if (page.equals("formulas")) renderFormulas();
        else if (page.startsWith("cat:")) renderCategoryPage(page.substring(4));
        else if (page.startsWith("tool:")) {
            String tid = page.substring(5); boolean known = false;
            for (Tool t : tools()) if (t.id.equals(tid)) known = true;
            if (known) renderTool(toolById(tid));
            else { page = "home"; renderHome(); }
        } else { page = "home"; renderHome(); }
        if (swRunning || timerRunning) startTicker();
        applyKeepScreenOn();
    }

    // ---------- calculator home ----------
    void renderHome() {
        // Whole calculator fits one page on every screen. Its height
        // is computed deterministically in calculatorBody() (keys are
        // capped, never stretched into a huge empty casing) and the
        // casing is centred in the space between header and nav.
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(10), dp(2), dp(10), dp(4));
        content.addView(calculatorBody(), lp(-1, -2));
        // Tall phones have spare room under the casing: Recent tools
        // and the All Tools banner live there (never pushing keys off).
        float scrH = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        float scrW = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        if (scrW <= scrH && scrH >= 930 && getResources().getConfiguration().fontScale <= 1.1f) {
            java.util.List<Tool> recent = recentTools();
            if (!recent.isEmpty()) {
                { TextView rt = sectionTitle("🕘  Recent  ›"); rt.setOnClickListener(v -> showPage("cat:Recent")); content.addView(rt); }
                content.addView(chipRow(recent));
            }
            content.addView(allToolsBanner());
        }
    }

    /**
     * The calculator as a physical device: moulded casing with a bevelled
     * edge, brand plate + solar strip, an inset LCD panel, a memory /
     * utility row and big raised 3D keys.
     */
    View calculatorBody() {
        // outer casing — light catches the top-left, deep shadow bottom-right
        LinearLayout casing = col();
        // Design 1 Physical Luxury: deep emerald casing with gold trim
        // in both modes (White mode lightens the page around it).
        int case1 = th.dark ? 0xFF14532D : 0xFF176B45;
        int case2 = th.dark ? 0xFF0B3D27 : 0xFF0E4D32;
        int case3 = th.dark ? 0xFF062419 : 0xFF093D27;
        GradientDrawable caseBg = grad3(case1, case2, case3, 34, 0);
        caseBg.setStroke(Math.max(1, dp(1)), 0xFFD9A62E);
        casing.setBackground(caseBg);
        casing.setElevation(dp(22));
        casing.setGravity(Gravity.TOP);
        // ---- deterministic height math (dp) ----
        float density = getResources().getDisplayMetrics().density;
        float screenH = getResources().getDisplayMetrics().heightPixels / density;
        float screenW = getResources().getDisplayMetrics().widthPixels / density;
        boolean landscape = screenW > screenH;
        veryShort = screenH < 560;
        float fontScale = getResources().getConfiguration().fontScale;
        // header + bottom nav + content padding (0 in landscape Home,
        // where the calculator is the whole screen)
        float chrome = landscape ? 6 : (compact() ? 136 : 170);
        if (!landscape && fontScale > 1.15f) chrome += (fontScale - 1f) * 90;
        float avail = Math.max(240, screenH - chrome);
        int casePad = veryShort ? 8 : 14, deckPad = 0;
        casing.setPadding(dp(casePad), dp(casePad), dp(casePad), dp(casePad));
        // On a short screen brand/foot give their space to the keys
        // so nothing is ever cut off the page.
        boolean hideBrand = veryShort;
        float brandH = hideBrand ? 0 : 52;
        float footH = 0; // no model/history line under the keypad
        lcdDisplayH = veryShort ? 44 : (compact() ? 58 : 68);
        float lcdH = 28 + (veryShort ? 14 : 16) + (veryShort ? 26 : 34) + lcdDisplayH;
        float modeH = veryShort ? 52 : 60; // utility tray: keys + padding + margin
        float stripH = 0; // history lives in its own tab, never under keys
        float fixed = brandH + lcdH + modeH + footH + stripH
                + 2 * casePad + 2 * deckPad;
        float padAvail = Math.max(120, avail - fixed);
        float rowH = padAvail / 5f;
        rowH = Math.max(30, Math.min(92, rowH));
        float used = 5 * rowH;
        float extra = padAvail - used;
        if (extra > 0) {
            // Tall phone: give a little extra to the LCD, keep the
            // casing its natural size (centred) instead of stretching
            // keys or leaving a huge empty box.
            int lcdExtra = (int) Math.min(30, extra * 0.4f);
            lcdDisplayH += lcdExtra;
        }
        // inner deck, slightly recessed into the casing
        LinearLayout deck = col();
        deck.setGravity(Gravity.TOP);
        deck.setPadding(0, 0, 0, 0); // keys sit directly on the casing
        if (!hideBrand) deck.addView(brandPlate());
        deck.addView(lcdPanel());
        deck.addView(utilityRow());
        String[][] keys = {
                {"C", "⌫", "%", "÷"}, {"7", "8", "9", "×"}, {"4", "5", "6", "−"},
                {"1", "2", "3", "+"}, {"±", "0", ".", "="}};
        LinearLayout pad = col();
        pad.setPadding(0, dp(2), 0, 0);
        for (String[] r : keys)
            pad.addView(keyRow(r), new LinearLayout.LayoutParams(-1, 0, 1));
        deck.addView(pad, lp(-1, dp(5 * rowH)));
        // Nothing below the keypad: no history strip, no model line.
        // The freed space goes to the LCD and taller keys above.
        casing.addView(deck, lp(-1, -2));
        return casing;
    }

    /** Brand plate on the left, realistic segmented solar strip
     *  on the right: dark blue-brown photovoltaic cells with silver
     *  busbar grid lines, a diagonal glass shine and a metal frame —
     *  never plain brown boxes. */
    View brandPlate() {
        LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(4), dp(2), dp(4), dp(6));
        LinearLayout brand = col();
        TextView name = tv("MASHRAFE", 17, 0xFFF2D98C, true, Gravity.START);
        name.setLetterSpacing(0.24f); name.setShadowLayer(dp(1), 0, dp(1), 0x66000000);
        name.setPadding(0, 0, 0, 0); name.setSingleLine(true);
        name.setIncludeFontPadding(false);
        brand.addView(name);
        TextView model = tv("MY CALCULATOR PRO", 8, 0xFFB9D2BE, true, Gravity.START);
        model.setLetterSpacing(0.18f); model.setPadding(0, dp(3), 0, 0);
        model.setSingleLine(true); model.setIncludeFontPadding(false);
        brand.addView(model);
        r.addView(brand);
        r.addView(hSpacer());
        LinearLayout solarWrap = col(); solarWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        View solar = new View(this) {
            @Override protected void onDraw(android.graphics.Canvas c) {
                super.onDraw(c);
                float w = getWidth(), h = getHeight();
                float rad = dp(7);
                android.graphics.Paint paint = new android.graphics.Paint(
                        android.graphics.Paint.ANTI_ALIAS_FLAG);
                // Metal frame.
                paint.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                        new int[]{0xFF8A6D2F, 0xFF5C4718, 0xFF2E2410},
                        null, android.graphics.Shader.TileMode.CLAMP));
                c.drawRoundRect(0, 0, w, h, rad, rad, paint);
                // Photovoltaic cells: 4 segments, dark blue-brown
                // silicon with a top-light gradient.
                float inset = dp(2), gap = dp(2);
                float cw = (w - 2 * inset - 3 * gap) / 4f;
                float ch = h - 2 * inset;
                for (int i = 0; i < 4; i++) {
                    float x = inset + i * (cw + gap);
                    paint.setShader(new android.graphics.LinearGradient(x, inset, x + cw, inset + ch,
                            new int[]{0xFF2E3D5C, 0xFF1B2745, 0xFF3A2A1E},
                            new float[]{0f, 0.55f, 1f},
                            android.graphics.Shader.TileMode.CLAMP));
                    c.drawRoundRect(x, inset, x + cw, inset + ch, dp(3), dp(3), paint);
                    // Silver busbar grid: vertical fingers + 2 horizontal bars.
                    paint.setShader(null);
                    paint.setColor(0x66C7D2E0);
                    paint.setStrokeWidth(Math.max(1f, dp(1) * 0.6f));
                    for (int gLine = 1; gLine <= 3; gLine++) {
                        float gx = x + cw * gLine / 4f;
                        c.drawLine(gx, inset + dp(1), gx, inset + ch - dp(1), paint);
                    }
                    paint.setColor(0x99D9E4F2);
                    paint.setStrokeWidth(Math.max(1f, dp(1)));
                    c.drawLine(x + dp(1), inset + ch * 0.34f, x + cw - dp(1), inset + ch * 0.34f, paint);
                    c.drawLine(x + dp(1), inset + ch * 0.68f, x + cw - dp(1), inset + ch * 0.68f, paint);
                }
                // Diagonal glass shine across the whole strip.
                paint.setShader(new android.graphics.LinearGradient(0, 0, w, h,
                        new int[]{0x00FFFFFF, 0x33FFFFFF, 0x00FFFFFF},
                        new float[]{0.25f, 0.48f, 0.72f},
                        android.graphics.Shader.TileMode.CLAMP));
                c.drawRoundRect(inset, inset, w - inset, h - inset, dp(5), dp(5), paint);
                // Top edge highlight.
                paint.setShader(null);
                paint.setColor(0x55FFFFFF);
                paint.setStrokeWidth(Math.max(1f, dp(1)));
                c.drawLine(rad, dp(1), w - rad, dp(1), paint);
            }
        };
        solar.setContentDescription("Solar panel");
        solar.setElevation(dp(3));
        solarWrap.addView(solar, lp(dp(148), dp(32)));
        TextView solarLabel = tv("SOLAR", 7, 0xFFB9D2BE, true, Gravity.CENTER);
        solarLabel.setLetterSpacing(0.3f); solarLabel.setPadding(dp(4), dp(3), 0, 0);
        solarLabel.setSingleLine(true); solarLabel.setIncludeFontPadding(false);
        solarWrap.addView(solarLabel);
        r.addView(solarWrap);
        return r;
    }

    /** Design 1 LCD: pale panel, BASIC/ANS on top, the expression
     *  small on the left and the live result huge on the right. */
    View lcdPanel() {
        LinearLayout lcd = col();
        GradientDrawable glass = grad3(0xFFF4F9E4, 0xFFE2F0C8, 0xFFCBE3AC, 18, 0);
        glass.setStroke(dp(2), 0xFF0A1F14);
        lcd.setBackground(glass);
        lcd.setElevation(dp(3));
        lcd.setPadding(dp(14), dp(10), dp(14), dp(8));
        LinearLayout ind = row(); ind.setGravity(Gravity.CENTER_VERTICAL);
        ind.addView(lcdText("BASIC", 11, true));
        ind.addView(lcdText("   ", 11, true));
        TextView memChip = lcdText(memory.signum() == 0 ? "" : "M=" + CalcEngine.format(memory), 11, true);
        if (memory.signum() != 0) {
            memChip.setContentDescription("Memory — tap to recall, long-press to clear");
            memChip.setOnClickListener(v -> press("MR"));
            memChip.setOnLongClickListener(v -> { press("MC"); return true; });
        }
        ind.addView(memChip);
        ind.addView(hSpacer());
        ansChip = lcdText("ANS = " + CalcEngine.format(ans), 11, true);
        ansChip.setSingleLine(true);
        ansChip.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ansChip.setMaxWidth(dp(190));
        ansChip.setOnClickListener(v -> press("ANS"));
        ind.addView(ansChip);
        lcd.addView(ind, lp(-1, dp(veryShort ? 18 : 20)));
        // Two uncrowded rows: expression on top, full result below.
        display = lcdText(displayExprText(), 20, false);
        display.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        display.setSingleLine(true);
        display.setEllipsize(null); // long sums shrink/scroll, never "...555"
        display.setHorizontallyScrolling(true);
        display.setTextColor(0xFF5A6E5A);
        display.setPadding(0, 0, 0, 0);
        display.setOnLongClickListener(v -> { copyResult(); return true; });
        display.setContentDescription("Expression — tap to place cursor");
        // Tap places the editing cursor at that character; keys then
        // insert there and backspace deletes before the cursor.
        final long[] downAt = {0}; final float[] downX = {0};
        display.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                downAt[0] = ev.getEventTime(); downX[0] = ev.getX();
            } else if (ev.getAction() == android.view.MotionEvent.ACTION_UP
                    && ev.getEventTime() - downAt[0] < 400
                    && Math.abs(ev.getX() - downX[0]) < dp(24)) {
                placeCursor(ev.getX());
            }
            return false; // long-press copy still works
        });
        handler.removeCallbacksAndMessages("cursor");
        handler.postDelayed(cursorBlink, "cursor", 530);
        lcd.addView(display, lp(-1, dp(veryShort ? 26 : 34)));
        preview = lcdText(previewText(), 44, true);
        preview.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        preview.setSingleLine(true);
        preview.setEllipsize(null); // full result, auto-sized to fit
        preview.setTextColor(0xFF0A2B1A);
        preview.setPadding(0, 0, 0, 0);
        preview.setOnLongClickListener(v -> { copyResult(); return true; });
        lcd.addView(preview, lp(-1, dp(lcdDisplayH)));
        refreshDisplay();
        refreshDisplayTextSize();
        return lcd;
    }
    /** Expression as shown on the LCD: grouped numbers, and after
     *  "=" the finished expression stays on the left. */
    String displayExprText() {
        String e = justEvaluated ? lastExpr : expr;
        if (e.isEmpty()) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\d{4,}(\\.\\d+)?").matcher(e);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String num = m.group();
            try { num = CalcEngine.format(new java.math.BigDecimal(num)); }
            catch (Exception ignored) {}
            m.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(num));
        }
        m.appendTail(sb);
        return sb.toString().replace("*", "×").replace("/", "÷").replace("-", "−");
    }
    /** Tap x on the LCD -> cursor index inside expr (grouping
     *  commas and the cursor marker itself don't count). */
    void placeCursor(float x) {
        if (justEvaluated && !lastExpr.isEmpty()) {
            expr = lastExpr; justEvaluated = false; // edit the finished sum
        }
        int off = expr.length();
        if (display != null && display.getLayout() != null) {
            off = display.getLayout().getOffsetForHorizontal(0,
                    x - display.getPaddingLeft() + display.getScrollX());
            CharSequence t = display.getText();
            int count = 0;
            for (int i = 0; i < Math.min(off, t.length()); i++) {
                char c = t.charAt(i);
                if (c != ',' && c != '│') count++;
            }
            off = count;
        }
        cursorPos = CalcEngine.snapCursor(expr, off);
        cursorActive = true; cursorOn = true;
        refreshDisplay();
        if (preview != null) preview.setText(previewText());
        refreshDisplayTextSize();
    }
    /** Expression text with the blinking cursor line inserted. */
    void refreshDisplay() {
        if (display == null) return;
        String shown = displayExprText();
        if (!cursorActive || justEvaluated) { display.setText(shown); return; }
        int p = CalcEngine.snapCursor(expr, cursorPos);
        int di = 0, count = 0;
        while (di < shown.length() && count < p) {
            if (shown.charAt(di) != ',') count++;
            di++;
        }
        android.text.SpannableString ss = new android.text.SpannableString(
                shown.substring(0, di) + (cursorOn ? "│" : " ") + shown.substring(di));
        ss.setSpan(new android.text.style.ForegroundColorSpan(0xFFB8860B),
                di, di + 1, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        ss.setSpan(new android.text.style.RelativeSizeSpan(0.92f),
                di, di + 1, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        display.setText(ss);
        final int cursorDi = di;
        // Extremely long sums: keep the cursor visible by scrolling.
        display.post(() -> {
            if (display.getLayout() == null) return;
            float cx = display.getLayout().getPrimaryHorizontal(cursorDi);
            int target = (int) Math.max(0, cx - display.getWidth() * 0.7f);
            if (Math.abs(display.getScrollX() - target) > dp(4))
                display.scrollTo(target, 0);
        });
    }
    TextView lcdText(String s, float size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        t.setTextColor(0xFF1A2B1A);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setPadding(0, 0, 0, 0);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        // faint ghost shadow like real LCD segments
        t.setShadowLayer(1f, dp(1), dp(1), 0x335A6E4A);
        return t;
    }

    /** Utility row: brackets, memory keys, tape, copy, history.
     *  Premium physical strip: a recessed tray holding nine uniform
     *  raised keys in three colour groups — brackets (emerald),
     *  memory MC/MR/M+/M− (deep teal), actions tape/copy/history
     *  (gold/green) — same height, same spacing, single-line labels,
     *  drawn icons (never emoji). In landscape Home the menu key
     *  joins as a tenth uniform key. */
    View utilityRow() {
        LinearLayout tray = row(); tray.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable trayBg = grad3(0xFF0A3524, 0xFF072A1C, 0xFF051F14, 18, 0);
        trayBg.setStroke(dp(1), 0xFF8A6D2F);
        tray.setBackground(trayBg);
        tray.setElevation(dp(2));
        tray.setPadding(dp(5), dp(5), dp(5), dp(5));
        LinearLayout.LayoutParams trayLp = lp(-1, -2);
        trayLp.topMargin = dp(veryShort ? 5 : 8);
        tray.setLayoutParams(trayLp);
        float sw = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        float sh = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        int keyH = dp(veryShort ? 38 : 42);
        // group colours: {c1, c2, text} per group, both modes readable
        int[][] grp = {{0xFF1B7A4B, 0xFF0E5A36, 0xFFFFFFFF},
                       {0xFF14586E, 0xFF0B3D4E, 0xFFFFFFFF},
                       {0xFFB98A2E, 0xFF8A6414, 0xFFFFFFFF}};
        if (sw > sh) {
            Button menu = utilKey("☰", null, grp[0], 15);
            menu.setContentDescription("Menu — all features");
            menu.setOnClickListener(v -> showMenu());
            tray.addView(menu, utilLp(keyH));
        }
        String[][] util = {{"(", "(", "0"}, {")", ")", "0"},
                {"MC", "MC", "1"}, {"MR", "MR", "1"},
                {"M+", "M+", "1"}, {"M−", "M−", "1"}};
        for (String[] u : util) {
            boolean bracket = u[2].equals("0");
            Button b = utilKey(u[0], null, grp[Integer.parseInt(u[2])],
                    bracket ? 17 : 12);
            b.setContentDescription(u[1].equals("MC") ? "Memory clear"
                    : u[1].equals("MR") ? "Memory recall"
                    : u[1].equals("M+") ? "Memory add"
                    : u[1].equals("M−") ? "Memory subtract" : u[1]);
            final String act = u[1];
            b.setOnClickListener(v -> press(act));
            tray.addView(b, utilLp(keyH));
        }
        // action keys carry drawn, name-matched icons
        String[][] acts = {{"tape", "Calculation tape"},
                {"copy", "Copy result"}, {"history", "History"}};
        for (String[] a : acts) {
            boolean labelled = !a[0].equals("history");
            Button b = utilKey(labelled
                    ? (a[0].equals("tape") ? "Tape" : "Copy") : "",
                    labelled ? null : a[0], grp[2], 10);
            b.setContentDescription(a[1]);
            final String act = a[0];
            b.setOnClickListener(v -> {
                if (act.equals("tape")) openTool(toolById("tape"));
                else if (act.equals("copy")) copyResult();
                else showPage("history");
            });
            tray.addView(b, utilLp(keyH));
        }
        return tray;
    }

    /** One uniform raised utility key: label or drawn icon, centred,
     *  single line (MC never stacks), physical press-down animation. */
    Button utilKey(String label, String iconKey, int[] grp, float size) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setTextColor(grp[2]);
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        b.setShadowLayer(dp(1), 0, dp(1), th.dark ? 0x66000000 : 0x33FFFFFF);
        b.setBackground(keyFace(grp[0], grp[1], 9));
        b.setPadding(0, 0, 0, dp(4));
        b.setMinHeight(0); b.setMinimumHeight(0);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setElevation(dp(6)); b.setStateListAnimator(null);
        if (iconKey != null) {
            android.graphics.drawable.Drawable d =
                    Icons.drawable(iconKey, th.dark);
            int px = dp(26);
            d.setBounds(0, 0, px, px);
            b.setCompoundDrawables(null, d, null, null);
            b.setCompoundDrawablePadding(0);
        } else {
            b.setText(label);
        }
        b.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.93f).scaleY(0.93f)
                        .translationY(dp(2)).setDuration(60).start();
                view.setElevation(dp(2));
            } else if (ev.getAction() == MotionEvent.ACTION_UP
                    || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f)
                        .translationY(0).setDuration(130).start();
                view.setElevation(dp(6));
            }
            return false;
        });
        return b;
    }

    LinearLayout.LayoutParams utilLp(int keyH) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, keyH, 1);
        p.setMargins(dp(2), 0, dp(2), 0);
        return p;
    }

    View allToolsBanner() {
        LinearLayout banner = row(); banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBackground(grad3(0xFF0E5A63, 0xFF116B42, 0xFF0A3D28, 26, 0xFFD9A62E));
        banner.setElevation(dp(8));
        banner.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams bp = lp(-1, -2); bp.topMargin = dp(14);
        banner.setLayoutParams(bp);
        TextView icon = tv("🧰", 26, 0xFFFFF8E7, false, Gravity.CENTER);
        icon.setBackground(ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
        icon.setPadding(0, dp(8), 0, dp(8));
        banner.addView(icon, lp(dp(54), dp(54)));
        LinearLayout mid = col();
        TextView t1 = tv("All Tools", 17, 0xFFFFF8E7, true, Gravity.START);
        t1.setPadding(dp(12), 0, 0, 0); mid.addView(t1);
        TextView t2 = tv(tools().size() + " tools — জমি, সোনা, বিল, GPA, আরও অনেক", 12, 0xFFF2D98C, false, Gravity.START);
        t2.setPadding(dp(12), dp(1), 0, 0); mid.addView(t2);
        banner.addView(mid, lpw(1));
        banner.addView(tv("›", 28, 0xFFF2D98C, true, Gravity.CENTER));
        banner.setOnClickListener(v -> showPage("tools"));
        pressFx(banner);
        return banner;
    }

    LinearLayout chipRow(List<Tool> tools) {
        LinearLayout r = row();
        for (Tool t : tools) {
            int[] cc = catColors(t.cat);
            Button b = pillBtn(t.icon + "  " + t.name, th.card, th.card2, th.text, 12, 999);
            b.setBackground(ripple(grad(th.card, th.card2, 999, cc[0]), 999));
            b.setOnClickListener(v -> openTool(t));
            LinearLayout.LayoutParams p = lp(-2, dp(compact() ? 36 : 42));
            p.setMargins(dp(3), dp(2), dp(3), dp(4));
            r.addView(b, p);
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(r);
        LinearLayout wrap = col(); wrap.addView(hs);
        return wrap;
    }

    LinearLayout keyRow(String[] keys) {
        LinearLayout r = row();
        for (String k : keys) {
            Button b;
            if (k.equals("=")) {
                b = keyBtn(k, 0xFFF2C94C, 0xFFD9A62E, 0xFF0A2B1A, 27);
                b.setElevation(dp(9));
            } else if (k.equals("C")) {
                b = keyBtn(k, 0xFFD93A3A, 0xFFB81F1F, 0xFFFFFFFF, 21);
            } else if (k.equals("⌫")) {
                b = keyBtn(k, 0xFFF08A24, 0xFFD96C0D, 0xFFFFFFFF, 21);
            } else if ("÷×−+%".contains(k)) {
                b = keyBtn(k, 0xFF1B7A4B, 0xFF0E5A36, 0xFFFFFFFF, 24);
                b.setElevation(dp(7));
            } else {
                // Design 1: every number key deep emerald, white digit,
                // thin pale outline — same in White and Dark modes.
                b = keyBtn(k, 0xFF145C3A, 0xFF0B3D27, 0xFFFFFFFF, 23);
                b.setElevation(dp(7));
            }
            b.setContentDescription(k.equals("⌫") ? "Backspace" : k);
            b.setOnClickListener(v -> press(k));
            if (k.equals("⌫")) {
                // Long-press backspace deletes repeatedly.
                final boolean[] repeating = {false};
                Runnable[] rep = new Runnable[1];
                rep[0] = () -> { if (repeating[0]) { press("⌫");
                        handler.postDelayed(rep[0], "backspace", 90); } };
                b.setOnLongClickListener(v -> { repeating[0] = true;
                        handler.postDelayed(rep[0], "backspace", 250); return true; });
                b.setOnTouchListener((v, ev) -> {
                    if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                        v.animate().scaleX(0.94f).scaleY(0.94f)
                                .translationY(dp(3)).setDuration(60).start();
                    } else if (ev.getAction() == MotionEvent.ACTION_UP
                            || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                        repeating[0] = false;
                        handler.removeCallbacksAndMessages("backspace");
                        v.animate().scaleX(1f).scaleY(1f)
                                .translationY(0).setDuration(130).start();
                    }
                    return false;
                });
            }
            LinearLayout.LayoutParams p = lpw(1);
            p.height = -1; // fill the weighted row: one-page fit
            p.setMargins(dp(5), dp(5), dp(5), dp(5));
            r.addView(b, p);
        }
        return r;
    }

    void copyResult() {
        if (expr.isEmpty()) { toast("Nothing to copy"); return; }
        try { copy(CalcEngine.copyExact(CalcEngine.eval(expr, ans))); }
        catch (Exception e) { toast("No result to copy — check the expression"); }
    }
    /** Shrink text (dp) until its measured width fits availDp —
     *  the full result always shows, never "...52488688". */
    float fitDp(TextView t, float maxDp, float minDp, float availDp) {
        float density = getResources().getDisplayMetrics().density;
        android.graphics.Paint paint = new android.graphics.Paint(t.getPaint());
        float size = maxDp;
        while (size > minDp) {
            paint.setTextSize(size * density);
            if (paint.measureText(t.getText().toString()) <= availDp * density) break;
            size -= 1f;
        }
        return Math.max(minDp, size);
    }
    void refreshDisplayTextSize() {
        if (display == null) return;
        float scrW = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        float avail = Math.max(120, scrW - 84); // content+case+LCD padding
        display.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,
                fitDp(display, 20, 10, avail));
        if (preview != null) {
            preview.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,
                    fitDp(preview, 44, 12, avail));
        }
    }
    void press(String k) {
        if (expr.length() > 120 && !k.equals("C") && !k.equals("⌫")
                && !k.equals("=") && !k.equals("±")) { toast("Expression too long"); return; }
        // Cursor in the middle: insert/delete exactly there, result
        // updates live. "=" / "C" / "±" act on the whole sum.
        if (cursorActive && !justEvaluated && cursorPos < expr.length()) {
            boolean insertable = k.length() == 1 || k.equals("ANS") || k.equals("MR");
            if (k.equals("⌫") || insertable) {
                String[] r = k.equals("⌫")
                        ? CalcEngine.backspaceAt(expr, cursorPos)
                        : CalcEngine.insertAt(expr, cursorPos,
                                k.equals("MR") ? "(" + memory.toPlainString() + ")" : k);
                expr = r[0]; cursorPos = Integer.parseInt(r[1]); cursorOn = true;
                saveState();
                refreshDisplay();
                if (preview != null) preview.setText(previewText());
                refreshDisplayTextSize();
                return;
            }
        }
        boolean followEnd = !cursorActive || cursorPos >= expr.length();
        boolean digitLike = k.length() == 1 && (Character.isDigit(k.charAt(0)) || k.equals("."));
        boolean starter = digitLike || k.equals("(") || k.equals("ANS");
        // After "=", a digit/function starts a NEW calculation; an
        // operator continues from the result (standard calculator).
        if (justEvaluated && starter) expr = "";
        else if (justEvaluated && !k.equals("=") && !k.equals("C") && !k.equals("⌫")
                && !k.equals("±") && !k.equals("MR") && !k.equals("MC")
                && !k.equals("M+") && !k.equals("M−")) {
            // Continue from the EXACT result (ANS), never rounded display.
            expr = "ANS"; justEvaluated = false;
        }
        switch (k) {
            case "C": expr = ""; lastExpr = ""; justEvaluated = false; break;
            case "⌫": expr = CalcEngine.backspaceToken(expr); justEvaluated = false; break;
            case "=": {
                if (justEvaluated) break; // no duplicate history entries
                if (expr.trim().isEmpty()) { toast("Write a calculation first"); break; }
                try {
                    java.math.BigDecimal v = CalcEngine.eval(expr, ans);
                    ans = v;
                    String res = CalcEngine.format(v);
                    lastExpr = expr;
                    addHistory(expr + " = " + res);
                    addTape(expr + " = " + res); markUsed("home");
                    expr = res;
                    justEvaluated = true;
                } catch (Exception e) {
                    // The real reason, not a generic message.
                    toast(e.getMessage() == null ? "Invalid expression" : e.getMessage());
                }
                break;
            }
            case "±":
                if (justEvaluated) { ans = ans.negate(); expr = CalcEngine.format(ans); }
                else expr = CalcEngine.toggleSign(expr);
                break;
            case "ANS": expr += "ANS"; justEvaluated = false; break;
            case "MC": memory = java.math.BigDecimal.ZERO; toast("Memory cleared"); render(); saveState(); return;
            case "MR":
                if (justEvaluated || expr.isEmpty()) expr = "(" + memory.toPlainString() + ")";
                else expr += "(" + memory.toPlainString() + ")";
                justEvaluated = false; break;
            case "M+": case "M−": {
                try {
                    java.math.BigDecimal v = CalcEngine.eval(
                            expr.isEmpty() ? "0" : expr, ans);
                    memory = k.equals("M+") ? memory.add(v) : memory.subtract(v);
                    toast("Memory = " + CalcEngine.format(memory));
                    render(); saveState(); return;
                } catch (Exception e) { toast("No value for memory"); break; }
            }
            default:
                expr = CalcEngine.appendToken(expr, k);
                justEvaluated = false;
        }
        cursorPos = CalcEngine.snapCursor(expr,
                followEnd ? expr.length() : Math.min(cursorPos, expr.length()));
        if (k.equals("=") || k.equals("C")) cursorPos = expr.length();
        cursorOn = true;
        saveState();
        if (display != null) {
            refreshDisplay();
            preview.setText(previewText());
            refreshDisplayTextSize();
            if (ansChip != null) ansChip.setText("ANS = " + CalcEngine.format(ans));
        }
    }
    String previewCacheKey = null, previewCacheVal = "";
    String previewText() {
        if (expr.isEmpty()) return "0";
        if (justEvaluated) return expr;
        // Cache: re-renders don't re-evaluate a big expression;
        // the engine itself refuses astronomical powers.
        String key = expr + "|" + ans;
        if (key.equals(previewCacheKey)) return previewCacheVal;
        String val;
        try { val = CalcEngine.format(CalcEngine.eval(expr, ans)); }
        catch (Exception e) { val = "—"; }
        previewCacheKey = key; previewCacheVal = val;
        return val;
    }
    static String fmt2(double v) {
        return CalcEngine.money(v); // HALF_UP, grouped, finite-checked
    }
    // ---------- tools registry ----------
    static class Tool{
        String id,name,cat,icon; String[] fields; String note;
        Tool(String id,String name,String cat,String icon,String[] fields,String note){
            this.id=id;this.name=name;this.cat=cat;this.icon=icon;this.fields=fields;this.note=note;}
    }
    static final String[] CATS={"💰 টাকা ও বাজার","🏠 জমি ও নির্মাণ","🎓 পড়াশোনা","❤️ শরীর","⚖️ ওজন","📏 দৈর্ঘ্য","🌡️ তাপমাত্রা ও শক্তি","👕 Size","🧮 গণিত","⏱️ সময়","📝 হিসাবের খাতা","🔬 বিজ্ঞান","📱 ডিজিটাল","📈 Live দাম"};
    static List<Tool> TOOLS_CACHE;
    List<Tool> tools(){
        if (TOOLS_CACHE != null) return TOOLS_CACHE;
        List<Tool> l=new ArrayList<>();
        l.add(new Tool("emi","Loan / EMI","💰 টাকা ও বাজার","🏦",new String[]{"Loan amount","Yearly interest %","Months"},"Monthly instalment, total payment and total interest."));
        l.add(new Tool("sinterest","Simple Interest","💰 টাকা ও বাজার","💵",new String[]{"Principal","Yearly rate %","Years"},""));
        l.add(new Tool("cinterest","Compound Interest","💰 টাকা ও বাজার","📈",new String[]{"Principal","Yearly rate %","Years","Times per year"},""));
        l.add(new Tool("discount","Discount","💰 টাকা ও বাজার","🏷️",new String[]{"Price","Discount %","Final price (optional, reverse)"},"ছাড়ের পর দাম, সাশ্রয়, আর final price দিলে আসল দামও বের হবে।"));
        l.add(new Tool("profit","Profit / Loss","💰 টাকা ও বাজার","⚖️",new String[]{"Cost price","Selling price"},""));
        l.add(new Tool("zakat","Zakat (বিস্তারিত)","💰 টাকা ও বাজার","🤲",new String[]{"Cash / bank money","Gold (gram)","Gold price per gram","Silver (gram)","Silver price per gram","Business goods value","Debts to pay (optional)","Nisab amount in taka (optional, cash-only)"},"সোনা, রুপা, নগদ টাকা ও ব্যবসার মাল মিলিয়ে যাকাত 2.5%। Nisab = 87.48g সোনা বা 612.36g রুপার দাম; দুটো দামই দিলে ছোট nisab ধরা হয়। ঋণ বাদ দিয়ে হিসাব হয়।"));
        l.add(new Tool("tax","Tax / VAT","💰 টাকা ও বাজার","🧾",new String[]{"Amount","Tax %"},"Shows amount with tax added and tax removed."));
        l.add(new Tool("currency","Currency Converter","💰 টাকা ও বাজার","💱",new String[]{},"যেকোনো থেকে যেকোনো — BDT→ETH, BDT→INR, USD→BTC। বিশ্বের সব currency (150+) + 250টা crypto, live rate, manual rate-ও বসানো যায়।"));
        l.add(new Tool("liveprices","Live দাম (Live Prices)","💰 টাকা ও বাজার","📈",new String[]{},"সোনা, রুপা, remittance live; জ্বালানি, বিদ্যুৎ, LPG, DSE, নিত্যপণ্য, সিমেন্ট/রড — নির্ভরযোগ্য free source না থাকলে নিজে বসানো last-known দাম তারিখসহ, ভুয়া live নয়।"));
        l.add(new Tool("split","Tip & Split Bill","💰 টাকা ও বাজার","🍽️",new String[]{"Bill amount","Tip %","People"},""));
        l.add(new Tool("bmi","BMI","❤️ শরীর","❤️",new String[]{"Weight (kg)","Height (cm)"},"WHO categories for adults (18+). Source: WHO."));
        l.add(new Tool("bmr","BMR & Calories","❤️ শরীর","🔥",new String[]{"Weight (kg)","Height (cm)","Age (years)"},"Mifflin–St Jeor formula for adults (18+). Choose Male/Female below."));
        l.add(new Tool("age","Age Calculator","❤️ শরীর","🎂",new String[]{"Birth year","Birth month (1-12)","Birth day","Birth time (optional)"},""));
        String[] convNames={"Length","Weight","Temperature","Area","Volume","Speed","Time"};
        String[] convIcons={"📏","⚖️","🌡️","⬜","🧴","🚗","⏱️"};
        for(int i=0;i<convNames.length;i++)
            l.add(new Tool("conv"+i,convNames[i]+" Converter","🔄 Converter",convIcons[i],new String[]{"Value"},""));
        l.add(new Tool("percent","Percentage","🎓 পড়াশোনা","%",new String[]{"Percent %","Of value","New value (optional, for % change)"},"Percent of a value, plus/minus, and percent change when a new value is given."));
        l.add(new Tool("average","Average","🎓 পড়াশোনা","📊",new String[]{"Numbers (comma separated)"},"Example format: 10, 20, 30"));
        l.add(new Tool("ratio","Ratio Simplify","🎓 পড়াশোনা","➗",new String[]{"First number","Second number"},""));
        l.add(new Tool("gcdlcm","GCD / LCM","🧮 গণিত","🔢",new String[]{"First number","Second number"},""));
        l.add(new Tool("prime","Prime Check","🧮 গণিত","✨",new String[]{"Number"},""));
        l.add(new Tool("fraction","Fraction Simplify","🧮 গণিত","½",new String[]{"Numerator","Denominator"},""));
        l.add(new Tool("power","Power & Root","🧮 গণিত","xʸ",new String[]{"Base","Power"},"Also shows square root of base."));
        l.add(new Tool("factorial","Factorial","🧮 গণিত","!",new String[]{"Number"},""));
        // ---- v2.1 everyday tools (15 requested + extras) ----
        l.add(new Tool("land","জমির হিসাব (Land)","🏠 জমি ও নির্মাণ","🌾",new String[]{"Value"},
            "1 শতাংশ = 435.6 sq ft • 1 কাঠা = 720 sq ft • 1 বিঘা = 20 কাঠা = 14,400 sq ft • 1 একর = 100 শতাংশ • 1 ছটাক = 45 sq ft • 1 গণ্ডা = 90 sq ft"));
        l.add(new Tool("gold","সোনার হিসাব (Gold)","💰 টাকা ও বাজার","🪙",new String[]{"Weight","Your price per ভরি (optional)"},
            "1 ভরি = 11.664 gram • 1 আনা = 0.729 gram • 1 রতি = 0.1215 gram. Result-এ live দাম অনুযায়ী আনুমানিক মূল্যও দেখা যাবে; নিজের দাম বসালে সেটাই ব্যবহার হবে।"));
        l.add(new Tool("electricity","বিদ্যুৎ বিল (Electricity Bill)","💰 টাকা ও বাজার","💡",
            new String[]{"Units used","Average rate per unit (optional)","Fixed / demand charge (optional)"},
            "আনুমানিক হিসাব — official bill নয়। Rate খালি রাখলে slab অনুযায়ী আনুমানিক হিসাব হবে (প্রথম 50 unit 4.63, 75 পর্যন্ত 5.26, 200 পর্যন্ত 7.20, 300 পর্যন্ত 7.59, 400 পর্যন্ত 8.02, 600 পর্যন্ত 12.67, তার বেশি 14.61 টাকা/unit + 5% VAT); নিজের এলাকার rate জানা থাকলে বসিয়ে দিন।"));
        l.add(new Tool("fuel","তেলের খরচ (Fuel Cost)","💰 টাকা ও বাজার","⛽",
            new String[]{"Distance (km)","Mileage (km per litre)","Fuel price per litre"},""));
        l.add(new Tool("salary","বেতনের হিসাব (Salary)","💰 টাকা ও বাজার","💼",
            new String[]{"Monthly salary","Working days in month","Hours per day","Overtime hours (optional)","Overtime rate per hour (optional)"},
            "Overtime rate খালি রাখলে সাধারণ ঘণ্টার rate-ই ধরা হবে।"));
        l.add(new Tool("gpa","GPA / CGPA","🎓 পড়াশোনা","🎓",new String[]{},
            "প্রতিটা subject-এর grade point আর credit বসান — CGPA = Σ(point×credit) ÷ Σcredit। Grade: 4.00 A+, 3.75+ A, 3.50+ A-, 3.25+ B+, 3.00+ B, 2.75+ B-, 2.50+ C+, 2.25+ C, 2.00+ D।"));
        l.add(new Tool("marks","নম্বর ও Grade","🎓 পড়াশোনা","📝",
            new String[]{"Obtained marks","Total marks"},
            "Bangladesh board grade: 80+ A+, 70+ A, 60+ A-, 50+ B, 40+ C, 33+ D, এর নিচে F."));
        l.add(new Tool("datecalc","তারিখের হিসাব (Date)","⏱️ সময়","📅",
            new String[]{"Start date (2026-12-31)","End date (2027-01-31)"},
            "দুই তারিখের মধ্যে কত বছর, মাস, দিন — মোট দিনসহ।"));
        l.add(new Tool("timecalc","সময়ের হিসাব (Time)","⏱️ সময়","⏰",
            new String[]{"First time — hours","First time — minutes","First time — seconds",
                "Second time — hours","Second time — minutes","Second time — seconds"},
            "দুইটা সময় যোগ বা বিয়োগ করুন।"));
        l.add(new Tool("words","সংখ্যা কথায় (Number to Words)","🧮 গণিত","🔤",
            new String[]{"Number (whole number)"},
            "বাংলা ও English দুই ভাষাতেই কথায় লেখা হবে — cheque-এর জন্য copy করা যাবে।"));
        l.add(new Tool("roman","Roman সংখ্যা","🧮 গণিত","🏛️",
            new String[]{"Number (1-3999) or Roman (MMXXVI)"},""));
        l.add(new Tool("construction","নির্মাণের হিসাব (Wall)","🏠 জমি ও নির্মাণ","🧱",
            new String[]{"Wall length (foot)","Wall height (foot)","Wall thickness (inch)",
                "Brick price each (optional)","Cement price per bag (optional)"},
            "আনুমানিক হিসাব: ইট 9.5×4.5×2.75 inch, mortar 1:6, 5% বাড়তি ইট ধরা হয়েছে। আসল খরচ কাজ অনুযায়ী বদলাতে পারে।"));
        l.add(new Tool("tape","Calculation Tape","📝 হিসাবের খাতা","🧾",new String[]{},
            "কাগজের tape-এর মতো পরপর সব হিসাব — মোটসহ copy/share করা যাবে।"));
        l.add(new Tool("voice","Voice হিসাব","📝 হিসাবের খাতা","🎤",new String[]{},
            "মুখে বললেই হিসাব বসবে — বাংলা বা English দুটোই চলবে।"));
        l.add(new Tool("stopwatch","Stopwatch & Timer","⏱️ সময়","⏱️",new String[]{},
            "Lapসহ stopwatch আর preset, progress ring ও alarmসহ timer।"));
        // extras
        l.add(new Tool("unitprice","কোনটা সস্তা? (Unit Price)","💰 টাকা ও বাজার","🛒",
            new String[]{"Price A","Quantity A","Price B","Quantity B"},
            "দুইটা pack-এর মধ্যে কোনটা আসলে সস্তা, প্রতি unit দামে তুলনা।"));
        l.add(new Tool("data","Data Converter + Download Time","🔄 Converter","💾",new String[]{"Value","Download speed Mbps (optional)"},
            "KB/MB/GB (1000 ভিত্তি) আর KiB/MiB/GiB (1024 ভিত্তি)। Speed দিলে download-এ কত সময় লাগবে তাও দেখাবে।"));
        l.add(new Tool("cooking","রান্নার মাপ (Cooking)","🔄 Converter","🥄",new String[]{"Amount"},
            "teaspoon, tablespoon, cup, ml, litre, fl oz, gram — একটা থেকে আরেকটা। Gram পানির হিসাবে (1 ml পানি ≈ 1 gram), অন্য উপকরণে ওজন বদলাতে পারে।"));
        l.add(new Tool("water","পানি পানের হিসাব","❤️ শরীর","💧",
            new String[]{"Weight (kg)","Exercise (minutes per day)"},
            "সাধারণ নির্দেশনা: প্রতি kg ওজনে প্রায় 35 ml, ব্যায়ামে বাড়তি।"));
        l.add(new Tool("birthday","জন্মদিন Countdown","❤️ শরীর","🎂",
            new String[]{"Birth date (2000-12-31)"},
            "পরের জন্মদিন আর কত দিন বাকি, বয়সসহ।"));
        l.add(new Tool("sleep","ঘুমের হিসাব (Sleep)","❤️ শরীর","😴",
            new String[]{"Sleep time (10:30 pm / 22:30)","Wake time (6:00 am / 06:00)"},
            "ঘুম 90 মিনিটের cycle-এ হয়, ঘুম আসতে প্রায় 15 মিনিট ধরা হয়েছে। ঘুমানোর সময় দিলে ওঠার ভালো সময়, ওঠার সময় দিলে ঘুমানোর সময় দেখাবে। যেকোনো একটা দিলেই হবে। এটা সাধারণ নির্দেশনা, সবার জন্য এক নয়।"));
        l.add(new Tool("bazar","বাজারের হিসাব (Bazar List)","📝 হিসাবের খাতা","🛍️",new String[]{},
            "জিনিস আর দাম যোগ করুন — মোট, দেওয়া টাকা আর ফেরত হিসাব হবে, list save থাকবে।"));
        l.add(new Tool("planet","গ্রহের ওজন (Planet Weight)","🔄 Converter","🪐",
            new String[]{"Weight (kg)"},
            "যেকোনো গ্রহ থেকে যেকোনো গ্রহে ওজন — সূর্য, সব গ্রহ, চাঁদ ও Pluto। ভর (mass) একই থাকে, শুধু ওজন বদলায়। Gravity মান NASA-র প্রকাশিত মান।"));
        l.add(new Tool("shoe","জুতার Size (Shoe)","🔄 Converter","👟",
            new String[]{"Foot length (cm) or UK size"},
            "পায়ের লম্বা cm দিলে UK/US/EU size। Standard table: পুরুষ UK 6 = 24.5 cm, প্রতি size +0.85 cm। EU আনুমানিক।"));
        l.add(new Tool("clothing","জামার Size (Clothing)","🔄 Converter","👕",
            new String[]{"Chest (inch)"},
            "বুকের মাপ inch দিলে S/M/L/XL size। Standard: S 34-36, M 36-38, L 38-40, XL 40-42 inch। Brand অনুযায়ী বদলাতে পারে।"));
        l.add(new Tool("ring","আংটির Size (Ring)","🔄 Converter","💍",
            new String[]{"Finger circumference (mm)"},
            "আঙুলের চারপাশের মাপ mm দিলে US/EU ring size ও diameter।"));
        l.add(new Tool("screen","Screen Size","🔄 Converter","📺",
            new String[]{"Diagonal (inch)"},
            "Screen-এর diagonal inch ও aspect ratio দিলে চওড়া ও লম্বা cm/inch।"));
        l.add(new Tool("energy","শক্তি (Energy / Power)","🔄 Converter","⚡",
            new String[]{"Value"},
            "Watt, Horsepower, Joule, kWh — একটা থেকে আরেকটা। 1 hp = 745.7 Watt, 1 kWh = 36,00,000 Joule।"));
        l.add(new Tool("pressure","চাপ (Pressure)","🔄 Converter","🎈",
            new String[]{"Value"},
            "Pascal, Bar, PSI, atmosphere — 1 Bar = 100,000 Pa, 1 atm = 101,325 Pa।"));
        l.add(new Tool("thunder","বজ্রের দূরত্ব (Thunder)","🔄 Converter","🌩️",
            new String[]{"Seconds between flash and sound"},
            "বিদ্যুৎ চমক আর শব্দের মাঝের সেকেন্ড গুনুন। শব্দের গতি প্রায় 343 m/s ধরে দূরত্ব — আনুমানিক।"));
        l.add(new Tool("quake","ভূমিকম্পের শক্তি (Earthquake)","🔄 Converter","🌋",
            new String[]{"Magnitude 1","Magnitude 2"},
            "দুই magnitude-এর শক্তির তুলনা: প্রতি 1 magnitude বাড়লে শক্তি প্রায় 31.6 গুণ।"));
        l.add(new Tool("petage","কুকুর/বিড়ালের বয়স","❤️ শরীর","🐶",
            new String[]{"Pet age (years)"},
            "কুকুর/বিড়ালের বয়স মানুষের বছরে — standard আনুমানিক হিসাব (প্রথম বছর 15, দ্বিতীয় 9, তারপর কুকুর 5/বছর, বিড়াল 4/বছর)।"));
        l.add(new Tool("planetage","গ্রহে বয়স (Planet Age)","🔄 Converter","🪐",
            new String[]{"Age on Earth (years)"},
            "পৃথিবীতে বয়স দিলে অন্য গ্রহে কত বছর — গ্রহের orbital period (NASA) দিয়ে হিসাব।"));
        l.add(new Tool("steps","হাঁটার হিসাব (Steps)","❤️ শরীর","👣",
            new String[]{"Steps","Stride length (cm)","Weight (kg)"},
            "Step থেকে দূরত্ব km ও calorie — আনুমানিক (calorie ≈ ওজন × km × 1.036)।"));
        l.add(new Tool("speedtime","গতি ও সময় (Speed & Time)","🔄 Converter","🚗",
            new String[]{"Speed (km/h)","Distance (km, optional)"},
            "km/h থেকে mph, আর দূরত্ব দিলে পৌঁছাতে কত সময় লাগবে।"));
        // 14-category assignment (counts 12+2+5+8+4+3+3+4+7+6+3+3+2+1=63).
        // Planet weight lives in ওজন; বিজ্ঞান has no planet weight.
        java.util.Map<String,String> catOf = new java.util.HashMap<>();
        String[][] groups = {
          {"💰 টাকা ও বাজার","emi","sinterest","cinterest","discount","profit","zakat","tax","split","electricity","fuel","salary","unitprice"},
          {"🏠 জমি ও নির্মাণ","land","construction"},
          {"🎓 পড়াশোনা","percent","average","ratio","gpa","marks"},
          {"❤️ শরীর","bmi","bmr","age","water","birthday","sleep","petage","steps"},
          {"⚖️ ওজন","conv1","planet","cooking","gold"},
          {"📏 দৈর্ঘ্য","conv0","conv3","conv4"},
          {"🌡️ তাপমাত্রা ও শক্তি","conv2","energy","pressure"},
          {"👕 Size","shoe","clothing","ring","screen"},
          {"🧮 গণিত","gcdlcm","prime","fraction","power","factorial","words","roman"},
          {"⏱️ সময়","datecalc","timecalc","stopwatch","conv6","conv5","speedtime"},
          {"📝 হিসাবের খাতা","tape","voice","bazar"},
          {"🔬 বিজ্ঞান","thunder","quake","planetage"},
          {"📱 ডিজিটাল","currency","data"},
          {"📈 Live দাম","liveprices"}};
        for (String[] g : groups) for (int i=1;i<g.length;i++) catOf.put(g[i], g[0]);
        for (Tool t : l) if (catOf.containsKey(t.id)) t.cat = catOf.get(t.id);
        // Order tools by category so Tools-page headers/grouping are exact.
        l.sort((a,b)->Integer.compare(java.util.Arrays.asList(CATS).indexOf(a.cat),
                java.util.Arrays.asList(CATS).indexOf(b.cat)));
        TOOLS_CACHE=l; return l;
    }
    Tool toolById(String id){for(Tool t:tools())if(t.id.equals(id))return t;return tools().get(0);}
    Set<String> favSet(){return new HashSet<>(sp.getStringSet("favs",new HashSet<>()));}
    List<Tool> favTools(){List<Tool> o=new ArrayList<>();Set<String> f=favSet();
        for(Tool t:tools())if(f.contains(t.id))o.add(t);return o;}
    List<Tool> recentTools(){List<Tool> o=new ArrayList<>();
        String r=sp.getString("recent","");if(r.isEmpty())return o;
        for(String id:r.split(",")){for(Tool t:tools())if(t.id.equals(id))o.add(t);}return o;}
    void openTool(Tool t){
        String r=sp.getString("recent","");
        List<String> ids=new ArrayList<>();
        if(!r.isEmpty())ids.addAll(Arrays.asList(r.split(",")));
        ids.remove(t.id);ids.add(0,t.id);
        while(ids.size()>6)ids.remove(ids.size()-1);
        sp.edit().putString("recent",String.join(",",ids)).apply();
        if (!toolSearch.trim().isEmpty()) saveSearchHistory(toolSearch.trim());
        showPage("tool:"+t.id);
    }

    String toolSearch=""; String toolCat="All"; String toolCatFilter=null;
    java.util.List<String> recentIds(){ java.util.List<String> r=new ArrayList<>(); for(Tool t:recentTools())r.add(t.id); return r; }
    /** Bangla + common-word search synonyms per tool/category. */
    String toolKeywords(Tool t) {
        String base = t.name.toLowerCase(Locale.US) + " " + t.cat.toLowerCase(Locale.US) + " " + Lang.toolName("bn", t.id) + " " + Lang.toolName("en", t.id) + " " + ExtraTools.searchKeywords(t.id);
        switch (t.id) {
            case "emi": return base + " loan কিস্তি ঋণ লোন loan calculator emi calculator";
            case "sinterest": case "cinterest": return base + " সুদ মুনাফা";
            case "discount": return base + " ছাড় ডিসকাউন্ট";
            case "profit": return base + " লাভ ক্ষতি";
            case "zakat": return base + " যাকাত জাকাত";
            case "tax": return base + " কর ভ্যাট ট্যাক্স";
            case "liveprices": return base + " live দাম সোনা রুপা silver fuel petrol octane diesel kerosene জ্বালানি বিদ্যুৎ tariff lpg remittance প্রবাসী dse শেয়ার চাল ডাল তেল চিনি সিমেন্ট রড cement rod price";
            case "currency": return base + " টাকা ডলার মুদ্রা currency taka dollar rate live bdt usd inr eth bitcoin বিটকয়েন crypto usdt btc eth bnb digital coin কয়েন converter";
            case "planet": return base + " গ্রহ মঙ্গল mars ওজন weight planet চাঁদ moon সূর্য sun বৃহস্পতি শনি gravity";
            case "shoe": return base + " জুতা shoe size uk us eu";
            case "clothing": return base + " জামা পোশাক clothing size chest";
            case "ring": return base + " আংটি ring finger";
            case "screen": return base + " স্ক্রিন screen inch display";
            case "energy": return base + " শক্তি watt horsepower joule kwh বিদ্যুৎ";
            case "pressure": return base + " চাপ pressure pascal bar psi";
            case "thunder": return base + " বজ্র thunder বাজ দূরত্ব";
            case "quake": return base + " ভূমিকম্প earthquake magnitude শক্তি";
            case "petage": return base + " কুকুর বিড়াল dog cat বয়স";
            case "planetage": return base + " গ্রহ বয়স planet age মঙ্গল";
            case "steps": return base + " হাঁটা steps calorie দূরত্ব";
            case "speedtime": return base + " গতি speed সময় travel";
            case "split": return base + " বিল ভাগ টিপ";
            case "bmi": return base + " ওজন উচ্চতা";
            case "bmr": return base + " ক্যালরি calorie";
            case "age": return base + " বয়স জন্ম age calculator";
            case "percent": return base + " শতকরা পারসেন্ট";
            case "average": return base + " গড়";
            case "ratio": return base + " অনুপাত";
            case "gcdlcm": return base + " গসাগু লসাগু gcd lcm";
            case "prime": return base + " মৌলিক";
            case "fraction": return base + " ভগ্নাংশ";
            case "power": return base + " ঘাত বর্গমূল root";
            case "factorial": return base + " ফ্যাক্টরিয়াল";
            case "land": return base + " জমি কাঠা বিঘা শতাংশ একর ছটাক গণ্ডা land katha bigha";
            case "gold": return base + " সোনা ভরি আনা রতি gold vori gold price সোনার দাম";
            case "electricity": return base + " বিদ্যুৎ বিল unit electricity bill";
            case "fuel": return base + " তেল পেট্রোল ডিজেল mileage fuel";
            case "salary": return base + " বেতন salary overtime";
            case "gpa": return base + " জিপিএ সিজিপিএ gpa cgpa result";
            case "marks": return base + " নম্বর grade marks percentage";
            case "datecalc": return base + " তারিখ দিন date days";
            case "timecalc": return base + " সময় ঘণ্টা মিনিট time hours";
            case "words": return base + " কথায় সংখ্যা cheque words";
            case "roman": return base + " রোমান roman";
            case "construction": return base + " ইট সিমেন্ট বালি দেয়াল নির্মাণ brick cement";
            case "tape": return base + " tape টেপ হিসাবের কাগজ";
            case "voice": return base + " ভয়েস মুখে বলা voice speak";
            case "stopwatch": return base + " stopwatch timer ঘড়ি সময় alarm";
            case "unitprice": return base + " সস্তা দাম তুলনা unit price compare";
            case "data": return base + " data mb gb storage মেগাবাইট";
            case "cooking": return base + " রান্না কাপ চামচ cooking cup spoon";
            case "water": return base + " পানি water drink";
            case "sleep": return base + " ঘুম sleep wake cycle";
            case "bazar": return base + " বাজার bazar market list কেনাকাটা";
            case "birthday": return base + " জন্মদিন birthday";
            default:
                if (t.id.startsWith("conv")) {
                    String[] bn = {"দৈর্ঘ্য মিটার ফুট ইঞ্চি", "ওজন কেজি গ্রাম পাউন্ড", "তাপমাত্রা সেলসিয়াস ফারেনহাইট",
                        "ক্ষেত্রফল বর্গ", "আয়তন লিটার গ্যালন", "গতি কিমি মাইল", "সময় ঘণ্টা মিনিট সেকেন্ড"};
                    int ci = Integer.parseInt(t.id.substring(4));
                    return base + " রূপান্তর convert unit একক " + (ci < bn.length ? bn[ci] : "");
                }
                return base + " " + Lang.toolName("bn", t.id) + " " + Lang.toolName("en", t.id);
        }
    }

    /** Per-category gradient colours for icon circles / chips. */
    int[] catColors(String cat) {
        switch (cat) {
            case "💰 টাকা ও বাজার": return new int[]{0xFFF2C94C, 0xFFD9A62E};
            case "🏠 জমি ও নির্মাণ": return new int[]{0xFF2ECC71, 0xFF0E7A45};
            case "🎓 পড়াশোনা": return new int[]{0xFFFFB84D, 0xFFE07B24};
            case "❤️ শরীর": return new int[]{0xFFFF8FA3, 0xFFE5486C};
            case "⚖️ ওজন": return new int[]{0xFF4CC9E8, 0xFF1273A8};
            case "📏 দৈর্ঘ্য": return new int[]{0xFF63D2FF, 0xFF1565C0};
            case "🌡️ তাপমাত্রা ও শক্তি": return new int[]{0xFFFF7043, 0xFFD84315};
            case "👕 Size": return new int[]{0xFFBA68C8, 0xFF6A1B9A};
            case "🔬 বিজ্ঞান": return new int[]{0xFF4DB6AC, 0xFF00695C};
            case "📱 ডিজিটাল": return new int[]{0xFF64B5F6, 0xFF283593};
            case "📈 Live দাম": return new int[]{0xFF81C784, 0xFF2E7D32};
            case "🧮 গণিত": return new int[]{0xFFB79CFF, 0xFF6D4AC8};
            case "⏱️ সময়": return new int[]{0xFF38D9C0, 0xFF0E7A6B};
            default: return new int[]{0xFFFF9E7A, 0xFFD95F33}; // হিসাবের খাতা
        }
    }
    String catIcon(String cat) {
        int sp = cat.indexOf(' ');
        return sp > 0 ? cat.substring(0, sp) : "🧰";
    }

    java.util.List<String> searchHistory() {
        String raw = sp.getString("search_hist", "");
        java.util.List<String> r = new ArrayList<>();
        if (!raw.isEmpty()) for (String x : raw.split("\n")) if (!x.isEmpty()) r.add(x);
        return r;
    }
    void saveSearchHistory(String q) {
        java.util.List<String> h = searchHistory(); h.remove(q); h.add(0, q);
        while (h.size() > 8) h.remove(h.size() - 1);
        sp.edit().putString("search_hist", String.join("\n", h)).apply();
    }
    void startVoiceSearch() {
        try {
            Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, isBn() ? "bn-BD" : "en-US");
            i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, L("বলুন…", "Speak…"));
            startActivityForResult(i, 78);
        } catch (Exception e) { toast(L("Voice search এই ফোনে নেই", "Voice search not available")); }
    }
    void renderTools() {
        LinearLayout titleRow = row(); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("🧰  All Tools", 22, th.text, true, Gravity.START);
        title.setPadding(dp(2), dp(6), dp(2), 0);
        titleRow.addView(title, lpw(1));
        Button refreshTools = pillBtn(
                (fetchingRates || fetchingCoins) ? "⏳ Refresh…" : "🔄 Refresh",
                th.op1, th.op2, th.opText, 12, 999);
        refreshTools.setContentDescription("Refresh rates and check update");
        refreshTools.setOnClickListener(v -> { refreshRates(); checkUpdate(true); });
        titleRow.addView(refreshTools, lp(dp(118), dp(46)));
        content.addView(titleRow);
        TextView sub = tv(tools().size() + "টা tool — " + CATS.length + "টা category-তে সাজানো",
                12, th.muted, false, Gravity.START);
        sub.setPadding(dp(4), 0, dp(4), dp(10));
        content.addView(sub);
        // search pill
        LinearLayout searchBox = row(); searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(grad(th.card, th.card2, 999, th.line));
        searchBox.setElevation(dp(4));
        searchBox.setPadding(dp(16), 0, dp(8), 0);
        searchBox.addView(tv("🔍", 15, th.muted, false, Gravity.CENTER));
        EditText search = new EditText(this);
        search.setHint(L("খুঁজুন — উদাহরণ: ওজন", "Search — example: weight")); search.setText(toolSearch);
        search.setTextColor(th.text); search.setHintTextColor(th.muted);
        search.setBackground(null); search.setSingleLine(true); search.setTextSize(14);
        searchBox.addView(search, lpw(1));
        Button clearSearch = circleBtn("✕", th.card2, th.card2, th.muted, 13);
        clearSearch.setContentDescription("Clear search");
        clearSearch.setOnClickListener(v -> { toolSearch = ""; toolCatFilter = null; focusToolSearch = true; renderKeepScroll(); });
        Button voiceSearch = circleBtn("🎤", th.card2, th.card2, th.accent, 14);
        voiceSearch.setContentDescription(L("Voice search", "Voice search"));
        voiceSearch.setOnClickListener(v -> startVoiceSearch());
        searchBox.addView(voiceSearch, lp(dp(48), dp(48)));
        searchBox.addView(clearSearch, lp(dp(48), dp(48)));
        content.addView(searchBox, lp(-1, dp(52)));
        // search history + popular suggestions when empty
        if (toolSearch.isEmpty()) {
            java.util.List<String> hist = searchHistory();
            LinearLayout chips = row();
            java.util.List<String> sugg = hist.isEmpty()
                ? java.util.Arrays.asList("সোনা", "ওজন", "EMI", "ডলার", "Stopwatch", "যাকাত") : hist;
            for (String hq : sugg) {
                Button cb = pillBtn((hist.isEmpty() ? "🔥 " : "🕘 ") + hq, th.card, th.card2, th.text, 12, 999);
                cb.setOnClickListener(v -> { toolSearch = hq; focusToolSearch = true; render(); });
                LinearLayout.LayoutParams cp2 = lp(-2, dp(40)); cp2.setMargins(dp(3), dp(6), dp(3), 0);
                chips.addView(cb, cp2);
            }
            if (!hist.isEmpty()) {
                Button clr = pillBtn(L("ইতিহাস মুছুন", "Clear history"), th.card, th.card2, th.muted, 12, 999);
                clr.setOnClickListener(v -> { sp.edit().remove("search_hist").apply(); render(); });
                LinearLayout.LayoutParams cp3 = lp(-2, dp(40)); cp3.setMargins(dp(3), dp(6), dp(3), 0);
                chips.addView(clr, cp3);
            }
            HorizontalScrollView chs = new HorizontalScrollView(this);
            chs.setHorizontalScrollBarEnabled(false); chs.addView(chips);
            content.addView(chs);
        } else {
            // category filter chips during search
            LinearLayout chips = row();
            java.util.List<String> catsF = new ArrayList<>(); catsF.add(null);
            for (String c : CATS) catsF.add(c);
            for (String c : catsF) {
                boolean selF = java.util.Objects.equals(toolCatFilter, c);
                Button cb = selF ? pillBtn(c == null ? L("সব", "All") : c, th.eq1, th.eq2, th.eqText, 11, 999)
                        : pillBtn(c == null ? L("সব", "All") : c, th.card, th.card2, th.text, 11, 999);
                cb.setOnClickListener(v -> { toolCatFilter = c; renderKeepScroll(); });
                LinearLayout.LayoutParams cp2 = lp(-2, dp(40)); cp2.setMargins(dp(3), dp(6), dp(3), 0);
                chips.addView(cb, cp2);
            }
            HorizontalScrollView chs = new HorizontalScrollView(this);
            chs.setHorizontalScrollBarEnabled(false); chs.addView(chips);
            content.addView(chs);
        }
        if (focusToolSearch) {
            focusToolSearch = false;
            search.post(() -> { search.requestFocus();
                search.setSelection(search.getText().length());
                android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(search, 0); });
        }
        // Recent + Favourite are really shown (they were saved but
        // never displayed before).
        java.util.List<Tool> recent = recentTools();
        if (!recent.isEmpty() && toolSearch.isEmpty()) {
            { TextView rt = sectionTitle("🕘  Recent  ›"); rt.setOnClickListener(v -> showPage("cat:Recent")); content.addView(rt); }
            content.addView(chipRow(recent));
        }
        java.util.List<Tool> favs = favTools();
        if (!favs.isEmpty() && toolSearch.isEmpty()) {
            { TextView ft = sectionTitle("⭐  Favourite  ›"); ft.setOnClickListener(v -> showPage("cat:⭐")); content.addView(ft); }
            content.addView(chipRow(favs));
        }
        // Category cards: tap one to see only its tools.
        content.addView(sectionTitle("🗂️  Category"));
        LinearLayout cats = row();
        java.util.List<String[]> allList = new ArrayList<>();
        allList.add(new String[]{"All", "🧰", "সব Tool"});
        for (String c : CATS) {
            int sp = c.indexOf(' ');
            allList.add(new String[]{c, c.substring(0, sp), c.substring(sp + 1)});
        }
        allList.add(new String[]{"⭐", "⭐", "Favourite"});
        for (String[] c : allList) {
            boolean sel = toolCat.equals(c[0]);
            int cnt = 0;
            if (c[0].equals("All")) cnt = tools().size();
            else if (c[0].equals("⭐")) cnt = favSet().size();
            else for (Tool t : tools()) if (t.cat.equals(c[0])) cnt++;
            int[] cc = c[0].equals("All") || c[0].equals("⭐")
                    ? new int[]{th.eq1, th.eq2} : catColors(c[0]);
            LinearLayout card = col(); card.setGravity(Gravity.CENTER_HORIZONTAL);
            card.setBackground(ripple(sel ? grad(th.eq1, th.eq2, 20, 0)
                    : grad(th.card, th.card2, 20, th.line), 20));
            if (sel) card.setElevation(dp(6));
            card.setPadding(dp(8), dp(10), dp(8), dp(8));
            int catIdx = java.util.Arrays.asList(CATS).indexOf(c[0]);
            View icon = Icons.make(this, catIdx >= 0 ? Icons.keyForCategory14(catIdx)
                    : (c[0].equals("⭐") ? "favourite" : "tools"), 46, th.dark);
            icon.setContentDescription(c[2] + " icon");
            card.addView(icon, lp(dp(46), dp(46)));
            TextView nm = tv(c[2], 11, sel ? th.eqText : th.text, true, Gravity.CENTER);
            nm.setPadding(0, dp(5), 0, 0);
            nm.setMaxLines(2);
            card.addView(nm);
            card.addView(tv(cnt + "টা", 10, sel ? th.eqText : th.muted, false, Gravity.CENTER));
            card.setContentDescription(c[2] + " category, " + cnt + " tools");
            card.setOnClickListener(v -> showPage("cat:" + c[0]));
            pressFx(card);
            LinearLayout.LayoutParams p = lp(dp(92), dp(118));
            p.setMargins(dp(3), dp(4), dp(3), dp(6));
            cats.addView(card, p);
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(cats);
        content.addView(hs);
        LinearLayout grid = col(); content.addView(grid);
        Runnable fill = () -> {
            grid.removeAllViews();
            String q = toolSearch.trim().toLowerCase(Locale.US);
            List<Tool> shown = new ArrayList<>();
            for (Tool t : tools()) {
                if (q.isEmpty() && toolCat.equals("⭐") && !favSet().contains(t.id)) continue;
                if (q.isEmpty() && !toolCat.equals("All") && !toolCat.equals("⭐") && !t.cat.equals(toolCat)) continue;
                if (!q.isEmpty()) {
                    if (toolCatFilter != null && !t.cat.equals(toolCatFilter)) continue;
                    if (SearchEngine.score(q, toolKeywords(t)) == 0) continue;
                }
                shown.add(t);
            }
            if (shown.isEmpty()) {
                LinearLayout empty = card(); empty.setGravity(Gravity.CENTER_HORIZONTAL);
                empty.addView(tv("🔍", 34, th.muted, false, Gravity.CENTER));
                empty.addView(tv("No feature found.\nTry another word.", 14, th.muted, false, Gravity.CENTER));
                LinearLayout.LayoutParams ep = lp(-1, -2); ep.topMargin = dp(12);
                grid.addView(empty, ep);
                return;
            }
            if (!q.isEmpty()) shown.sort((a, b) -> {
                int sa = SearchEngine.score(q, toolKeywords(a)) + (favSet().contains(a.id) ? 25 : 0)
                        + (recentIds().contains(a.id) ? 12 : 0);
                int sb = SearchEngine.score(q, toolKeywords(b)) + (favSet().contains(b.id) ? 25 : 0)
                        + (recentIds().contains(b.id) ? 12 : 0);
                return sb - sa;
            });
            String lastCat = "";
            int shownLimit = Math.min(toolsShown, shown.size());
            float gw = getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density;
            int cols = gw >= 900 ? 4 : gw >= 600 ? 3 : 2;
            for (int i = 0; i < shownLimit; i += cols) {
                Tool a = shown.get(i);
                if (!a.cat.equals(lastCat) && toolCat.equals("All") && q.isEmpty()) {
                    lastCat = a.cat;
                    LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
                    int catIdx2 = java.util.Arrays.asList(CATS).indexOf(a.cat);
                    head.addView(Icons.make(this, Icons.keyForCategory14(catIdx2), 30, th.dark),
                            lp(dp(30), dp(30)));
                    head.addView(tv(a.cat, 15, th.text, true, Gravity.START));
                    head.addView(hSpacer());
                    int cnt = 0;
                    for (Tool t : tools()) if (t.cat.equals(a.cat)) cnt++;
                    int[] cc = catColors(a.cat);
                    TextView badge = chip(cnt + " tools  ›", cc[0], cc[1], 0xFFFFFFFF);
                    badge.setContentDescription(a.cat + " " + cnt + " tools — " + L("সব দেখুন", "see all"));
                    head.addView(badge);
                    final String catName = a.cat;
                    head.setOnClickListener(v -> showPage("cat:" + catName));
                    head.setContentDescription(catName + " — " + L("সব দেখুন", "see all"));
                    pressFx(head);
                    LinearLayout.LayoutParams hp = lp(-1, -2);
                    hp.setMargins(0, dp(14), 0, dp(4));
                    grid.addView(head, hp);
                }
                LinearLayout r = row();
                for (int colI = 0; colI < cols; colI++) {
                    if (i + colI < shownLimit) r.addView(toolCard(shown.get(i + colI)), cardLp(colI == 0));
                    else {
                        View placeholder = new View(this);
                        LinearLayout.LayoutParams php = cardLp(colI == 0);
                        php.height = 0;
                        r.addView(placeholder, php);
                    }
                }
                grid.addView(r);
            }
            if (shown.size() > shownLimit) {
                Button moreT = pillBtn(L("আরো দেখুন (", "Show more (") + (shown.size() - shownLimit) + ")",
                        th.card, th.card2, th.text, 13, 999);
                moreT.setOnClickListener(v -> { toolsShown += 24; renderKeepScroll(); });
                LinearLayout.LayoutParams mtp = lp(-1, dp(48)); mtp.topMargin = dp(8);
                grid.addView(moreT, mtp);
            }
        };
        fill.run();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { toolSearch = s.toString(); toolsShown = 24; handler.removeCallbacksAndMessages("toolsearch"); handler.postDelayed(fill, "toolsearch", 180); }
            public void afterTextChanged(Editable e) {}
        });
    }
    LinearLayout.LayoutParams cardLp(boolean left) {
        LinearLayout.LayoutParams p = lpw(1);
        p.setMargins(left ? 0 : dp(5), dp(5), left ? dp(5) : 0, dp(5));
        return p;
    }
    int toolsShown = 24;
    String catSearch = ""; boolean catSortRecent = false; int catShown = 24; String lastCatPage = null;
    void renderCategoryPage(String cat) {
        if (!cat.equals(lastCatPage)) { catSearch = ""; catShown = 24; lastCatPage = cat; }
        java.util.List<Tool> all = new ArrayList<>();
        String title;
        if (cat.equals("All")) { all.addAll(tools()); title = L("সব Tool", "All Tools"); }
        else if (cat.equals("⭐")) { all.addAll(favTools()); title = L("Favourite", "Favourite"); }
        else if (cat.equals("Recent")) { all.addAll(recentTools()); title = L("Recent", "Recent"); }
        else { for (Tool t : tools()) if (t.cat.equals(cat)) all.add(t); title = cat; }
        Button back = pillBtn("←  Back to " + previousPageLabel(), th.card, th.card2, th.text, 13, 999);
        back.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        back.setOnClickListener(v -> goBack());
        content.addView(back, lp(-1, dp(46)));
        LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
        int[] cc = catColors(cat.equals("All") || cat.equals("⭐") || cat.equals("Recent")
                ? CATS[0] : cat);
        head.setBackground(grad(cc[0], cc[1], 26, 0));
        head.setElevation(dp(8));
        head.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams hp = lp(-1, -2); hp.topMargin = dp(12);
        head.setLayoutParams(hp);
        int cIdx = java.util.Arrays.asList(CATS).indexOf(cat);
        head.addView(Icons.make(this, cIdx >= 0 ? Icons.keyForCategory14(cIdx)
                : cat.equals("⭐") ? "favourite" : cat.equals("Recent") ? "history" : "tools",
                54, th.dark), lp(dp(54), dp(54)));
        LinearLayout mid = col();
        TextView nm = tv(title, 19, 0xFFFFFFFF, true, Gravity.START);
        nm.setShadowLayer(dp(2), 0, dp(1), 0xAA000000);
        nm.setPadding(dp(14), 0, 0, 0); mid.addView(nm);
        TextView ct = tv(all.size() + L("টা tool", " tools"), 12, 0xE6FFFFFF, false, Gravity.START);
        ct.setPadding(dp(14), dp(2), 0, 0); mid.addView(ct);
        head.addView(mid, lpw(1));
        content.addView(head);
        // search within category + sort
        LinearLayout searchBox = row(); searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(grad(th.card, th.card2, 999, th.line));
        searchBox.setElevation(dp(4)); searchBox.setPadding(dp(16), 0, dp(8), 0);
        searchBox.addView(tv("🔍", 15, th.muted, false, Gravity.CENTER));
        EditText search = new EditText(this);
        search.setHint(L("এই category-তে খুঁজুন — উদাহরণ: সোনা", "Search in this category — example: gold"));
        search.setText(catSearch); search.setTextColor(th.text);
        search.setHintTextColor(th.muted); search.setBackground(null);
        search.setSingleLine(true); search.setTextSize(14);
        searchBox.addView(search, lpw(1));
        LinearLayout.LayoutParams sbp = lp(-1, dp(52)); sbp.topMargin = dp(12);
        content.addView(searchBox, sbp);
        Button sort = pillBtn(catSortRecent ? L("Sort: Recent", "Sort: Recent")
                : L("Sort: A–Z", "Sort: A–Z"), th.card, th.card2, th.text, 12, 999);
        sort.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        sort.setOnClickListener(v -> { catSortRecent = !catSortRecent; renderKeepScroll(); });
        LinearLayout.LayoutParams sop = lp(-1, dp(44)); sop.topMargin = dp(8);
        content.addView(sort, sop);
        LinearLayout grid = col(); content.addView(grid);
        Runnable fill = () -> {
            grid.removeAllViews();
            String q = catSearch.trim().toLowerCase(Locale.US);
            java.util.List<Tool> shown = new ArrayList<>();
            for (Tool t : all) {
                if (!q.isEmpty() && !SearchEngine.matches(q, toolKeywords(t))) continue;
                shown.add(t);
            }
            if (catSortRecent) {
                java.util.List<Tool> rec = recentTools();
                shown.sort((a, b) -> Integer.compare(
                        rec.indexOf(a) < 0 ? 999 : rec.indexOf(a),
                        rec.indexOf(b) < 0 ? 999 : rec.indexOf(b)));
            } else shown.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            if (shown.isEmpty()) {
                grid.addView(tv(L("কিছু পাওয়া যায়নি।", "Nothing found."), 14, th.muted, false, Gravity.CENTER));
                return;
            }
            float gw = getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density;
            int cols = gw >= 900 ? 4 : gw >= 600 ? 3 : 2;
            int limit = Math.min(catShown, shown.size());
            for (int i = 0; i < limit; i += cols) {
                LinearLayout r = row();
                for (int colI = 0; colI < cols; colI++) {
                    if (i + colI < limit) r.addView(toolCard(shown.get(i + colI)), cardLp(colI == 0));
                    else { View ph = new View(this);
                        LinearLayout.LayoutParams php = cardLp(colI == 0); php.height = 0;
                        r.addView(ph, php); }
                }
                grid.addView(r);
            }
            if (shown.size() > limit) {
                Button more = pillBtn(L("আরো দেখুন (", "Show more (") + (shown.size() - limit) + ")",
                        th.card, th.card2, th.text, 13, 999);
                more.setOnClickListener(v -> { catShown += 24; renderKeepScroll(); });
                LinearLayout.LayoutParams mp = lp(-1, dp(48)); mp.topMargin = dp(8);
                grid.addView(more, mp);
            }
        };
        fill.run();
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            public void onTextChanged(CharSequence a, int b, int c, int d) {
                catSearch = a.toString(); catShown = 24;
                handler.removeCallbacksAndMessages("catsearch");
                handler.postDelayed(fill, "catsearch", 180);
            }
            public void afterTextChanged(Editable e) {}
        });
    }
    View toolCard(Tool t) {
        int[] cc = catColors(t.cat);
        LinearLayout c = col();
        c.setBackground(ripple(grad(th.card, th.card2, 24, th.line), 24));
        c.setElevation(dp(5));
        c.setPadding(dp(compact() ? 10 : 14), dp(compact() ? 10 : 14),
                dp(compact() ? 10 : 14), dp(compact() ? 10 : 14));
        LinearLayout top = row(); top.setGravity(Gravity.CENTER_VERTICAL);
        View icon = Icons.make(this, Icons.keyForTool(t.id), compact() ? 44 : 52, th.dark);
        icon.setElevation(dp(4));
        icon.setContentDescription(t.name + " icon");
        top.addView(icon, lp(dp(compact() ? 44 : 52), dp(compact() ? 44 : 52)));
        top.addView(hSpacer());
        boolean fav = favSet().contains(t.id);
        Button star = circleBtn(fav ? "★" : "☆",
                fav ? 0xFFFFD54F : (th.dark ? 0xFF1E5B3B : 0xFFFFF0C2),
                fav ? 0xFFE0AC33 : (th.dark ? 0xFF0E3B27 : 0xFFF5D67A),
                fav ? 0xFF6B4E00 : (th.dark ? 0xFFF2D98C : 0xFF9C6D00), 19);
        star.setBackground(keyFace(fav ? 0xFFFFD54F : (th.dark ? 0xFF1E5B3B : 0xFFFFF0C2),
                fav ? 0xFFE0AC33 : (th.dark ? 0xFF0E3B27 : 0xFFF5D67A), 999));
        star.setShadowLayer(dp(1), 0, dp(1), 0x66000000);
        star.setContentDescription(fav ? "Remove from favourite" : "Add to favourite");
        star.setOnClickListener(v -> {
            Set<String> f = favSet();
            if (f.contains(t.id)) f.remove(t.id); else f.add(t.id);
            sp.edit().putStringSet("favs", f).apply(); renderKeepScroll();
        });
        top.addView(star, lp(dp(48), dp(48)));
        c.addView(top);
        TextView name = tv(t.name, 14, th.text, true, Gravity.START);
        if (!toolSearch.trim().isEmpty()) {
            String q0 = toolSearch.trim().toLowerCase(Locale.US);
            int hi = t.name.toLowerCase(Locale.US).indexOf(q0);
            if (hi >= 0) {
                android.text.SpannableString ss = new android.text.SpannableString(t.name);
                ss.setSpan(new android.text.style.BackgroundColorSpan(0x66FFD54F),
                        hi, hi + q0.length(), android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                name.setText(ss);
            }
        }
        name.setPadding(0, dp(10), 0, dp(2));
        name.setMinLines(2);
        c.addView(name);
        c.addView(lastLine(lastUsedLine(t.id)));
        LinearLayout foot = row(); foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.addView(chip(t.cat, cc[0], cc[1], 0xFFFFFFFF));
        foot.addView(hSpacer());
        foot.addView(tv("›", 20, th.muted, true, Gravity.CENTER));
        c.addView(foot);
        c.setOnClickListener(v -> openTool(t));
        pressFx(c);
        return c;
    }

    // ---------- generic tool page ----------
    boolean male = true;
    EditText toolInput(String hint, boolean text) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setTextColor(th.text); e.setHintTextColor(th.muted);
        e.setTextSize(16);
        e.setBackground(grad(th.dark ? 0xFF06231A : 0xFFF7FAF0,
                th.dark ? 0xFF0A2E20 : 0xFFEFF6E4, 16, th.line));
        e.setPadding(dp(16), dp(8), dp(16), dp(8));
        e.setSingleLine(!text);
        if (text) { e.setMinLines(2); e.setGravity(Gravity.TOP); }
        e.setInputType(text ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                : InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                        | InputType.TYPE_NUMBER_FLAG_SIGNED);
        return e;
    }

    /** Placeholder example prefix, by language. Label stays above the
     *  field; the box itself shows what to type, e.g. "উদাহরণ: 85".
     *  Examples are generic samples only — never personal data. */
    String ex(String v) { return L("উদাহরণ: ", "Example: ") + v; }
    /** Realistic example for every generic tool field (all 63 tools).
     *  Audit: every field of every tool has an entry here or falls back
     *  to a numeric example — no box repeats its label only. */
    String exampleHint(Tool t, int idx) {
        String[] e;
        switch (t.id) {
            case "emi": e = new String[]{"500000", "12", "60"}; break;
            case "sinterest": e = new String[]{"100000", "10", "2"}; break;
            case "cinterest": e = new String[]{"100000", "10", "5", "12"}; break;
            case "discount": e = new String[]{"2000", "25", "1500"}; break;
            case "profit": e = new String[]{"800", "1000"}; break;
            case "zakat": e = new String[]{"500000", "50", "12000", "500",
                    "150", "200000", "20000", "650000"}; break;
            case "tax": e = new String[]{"10000", "15"}; break;
            case "split": e = new String[]{"3000", "10", "4"}; break;
            case "bmi": e = new String[]{"65", "170"}; break;
            case "bmr": e = new String[]{"65", "170", "30"}; break;
            case "age": e = new String[]{"1995", "6", "15", "10:30:45 am"}; break;
            case "conv0": e = new String[]{"100"}; break;
            case "conv1": e = new String[]{"50"}; break;
            case "conv2": e = new String[]{"37"}; break;
            case "conv3": e = new String[]{"100"}; break;
            case "conv4": e = new String[]{"5"}; break;
            case "conv5": e = new String[]{"60"}; break;
            case "conv6": e = new String[]{"90"}; break;
            case "percent": e = new String[]{"15", "2000", "2300"}; break;
            case "average": e = new String[]{"10, 20, 30"}; break;
            case "ratio": e = new String[]{"12", "18"}; break;
            case "gcdlcm": e = new String[]{"24", "36"}; break;
            case "prime": e = new String[]{"97"}; break;
            case "fraction": e = new String[]{"6", "8"}; break;
            case "power": e = new String[]{"2", "10"}; break;
            case "factorial": e = new String[]{"5"}; break;
            case "land": e = new String[]{"5"}; break;
            case "gold": e = new String[]{"2", "150000"}; break;
            case "electricity": e = new String[]{"250", "8", "50"}; break;
            case "fuel": e = new String[]{"120", "40", "125"}; break;
            case "salary": e = new String[]{"50000", "26", "8", "10", "300"}; break;
            case "marks": e = new String[]{"85", "100"}; break;
            case "datecalc": e = new String[]{"2026-01-01", "2026-12-31"}; break;
            case "timecalc": e = new String[]{"2", "30", "0", "1", "45", "0"}; break;
            case "words": e = new String[]{"12500"}; break;
            case "roman": e = new String[]{"2026"}; break;
            case "construction": e = new String[]{"20", "10", "5", "15", "550"}; break;
            case "unitprice": e = new String[]{"650", "5", "350", "2"}; break;
            case "data": e = new String[]{"1024", "10"}; break;
            case "cooking": e = new String[]{"2"}; break;
            case "water": e = new String[]{"65", "30"}; break;
            case "birthday": e = new String[]{"1995-06-15"}; break;
            case "sleep": e = new String[]{L("রাত 10:30", "10:30 pm"), "6:00 am"}; break;
            case "planet": e = new String[]{"50"}; break;
            case "shoe": e = new String[]{"25"}; break;
            case "clothing": e = new String[]{"38"}; break;
            case "ring": e = new String[]{"54"}; break;
            case "screen": e = new String[]{"55"}; break;
            case "energy": e = new String[]{"1000"}; break;
            case "pressure": e = new String[]{"1"}; break;
            case "thunder": e = new String[]{"6"}; break;
            case "quake": e = new String[]{"6", "7"}; break;
            case "petage": e = new String[]{"5"}; break;
            case "planetage": e = new String[]{"30"}; break;
            case "steps": e = new String[]{"10000", "75", "65"}; break;
            case "speedtime": e = new String[]{"60", "120"}; break;
            default: e = new String[]{"100"}; break;
        }
        return ex(idx < e.length ? e[idx] : "100");
    }
    void preserveOnType(EditText e, Runnable save) {
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            public void onTextChanged(CharSequence a, int b, int c, int d) { save.run(); }
            public void afterTextChanged(Editable a) {}
        });
    }
    /** Selector rows for the new tools: id -> rows of {label, options…}. */
    String[][] extraSelectors(String id) {
        switch (id) {
            case "land": return new String[][]{joinRow("Unit", ExtraTools.LAND_UNITS)};
            case "timecalc": return new String[][]{{"Operation", "যোগ (Add)", "বিয়োগ (Subtract)"}};
            case "data": return new String[][]{joinRow("From", ExtraTools.DATA_UNITS),
                    joinRow("To", ExtraTools.DATA_UNITS)};
            case "cooking": return new String[][]{joinRow("From", ExtraTools.COOK_UNITS),
                    joinRow("To", ExtraTools.COOK_UNITS)};
            case "planet": return new String[][]{joinRow("From planet", ExtraTools.PLANET_NAMES),
                    joinRow("To planet", ExtraTools.PLANET_NAMES)};
            case "shoe": return new String[][]{{"কার জন্য", "পুরুষ (Men)", "মহিলা (Women)"},
                    {"Input", "Foot cm", "UK size"}};
            case "screen": return new String[][]{{"Aspect ratio", "16:9", "4:3", "21:9", "1:1"}};
            case "energy": return new String[][]{joinRow("From", ExtraTools.ENERGY_UNITS),
                    joinRow("To", ExtraTools.ENERGY_UNITS)};
            case "pressure": return new String[][]{joinRow("From", ExtraTools.PRESSURE_UNITS),
                    joinRow("To", ExtraTools.PRESSURE_UNITS)};
            case "petage": return new String[][]{{"Pet", "কুকুর (Dog)", "বিড়াল (Cat)"}};
            case "planetage": return new String[][]{joinRow("Planet", ExtraTools.PLANET_NAMES)};
            case "gold": return new String[][]{joinRow("Unit", ExtraTools.GOLD_UNITS),
                    joinRow("Karat", ExtraTools.KARAT)};
            default: return null;
        }
    }
    String[] joinRow(String label, String[] options) {
        String[] r = new String[options.length + 1];
        r[0] = label; System.arraycopy(options, 0, r, 1, options.length);
        return r;
    }
    int sel(String id, int row) {
        int[] a = extraSel.get(id);
        if (a == null || row >= a.length) {
            // Shoe input defaults to Foot cm (row 1 = 0), not UK size.
            if (id.equals("shoe")) return 0;
            return row == 1 ? 1 : 0;
        }
        return a[row];
    }
    boolean isTextTool(String id) {
        return id.equals("words") || id.equals("roman")
                || id.equals("datecalc") || id.equals("birthday")
                || id.equals("sleep");
    }
    boolean isSpecialTool(String id) {
        return id.equals("gpa") || id.equals("tape") || id.equals("bazar")
                || id.equals("voice") || id.equals("stopwatch")
                || id.equals("currency") || id.equals("liveprices");
    }

    /** Clear one tool's current-session inputs/result/selectors
     *  (Reset button). History, favourites, tape and settings
     *  are untouched. */
    void clearToolSaved(String id) {
        toolInputs.remove(id); toolResults.remove(id);
        staleResults.remove(id); extraSel.remove(id);
        if (id.startsWith("conv")) {
            int cat = Integer.parseInt(id.substring(4));
            convSel[cat][0] = 0; convSel[cat][1] = 1;
        }
        SharedPreferences.Editor ed = sp.edit();
        switch (id) {
            case "gpa": ed.remove("gpa_rows"); break;
            case "bazar": ed.remove("bazar_rows").remove("bazar_paid"); break;
            case "voice": ed.remove("voice_manual"); break;
            case "stopwatch":
                swRunning = false; swAccum = 0; swStartAt = 0; swLaps.clear();
                timerRunning = false; timerPaused = false;
                timerEndAt = 0; timerTotalMs = 0; timerPausedLeft = 0;
                cancelTimerAlarm();
                ed.remove("timer_h").remove("timer_m").remove("timer_s");
                break;
            case "currency":
                for (String k : new java.util.ArrayList<>(sp.getAll().keySet()))
                    if (k.startsWith("any_")) ed.remove(k);
                ed.remove("picker_search");
                break;
            case "liveprices":
                for (String k : new java.util.ArrayList<>(sp.getAll().keySet()))
                    if (k.startsWith("lp_")) ed.remove(k);
                break;
        }
        ed.commit();
        saveState();
    }
    /** Settings: clear every current-session calculation now.
     *  History, tape, favourites, settings, manual rates/prices
     *  and a running stopwatch/timer stay. */
    void clearAllSavedInputs() {
        toolInputs.clear(); toolResults.clear();
        staleResults.clear(); extraSel.clear();
        for (int[] pair : convSel) { pair[0] = 0; pair[1] = 1; }
        currSel[0] = 0; currSel[1] = 1;
        male = true;
        expr = ""; ans = java.math.BigDecimal.ZERO;
        memory = java.math.BigDecimal.ZERO; justEvaluated = false;
        toolSearch = ""; toolCatFilter = null;
        historySearch = ""; formulaSearch = "";
        if (!swRunning) { swAccum = 0; swStartAt = 0; swLaps.clear(); }
        if (!timerRunning) {
            timerPaused = false; timerEndAt = 0;
            timerTotalMs = 0; timerPausedLeft = 0;
        }
        purgeSavedInputs();
        saveState();
    }
    void confirmResetTool(Tool t) {
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(L("এই tool reset করবেন?", "Reset this tool?"))
                .setMessage(L("এই tool-এর এখনকার input আর result মুছে নতুন করে শুরু হবে। History থাকবে।",
                        "This tool's current inputs and result will be cleared for a fresh start. History stays."))
                .setPositiveButton(L("হ্যাঁ, reset", "Yes, reset"), (dd, w) -> {
                    clearToolSaved(t.id);
                    toast(L("Reset হয়েছে ✓", "Reset ✓"));
                    renderKeepScroll();
                })
                .setNegativeButton(L("না", "No"), null).create();
        d.show(); styleDialog(d);
    }
    Button resetToolBtn(Tool t) {
        Button b = pillBtn("↺  Reset", th.card, th.card2, th.muted, 13, 999);
        b.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        b.setContentDescription(L("এখনকার input মুছুন", "Clear current inputs"));
        b.setOnClickListener(v -> confirmResetTool(t));
        return b;
    }
    void renderTool(Tool t) {
        if (isSpecialTool(t.id)) { renderSpecialTool(t); return; }
        int[] cc = catColors(t.cat);
        Button back = pillBtn("←  Back to " + previousPageLabel(), th.card, th.card2, th.text, 13, 999);
        back.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        back.setOnClickListener(v -> goBack());
        content.addView(back, lp(-1, dp(compact() ? 40 : 46)));
        // gradient header banner
        LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(grad(cc[0], cc[1], 26, 0));
        head.setElevation(dp(8));
        head.setPadding(dp(16), dp(compact() ? 10 : 16), dp(16), dp(compact() ? 10 : 16));
        LinearLayout.LayoutParams hp = lp(-1, -2); hp.topMargin = dp(12);
        head.setLayoutParams(hp);
        View icon = Icons.make(this, Icons.keyForTool(t.id), compact() ? 50 : 62, th.dark);
        icon.setElevation(dp(4));
        icon.setContentDescription(t.name + " icon");
        head.addView(icon, lp(dp(compact() ? 50 : 62), dp(compact() ? 50 : 62)));
        LinearLayout mid = col();
        TextView nm = tv(t.name, 19, 0xFFFFFFFF, true, Gravity.START); nm.setShadowLayer(dp(2), 0, dp(1), 0xAA000000);
        nm.setPadding(dp(14), 0, 0, 0); mid.addView(nm);
        TextView ct = tv(t.cat + " tool", 12, 0xE6FFFFFF, false, Gravity.START);
        ct.setPadding(dp(14), dp(2), 0, 0); mid.addView(ct);
        head.addView(mid, lpw(1));
        content.addView(head);
        if (t.id.equals("gold") && sp.getLong("gold_time", 0) > 0)
            content.addView(lastLine(updatedLine(sp.getLong("gold_time", 0))));
        if (t.id.equals("gold")) content.addView(goldLiveCard());
        String noteText = t.id.equals("age")
                ? L("জন্মের সময় দিলে সেকেন্ড পর্যন্ত একদম সঠিক বয়স, প্রতি সেকেন্ডে live হালনাগাদ হবে। সময় না দিলে দিনের শুরু (রাত ১২:০০) ধরা হবে।",
                        "Give the birth time for exact age to the second, updated live every second. Without it, start of day (12:00 am) is assumed.")
                : t.note;
        if (noteText != null && !noteText.isEmpty()) {
            LinearLayout note = row(); note.setGravity(Gravity.CENTER_VERTICAL);
            note.setBackground(grad(th.card, th.card2, 18, th.line));
            note.setPadding(dp(12), dp(8), dp(12), dp(8));
            note.addView(tv("💡", 15, th.accent, false, Gravity.CENTER));
            note.addView(tv(noteText, 12, th.muted, false, Gravity.START), lpw(1));
            LinearLayout.LayoutParams np = lp(-1, -2); np.topMargin = dp(10);
            content.addView(note, np);
        }
        // inputs card
        LinearLayout form = card();
        LinearLayout.LayoutParams fp = lp(-1, -2); fp.topMargin = dp(12);
        form.setLayoutParams(fp);
        final EditText[] inputs = new EditText[t.fields.length];
        // Auto-recalculate: typing or changing any selector updates the
        // result in place (wired up once the result card exists below).
        final Runnable[] autoCalcRef = new Runnable[1];
        String[] saved = toolInputs.get(t.id);
        // Field-count migration (e.g. Age gained optional birth
        // time in v3.1): pad old in-session values so typing in one
        // box never wipes the restored values in the others.
        if (saved != null && saved.length != t.fields.length) {
            String[] padded = new String[t.fields.length];
            System.arraycopy(saved, 0, padded, 0,
                    Math.min(saved.length, padded.length));
            saved = padded;
            toolInputs.put(t.id, saved);
        }
        for (int i = 0; i < t.fields.length; i++) {
            final int idx = i;
            String fieldLabel = t.fields[i];
            if (t.id.equals("age")) {
                String[] ageLabels = {
                        L("জন্মের বছর", "Birth year"),
                        L("জন্মের মাস (১-১২)", "Birth month (1-12)"),
                        L("জন্মের দিন", "Birth day"),
                        L("জন্মের সময় (ঐচ্ছিক)", "Birth time (optional)")};
                if (i < ageLabels.length) fieldLabel = ageLabels[i];
            }
            if (t.id.equals("gold")) {
                String[] goldLabels = {
                        L("সোনার ওজন", "Gold weight"),
                        L("নিজের দাম প্রতি ভরি (ঐচ্ছিক, বাছাই করা karat)",
                                "Your price per ভরি (optional, selected karat)")};
                if (i < goldLabels.length) fieldLabel = goldLabels[i];
            }
            TextView label = tv(fieldLabel, 12, th.muted, true, Gravity.START);
            label.setLetterSpacing(0.04f);
            label.setPadding(dp(4), i == 0 ? 0 : dp(compact() ? 6 : 10), dp(4), dp(4));
            form.addView(label);
            EditText e = toolInput(exampleHint(t, i), t.id.equals("average") || isTextTool(t.id)
                    || (t.id.equals("age") && i == 3));
            if (t.id.equals("age") && i == 3) {
                e.setSingleLine(true); e.setMinLines(1);
                e.setGravity(Gravity.CENTER_VERTICAL);
            }
            // Restore what the user typed: selector taps, Male/Female,
            // theme changes and Back must never wipe tool inputs.
            if (saved != null && idx < saved.length && saved[idx] != null)
                e.setText(saved[idx]);
            preserveOnType(e, () -> {
                staleResults.add(t.id); // old result no longer matches
                String[] arr = toolInputs.get(t.id);
                if (arr == null || arr.length != t.fields.length) {
                    arr = new String[t.fields.length];
                    toolInputs.put(t.id, arr);
                }
                arr[idx] = e.getText().toString();
                handler.removeCallbacksAndMessages("persist");
                handler.postDelayed(this::saveState, "persist", 350);
                if (autoCalcRef[0] != null) { handler.removeCallbacksAndMessages("autocalc"); handler.postDelayed(autoCalcRef[0], "autocalc", 200); }
            });
            inputs[i] = e; form.addView(e, lp(-1, dp(compact() ? 46 : 54)));
        }
        content.addView(form);
        final EditText rateFromEdit = new EditText(this);
        final EditText rateToEdit = new EditText(this);
        if (t.id.startsWith("conv")) {
            int cat = Integer.parseInt(t.id.substring(4));
            String[] units = CalcEngine.UNITS[cat];
            content.addView(selectorRow("From", units, convSel[cat][0],
                    idx -> { convSel[cat][0] = idx; staleResults.add(t.id); saveState(); renderKeepScroll(); }));
            content.addView(selectorRow("To", units, convSel[cat][1],
                    idx -> { convSel[cat][1] = idx; staleResults.add(t.id); saveState(); renderKeepScroll(); }));
            Button swap = pillBtn("⇅  Swap units", th.card, th.card2, th.text, 12, 999);
            swap.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
            swap.setOnClickListener(v -> {
                int tmp = convSel[cat][0]; convSel[cat][0] = convSel[cat][1];
                convSel[cat][1] = tmp; staleResults.add(t.id); saveState(); renderKeepScroll();
            });
            LinearLayout.LayoutParams swp = lp(-1, dp(compact() ? 38 : 44));
            swp.topMargin = dp(8); content.addView(swap, swp);
        } else if (t.id.equals("currency")) {
            content.addView(selectorRow("From", CalcEngine.CURRENCIES, currSel[0],
                    idx -> { currSel[0] = idx; staleResults.add(t.id); saveState(); renderKeepScroll(); }));
            content.addView(selectorRow("To", CalcEngine.CURRENCIES, currSel[1],
                    idx -> { currSel[1] = idx; staleResults.add(t.id); saveState(); renderKeepScroll(); }));
            Button swap = pillBtn("⇅  Swap currencies", th.card, th.card2, th.text, 12, 999);
            swap.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
            swap.setOnClickListener(v -> {
                int tmp = currSel[0]; currSel[0] = currSel[1]; currSel[1] = tmp; staleResults.add(t.id); saveState(); renderKeepScroll();
            });
            LinearLayout.LayoutParams swp = lp(-1, dp(compact() ? 38 : 44));
            swp.topMargin = dp(8); content.addView(swap, swp);
            LinearLayout rateCard = card();
            LinearLayout.LayoutParams rcp = lp(-1, -2); rcp.topMargin = dp(10);
            rateCard.setLayoutParams(rcp);
            rateCard.addView(tv("Rates (units per 1 USD) — offline approximate, both editable:",
                    12, th.muted, true, Gravity.START));
            // BOTH rates are shown and validated; editing one currency
            // never silently changes the other side.
            EditText[] rateEdits = {rateFromEdit, rateToEdit};
            String[] rateLabels = {"From rate — " + CalcEngine.CURRENCIES[currSel[0]],
                    "To rate — " + CalcEngine.CURRENCIES[currSel[1]]};
            int[] rateIdx = {currSel[0], currSel[1]};
            for (int i = 0; i < 2; i++) {
                if (i == 1 && currSel[0] == currSel[1]) {
                    rateCard.addView(tv("Same currency on both sides — one rate is enough.",
                            11, th.muted, false, Gravity.START));
                    continue;
                }
                final int ri = rateIdx[i];
                TextView rl = tv(rateLabels[i], 12, th.muted, true, Gravity.START);
                rl.setPadding(dp(4), dp(8), dp(4), dp(4));
                rateCard.addView(rl);
                EditText re = rateEdits[i];
                re.setText(trimNum(currencyRates[ri]));
                re.setHint(ex("120"));
                re.setTextColor(th.text); re.setHintTextColor(th.muted); re.setTextSize(16);
                re.setBackground(grad(th.dark ? 0xFF06231A : 0xFFF7FAF0,
                        th.dark ? 0xFF0A2E20 : 0xFFEFF6E4, 16, th.line));
                re.setPadding(dp(16), dp(8), dp(16), dp(8)); re.setSingleLine(true);
                re.setInputType(InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                preserveOnType(re, () -> {
                    staleResults.add(t.id);
                    try {
                        double v = Double.parseDouble(re.getText().toString().trim());
                        if (v > 0 && !Double.isInfinite(v)) currencyRates[ri] = v;
                    } catch (Exception ignored) {}
                    if (autoCalcRef[0] != null) { handler.removeCallbacksAndMessages("autocalc"); handler.postDelayed(autoCalcRef[0], "autocalc", 200); }
                });
                rateCard.addView(re, lp(-1, dp(compact() ? 46 : 54)));
            }
            rateCard.addView(tv("Offline rates — not live. Edit them if you know today's rates.",
                    11, th.muted, false, Gravity.START));
            content.addView(rateCard);
        } else if (t.id.equals("bmr")) {
            LinearLayout r = row();
            Button m = male ? pillBtn("♂  Male", th.eq1, th.eq2, th.eqText, 14, 999)
                    : pillBtn("♂  Male", th.card, th.card2, th.text, 14, 999);
            Button f = !male ? pillBtn("♀  Female", th.eq1, th.eq2, th.eqText, 14, 999)
                    : pillBtn("♀  Female", th.card, th.card2, th.text, 14, 999);
            m.setOnClickListener(v -> { male = true; staleResults.add(t.id); saveState(); renderKeepScroll(); });
            f.setOnClickListener(v -> { male = false; staleResults.add(t.id); saveState(); renderKeepScroll(); });
            LinearLayout.LayoutParams mp = lpw(1); mp.height = dp(50);
            mp.setMargins(0, dp(12), dp(5), 0);
            LinearLayout.LayoutParams fpp = lpw(1); fpp.height = dp(50);
            fpp.setMargins(dp(5), dp(12), 0, 0);
            r.addView(m, mp); r.addView(f, fpp); content.addView(r);
        }
        String[][] sels = extraSelectors(t.id);
        if (sels != null) {
            for (int rI = 0; rI < sels.length; rI++) {
                final int row = rI;
                String[] opts = java.util.Arrays.copyOfRange(sels[rI], 1, sels[rI].length);
                content.addView(selectorRow(sels[rI][0], opts, sel(t.id, row),
                        idx -> {
                            int[] a = extraSel.get(t.id);
                            if (a == null || a.length != sels.length) {
                                a = new int[sels.length];
                                for (int i = 0; i < a.length; i++) a[i] = sel(t.id, i);
                                extraSel.put(t.id, a);
                            }
                            a[row] = idx; staleResults.add(t.id);
                            saveState(); renderKeepScroll();
                        }));
            }
        }
        Button calc = pillBtn("✦  Calculate", th.eq1, th.eq2, th.eqText, 17, 999);
        calc.setElevation(dp(8));
        LinearLayout calcRow = row();
        LinearLayout.LayoutParams cp = lpw(2); cp.height = dp(58);
        cp.topMargin = dp(16); cp.setMargins(0, dp(16), dp(5), 0);
        calcRow.addView(calc, cp);
        LinearLayout.LayoutParams rsp = lpw(1); rsp.height = dp(58);
        rsp.setMargins(dp(5), dp(16), 0, 0);
        calcRow.addView(resetToolBtn(t), rsp);
        content.addView(calcRow);
        // professional result card (whole-app system)
        LinearLayout resultCard = col();
        resultCard.setBackground(grad(th.disp1, th.disp2, 26, 0xFFD9A62E));
        resultCard.setElevation(dp(8));
        resultCard.setPadding(dp(18), dp(14), dp(18), dp(14));
        LinearLayout.LayoutParams rpp = lp(-1, -2); rpp.topMargin = dp(14);
        resultCard.setLayoutParams(rpp);
        String savedResult = toolResults.get(t.id);
        renderResultInto(resultCard, t, savedResult, false);
        // Auto-recalculate in place: never resets the page, scroll or
        // focus, and never needs Calculate pressed again. Invalid or
        // incomplete input keeps the last result with a gentle hint.
        autoCalcRef[0] = () -> {
            boolean anyInput = false;
            for (EditText e : inputs)
                if (!e.getText().toString().trim().isEmpty()) anyInput = true;
            if (!anyInput && !isRealResult(toolResults.get(t.id))) return;
            try {
                String out = computeTool(t, inputs, rateFromEdit, rateToEdit);
                boolean changed = !out.equals(toolResults.get(t.id));
                toolResults.put(t.id, out);
                staleResults.remove(t.id);
                if (changed) markUsed(t.id);
                resultCard.removeAllViews();
                renderResultInto(resultCard, t, out, false);
                if (changed && !reducedMotion()) {
                    resultCard.setAlpha(0.82f);
                    resultCard.animate().alpha(1f).setDuration(150).start();
                }
                saveState();
            } catch (Exception e) {
                String prev = toolResults.get(t.id);
                resultCard.removeAllViews();
                if (isRealResult(prev)) {
                    renderResultInto(resultCard, t, prev + "\nNote: "
                            + L("input ঠিকমতো বসালেই result নিজে থেকে বদলাবে।",
                                    "fix the input and the result updates by itself."),
                            false);
                } else {
                    renderResultInto(resultCard, t, null, false);
                }
            }
        };
        content.addView(resultCard);
        LinearLayout actions = row();
        Button copyB = pillBtn("📋  Copy result", th.card, th.card2, th.text, 13, 999);
        copyB.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        Button shareB = pillBtn("↗  Share result", th.op1, th.op2, th.opText, 13, 999);
        copyB.setOnClickListener(v -> {
            String rs = toolResults.get(t.id);
            if (isRealResult(rs)) copy(rs); else toast(L("আগে Calculate করুন", "Calculate first"));
        });
        shareB.setOnClickListener(v -> {
            String rs = toolResults.get(t.id);
            if (!isRealResult(rs)) { toast(L("আগে Calculate করুন", "Calculate first")); return; }
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, t.name + "\n" + rs);
            try { startActivity(Intent.createChooser(i, "Share result")); }
            catch (Exception e) { toast("No app found to share"); }
        });
        LinearLayout.LayoutParams ap1 = lpw(1); ap1.height = dp(50);
        ap1.setMargins(0, dp(12), dp(5), 0);
        LinearLayout.LayoutParams ap2 = lpw(1); ap2.height = dp(50);
        ap2.setMargins(dp(5), dp(12), 0, 0);
        actions.addView(copyB, ap1); actions.addView(shareB, ap2);
        content.addView(actions);
        calc.setOnClickListener(v -> {
            try {
                String out = computeTool(t, inputs, rateFromEdit, rateToEdit);
                toolResults.put(t.id, out);
                staleResults.remove(t.id); markUsed(t.id);
                String entry = t.name + ": " + out.replace("\n", " | ");
                java.util.List<String> hist = historyList();
                if (hist.isEmpty() || !histEntryText(hist.get(0)).equals(entry))
                    addHistory(entry);
                saveState();
                resultCard.removeAllViews();
                renderResultInto(resultCard, t, out, false);
            } catch (Exception e) {
                String err = "⚠️ " + (e.getMessage() == null ? "Please check the numbers" : e.getMessage());
                toolResults.put(t.id, err); saveState();
                resultCard.removeAllViews();
                renderResultInto(resultCard, t, err, false);
            }
        });
        // Selector/swap/gender taps re-render the page; recompute at
        // once with the new selection so e.g. Mars → Moon shows the
        // Moon result immediately instead of a reset/stale card.
        if (staleResults.contains(t.id) || isRealResult(savedResult))
            autoCalcRef[0].run();
        else {
            for (EditText e : inputs)
                if (!e.getText().toString().trim().isEmpty()) {
                    autoCalcRef[0].run(); break;
                }
        }
        // Age page: live age to the second. Only the result card
        // text is refreshed (no page rebuild, no alpha animation,
        // focus/scroll untouched), aligned to the next second.
        if (t.id.equals("age")) {
            handler.removeCallbacksAndMessages("agetick");
            final Runnable[] tickRef = new Runnable[1];
            tickRef[0] = () -> {
                if (!page.equals("tool:age") || !inForeground
                        || resultCard.getParent() == null) return;
                try {
                    String out = computeTool(t, inputs, rateFromEdit, rateToEdit);
                    if (!out.equals(toolResults.get(t.id))) {
                        toolResults.put(t.id, out);
                        staleResults.remove(t.id);
                        resultCard.removeAllViews();
                        renderResultInto(resultCard, t, out, false);
                    }
                } catch (Exception ignored) {
                    // Incomplete/invalid input: auto-recalculate
                    // already shows the gentle hint; keep it.
                }
                long delay = 1000 - (System.currentTimeMillis() % 1000) + 20;
                handler.postDelayed(tickRef[0], "agetick", delay);
            };
            ageTickRunnable = tickRef[0];
            long delay = 1000 - (System.currentTimeMillis() % 1000) + 20;
            handler.postDelayed(tickRef[0], "agetick", delay);
        }
    }
    boolean isRealResult(String s) {
        return s != null && !s.isEmpty() && !s.startsWith("Your result")
                && !s.startsWith("⚠️") && !s.startsWith("Input changed");
    }
    /** Professional result presentation for every tool: icon header,
     *  HUGE main value, breakdown rows with dividers, formula/note
     *  muted, last-used time. Never a plain paragraph block. */
    void appendGoldKaratTable(StringBuilder r,double[][] prices,int selected){
        r.append("\n").append(L("সব karat-এর আনুমানিক দাম","Estimated price for all karats"));
        for(int k=0;k<ExtraTools.KARAT.length;k++){
            String name=ExtraTools.KARAT[k].replace(" (খাঁটি)","");
            r.append("\n").append(k==selected?"★ ":"")
             .append(name).append(k==selected?L(" (বাছাই করা)"," (selected)"):"")
             .append(": ৳").append(Lang.fmtNum(prices[k][2],2))
             .append(" • ৳").append(Lang.fmtNum(prices[k][1],2)).append("/ভরি")
             .append(" • ৳").append(Lang.fmtNum(prices[k][0],2)).append("/gram");
        }
    }
    void renderResultInto(LinearLayout card, Tool t, String text, boolean stale) {
        LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Icons.make(this, Icons.keyForTool(t.id), 30, th.dark), lp(dp(30), dp(30)));
        TextView rLabel = tv("  ✦  RESULT", 11, th.dispMuted, true, Gravity.START);
        rLabel.setLetterSpacing(0.2f);
        head.addView(rLabel, lpw(1));
        card.addView(head);
        if (stale) {
            TextView w = tv(L("Input বদলেছে — নতুন result-এর জন্য Calculate চাপুন।",
                    "Input changed — tap Calculate for the new result."),
                    15, th.dispText, true, Gravity.START);
            w.setPadding(0, dp(10), 0, 0); card.addView(w); return;
        }
        if (text == null || text.isEmpty()) {
            TextView w = tv(L("এখানে result দেখা যাবে।", "Your result will appear here."),
                    15, th.dispMuted, false, Gravity.START);
            w.setPadding(0, dp(10), 0, 0); card.addView(w); return;
        }
        if (text.startsWith("⚠️")) {
            TextView w = tv(text, 15, 0xFFFF8A80, true, Gravity.START);
            w.setPadding(0, dp(10), 0, 0); card.addView(w); return;
        }
        String[] lines = text.split("\n");
        // Planet visual: From pic → To pic + huge value
        if (t.id.equals("planet") || t.id.equals("planetage")) {
            int fi = sel(t.id, 0), ti = t.id.equals("planet") ? sel(t.id, 1) : fi;
            LinearLayout vis = row(); vis.setGravity(Gravity.CENTER);
            vis.setPadding(0, dp(10), 0, dp(2));
            LinearLayout fc = col(); fc.setGravity(Gravity.CENTER_HORIZONTAL);
            fc.addView(Icons.make(this, Icons.keyForPlanet(ExtraTools.PLANET_NAMES[fi]), 64, th.dark), lp(dp(64), dp(64)));
            fc.addView(tv(ExtraTools.PLANET_NAMES[fi], 11, th.dispMuted, true, Gravity.CENTER));
            vis.addView(fc);
            vis.addView(tv("  ➜  ", 22, 0xFFFFD54F, true, Gravity.CENTER));
            LinearLayout tc = col(); tc.setGravity(Gravity.CENTER_HORIZONTAL);
            tc.addView(Icons.make(this, Icons.keyForPlanet(ExtraTools.PLANET_NAMES[ti]), 64, th.dark), lp(dp(64), dp(64)));
            tc.addView(tv(ExtraTools.PLANET_NAMES[ti], 11, th.dispMuted, true, Gravity.CENTER));
            vis.addView(tc);
            card.addView(vis);
        }
        // main value: part after last ':' or '≈'/'=' of first line, else whole line
        String first = lines[0];
        String main = first, mainLabel = "";
        int cut = -1;
        for (int i = 0; i < first.length(); i++) {
            char ch = first.charAt(i);
            if (ch == ':' || ch == '≈' || ch == '=') { cut = i; break; }
        }
        // "3:4" / "00:30" alone is the value itself, not label:value.
        if (cut > 0 && first.substring(0, cut).trim().matches("[0-9]+")) cut = -1;
        if (cut > 0 && cut < first.length() - 1) {
            mainLabel = first.substring(0, cut).trim();
            main = first.substring(cut + 1).trim();
        }
        if (!mainLabel.isEmpty()) {
            TextView ml = tv(mainLabel, 12, th.dispMuted, false, Gravity.CENTER);
            ml.setPadding(0, dp(8), 0, 0); card.addView(ml);
        }
        TextView big = tv(main, main.length() > 28 ? 20 : main.length() > 18 ? 26 : 36, 0xFFFFD54F, true, Gravity.CENTER);
        big.setPadding(0, dp(2), 0, dp(6));
        card.addView(big);
        // breakdown rows
        for (int i = 1; i < lines.length; i++) {
            String ln = lines[i].trim(); if (ln.isEmpty()) continue;
            if (ln.startsWith("Formula") || ln.startsWith("সূত্র")) continue;
            View div = new View(this); div.setBackgroundColor(0x33D9A62E);
            card.addView(div, lp(-1, dp(1)));
            if (t.id.equals("gold") && ln.matches("^(★ )?(24|22|21|18)K.*")) {
                boolean selected = ln.startsWith("★");
                int c2 = ln.indexOf(':');
                String left = c2 > 0 ? ln.substring(0, c2).trim() : ln;
                String right = c2 > 0 ? ln.substring(c2 + 1).trim() : "";
                String[] parts = right.split(" • ");
                LinearLayout box = col();
                box.setPadding(dp(10), dp(7), dp(10), dp(7));
                if (selected) box.setBackground(grad(0xFF6B5510, 0xFF4A3A08, 14, 0xFFFFD54F));
                LinearLayout top = row(); top.setGravity(Gravity.CENTER_VERTICAL);
                top.addView(tv(left, 14, selected ? 0xFFFFD54F : th.dispText, true, Gravity.START), lpw(1));
                top.addView(tv(parts.length > 0 ? parts[0] : right, 15,
                        selected ? 0xFFFFD54F : th.dispText, true, Gravity.END));
                box.addView(top);
                if (parts.length > 1) {
                    String sub = parts[1] + (parts.length > 2 ? "  •  " + parts[2] : "");
                    TextView sv = tv(sub, 11, th.dispMuted, false, Gravity.END);
                    sv.setPadding(0, dp(2), 0, 0); box.addView(sv);
                }
                LinearLayout.LayoutParams bp = lp(-1, -2);
                bp.setMargins(0, dp(4), 0, dp(4));
                card.addView(box, bp);
                continue;
            }
            boolean note = ln.startsWith("Note")
                    || ln.length() > 70;
            if (note) {
                TextView nv = tv(ln, 11, th.dispMuted, false, Gravity.START);
                nv.setTypeface(Typeface.MONOSPACE);
                nv.setPadding(0, dp(7), 0, dp(7)); card.addView(nv);
            } else {
                // Split at the FIRST colon (label:value), so a
                // value containing a time like 10:30:45 stays whole
                // instead of breaking at its last colon. A line
                // that is only a time/number has no label.
                int c2 = ln.indexOf(':');
                if (c2 > 0 && (ln.substring(0, c2).trim().matches("[0-9]+")
                        || c2 > 45)) c2 = -1;
                LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(0, dp(7), 0, dp(7));
                if (c2 > 0) {
                    r.addView(tv(ln.substring(0, c2).trim(), 13, th.dispMuted, false, Gravity.START), lpw(1));
                    r.addView(tv(ln.substring(c2 + 1).trim(), 14, th.dispText, true, Gravity.END));
                } else r.addView(tv(ln, 13, th.dispText, false, Gravity.START), lpw(1));
                card.addView(r);
            }
        }
        card.addView(tinyLastUsed(t.id));
    }
    View selectorRow(String label, String[] options, int selected,
                     java.util.function.IntConsumer onPick) {
        LinearLayout wrap = col();
        TextView lb = tv(label, 12, th.muted, true, Gravity.START);
        lb.setLetterSpacing(0.04f);
        lb.setPadding(dp(4), dp(12), dp(4), dp(4));
        wrap.addView(lb);
        LinearLayout field = row(); field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(ripple(grad(th.card, th.card2, 18, th.line), 18));
        field.setElevation(dp(3)); field.setPadding(dp(12), dp(8), dp(12), dp(8));
        String cur = selected >= 0 && selected < options.length ? options[selected] : "";
        for (String pn : ExtraTools.PLANET_NAMES)
            if (pn.equals(cur)) field.addView(Icons.make(this, Icons.keyForPlanet(pn), 34, th.dark), lp(dp(34), dp(34)));
        TextView val = tv(cur, 15, th.text, true, Gravity.START);
        val.setPadding(dp(8), 0, 0, 0);
        field.addView(val, lpw(1));
        field.addView(tv("▾", 16, th.accent, true, Gravity.CENTER));
        field.setContentDescription(label + ": " + cur + " — " + L("বদলাতে চাপুন", "tap to change"));
        field.setOnClickListener(v -> showSelectorPopup(label, options, selected, onPick));
        pressFx(field);
        wrap.addView(field, lp(-1, dp(56)));
        return wrap;
    }
    /** Premium selector popup: icon+name+sub, search in long lists,
     *  checkmark, scrolls to selected, outside/Back cancels. */
    void showSelectorPopup(String title, String[] options, int selected,
                           java.util.function.IntConsumer onPick) {
        android.app.Dialog d = new android.app.Dialog(this);
        LinearLayout box = col();
        box.setBackground(grad(th.card, th.card2, 26, th.line));
        box.setElevation(dp(16));
        box.setPadding(dp(16), dp(14), dp(16), dp(12));
        box.addView(tv(title, 17, th.text, true, Gravity.START));
        EditText search = null;
        if (options.length > 8) {
            search = new EditText(this);
            search.setHint(L("খুঁজুন — উদাহরণ: Mars", "Search — example: Mars"));
            search.setTextColor(th.text); search.setHintTextColor(th.muted);
            search.setBackground(grad(th.card2, th.card, 999, th.line));
            search.setPadding(dp(16), dp(6), dp(16), dp(6)); search.setSingleLine(true);
            LinearLayout.LayoutParams sp2 = lp(-1, dp(48)); sp2.topMargin = dp(10);
            box.addView(search, sp2);
        }
        ScrollView sv = new ScrollView(this);
        LinearLayout list = col(); sv.addView(list);
        float scrHdp = getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density;
        int listH = (int) Math.min(Math.min(420, 64 + options.length * 58),
                Math.max(150, scrHdp * 0.62f - (options.length > 8 ? 70 : 20)));
        box.addView(sv, lp(-1, dp(listH)));
        Runnable[] fill = new Runnable[1]; final boolean[] firstFill = {true};
        final EditText sRef = search;
        fill[0] = () -> {
            list.removeAllViews();
            String q = sRef == null ? "" : sRef.getText().toString();
            View selView = null;
            for (int i = 0; i < options.length; i++) {
                String sub = "";
                for (int pi = 0; pi < ExtraTools.PLANET_NAMES.length; pi++)
                    if (ExtraTools.PLANET_NAMES[pi].equals(options[i]))
                        sub = L("অভিকর্ষ ", "Gravity ") + ExtraTools.PLANET_G[pi] + " m/s²";
                if (!q.isEmpty() && !SearchEngine.matches(q, options[i] + " " + sub)) continue;
                final int idx = i; boolean sel = i == selected;
                LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
                r.setBackground(ripple(grad(sel ? th.eq1 : th.card2, sel ? th.eq2 : th.card, 16,
                        sel ? 0 : th.line), 16));
                r.setPadding(dp(10), dp(7), dp(12), dp(7));
                for (String pn : ExtraTools.PLANET_NAMES)
                    if (pn.equals(options[i]))
                        r.addView(Icons.make(this, Icons.keyForPlanet(pn), 40, th.dark), lp(dp(40), dp(40)));
                LinearLayout texts = col(); texts.setPadding(dp(10), 0, 0, 0);
                TextView nameTv = tv(options[i], 15, sel ? th.eqText : th.text, sel, Gravity.START);
                nameTv.setSingleLine(true);
                nameTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                nameTv.setPadding(0, dp(1), 0, 0);
                texts.addView(nameTv);
                if (!sub.isEmpty()) {
                    TextView subTv = tv(sub, 11, sel ? th.eqText : th.muted, false, Gravity.START);
                    subTv.setSingleLine(true); subTv.setPadding(0, 0, 0, dp(1));
                    texts.addView(subTv);
                }
                r.addView(texts, lpw(1));
                if (sel) { r.addView(tv("✓", 18, th.eqText, true, Gravity.CENTER)); selView = r; }
                r.setContentDescription(options[i] + (sel ? " selected" : ""));
                r.setOnClickListener(v -> { d.dismiss(); onPick.accept(idx); });
                pressFx(r);
                LinearLayout.LayoutParams rp = lp(-1, -2); rp.setMargins(0, dp(3), 0, dp(3));
                list.addView(r, rp);
            }
            if (list.getChildCount() == 0)
                list.addView(tv(L("কিছু পাওয়া যায়নি", "Nothing found"), 13, th.muted, false, Gravity.CENTER));
            if (selView != null && firstFill[0]) { final View svv = selView;
                sv.post(() -> sv.scrollTo(0, Math.max(0, svv.getTop() - dp(8)))); }
            firstFill[0] = false;
        };
        fill[0].run();
        if (search != null) search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int e) {}
            public void onTextChanged(CharSequence a, int b, int c, int e) { fill[0].run(); }
            public void afterTextChanged(Editable e) {}
        });
        d.setContentView(box);
        d.setCanceledOnTouchOutside(true);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            d.getWindow().setDimAmount(0.62f);
            d.getWindow().setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.92),
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
            if (!reducedMotion())
                d.getWindow().setWindowAnimations(android.R.style.Animation_Dialog);
        }
        d.show();
    }
    static String trimNum(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15)
            return String.valueOf((long) v);
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
    double num(EditText e){
        // Strict: 1d / 1f / 0x10 / NaN pasted text is rejected.
        return CalcEngine.parseStrict(e.getText().toString());
    }
    double numOptional(EditText e,double fallback){
        if(e.getText().toString().trim().isEmpty())return fallback;
        return num(e);
    }
    /** Money inputs are capped so results can never overflow. */
    double moneyIn(EditText e,String name){
        double v=num(e);
        if(Math.abs(v)>1e15)throw new CalcEngine.CalcException(name+" is too large");
        return v;
    }
    double reqPos(double v,String name){
        if(!(v>0))throw new CalcEngine.CalcException(name+" must be greater than 0");
        return v;
    }
    double reqNonNeg(double v,String name){
        if(v<0)throw new CalcEngine.CalcException(name+" cannot be negative");
        return v;
    }
    double reqRange(double v,double lo,double hi,String name){
        if(v<lo||v>hi)throw new CalcEngine.CalcException(
            name+" must be "+trimNum(lo)+"-"+trimNum(hi));
        return v;
    }
    long reqInt(double v,double lo,double hi,String name){
        if(v!=Math.rint(v)||v<lo||v>hi)throw new CalcEngine.CalcException(
            name+" must be a whole number "+trimNum(lo)+"-"+trimNum(hi));
        return (long)v;
    }
    double parseRate(EditText e,String which){
        String s=e.getText().toString().trim();
        double v;
        try{v=Double.parseDouble(s);}
        catch(Exception ex){throw new CalcEngine.CalcException(which+" rate is invalid");}
        if(!(v>0)||Double.isInfinite(v))
            throw new CalcEngine.CalcException(which+" rate must be greater than 0");
        return v;
    }
    /** "10:30 pm" / "22:30" / "6 am" -> minutes since midnight. */
    int parseClock(String raw){
        String t=ExtraTools.banglaDigitsToAscii(raw.trim().toLowerCase(java.util.Locale.US));
        boolean pm=t.contains("pm"),am=t.contains("am");
        t=t.replace("pm","").replace("am","").trim();
        String[] parts=t.split(":");
        try{
            int h=Integer.parseInt(parts[0].trim());
            int m=parts.length>1?Integer.parseInt(parts[1].trim()):0;
            if((pm||am)&&(h<1||h>12))throw new Exception();
            if(pm&&h<12)h+=12;
            if(am&&h==12)h=0;
            if(h<0||h>23||m<0||m>59)throw new Exception();
            return h*60+m;
        }catch(Exception e){
            throw new CalcEngine.CalcException("সময় লিখুন যেমন 10:30 pm");
        }
    }
    // ---------- Age result formatting (Bangla / English) ----------
    String ageNum(long v, boolean grouped) {
        Lang.setMode(langMode);
        return grouped ? Lang.fmtNum((double) v, 0) : Lang.num(v);
    }
    String ageUnit(long v, String bn, String enSing, String enPlur) {
        return ageNum(v, false) + " " + L(bn, v == 1 ? enSing : enPlur);
    }
    String ageSpan(long y, long mo, long d, long h, long mi, long s) {
        return ageUnit(y, "বছর", "year", "years") + ", "
                + ageUnit(mo, "মাস", "month", "months") + ", "
                + ageUnit(d, "দিন", "day", "days") + ", "
                + ageUnit(h, "ঘণ্টা", "hour", "hours") + ", "
                + ageUnit(mi, "মিনিট", "minute", "minutes") + ", "
                + ageUnit(s, "সেকেন্ড", "second", "seconds");
    }
    String ageDateTime(java.time.LocalDateTime dt) {
        String[] bnMon = {"জানুয়ারি","ফেব্রুয়ারি","মার্চ","এপ্রিল","মে","জুন",
                "জুলাই","আগস্ট","সেপ্টেম্বর","অক্টোবর","নভেম্বর","ডিসেম্বর"};
        String[] enMon = {"January","February","March","April","May","June",
                "July","August","September","October","November","December"};
        int h = dt.getHour();
        int h12 = h % 12; if (h12 == 0) h12 = 12;
        String time = String.format(Locale.US, "%d:%02d:%02d",
                h12, dt.getMinute(), dt.getSecond());
        if (isBn()) {
            String part = h >= 4 && h < 12 ? "সকাল"
                    : h >= 12 && h < 16 ? "দুপুর"
                    : h >= 16 && h < 19 ? "বিকেল" : "রাত";
            Lang.setMode(langMode);
            return Lang.num(dt.getDayOfMonth()) + " " + bnMon[dt.getMonthValue() - 1]
                    + " " + Lang.num(dt.getYear()) + ", " + part + " " + Lang.num(time);
        }
        return dt.getDayOfMonth() + " " + enMon[dt.getMonthValue() - 1]
                + " " + dt.getYear() + ", " + time + (h < 12 ? " am" : " pm");
    }
    String computeTool(Tool t,EditText[] in,EditText rateFromEdit,EditText rateToEdit){
        switch(t.id){
            case "emi":{double p=reqPos(num(in[0]),"Loan amount");
                double r=reqRange(num(in[1]),0,100,"Interest %");
                long m=reqInt(num(in[2]),1,600,"Months");
                double e=CalcEngine.emi(p,r,m);
                double rounded=Math.round(e*100.0)/100.0;
                StringBuilder sb=new StringBuilder();
                java.util.List<double[]> sched=ExtraTools.emiSchedule(p,r,(int)m);
                java.math.BigDecimal[] totals=ExtraTools.emiScheduleTotals(sched);
                sb.append("Monthly EMI: ").append(fmt2(rounded))
                  .append("\nTotal payment: ").append(fmt2(totals[0].doubleValue()))
                  .append("\nTotal interest: ").append(fmt2(totals[1].doubleValue()))
                  .append("\n\nমাস অনুযায়ী schedule:");
                int showSched=Math.min(sched.size(),60);
                for(int si=0;si<showSched;si++){double[] row=sched.get(si);
                    sb.append("\nMonth ").append((long)row[0])
                      .append(": pay ").append(fmt2(row[1]))
                      .append(" | interest ").append(fmt2(row[2]))
                      .append(" | principal ").append(fmt2(row[3]))
                      .append(" | balance ").append(fmt2(row[4]));
                }
                if(sched.size()>showSched)sb.append("\n… আরো ")
                    .append(sched.size()-showSched).append(" মাসের schedule (মোট ")
                    .append(sched.size()).append(" মাস)");
                return sb.toString();}
            case "sinterest":{double p=reqNonNeg(num(in[0]),"Principal");
                double i=CalcEngine.simpleInterest(p,
                    reqRange(num(in[1]),0,100,"Rate %"),
                    reqRange(num(in[2]),0,100,"Years"));
                return "Interest: "+fmt2(i)+"\nTotal: "+fmt2(p+i);}
            case "cinterest":{double p=reqNonNeg(num(in[0]),"Principal");
                double a=CalcEngine.compoundAmount(p,
                    reqRange(num(in[1]),0,100,"Rate %"),
                    reqRange(num(in[2]),0,100,"Years"),
                    reqInt(num(in[3]),1,365,"Times per year"));
                return "Final amount: "+fmt2(a)+"\nInterest earned: "+fmt2(a-p);}
            case "discount":{double d=reqRange(num(in[1]),0,100,"Discount %");
                String r="";
                if(!in[0].getText().toString().trim().isEmpty()){
                    double p=reqNonNeg(num(in[0]),"Price");
                    r="You pay: "+fmt2(CalcEngine.discountFinalPaisa(p,d).doubleValue())
                        +"\nYou save: "+fmt2(CalcEngine.discountSavedPaisa(p,d).doubleValue());
                }
                if(in.length>2&&!in[2].getText().toString().trim().isEmpty()){
                    double fin=reqNonNeg(num(in[2]),"Final price");
                    double orig=ExtraTools.discountOriginal(fin,d);
                    if(!r.isEmpty())r+="\n";
                    r+="Original price was: "+fmt2(orig)
                        +"\nDiscount amount: "+fmt2(orig-fin);
                }
                if(r.isEmpty())throw new CalcEngine.CalcException("Give price or final price");
                return r;}
            case "profit":{double c=reqPos(num(in[0]),"Cost price");
                double sell=reqNonNeg(num(in[1]),"Selling price");
                return (sell==c?"No profit, no loss: ":(sell>c?"Profit: ":"Loss: "))+fmt2(Math.abs(sell-c))
                    +"\nPercentage: "+fmt2(CalcEngine.profitPct(c,sell))+"%";}
            case "zakat":{double[] z=ExtraTools.zakatDetailedWithNisab(
                    numOptional(in[0],0),numOptional(in[1],0),numOptional(in[2],0),
                    numOptional(in[3],0),numOptional(in[4],0),numOptional(in[5],0),
                    in.length>6?numOptional(in[6],0):0,
                    in.length>7?numOptional(in[7],0):0);
                return "মোট যাকাতযোগ্য সম্পদ: "+fmt2(z[0])+" টাকা"
                    +"\nNisab: "+fmt2(z[1])+" টাকা"
                    +"\n"+(z[2]>0?"যাকাত (2.5%): "+fmt2(z[2])+" টাকা"
                        :"সম্পদ nisab-এর নিচে — এই পরিমাণে যাকাত ফরজ নয়।");}
            case "tax":{double a=reqNonNeg(num(in[0]),"Amount");
                double pc=reqRange(num(in[1]),0,100,"Tax %");
                return "With tax added: "+fmt2(CalcEngine.vatAdd(a,pc))
                    +"\nTax part: "+fmt2(CalcEngine.vatAdd(a,pc)-a)
                    +"\nIf tax already included, before tax: "+fmt2(CalcEngine.vatRemove(a,pc));}
            case "currency":{double a=reqNonNeg(moneyIn(in[0],"Amount"),"Amount");
                // BOTH rates validated before anything is saved/used.
                double rf=parseRate(rateFromEdit,"From");
                double rt=currSel[0]==currSel[1]?rf:parseRate(rateToEdit,"To");
                currencyRates[currSel[0]]=rf;
                currencyRates[currSel[1]]=rt;
                double out=CalcEngine.convertCurrency(a,currSel[0],currSel[1],currencyRates);
                String outS=(out!=0&&Math.abs(out)<0.01)
                    ?CalcEngine.format(java.math.BigDecimal.valueOf(out)):fmt2(out);
                return fmt2(a)+" "+CalcEngine.CURRENCIES[currSel[0]]+" = "+outS
                    +" "+CalcEngine.CURRENCIES[currSel[1]]
                    +"\n(offline approximate rate)";}
            case "split":{double b=reqNonNeg(num(in[0]),"Bill amount");
                double tip=reqRange(num(in[1]),0,1000,"Tip %");
                long people=reqInt(num(in[2]),1,10000,"People");
                double total=b*(1+tip/100);
                long totalPaisa=Math.round(total*100);
                long base=totalPaisa/people; long remP=totalPaisa%people;
                String per=remP==0?fmt2(base/100.0)
                    :remP+" জন "+fmt2((base+1)/100.0)+", "+(people-remP)+" জন "+fmt2(base/100.0);
                return "Total with tip: "+fmt2(totalPaisa/100.0)+"\nPer person: "+per;}
            case "bmi":{double b=CalcEngine.bmi(
                    reqRange(num(in[0]),0.1,1000,"Weight (kg)"),
                    reqRange(num(in[1]),30,300,"Height (cm)"));
                return "BMI: "+fmt2(b)+"\nCategory: "+CalcEngine.bmiCategory(b);}
            case "bmr":{double b=CalcEngine.bmr(male,
                    reqRange(num(in[0]),0.1,1000,"Weight (kg)"),
                    reqRange(num(in[1]),30,300,"Height (cm)"),
                    reqInt(num(in[2]),1,120,"Age"));
                return "BMR: "+fmt2(b)+" kcal/day"
                    +"\nSedentary: "+fmt2(b*1.2)+" kcal/day"
                    +"\nLight activity: "+fmt2(b*1.375)+" kcal/day"
                    +"\nModerate activity: "+fmt2(b*1.55)+" kcal/day"
                    +"\nActive: "+fmt2(b*1.725)+" kcal/day"
                    +"\nAthlete: "+fmt2(b*1.9)+" kcal/day";}
            case "age":{int y=(int)reqInt(num(in[0]),1000,2100,"Birth year");
                int mo=(int)reqInt(num(in[1]),1,12,"Birth month");
                int d=(int)reqInt(num(in[2]),1,31,"Birth day");
                java.time.LocalDate birthDate;
                try{birthDate=java.time.LocalDate.of(y,mo,d);}
                catch(Exception ex){throw new CalcEngine.CalcException(
                        L("এই তারিখটা নেই — দিন/মাস ঠিক করুন",
                                "That date does not exist"));}
                String timeRaw=in.length>3?in[3].getText().toString().trim():"";
                boolean hasTime=!timeRaw.isEmpty();
                int birthSec=hasTime?ExtraTools.parseClockSeconds(timeRaw):0;
                java.time.LocalDateTime birthDt=birthDate.atTime(
                        birthSec/3600,(birthSec%3600)/60,birthSec%60);
                java.time.LocalDateTime nowDt=java.time.LocalDateTime.now().withNano(0);
                if(birthDt.isAfter(nowDt))throw new CalcEngine.CalcException(
                        L("জন্মতারিখ/সময় ভবিষ্যতে আছে",
                                "Birth date/time is in the future"));
                long[] ad=ExtraTools.ageExact(birthDt,nowDt);
                java.time.LocalDateTime nextB=
                        ExtraTools.nextBirthdayDateTime(birthDt,nowDt);
                long cd=ad[10];
                long cdD=cd/86400, cdH=(cd%86400)/3600,
                        cdM=(cd%3600)/60, cdS=cd%60;
                boolean birthdayToday=ExtraTools.birthdayInYear(
                        birthDate,nowDt.getYear()).equals(nowDt.toLocalDate());
                StringBuilder sb=new StringBuilder();
                sb.append(L("বয়স: ","Age: "))
                  .append(ageSpan(ad[0],ad[1],ad[2],ad[3],ad[4],ad[5]));
                if(birthdayToday)
                    sb.append("\n").append(L("🎂 আজই জন্মদিন! শুভ জন্মদিন!",
                            "🎂 Today is the birthday! Happy birthday!"));
                sb.append("\n").append(L("মোট দিন: ","Total days: "))
                  .append(ageNum(ad[6],true));
                sb.append("\n").append(L("মোট ঘণ্টা: ","Total hours: "))
                  .append(ageNum(ad[7],true));
                sb.append("\n").append(L("মোট মিনিট: ","Total minutes: "))
                  .append(ageNum(ad[8],true));
                sb.append("\n").append(L("মোট সেকেন্ড: ","Total seconds: "))
                  .append(ageNum(ad[9],true));
                sb.append("\n").append(L("পরের জন্মদিন: ","Next birthday: "))
                  .append(ageDateTime(nextB))
                  .append(L(" ("," ("))
                  .append(ageUnit(ad[11],"বছর পূর্ণ হবে","year old","years old"))
                  .append(")");
                sb.append("\n").append(L("জন্মদিন বাকি: ","Birthday in: "))
                  .append(ageUnit(cdD,"দিন","day","days")).append(", ")
                  .append(ageUnit(cdH,"ঘণ্টা","hour","hours")).append(", ")
                  .append(ageUnit(cdM,"মিনিট","minute","minutes")).append(", ")
                  .append(ageUnit(cdS,"সেকেন্ড","second","seconds"));
                if(hasTime)
                    sb.append("\n").append(L("জন্মের সময়: ","Birth time: "))
                      .append(ageDateTime(birthDt));
                else
                    sb.append("\nNote: ").append(L(
                            "জন্মের সময় দেওয়া হয়নি — দিনের শুরু (রাত ১২:০০:০০) ধরে হিসাব করা হয়েছে। সঠিক সময় দিলে সেকেন্ড পর্যন্ত একদম সঠিক হবে।",
                            "No birth time given — start of day (12:00:00 am) is assumed. Add the exact birth time for age exact to the second."));
                sb.append("\n").append(L("Live: প্রতি সেকেন্ডে নিজে থেকে হালনাগাদ হচ্ছে",
                        "Live: updating by itself every second"));
                return sb.toString();}
            case "percent":{double pc=num(in[0]),of=num(in[1]);
                String r=fmt2(pc)+"% of "+fmt2(of)+" = "+fmt2(CalcEngine.percentageOf(pc,of))
                    +"\n"+fmt2(of)+" + "+fmt2(pc)+"% = "+fmt2(of+CalcEngine.percentageOf(pc,of))
                    +"\n"+fmt2(of)+" − "+fmt2(pc)+"% = "+fmt2(of-CalcEngine.percentageOf(pc,of));
                if(!in[2].getText().toString().trim().isEmpty()){
                    double nv=num(in[2]);
                    r+="\nPercent change "+fmt2(of)+" → "+fmt2(nv)+": "
                        +fmt2(CalcEngine.percentChange(of,nv))+"%";
                }
                return r;}
            case "average":{String str=in[0].getText().toString().trim();
                if(str.isEmpty())throw new CalcEngine.CalcException("Please write numbers");
                if(str.endsWith(",")||str.startsWith(",")||str.contains(",,"))
                    throw new CalcEngine.CalcException("Remove the extra comma");
                String[] parts=str.split("[,\\s]+");
                if(parts.length>1000)throw new CalcEngine.CalcException("Too many numbers (max 1000)");
                java.math.BigDecimal sum=java.math.BigDecimal.ZERO;
                double mn=Double.MAX_VALUE,mx=-Double.MAX_VALUE;
                for(String part:parts){
                    double v=CalcEngine.parseStrict(part);
                    sum=sum.add(java.math.BigDecimal.valueOf(v));
                    mn=Math.min(mn,v);mx=Math.max(mx,v);
                }
                java.math.BigDecimal avg=sum.divide(
                    java.math.BigDecimal.valueOf(parts.length),CalcEngine.MC);
                return "Count: "+parts.length
                    +"\nSum: "+CalcEngine.format(sum)
                    +"\nAverage: "+CalcEngine.format(avg)
                    +"\nSmallest: "+fmt2(mn)+"\nLargest: "+fmt2(mx);}
            case "ratio":{long[] f=CalcEngine.simplifyDecimalRatio(
                    in[0].getText().toString(),in[1].getText().toString());
                return in[0].getText().toString().trim()+" : "
                    +in[1].getText().toString().trim()
                    +"  =  "+f[0]+" : "+f[1];}
            case "gcdlcm":{long a=reqInt(num(in[0]),-1000000000000L,1000000000000L,"First number");
                long b=reqInt(num(in[1]),-1000000000000L,1000000000000L,"Second number");
                if(a==0&&b==0)throw new CalcEngine.CalcException("Both numbers cannot be zero");
                return "GCD: "+CalcEngine.gcd(a,b)+"\nLCM: "+CalcEngine.lcm(a,b);}
            case "prime":{long n=reqInt(num(in[0]),-999999999999999L,999999999999999L,"Number");
                if(n<2)return n+" is not a prime number";
                return n+(CalcEngine.isPrime(n)?" is a prime number ✅":" is not a prime number");}
            case "fraction":{long[] f=CalcEngine.simplifyDecimalRatio(
                    in[0].getText().toString(),in[1].getText().toString());
                return in[0].getText().toString().trim()+"/"
                    +in[1].getText().toString().trim()
                    +" = "+f[0]+"/"+f[1]
                    +"\nDecimal: "+CalcEngine.format(
                        java.math.BigDecimal.valueOf(f[0]).divide(
                            java.math.BigDecimal.valueOf(f[1]),CalcEngine.MC));}
            case "power":{double base=num(in[0]),pw=num(in[1]);
                if(base==0&&pw<0)throw new CalcEngine.CalcException("0 cannot have a negative power");
                if(base<0&&pw!=Math.rint(pw))
                    throw new CalcEngine.CalcException("Negative base needs a whole-number power");
                java.math.BigDecimal res=CalcEngine.powerExact(base,pw);
                String sq=base<0?"√ of negative is not real"
                    :"√"+trimNum(base)+" = "+CalcEngine.format(
                        java.math.BigDecimal.valueOf(base).sqrt(CalcEngine.MC));
                return trimNum(base)+" ^ "+trimNum(pw)+" = "
                    +CalcEngine.format(res)+"\n"+sq;}
            case "factorial":{double n=num(in[0]);
                if(n>170)throw new CalcEngine.CalcException("Number must be 170 or less");
                if(n<0&&n==Math.rint(n))
                    throw new CalcEngine.CalcException("Factorial of a negative whole number is undefined");
                String fr=trimNum(n)+"! = "+CalcEngine.format(
                    CalcEngine.factorial(java.math.BigDecimal.valueOf(n)));
                if(n!=Math.rint(n))fr+="\n(Decimal factorial uses the gamma function: n! = Γ(n+1).)";
                return fr;}
            case "land":{double v=reqNonNeg(num(in[0]),"Value");
                int from=sel(t.id,0);
                double[] all=ExtraTools.landConvert(v,from);
                StringBuilder sb=new StringBuilder();
                sb.append(trimNum(v)).append(" ").append(ExtraTools.LAND_UNITS[from]).append(" =");
                for(int i=0;i<all.length;i++){
                    if(i==from)continue;
                    sb.append("\n").append(ExtraTools.LAND_UNITS[i]).append(": ")
                      .append(CalcEngine.format(java.math.BigDecimal.valueOf(all[i])));
                }
                return sb.toString();}
            case "gold":{double v=reqNonNeg(num(in[0]),"Weight");
                int from=sel(t.id,0);
                double grams=ExtraTools.goldGrams(v,from);
                double[] bd=ExtraTools.goldBreakdown(grams);
                int karat=sel(t.id,1);
                String karatName=ExtraTools.KARAT[karat].replace(" (খাঁটি)","");
                double pure=ExtraTools.karatPureGrams(grams,karat);
                Lang.setMode(langMode);
                StringBuilder r=new StringBuilder();
                r.append(trimNum(v)).append(" ").append(ExtraTools.GOLD_UNITS[from])
                 .append(" = ")
                 .append(CalcEngine.format(java.math.BigDecimal.valueOf(grams)))
                 .append(" gram");
                r.append("\n= ").append(trimNum(bd[0])).append(" ভরি ")
                 .append(trimNum(bd[1])).append(" আনা ")
                 .append(CalcEngine.format(java.math.BigDecimal.valueOf(bd[2])))
                 .append(" রতি");
                r.append("\n").append(karatName)
                 .append(L(" — খাঁটি সোনা ≈ "," — pure gold ≈ "))
                 .append(CalcEngine.format(java.math.BigDecimal.valueOf(pure)))
                 .append(" gram");
                double manual=numOptional(in[1],0);
                if(manual<0)throw new CalcEngine.CalcException(
                        L("সোনার দাম ঋণাত্মক হতে পারবে না",
                                "Gold price cannot be negative"));
                if(manual>0){
                    // Manual override: price per vori for the
                    // SELECTED karat, as jewellers quote it.
                    appendGoldKaratTable(r,
                        ExtraTools.goldManualAllKarats(grams,karat,manual),karat);
                    r.append("\n").append(L("দামের ধরন: নিজের বসানো দাম (বাছাই করা karat অনুযায়ী বাকিগুলো আনুপাতিক) — live দাম ব্যবহার হয়নি",
                            "Price type: your entered price (other karats scaled proportionally) — live price not used"));
                }else{
                    double oz=Double.longBitsToDouble(sp.getLong("gold_oz_bits",0));
                    long gt=sp.getLong("gold_time",0);
                    long fiatAt=sp.getLong("fiat_at",0);
                    double usdBdt=0;
                    try{java.math.BigDecimal fr=fiatRate("BDT");
                        if(fr!=null)usdBdt=fr.doubleValue();}
                    catch(Exception ignored){}
                    if(oz>0&&usdBdt>0){
                        double[][] gp=ExtraTools.goldPriceAllKarats(grams,oz,usdBdt);
                        long nowMs=System.currentTimeMillis();
                        boolean fiatCached=fiatAt>0;
                        boolean live=gt>0&&nowMs-gt<=65L*60*1000
                                &&fiatCached&&nowMs-fiatAt<=6L*3600*1000;
                        appendGoldKaratTable(r,gp,karat);
                        r.append("\n").append(live
                                ?L("দামের ধরন: Live দাম","Price type: Live price")
                                :L("দামের ধরন: Save করা দাম (live নয়)",
                                        "Price type: Saved price (not live)"));
                        long upd=gt>0?gt:fiatAt;
                        r.append("\nNote: ").append(updatedLine(upd))
                         .append(" • Source: Gold-API.com + ExchangeRate-API");
                        if(!fiatCached)
                            r.append("\nNote: ").append(L(
                                    "USD rate save করা নেই — আনুমানিক rate ধরা হয়েছে, Refresh চাপলে live rate আসবে।",
                                    "No saved USD rate — an approximate rate is used; tap Refresh for the live rate."));
                    }else{
                        r.append("\nNote: ").append(L(
                                "Live দাম এখনো আনা হয়নি — উপরে Refresh চাপুন, অথবা নিজের দাম প্রতি ভরি বসান।",
                                "Live price not fetched yet — tap Refresh above, or enter your price per ভরি."));
                    }
                }
                r.append("\nNote: ").append(L(
                        "মজুরি (making charge) ও VAT ধরা নেই; বাংলাদেশের জুয়েলারি দাম আলাদা হতে পারে।",
                        "Making charge and VAT are not included; Bangladesh jeweller prices may differ."));
                return r.toString();}
            case "electricity":{double units=reqNonNeg(num(in[0]),"Units");
                double rate=numOptional(in[1],0);
                double fixed=numOptional(in[2],0);
                if(rate<0||fixed<0)throw new CalcEngine.CalcException("Rate/charge cannot be negative");
                double energy=rate>0?units*rate:ExtraTools.electricitySlabBill(units);
                double vat=(energy+fixed)*0.05;
                return "Units: "+trimNum(units)
                    +"\nEnergy charge (আনুমানিক): "+fmt2(energy)+" টাকা"
                    +(fixed>0?"\nFixed charge: "+fmt2(fixed)+" টাকা":"")
                    +"\nVAT 5%: "+fmt2(vat)+" টাকা"
                    +"\nEstimated total: "+fmt2(energy+fixed+vat)+" টাকা"
                    +"\n(আনুমানিক — official bill আলাদা হতে পারে)";}
            case "fuel":{double[] f=ExtraTools.fuelCost(
                    reqNonNeg(num(in[0]),"Distance"),
                    reqPos(num(in[1]),"Mileage"),
                    reqNonNeg(num(in[2]),"Fuel price"));
                return "Fuel needed: "+CalcEngine.format(java.math.BigDecimal.valueOf(f[0]))+" litre"
                    +"\nTotal cost: "+fmt2(f[1])+" টাকা";}
            case "salary":{double[] sal=ExtraTools.salary(
                    reqNonNeg(num(in[0]),"Monthly salary"),
                    reqRange(num(in[1]),0.5,31,"Working days"),
                    reqRange(num(in[2]),0.1,24,"Hours per day"),
                    numOptional(in[3],0),numOptional(in[4],0));
                double monthly=reqNonNeg(num(in[0]),"Monthly salary");
                return "Daily salary: "+fmt2(sal[0])+" টাকা"
                    +"\nHourly salary: "+fmt2(sal[1])+" টাকা"
                    +"\nWeekly salary: "+fmt2(monthly*12/52)+" টাকা"
                    +"\nYearly salary: "+fmt2(monthly*12)+" টাকা"
                    +"\nOvertime pay: "+fmt2(sal[2])+" টাকা"
                    +"\nTotal this month: "+fmt2(sal[3])+" টাকা";}
            case "marks":{double pct=ExtraTools.marksPercent(
                    reqNonNeg(num(in[0]),"Obtained marks"),
                    reqPos(num(in[1]),"Total marks"));
                return "Percentage: "+fmt2(pct)+"%"
                    +"\nGrade: "+ExtraTools.marksGrade(pct);}
            case "datecalc":{java.time.LocalDate a=ExtraTools.parseDate(in[0].getText().toString());
                java.time.LocalDate b=ExtraTools.parseDate(in[1].getText().toString());
                long[] d=ExtraTools.dateDiff(a,b);
                return "Difference: "+d[0]+" years, "+d[1]+" months, "+d[2]+" days"
                    +"\nTotal days: "+d[3]
                    +"\nTotal weeks: "+(d[3]/7)+" weeks "+(d[3]%7)+" days";}
            case "timecalc":{java.math.BigDecimal t1=ExtraTools.timeToSecondsDecimal(
                    reqNonNeg(num(in[0]),"Hours"),reqNonNeg(num(in[1]),"Minutes"),
                    reqNonNeg(num(in[2]),"Seconds"));
                java.math.BigDecimal t2=ExtraTools.timeToSecondsDecimal(
                    reqNonNeg(num(in[3]),"Hours"),reqNonNeg(num(in[4]),"Minutes"),
                    reqNonNeg(num(in[5]),"Seconds"));
                boolean add=sel(t.id,0)==0;
                java.math.BigDecimal res=add?t1.add(t2):t1.subtract(t2);
                return ExtraTools.formatDuration(t1)+(add?" + ":" − ")
                    +ExtraTools.formatDuration(t2)
                    +"\n= "+ExtraTools.formatDuration(res)
                    +"\nTotal seconds: "+CalcEngine.format(res);}
            case "words":{String raw=in[0].getText().toString().trim();
                return "বাংলা: "+ExtraTools.numberToWords(raw,true)
                    +"\nEnglish: "+ExtraTools.numberToWords(raw,false);}
            case "roman":{String raw=in[0].getText().toString().trim();
                if(raw.matches("[0-9০-৯]+")){
                    long n=Long.parseLong(ExtraTools.banglaDigitsToAscii(raw));
                    return n+" = "+ExtraTools.toRoman(n);
                }
                return raw.toUpperCase(java.util.Locale.US)+" = "+ExtraTools.fromRoman(raw);}
            case "construction":{double[] w=ExtraTools.wallEstimate(
                    reqPos(num(in[0]),"Wall length"),
                    reqPos(num(in[1]),"Wall height"),
                    reqPos(num(in[2]),"Wall thickness"));
                String r="Wall area: "+fmt2(w[3])+" sq ft"
                    +"\nBricks (5% বাড়তিসহ): "+trimNum(w[0])+" pcs"
                    +"\nCement: "+CalcEngine.format(java.math.BigDecimal.valueOf(w[1]))+" bag"
                    +"\nSand: "+CalcEngine.format(java.math.BigDecimal.valueOf(w[2]))+" cu ft";
                double bp=numOptional(in[3],0),cp=numOptional(in[4],0); if(bp<0||cp<0)throw new CalcEngine.CalcException("Price cannot be negative");
                if(bp>0)r+="\nBrick cost: "+fmt2(w[0]*bp)+" টাকা";
                if(cp>0)r+="\nCement cost: "+fmt2(Math.ceil(w[1])*cp)+" টাকা";
                return r+"\n(আনুমানিক হিসাব)";}
            case "unitprice":{double[] u=ExtraTools.unitPrice(
                    reqNonNeg(num(in[0]),"Price A"),reqPos(num(in[1]),"Quantity A"),
                    reqNonNeg(num(in[2]),"Price B"),reqPos(num(in[3]),"Quantity B"));
                String verdict=u[2]<0?"দুটোই সমান দাম"
                    :(u[2]==0?"A সস্তা ✅":"B সস্তা ✅")+" — "+fmt2(u[3])+"% সাশ্রয়";
                return "A প্রতি unit: "+fmt2(u[0])+" টাকা"
                    +"\nB প্রতি unit: "+fmt2(u[1])+" টাকা\n"+verdict;}
            case "data":{double v=reqNonNeg(num(in[0]),"Value");
                int from=sel(t.id,0),to=sel(t.id,1);
                String r=trimNum(v)+" "+ExtraTools.DATA_UNITS[from]+" = "
                    +CalcEngine.format(java.math.BigDecimal.valueOf(
                        ExtraTools.dataConvert(v,from,to)))
                    +" "+ExtraTools.DATA_UNITS[to];
                double speed=in.length>1?numOptional(in[1],0):0; if(speed<0)throw new CalcEngine.CalcException("Speed cannot be negative");
                if(speed>0){
                    double sizeMB=ExtraTools.dataConvert(v,from,3);
                    double sec=ExtraTools.downloadSeconds(sizeMB,speed);
                    r+="\nDownload time at "+trimNum(speed)+" Mbps: "
                        +ExtraTools.secondsToHms(Math.round(sec));
                }
                return r;}
            case "cooking":{double v=reqNonNeg(num(in[0]),"Amount");
                int from=sel(t.id,0),to=sel(t.id,1);
                return trimNum(v)+" "+ExtraTools.COOK_UNITS[from]+" = "
                    +CalcEngine.format(java.math.BigDecimal.valueOf(
                        ExtraTools.cookConvert(v,from,to)))
                    +" "+ExtraTools.COOK_UNITS[to];}
            case "water":{double litres=ExtraTools.waterLitres(
                    reqRange(num(in[0]),1,500,"Weight (kg)"),
                    reqRange(numOptional(in[1],0),0,1440,"Exercise minutes"));
                return "Daily water: "+CalcEngine.format(
                        java.math.BigDecimal.valueOf(litres))+" litre"
                    +"\n≈ "+trimNum(Math.ceil(litres*1000/250))+" glass (250 ml)";}
            case "birthday":{java.time.LocalDate birth=
                    ExtraTools.parseDate(in[0].getText().toString());
                java.time.LocalDate today=java.time.LocalDate.now();
                if(birth.isAfter(today))
                    throw new CalcEngine.CalcException("Birth date is in the future");
                long days=ExtraTools.daysToBirthday(birth,today);
                // Same anniversary arithmetic as Age Calculator,
                // so month-end/leap ages agree in both tools.
                long[] age=ExtraTools.ageExact(birth.atStartOfDay(),
                        today.atStartOfDay());
                return "Age: "+age[0]+" years, "+age[1]+" months, "+age[2]+" days"
                    +"\n"+(days==0?"🎂 আজই জন্মদিন! শুভ জন্মদিন!"
                        :"Next birthday in "+days+" days");}
            case "sleep":{String sleepT=in[0].getText().toString().trim();
                String wakeT=in[1].getText().toString().trim();
                if(sleepT.isEmpty()&&wakeT.isEmpty())
                    throw new CalcEngine.CalcException("ঘুমানো বা ওঠার যেকোনো একটা সময় দিন");
                StringBuilder sb=new StringBuilder();
                if(!sleepT.isEmpty()){
                    int start=parseClock(sleepT);
                    sb.append("ঘুমালে ওঠার ভালো সময় (90 মিনিট cycle):");
                    int[] wakes=ExtraTools.sleepWakeTimes(start,6);
                    for(int i=0;i<wakes.length;i++)
                        sb.append("\n").append(i+1).append(" cycle (")
                          .append(ExtraTools.formatElapsed((15+(i+1)*90)*60000L)
                                  .replaceAll("\\.\\d+$",""))
                          .append("): ").append(ExtraTools.clock12(wakes[i]));
                }
                if(!wakeT.isEmpty()){
                    if(sb.length()>0)sb.append("\n\n");
                    int wake=parseClock(wakeT);
                    sb.append("উঠতে চাইলে ঘুমানোর ভালো সময়:");
                    int[] beds=ExtraTools.sleepBedTimes(wake,6);
                    for(int i=0;i<beds.length;i++)
                        sb.append("\n").append(i+1).append(" cycle: ")
                          .append(ExtraTools.clock12(beds[i]));
                }
                return sb.toString();}
            case "planet":{double w=reqNonNeg(num(in[0]),"Weight");
                int fi=sel(t.id,0),ti=sel(t.id,1);
                java.math.BigDecimal r=ExtraTools.planetWeight(
                    java.math.BigDecimal.valueOf(w),fi,ti);
                return ExtraTools.PLANET_NAMES[fi]+"-এ "+trimNum(w)+" kg → "
                    +ExtraTools.PLANET_NAMES[ti]+"-এ ওজন ≈ "
                    +CalcEngine.format(r.setScale(2,java.math.RoundingMode.HALF_UP))+" kg"
                    +"\nGravity: "+ExtraTools.PLANET_NAMES[fi]+" "+ExtraTools.PLANET_G[fi]
                    +" m/s², "+ExtraTools.PLANET_NAMES[ti]+" "+ExtraTools.PLANET_G[ti]+" m/s²"
                    +"\nভর একই থাকে, শুধু ওজন বদলায়।";}
            case "shoe":{double v=reqPos(num(in[0]),"Value");
                boolean women=sel(t.id,0)==1;
                double cm=sel(t.id,1)==1?ExtraTools.shoeCmFromUk(v,women):v;
                double[] sh=ExtraTools.shoeFromCm(cm,women);
                return "Foot: "+fmt2(cm)+" cm"
                    +"\nUK size ≈ "+fmt2(sh[0])+"\nUS size ≈ "+fmt2(sh[1])
                    +"\nEU size ≈ "+fmt2(sh[2])+" (আনুমানিক)";}
            case "clothing":{double chest=reqPos(num(in[0]),"Chest");
                return "Chest "+trimNum(chest)+" inch ("+fmt2(chest*2.54)+" cm)"
                    +"\nSize: "+ExtraTools.clothingSize(chest)
                    +"\n(brand অনুযায়ী বদলাতে পারে)";}
            case "ring":{double c=reqPos(num(in[0]),"Circumference");
                double[] rg=ExtraTools.ringSizes(c);
                return "Diameter: "+fmt2(rg[0])+" mm"
                    +"\nUS ring size ≈ "+fmt2(rg[1])
                    +"\nEU ring size = "+fmt2(rg[2]);}
            case "screen":{double d=reqPos(num(in[0]),"Diagonal");
                double[][] ar={{16,9},{4,3},{21,9},{1,1}};
                int ai=sel(t.id,0);
                double[] sc=ExtraTools.screenSize(d,ar[ai][0],ar[ai][1]);
                return "Diagonal: "+trimNum(d)+" inch = "+fmt2(sc[2])+" cm"
                    +"\nWidth: "+fmt2(sc[0])+" cm ("+fmt2(sc[0]/2.54)+" inch)"
                    +"\nHeight: "+fmt2(sc[1])+" cm ("+fmt2(sc[1]/2.54)+" inch)";}
            case "energy":{double v=reqNonNeg(num(in[0]),"Value");
                int fi=sel(t.id,0),ti=sel(t.id,1);
                return trimNum(v)+" "+ExtraTools.ENERGY_UNITS[fi]+" = "
                    +CalcEngine.format(java.math.BigDecimal.valueOf(
                        ExtraTools.energyConvert(v,fi,ti)))
                    +" "+ExtraTools.ENERGY_UNITS[ti];}
            case "pressure":{double v=num(in[0]);
                int fi=sel(t.id,0),ti=sel(t.id,1);
                return trimNum(v)+" "+ExtraTools.PRESSURE_UNITS[fi]+" = "
                    +CalcEngine.format(java.math.BigDecimal.valueOf(
                        ExtraTools.pressureConvert(v,fi,ti)))
                    +" "+ExtraTools.PRESSURE_UNITS[ti];}
            case "thunder":{double sec=reqNonNeg(num(in[0]),"Seconds");
                double km=ExtraTools.thunderKm(sec);
                return "বজ্র প্রায় "+fmt2(km)+" km দূরে ("
                    +fmt2(km/1.609344)+" mile)\n(আনুমানিক — শব্দ 343 m/s ধরা)";}
            case "quake":{double m1=num(in[0]),m2=num(in[1]);
                double ratio=ExtraTools.quakeEnergyRatio(m1,m2);
                if(ratio>=1)return "Magnitude "+trimNum(m2)+" ভূমিকম্প Magnitude "+trimNum(m1)
                    +"-এর চেয়ে প্রায় "+CalcEngine.format(
                        java.math.BigDecimal.valueOf(ratio))+" গুণ বেশি শক্তি ছাড়ে।";
                return "Magnitude "+trimNum(m2)+" ভূমিকম্প Magnitude "+trimNum(m1)
                    +"-এর চেয়ে কম শক্তি ছাড়ে — প্রায় "+CalcEngine.format(
                        java.math.BigDecimal.valueOf(1.0/ratio))+" ভাগের ১ ভাগ।";}
            case "petage":{double y=reqNonNeg(num(in[0]),"Age");
                boolean cat=sel(t.id,0)==1;
                double h=cat?ExtraTools.catHumanAge(y):ExtraTools.dogHumanAge(y);
                return (cat?"বিড়াল":"কুকুর")+" "+trimNum(y)+" বছর ≈ মানুষের "
                    +fmt2(h)+" বছর (আনুমানিক)";}
            case "planetage":{double y=reqNonNeg(num(in[0]),"Age");
                int pi=sel(t.id,0);
                return "পৃথিবীতে "+trimNum(y)+" বছর = "+ExtraTools.PLANET_NAMES[pi]
                    +"-এ "+fmt2(ExtraTools.planetAge(y,pi))+" বছর"
                    +"\n("+ExtraTools.PLANET_NAMES[pi]+"-এর 1 বছর = "
                    +ExtraTools.PLANET_YEAR[pi]+" পৃথিবী-বছর)";}
            case "steps":{double[] st=ExtraTools.stepsCalc(
                    reqNonNeg(num(in[0]),"Steps"),
                    reqPos(num(in[1]),"Stride"),
                    reqPos(num(in[2]),"Weight"));
                return "Distance: "+fmt2(st[0])+" km"
                    +"\nCalories ≈ "+fmt2(st[1])+" kcal (আনুমানিক)";}
            case "speedtime":{double kmh=reqNonNeg(num(in[0]),"Speed");
                double dist=numOptional(in[1],0);
                String r=trimNum(kmh)+" km/h = "+fmt2(ExtraTools.kmhToMph(kmh))+" mph";
                if(dist>0){if(kmh<=0)throw new CalcEngine.CalcException("Speed must be above 0");
                    double hrs=ExtraTools.travelHours(dist,kmh);
                    long mins=Math.round(hrs*60);
                    r+="\n"+trimNum(dist)+" km যেতে সময় ≈ "+(mins/60)+" ঘণ্টা "
                        +(mins%60)+" মিনিট";}
                return r;}
            default:
                if(t.id.startsWith("conv")){
                    int cat=Integer.parseInt(t.id.substring(4));
                    double v=num(in[0]);
                    int from=convSel[cat][0],to=convSel[cat][1];
                    double out=CalcEngine.convertUnit(cat,v,from,to);
                    return trimNum(v)+" "+CalcEngine.UNITS[cat][from]+" = "
                        +CalcEngine.format(java.math.BigDecimal.valueOf(out))
                        +" "+CalcEngine.UNITS[cat][to];
                }
                throw new CalcEngine.CalcException("Unknown tool");
        }
    }


    // ---------- special tool pages (GPA / Tape / Voice / Stopwatch) ----------
    void specialHeader(Tool t) {
        int[] cc = catColors(t.cat);
        Button back = pillBtn("←  Back to " + previousPageLabel(), th.card, th.card2, th.text, 13, 999);
        back.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        back.setOnClickListener(v -> goBack());
        content.addView(back, lp(-1, dp(compact() ? 40 : 46)));
        LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackground(grad(cc[0], cc[1], 26, 0));
        head.setElevation(dp(8));
        head.setPadding(dp(16), dp(compact() ? 10 : 16), dp(16), dp(compact() ? 10 : 16));
        LinearLayout.LayoutParams hp = lp(-1, -2); hp.topMargin = dp(12);
        head.setLayoutParams(hp);
        View icon = Icons.make(this, Icons.keyForTool(t.id), compact() ? 50 : 62, th.dark);
        icon.setElevation(dp(4));
        icon.setContentDescription(t.name + " icon");
        head.addView(icon, lp(dp(compact() ? 50 : 62), dp(compact() ? 50 : 62)));
        LinearLayout mid = col();
        TextView nm = tv(t.name, 19, 0xFFFFFFFF, true, Gravity.START);
        nm.setPadding(dp(14), 0, 0, 0); mid.addView(nm);
        TextView ct = tv(t.cat + " tool", 12, 0xE6FFFFFF, false, Gravity.START);
        ct.setPadding(dp(14), dp(2), 0, 0); mid.addView(ct);
        head.addView(mid, lpw(1));
        content.addView(head);
        LinearLayout.LayoutParams sRsp = lp(-1, dp(44));
        sRsp.topMargin = dp(8);
        content.addView(resetToolBtn(t), sRsp);
        if (t.id.equals("voice") || t.id.equals("stopwatch") || t.id.equals("liveprices"))
            content.addView(lastLine(lastUsedLine(t.id)));
        if (t.note != null && !t.note.isEmpty()) {
            LinearLayout note = row(); note.setGravity(Gravity.CENTER_VERTICAL);
            note.setBackground(grad(th.card, th.card2, 18, th.line));
            note.setPadding(dp(12), dp(8), dp(12), dp(8));
            note.addView(tv("💡", 15, th.accent, false, Gravity.CENTER));
            note.addView(tv(t.note, 12, th.muted, false, Gravity.START), lpw(1));
            LinearLayout.LayoutParams np = lp(-1, -2); np.topMargin = dp(10);
            content.addView(note, np);
        }
    }
    LinearLayout resultCardView(String label) {
        LinearLayout rc = col();
        rc.setBackground(grad(th.disp1, th.disp2, 26, 0xFFD9A62E));
        rc.setElevation(dp(8));
        rc.setPadding(dp(18), dp(14), dp(18), dp(14));
        LinearLayout.LayoutParams p = lp(-1, -2); p.topMargin = dp(14);
        rc.setLayoutParams(p);
        TextView l = tv(label, 11, th.dispMuted, true, Gravity.START);
        l.setLetterSpacing(0.2f); l.setPadding(0, 0, 0, dp(4));
        rc.addView(l);
        return rc;
    }
    void renderSpecialTool(Tool t) {
        specialHeader(t);
        switch (t.id) {
            case "gpa": renderGpa(); break;
            case "tape": renderTape(); break;
            case "voice": renderVoice(); break;
            case "stopwatch": renderStopwatch(); break;
            case "bazar": renderBazar(); break;
            case "currency": renderAnyConverter(); break;
            case "liveprices": renderLivePrices(); break;
        }
    }

    // ----- GPA with add/remove subject rows -----
    void renderGpa() {
        String raw = sp.getString("gpa_rows", "");
        java.util.List<String[]> rows = new ArrayList<>();
        if (!raw.isEmpty()) for (String line : raw.split("\n")) {
            String[] parts = line.split(",", -1);
            if (parts.length >= 3) rows.add(new String[]{parts[0], parts[1], parts[2]});
            else rows.add(new String[]{"", parts.length > 0 ? parts[0] : "",
                    parts.length > 1 ? parts[1] : ""});
        }
        if (rows.isEmpty()) for (int i = 0; i < 4; i++) rows.add(new String[]{"", "", ""});
        LinearLayout form = card();
        LinearLayout.LayoutParams fp = lp(-1, -2); fp.topMargin = dp(12);
        form.setLayoutParams(fp);
        LinearLayout headRow = row();
        headRow.addView(tv(L("Subject-এর নাম", "Subject name"), 12, th.muted, true, Gravity.START), lpw(2));
        headRow.addView(tv("Grade point", 12, th.muted, true, Gravity.START), lpw(1));
        headRow.addView(tv("Credit", 12, th.muted, true, Gravity.START), lpw(1));
        headRow.addView(tv("", 12, th.muted, true, Gravity.CENTER), lp(dp(48), -2));
        form.addView(headRow);
        final EditText[][] edits = new EditText[rows.size()][3];
        final Runnable[] gpaAutoRef = new Runnable[1];
        Runnable saveRows = () -> {
            StringBuilder sb = new StringBuilder();
            for (EditText[] pair : edits) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(pair[0].getText().toString().trim().replace(",", " ")).append(',')
                  .append(pair[1].getText().toString().trim()).append(',')
                  .append(pair[2].getText().toString().trim());
            }
            sp.edit().putString("gpa_rows", sb.toString()).apply(); flushPrefsSoon();
            if (gpaAutoRef[0] != null) {
                handler.removeCallbacksAndMessages("autocalc");
                handler.postDelayed(gpaAutoRef[0], "autocalc", 200);
            }
        };
        for (int i = 0; i < rows.size(); i++) {
            final int idx = i;
            LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
            EditText subj = toolInput(ex(L("বাংলা", "Bangla")), true);
            subj.setSingleLine(true); subj.setText(rows.get(i)[0]);
            EditText point = toolInput(ex("4.00"), false);
            point.setText(rows.get(i)[1]);
            EditText credit = toolInput(ex("3"), false);
            credit.setText(rows.get(i)[2]);
            edits[i][0] = subj; edits[i][1] = point; edits[i][2] = credit;
            preserveOnType(subj, saveRows);
            preserveOnType(point, saveRows); preserveOnType(credit, saveRows);
            LinearLayout.LayoutParams p0 = lpw(2); p0.height = dp(52);
            p0.setMargins(0, dp(5), dp(5), dp(5));
            LinearLayout.LayoutParams p1 = lpw(1); p1.height = dp(52);
            p1.setMargins(dp(5), dp(5), dp(5), dp(5));
            LinearLayout.LayoutParams p2 = lpw(1); p2.height = dp(52);
            p2.setMargins(dp(5), dp(5), dp(5), dp(5));
            r.addView(subj, p0); r.addView(point, p1); r.addView(credit, p2);
            Button del = circleBtn("🗑", th.danger1, th.danger2, 0xFFFFFFFF, 14);
            del.setContentDescription("Remove subject " + (idx + 1));
            del.setOnClickListener(v -> {
                saveRows.run();
                String cur = sp.getString("gpa_rows", "");
                java.util.List<String> lines = new ArrayList<>(Arrays.asList(cur.split("\n")));
                if (idx < lines.size()) lines.remove(idx);
                sp.edit().putString("gpa_rows", String.join("\n", lines)).apply();
                renderKeepScroll();
            });
            r.addView(del, lp(dp(48), dp(48)));
            form.addView(r);
        }
        content.addView(form);
        Button add = pillBtn("➕  Add subject", th.card, th.card2, th.text, 14, 999);
        add.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        add.setOnClickListener(v -> {
            saveRows.run();
            String cur = sp.getString("gpa_rows", "");
            sp.edit().putString("gpa_rows", cur.isEmpty() ? ",," : cur + "\n,,").apply();
            renderKeepScroll();
        });
        LinearLayout.LayoutParams ap = lp(-1, dp(50)); ap.topMargin = dp(10);
        content.addView(add, ap);
        Button calc = pillBtn("✦  Calculate CGPA", th.eq1, th.eq2, th.eqText, 17, 999);
        calc.setElevation(dp(8));
        LinearLayout.LayoutParams cp = lp(-1, dp(58)); cp.topMargin = dp(12);
        content.addView(calc, cp);
        LinearLayout rc = resultCardView("✦  RESULT");
        TextView result = tv(toolResults.getOrDefault("gpa", "Subject-এর point আর credit বসিয়ে Calculate চাপুন।"),
                16, th.dispText, false, Gravity.START);
        result.setPadding(0, 0, 0, 0);
        rc.addView(result);
        rc.addView(tinyLastUsed("gpa"));
        content.addView(rc);
        final boolean[] gpaOk = {false};
        gpaAutoRef[0] = () -> {
            boolean any = false;
            for (EditText[] pair : edits)
                if (!pair[1].getText().toString().trim().isEmpty()
                        || !pair[2].getText().toString().trim().isEmpty()) any = true;
            if (!any) return;
            try {
                java.util.List<Double> pts = new ArrayList<>(), crs = new ArrayList<>();
                for (EditText[] pair : edits) {
                    String ps = pair[1].getText().toString().trim();
                    String cs = pair[2].getText().toString().trim();
                    if (ps.isEmpty() && cs.isEmpty()) continue;
                    pts.add(CalcEngine.parseStrict(ps));
                    crs.add(CalcEngine.parseStrict(cs));
                }
                double[] pp = new double[pts.size()], cc2 = new double[crs.size()];
                double totalCr = 0;
                for (int i = 0; i < pp.length; i++) { pp[i] = pts.get(i); cc2[i] = crs.get(i); totalCr += cc2[i]; }
                double g = ExtraTools.cgpa(pp, cc2);
                String out = "CGPA: " + fmt2(g) + "  (" + ExtraTools.gpaGrade(g) + ")"
                        + "\nSubjects: " + pp.length
                        + "\nTotal credit: " + trimNum(totalCr);
                result.setText(out); toolResults.put("gpa", out); gpaOk[0] = true;
                saveState();
            } catch (Exception e) {
                gpaOk[0] = false;
                String prev = toolResults.get("gpa");
                result.setText(isRealResult(prev) ? prev + "\n"
                        + L("input ঠিকমতো বসালেই result নিজে থেকে বদলাবে।",
                                "Fix the input and the result updates by itself.")
                        : L("Subject-এর point আর credit বসালেই result আসবে।",
                                "Enter point and credit — the result appears by itself."));
            }
        };
        gpaAutoRef[0].run();
        calc.setOnClickListener(v -> {
            gpaAutoRef[0].run();
            if (gpaOk[0]) {
                markUsed("gpa");
                String ge = "GPA / CGPA: " + toolResults.get("gpa").replace("\n", " | ");
                java.util.List<String> gh = historyList();
                if (gh.isEmpty() || !histEntryText(gh.get(0)).equals(ge)) addHistory(ge);
                saveState();
            }
        });
    }

    // ----- Calculation tape -----
    java.util.List<String> tapeList() {
        String raw = sp.getString("tape", "");
        java.util.List<String> o = new ArrayList<>();
        if (!raw.isEmpty()) o.addAll(Arrays.asList(raw.split("\n")));
        return o;
    }
    void addTape(String entry) {
        java.util.List<String> list = tapeList();
        list.add(entry);
        while (list.size() > 500) { list.remove(0); toast(L("Tape পূর্ণ — সবচেয়ে পুরোনোটা মোছা হয়েছে", "Tape full — oldest entry removed")); }
        sp.edit().putString("tape", String.join("\n", list)).apply();
    }
    java.math.BigDecimal tapeTotal(java.util.List<String> list) {
        java.util.List<String> exprs = new ArrayList<>();
        for (String e : list) {
            int eq = e.lastIndexOf(" = ");
            if (eq > 0) exprs.add(e.substring(0, eq));
        }
        try {
            return CalcEngine.tapeTotalExpressions(
                    exprs.toArray(new String[0]), ans);
        } catch (Exception ex) {
            java.math.BigDecimal total = java.math.BigDecimal.ZERO;
            for (String e : list) {
                String r = CalcEngine.reusableResult(e);
                if (r != null) try { total = total.add(new java.math.BigDecimal(r)); }
                    catch (Exception ignored) {}
            }
            return total;
        }
    }
    int tapeShown = 100;
    void renderTape() {
        java.util.List<String> list = tapeList();
        LinearLayout rc = resultCardView("🧾  TAPE TOTAL");
        TextView total = tv(list.isEmpty() ? "Tape খালি — Home-এ হিসাব করলেই এখানে যোগ হবে।"
                : "মোট: " + CalcEngine.format(tapeTotal(list))
                        + "   (" + list.size() + "টা হিসাব)",
                17, th.dispText, true, Gravity.START);
        total.setPadding(0, 0, 0, 0);
        rc.addView(total);
        rc.addView(tinyLastUsed("tape"));
        content.addView(rc);
        LinearLayout actions = row();
        Button addCur = pillBtn("➕  বর্তমান হিসাব যোগ", th.eq1, th.eq2, th.eqText, 13, 999);
        addCur.setOnClickListener(v -> {
            if (expr.trim().isEmpty()) { toast("Home-এ আগে হিসাব লিখুন"); return; }
            try {
                String res = CalcEngine.format(CalcEngine.eval(expr, ans));
                addTape(expr + " = " + res);
                toast("Tape-এ যোগ হয়েছে ✓");
                renderKeepScroll();
            } catch (Exception e) { toast("হিসাবটা ঠিক নেই"); }
        });
        Button copyB = pillBtn("📋  Copy", th.card, th.card2, th.text, 13, 999);
        copyB.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        copyB.setOnClickListener(v -> {
            if (list.isEmpty()) { toast("Tape খালি"); return; }
            copy(tapeText(list));
        });
        Button shareB = pillBtn("↗  Share", th.op1, th.op2, th.opText, 13, 999);
        shareB.setOnClickListener(v -> {
            if (list.isEmpty()) { toast("Tape খালি"); return; }
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, tapeText(list));
            try { startActivity(Intent.createChooser(i, "Share tape")); }
            catch (Exception e) { toast("No app found to share"); }
        });
        LinearLayout.LayoutParams a1 = lpw(2); a1.height = dp(50);
        a1.setMargins(0, dp(12), dp(5), 0);
        LinearLayout.LayoutParams a2 = lpw(1); a2.height = dp(50);
        a2.setMargins(dp(5), dp(12), dp(5), 0);
        LinearLayout.LayoutParams a3 = lpw(1); a3.height = dp(50);
        a3.setMargins(dp(5), dp(12), 0, 0);
        actions.addView(addCur, a1); actions.addView(copyB, a2); actions.addView(shareB, a3);
        content.addView(actions);
        for (int i = Math.max(0, list.size() - tapeShown); i < list.size(); i++) {
            LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(ripple(grad(th.card, th.card2, 20, th.line), 20));
            r.setElevation(dp(3));
            r.setPadding(dp(12), dp(10), dp(12), dp(10));
            TextView num = tv(String.valueOf(i + 1), 12, th.eqText, true, Gravity.CENTER);
            num.setBackground(ovalGrad(th.eq1, th.eq2, 0));
            num.setPadding(0, dp(7), 0, dp(7));
            r.addView(num, lp(dp(36), dp(36)));
            TextView entry = tv(list.get(i), 14, th.text, false, Gravity.START);
            entry.setPadding(dp(10), 0, 0, 0);
            r.addView(entry, lpw(1));
            final int idx = i;
            Button del = circleBtn("🗑", th.danger1, th.danger2, 0xFFFFFFFF, 13);
            del.setContentDescription("Delete tape entry " + (idx + 1));
            del.setOnClickListener(v -> {
                java.util.List<String> cur = tapeList();
                if (idx < cur.size()) cur.remove(idx);
                sp.edit().putString("tape", String.join("\n", cur)).apply();
                renderKeepScroll();
            });
            r.addView(del, lp(dp(48), dp(48)));
            LinearLayout.LayoutParams p = lp(-1, -2);
            p.setMargins(0, dp(4), 0, dp(4));
            content.addView(r, p);
        }
        if (list.size() > tapeShown) {
            Button older = pillBtn(L("আগের হিসাব দেখুন (আরো ", "Show older (")
                    + (list.size() - tapeShown) + ")", th.card, th.card2, th.text, 13, 999);
            older.setOnClickListener(v -> { tapeShown += 100; renderKeepScroll(); });
            LinearLayout.LayoutParams op = lp(-1, dp(48)); op.topMargin = dp(8);
            content.addView(older, op);
        }
        if (!list.isEmpty()) {
            Button clear = pillBtn("🗑  Clear tape", th.danger1, th.danger2, 0xFFFFFFFF, 13, 999);
            clear.setOnClickListener(v -> {
                AlertDialog d = new AlertDialog.Builder(this)
                        .setTitle("Clear tape?")
                        .setMessage("Tape-এর সব হিসাব মুছে যাবে।")
                        .setPositiveButton("Yes, clear", (dd, w) -> {
                            sp.edit().remove("tape").apply(); renderKeepScroll(); })
                        .setNegativeButton("No", null).create();
                d.show(); styleDialog(d);
            });
            LinearLayout.LayoutParams clp = lp(-1, dp(50));
            clp.setMargins(0, dp(12), 0, dp(10));
            content.addView(clear, clp);
        }
    }
    String tapeText(java.util.List<String> list) {
        StringBuilder sb = new StringBuilder("🧾 Calculation Tape\n");
        for (int i = 0; i < list.size(); i++)
            sb.append(i + 1).append(". ").append(list.get(i)).append('\n');
        sb.append("মোট: ").append(
                CalcEngine.format(tapeTotal(list)));
        return sb.toString();
    }

    // ----- Voice calculation -----
    void renderVoice() {
        LinearLayout card = card();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams cp = lp(-1, -2); cp.topMargin = dp(12);
        card.setLayoutParams(cp);
        Button mic = circleBtn("🎤", th.eq1, th.eq2, th.eqText, 34);
        mic.setBackground(keyFace(th.eq1, th.eq2, 999));
        mic.setElevation(dp(9));
        mic.setContentDescription("Speak calculation");
        mic.setOnClickListener(v -> startVoice());
        card.addView(mic, lp(dp(96), dp(96)));
        TextView hint = tv("বোতাম চেপে বলুন — যেমন “পাঁচ যোগ তিন” বা “five times six”",
                14, th.text, true, Gravity.CENTER);
        hint.setPadding(0, dp(12), 0, 0);
        card.addView(hint);
        card.addView(tv("যোগ • বিয়োগ • গুণ • ভাগ • শতাংশ • দশমিক — বাংলা সংখ্যাও চলবে (১২ ভাগ ৩)",
                12, th.muted, false, Gravity.CENTER));
        content.addView(card);
        LinearLayout form = card();
        LinearLayout.LayoutParams fp = lp(-1, -2); fp.topMargin = dp(12);
        form.setLayoutParams(fp);
        form.addView(tv("অথবা লিখে দিন (voice না চললে)", 12, th.muted, true, Gravity.START));
        EditText manual = toolInput(ex(L("পাঁচ যোগ তিন", "five plus three")), true);
        manual.setText(sp.getString("voice_manual", ""));
        preserveOnType(manual, () -> {
            sp.edit().putString("voice_manual", manual.getText().toString()).apply();
            flushPrefsSoon();
        });
        form.addView(manual, lp(-1, dp(56)));
        Button go = pillBtn("✦  হিসাব বসাও", th.eq1, th.eq2, th.eqText, 15, 999);
        go.setOnClickListener(v -> applyVoiceText(manual.getText().toString()));
        LinearLayout.LayoutParams gp = lp(-1, dp(54)); gp.topMargin = dp(10);
        form.addView(go, gp);
        content.addView(form);
        content.addView(tv("Voice recognition ফোনের নিজের system দিয়ে হয় — কোনো কোনো ফোনে internet লাগতে পারে, আর বাংলা না বুঝলে English-এ বললেও চলবে।",
                11, th.muted, false, Gravity.CENTER));
    }
    void startVoice() {
        Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, isBn() ? "bn-BD" : "en-US");
        i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                "হিসাব বলুন — যেমন পাঁচ যোগ তিন");
        try { startActivityForResult(i, REQ_VOICE); }
        catch (Exception e) {
            toast("এই ফোনে voice recognition নেই — নিচে লিখে দিন");
        }
    }
    void applyVoiceText(String spoken) {
        try {
            String parsed = ExtraTools.parseVoice(spoken);
            AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(L("হিসাবটা ঠিক আছে?", "Is this calculation right?"))
                .setMessage(spoken.trim() + "\n→  " + parsed)
                .setPositiveButton(L("হ্যাঁ, বসাও", "Yes, use it"), (dd, w) -> {
                    expr = parsed; justEvaluated = false; saveState(); markUsed("voice");
                    showPage("home"); })
                .setNegativeButton(L("না", "No"), null).create();
            d.show(); styleDialog(d);
        } catch (Exception e) {
            toast(e.getMessage() == null ? "বুঝতে পারিনি, আবার বলুন" : e.getMessage());
        }
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE && resultCode == RESULT_OK && data != null) {
            java.util.List<String> heard = data.getStringArrayListExtra(
                    android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (heard != null && !heard.isEmpty()) applyVoiceText(heard.get(0));
            else toast("কিছু শোনা যায়নি, আবার চেষ্টা করুন");
        } else if (requestCode == 78) {
            java.util.List<String> heard = resultCode == RESULT_OK && data != null
                    ? data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS) : null;
            if (heard != null && !heard.isEmpty()) {
                toolSearch = heard.get(0); toolCatFilter = null; focusToolSearch = true;
                if (page.equals("tools")) renderKeepScroll(); else showPage("tools");
            } else toast(L("কিছু শোনা যায়নি, আবার চেষ্টা করুন", "Nothing heard, try again"));
        } else if (requestCode == REQ_VOICE) {
            toast(L("Voice বাতিল হয়েছে", "Voice cancelled"));
        }
    }

    // ----- Stopwatch & Timer -----
    long swElapsed() {
        return swAccum + (swRunning ? System.currentTimeMillis() - swStartAt : 0);
    }
    void applyKeepScreenOn() {
        if (keepScreenOn && (swRunning || timerRunning))
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else
            getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    void startTicker() {
        handler.removeCallbacks(tickRunnable);
        handler.post(tickRunnable);
    }
    void tick() {
        if (page.equals("tool:stopwatch")) {
            if (swDisplay != null) swDisplay.setText(ExtraTools.formatElapsed(swElapsed()));
            if (timerRing != null && timerDisplay != null) {
                long left = timerPaused ? timerPausedLeft
                        : timerRunning ? ExtraTools.timerRemaining(timerEndAt, System.currentTimeMillis()) : 0;
                timerRing.centre = ExtraTools.formatElapsed(left > 0 ? ((left + 999) / 1000) * 1000 : 0).replaceAll("\\.\\d+$", "");
                timerRing.fraction = timerTotalMs > 0 ? (float) left / timerTotalMs : 1f;
                timerRing.invalidate();
                timerDisplay.setText(timerRunning ? "Timer চলছে…"
                        : timerPaused ? "Timer থামানো আছে" : "Timer বন্ধ");
            }
        }
        if (timerRunning && System.currentTimeMillis() >= timerEndAt) {
            timerRunning = false; timerPaused = false;
            cancelTimerAlarm(); saveState(); applyKeepScreenOn();
            timerFinished();
            if (page.equals("tool:stopwatch")) renderKeepScroll();
        }
        if (swRunning || timerRunning)
            handler.postDelayed(tickRunnable, page.equals("tool:stopwatch") ? 31 : 500);
    }
    void timerFinished() {
        try {
            android.media.ToneGenerator tg = new android.media.ToneGenerator(
                    android.media.AudioManager.STREAM_ALARM, 100);
            tg.startTone(android.media.ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 1500);
            handler.postDelayed(tg::release, 2000);
        } catch (Exception ignored) {}
        try {
            android.os.Vibrator vib = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(
                    android.os.VibrationEffect.createWaveform(
                            new long[]{0, 400, 200, 400, 200, 600}, -1));
        } catch (Exception ignored) {}
        if (inForeground) toast("⏰ Timer শেষ!");
        else TimerReceiver.notifyTimerDone(this);
    }
    void scheduleTimerAlarm() { TimerReceiver.schedule(this, timerEndAt); }
    void cancelTimerAlarm() { TimerReceiver.cancel(this); }
    void startTimer(long ms) {
        if (ms <= 0) { toast("সময় বসান"); return; }
        if (timerRunning || timerPaused) {
            AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(L("চলমান timer বদলাবেন?", "Replace running timer?"))
                .setMessage(L("আগের timer বন্ধ হয়ে নতুনটা শুরু হবে।",
                        "The current timer will stop and the new one will start."))
                .setPositiveButton(L("হ্যাঁ, নতুন শুরু", "Yes, start new"), (dd, w) -> {
                    timerRunning = false; timerPaused = false; startTimer(ms); })
                .setNegativeButton(L("না", "No"), null).create();
            d.show(); styleDialog(d); return;
        }
        if (!TimerReceiver.canScheduleExact(this))
            toast(L("ঠিক সময়ে alarm-এর জন্য Settings-এ Alarms & reminders চালু করুন",
                    "Allow Alarms & reminders in Settings for an exact timer"));
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 3);
        timerTotalMs = ms;
        timerEndAt = System.currentTimeMillis() + ms;
        timerRunning = true; timerPaused = false; timerPausedLeft = 0;
        saveState(); scheduleTimerAlarm(); startTicker(); applyKeepScreenOn();
        renderKeepScroll();
    }
    void renderStopwatch() {
        // --- stopwatch card ---
        content.addView(sectionTitle("⏱️  Stopwatch"));
        LinearLayout swCard = card(); swCard.setGravity(Gravity.CENTER_HORIZONTAL);
        swDisplay = tv(ExtraTools.formatElapsed(swElapsed()), 44, th.text, true, Gravity.CENTER);
        swDisplay.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        swDisplay.setPadding(0, dp(8), 0, dp(4));
        swCard.addView(swDisplay);
        LinearLayout swBtns = row();
        Button startPause = pillBtn(swRunning ? "⏸  Pause" : (swAccum > 0 ? "▶  Resume" : "▶  Start"),
                th.eq1, th.eq2, th.eqText, 15, 999);
        startPause.setOnClickListener(v -> {
            if (swRunning) { swAccum = swElapsed(); swRunning = false; }
            else { swStartAt = System.currentTimeMillis(); swRunning = true; startTicker(); }
            saveState(); applyKeepScreenOn(); renderKeepScroll();
        });
        Button lap = pillBtn("🏁  Lap", th.op1, th.op2, th.opText, 15, 999);
        lap.setOnClickListener(v -> {
            if (!swRunning) { toast(L("Lap নিতে Stopwatch চলমান থাকতে হবে", "Stopwatch must be running for a lap")); return; }
            if (!swLaps.isEmpty() && swLaps.get(swLaps.size() - 1) == swElapsed()) return;
            swLaps.add(swElapsed()); markUsed("stopwatch"); saveState(); renderKeepScroll();
        });
        Button reset = pillBtn("↺  Reset", th.card, th.card2, th.text, 15, 999);
        reset.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        reset.setOnClickListener(v -> {
            AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(L("Stopwatch reset?", "Reset stopwatch?"))
                .setMessage(L("সময় আর lap মুছে যাবে।", "Time and laps will be cleared."))
                .setPositiveButton(L("হ্যাঁ", "Yes"), (dd, w) -> {
                    swRunning = false; swAccum = 0; swStartAt = 0; swLaps.clear();
                    saveState(); applyKeepScreenOn(); renderKeepScroll(); })
                .setNegativeButton(L("না", "No"), null).create();
            d.show(); styleDialog(d);
        });
        LinearLayout.LayoutParams sb1 = lpw(1); sb1.height = dp(54);
        sb1.setMargins(0, dp(8), dp(5), dp(4));
        LinearLayout.LayoutParams sb2 = lpw(1); sb2.height = dp(54);
        sb2.setMargins(dp(5), dp(8), dp(5), dp(4));
        LinearLayout.LayoutParams sb3 = lpw(1); sb3.height = dp(54);
        sb3.setMargins(dp(5), dp(8), 0, dp(4));
        swBtns.addView(startPause, sb1); swBtns.addView(lap, sb2); swBtns.addView(reset, sb3);
        swCard.addView(swBtns);
        content.addView(swCard);
        // lap list
        if (!swLaps.isEmpty()) {
            long[] cum = new long[swLaps.size()];
            for (int i = 0; i < cum.length; i++) cum[i] = swLaps.get(i);
            long[] durs = ExtraTools.lapDurations(cum);
            int fastest = ExtraTools.fastestLap(durs);
            int slowest = ExtraTools.slowestLap(durs);
            swLapBox = col();
            for (int i = swLaps.size() - 1; i >= Math.max(0, swLaps.size() - 100); i--) {
                LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
                boolean isFast = i == fastest, isSlow = i == slowest && slowest != fastest;
                r.setBackground(grad(isFast ? 0xFF14532D : isSlow ? 0xFF5C1F1F : th.card,
                        isFast ? 0xFF0C3524 : isSlow ? 0xFF3D1414 : th.card2, 18, th.line));
                r.setPadding(dp(12), dp(9), dp(12), dp(9));
                TextView no = tv("Lap " + (i + 1), 13,
                        (isFast || isSlow) ? 0xFFFFF8E7 : th.text, true, Gravity.START);
                no.setPadding(0, 0, 0, 0);
                r.addView(no, lpw(1));
                if (isFast) r.addView(chip("⚡ Fastest", 0xFF2ECC71, 0xFF0E7A45, 0xFFFFFFFF));
                if (isSlow) r.addView(chip("🐢 Slowest", 0xFFF26D6D, 0xFFD93A3A, 0xFFFFFFFF));
                TextView times = tv(ExtraTools.formatElapsed(durs[i])
                        + "  •  মোট " + ExtraTools.formatElapsed(cum[i]), 13,
                        (isFast || isSlow) ? 0xFFFFF8E7 : th.muted, false, Gravity.END);
                times.setPadding(dp(8), 0, 0, 0);
                r.addView(times);
                LinearLayout.LayoutParams p = lp(-1, -2);
                p.setMargins(0, dp(3), 0, dp(3));
                swLapBox.addView(r, p);
            }
            content.addView(swLapBox);
            LinearLayout lapActions = row();
            Button copyLaps = pillBtn("📋  Copy laps", th.card, th.card2, th.text, 13, 999);
            copyLaps.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
            copyLaps.setOnClickListener(v -> copy(lapText()));
            Button shareLaps = pillBtn("↗  Share laps", th.op1, th.op2, th.opText, 13, 999);
            shareLaps.setOnClickListener(v -> {
                Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, lapText());
                try { startActivity(Intent.createChooser(i, "Share laps")); }
                catch (Exception e) { toast("No app found to share"); }
            });
            LinearLayout.LayoutParams la1 = lpw(1); la1.height = dp(50);
            la1.setMargins(0, dp(10), dp(5), 0);
            LinearLayout.LayoutParams la2 = lpw(1); la2.height = dp(50);
            la2.setMargins(dp(5), dp(10), 0, 0);
            lapActions.addView(copyLaps, la1); lapActions.addView(shareLaps, la2);
            content.addView(lapActions);
        }
        // --- timer card ---
        content.addView(sectionTitle("⏰  Timer"));
        LinearLayout tCard = card(); tCard.setGravity(Gravity.CENTER_HORIZONTAL);
        timerRing = new ProgressRing();
        long leftNow = timerPaused ? timerPausedLeft
                : timerRunning ? ExtraTools.timerRemaining(timerEndAt, System.currentTimeMillis()) : 0;
        timerRing.centre = ExtraTools.formatElapsed(leftNow > 0 ? ((leftNow + 999) / 1000) * 1000 : 0).replaceAll("\\.\\d+$", "");
        timerRing.fraction = timerTotalMs > 0 ? (float) leftNow / timerTotalMs : 1f;
        tCard.addView(timerRing, lp(dp(190), dp(190)));
        timerDisplay = tv(timerRunning ? "Timer চলছে…"
                : timerPaused ? "Timer থামানো আছে" : "Timer বন্ধ",
                13, th.muted, true, Gravity.CENTER);
        tCard.addView(timerDisplay);
        // preset chips
        LinearLayout presets = row();
        int[] presetMin = {1, 5, 10, 15, 30};
        for (int m : presetMin) {
            Button b = pillBtn(m + " min", th.card2, th.card, th.text, 13, 999);
            b.setBackground(ripple(grad(th.card2, th.card, 999, th.line), 999));
            final int mins = m;
            b.setOnClickListener(v -> startTimer(mins * 60000L));
            LinearLayout.LayoutParams p = lpw(1); p.height = dp(46);
            p.setMargins(dp(3), dp(10), dp(3), dp(4));
            presets.addView(b, p);
        }
        tCard.addView(presets);
        // custom h/m/s
        LinearLayout custom = row(); custom.setGravity(Gravity.CENTER_VERTICAL);
        EditText thIn = toolInput(ex("1"), false);
        EditText tmIn = toolInput(ex("30"), false);
        EditText tsIn = toolInput(ex("0"), false);
        thIn.setText(sp.getString("timer_h", ""));
        tmIn.setText(sp.getString("timer_m", ""));
        tsIn.setText(sp.getString("timer_s", ""));
        preserveOnType(thIn, () -> { sp.edit().putString("timer_h", thIn.getText().toString()).apply(); flushPrefsSoon(); });
        preserveOnType(tmIn, () -> { sp.edit().putString("timer_m", tmIn.getText().toString()).apply(); flushPrefsSoon(); });
        preserveOnType(tsIn, () -> { sp.edit().putString("timer_s", tsIn.getText().toString()).apply(); flushPrefsSoon(); });
        LinearLayout.LayoutParams c1 = lpw(1); c1.height = dp(52);
        c1.setMargins(0, dp(6), dp(5), dp(4));
        LinearLayout.LayoutParams c2 = lpw(1); c2.height = dp(52);
        c2.setMargins(dp(5), dp(6), dp(5), dp(4));
        LinearLayout.LayoutParams c3 = lpw(1); c3.height = dp(52);
        c3.setMargins(dp(5), dp(6), 0, dp(4));
        custom.addView(thIn, c1); custom.addView(tmIn, c2); custom.addView(tsIn, c3);
        tCard.addView(custom);
        Button startCustom = pillBtn("▶  Custom timer শুরু", th.eq1, th.eq2, th.eqText, 15, 999);
        startCustom.setOnClickListener(v -> {
            try {
                long h = (long) numOptional(thIn, 0);
                long m = (long) numOptional(tmIn, 0);
                long sec = (long) numOptional(tsIn, 0);
                if (h < 0 || m < 0 || sec < 0) throw new CalcEngine.CalcException("সময় ঋণাত্মক হতে পারে না");
                startTimer((h * 3600 + m * 60 + sec) * 1000L);
            } catch (Exception e) {
                toast(e.getMessage() == null ? "সময় ঠিকমতো বসান" : e.getMessage());
            }
        });
        LinearLayout.LayoutParams scp = lp(-1, dp(54)); scp.topMargin = dp(8);
        tCard.addView(startCustom, scp);
        // running controls
        LinearLayout tBtns = row();
        Button pauseResume = pillBtn(timerPaused ? "▶  Resume" : "⏸  Pause",
                th.op1, th.op2, th.opText, 14, 999);
        pauseResume.setOnClickListener(v -> {
            if (timerRunning) {
                timerPausedLeft = ExtraTools.timerRemaining(
                        timerEndAt, System.currentTimeMillis());
                timerRunning = false; timerPaused = true;
                cancelTimerAlarm();
            } else if (timerPaused) {
                timerEndAt = System.currentTimeMillis() + timerPausedLeft;
                timerRunning = true; timerPaused = false;
                scheduleTimerAlarm(); startTicker();
            } else { toast("Timer চলছে না"); return; }
            saveState(); applyKeepScreenOn(); renderKeepScroll();
        });
        Button plusOne = pillBtn("➕ 1 min", th.card, th.card2, th.text, 14, 999);
        plusOne.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        plusOne.setOnClickListener(v -> {
            if (timerRunning) {
                timerEndAt += 60000; timerTotalMs += 60000;
                scheduleTimerAlarm();
            } else if (timerPaused) {
                timerPausedLeft += 60000; timerTotalMs += 60000;
            } else { toast("Timer চলছে না"); return; }
            saveState(); renderKeepScroll();
        });
        Button cancel = pillBtn("✕  Cancel", th.danger1, th.danger2, 0xFFFFFFFF, 14, 999);
        cancel.setOnClickListener(v -> {
            timerRunning = false; timerPaused = false;
            timerEndAt = 0; timerTotalMs = 0; timerPausedLeft = 0;
            cancelTimerAlarm(); saveState(); applyKeepScreenOn(); renderKeepScroll();
        });
        LinearLayout.LayoutParams tb1 = lpw(1); tb1.height = dp(52);
        tb1.setMargins(0, dp(10), dp(5), dp(4));
        LinearLayout.LayoutParams tb2 = lpw(1); tb2.height = dp(52);
        tb2.setMargins(dp(5), dp(10), dp(5), dp(4));
        LinearLayout.LayoutParams tb3 = lpw(1); tb3.height = dp(52);
        tb3.setMargins(dp(5), dp(10), 0, dp(4));
        tBtns.addView(pauseResume, tb1); tBtns.addView(plusOne, tb2); tBtns.addView(cancel, tb3);
        tCard.addView(tBtns);
        content.addView(tCard);
        // keep screen on toggle
        LinearLayout keepRow = row(); keepRow.setGravity(Gravity.CENTER_VERTICAL);
        keepRow.setBackground(ripple(grad(th.card, th.card2, 20, th.line), 20));
        keepRow.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView keepLabel = tv("🔆  চলার সময় screen জ্বলে থাকবে", 14, th.text, true, Gravity.START);
        keepLabel.setPadding(0, 0, 0, 0);
        keepRow.addView(keepLabel, lpw(1));
        keepRow.addView(chip(keepScreenOn ? "ON ●" : "○ OFF",
                keepScreenOn ? th.eq1 : th.card2, keepScreenOn ? th.eq2 : th.card,
                keepScreenOn ? th.eqText : th.muted));
        keepRow.setOnClickListener(v -> {
            keepScreenOn = !keepScreenOn; saveState();
            applyKeepScreenOn(); renderKeepScroll();
        });
        LinearLayout.LayoutParams kp = lp(-1, -2); kp.topMargin = dp(12);
        content.addView(keepRow, kp);
        content.addView(tv("Timer শেষ হলে শব্দ + vibration হবে, app পেছনে থাকলে notification-ও আসবে। Android-এর battery saving-এর কারণে background-এ কয়েক মুহূর্ত দেরি হতে পারে।",
                11, th.muted, false, Gravity.CENTER));
        if (swRunning || timerRunning) startTicker();
    }
    String lapText() {
        long[] cum = new long[swLaps.size()];
        for (int i = 0; i < cum.length; i++) cum[i] = swLaps.get(i);
        long[] durs = ExtraTools.lapDurations(cum);
        int fastest = ExtraTools.fastestLap(durs);
        int slowest = ExtraTools.slowestLap(durs);
        StringBuilder sb = new StringBuilder("⏱️ Stopwatch laps\n");
        for (int i = 0; i < cum.length; i++) {
            sb.append("Lap ").append(i + 1).append(": ")
              .append(ExtraTools.formatElapsed(durs[i]))
              .append(" (মোট ").append(ExtraTools.formatElapsed(cum[i])).append(')');
            if (i == fastest) sb.append(" ⚡ Fastest");
            if (i == slowest && slowest != fastest) sb.append(" 🐢 Slowest");
            sb.append('\n');
        }
        return sb.toString().trim();
    }

    // ----- Bazar list -----
    void renderBazar() {
        String raw = sp.getString("bazar_rows", "");
        java.util.List<String[]> rows = new ArrayList<>();
        if (!raw.isEmpty()) for (String line : raw.split("\n")) {
            String[] parts = line.split("\t", -1);
            rows.add(new String[]{parts.length > 0 ? parts[0] : "",
                    parts.length > 1 ? parts[1] : ""});
        }
        if (rows.isEmpty()) for (int i = 0; i < 5; i++) rows.add(new String[]{"", ""});
        LinearLayout form = card();
        LinearLayout.LayoutParams fp = lp(-1, -2); fp.topMargin = dp(12);
        form.setLayoutParams(fp);
        LinearLayout headRow = row();
        headRow.addView(tv("জিনিসের নাম", 12, th.muted, true, Gravity.START), lpw(2));
        headRow.addView(tv("দাম (টাকা)", 12, th.muted, true, Gravity.START), lpw(1));
        headRow.addView(tv("", 12, th.muted, true, Gravity.CENTER), lp(dp(48), -2));
        form.addView(headRow);
        final EditText[][] edits = new EditText[rows.size()][2];
        final Runnable[] bazarAutoRef = new Runnable[1];
        Runnable saveRows = () -> {
            StringBuilder sb = new StringBuilder();
            for (EditText[] pair : edits) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(pair[0].getText().toString().trim().replace("\t", " ").replace("\n", " ").replace("\r", " "))
                  .append('\t')
                  .append(pair[1].getText().toString().trim());
            }
            sp.edit().putString("bazar_rows", sb.toString()).apply(); flushPrefsSoon();
            if (bazarAutoRef[0] != null) {
                handler.removeCallbacksAndMessages("autocalc");
                handler.postDelayed(bazarAutoRef[0], "autocalc", 200);
            }
        };
        for (int i = 0; i < rows.size(); i++) {
            final int idx = i;
            LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
            EditText name = toolInput(ex(L("চাল", "Rice")), true);
            name.setText(rows.get(i)[0]);
            EditText price = toolInput(ex("650"), false);
            price.setText(rows.get(i)[1]);
            edits[i][0] = name; edits[i][1] = price;
            preserveOnType(name, saveRows); preserveOnType(price, saveRows);
            LinearLayout.LayoutParams p1 = lpw(2); p1.height = dp(52);
            p1.setMargins(0, dp(5), dp(5), dp(5));
            LinearLayout.LayoutParams p2 = lpw(1); p2.height = dp(52);
            p2.setMargins(dp(5), dp(5), dp(5), dp(5));
            r.addView(name, p1); r.addView(price, p2);
            Button del = circleBtn("🗑", th.danger1, th.danger2, 0xFFFFFFFF, 14);
            del.setContentDescription("Remove item " + (idx + 1));
            del.setOnClickListener(v -> {
                saveRows.run();
                String cur = sp.getString("bazar_rows", "");
                java.util.List<String> lines = new ArrayList<>(Arrays.asList(cur.split("\n")));
                if (idx < lines.size()) lines.remove(idx);
                sp.edit().putString("bazar_rows", String.join("\n", lines)).apply();
                renderKeepScroll();
            });
            r.addView(del, lp(dp(48), dp(48)));
            form.addView(r);
        }
        content.addView(form);
        Button add = pillBtn("➕  জিনিস যোগ করুন", th.card, th.card2, th.text, 14, 999);
        add.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        add.setOnClickListener(v -> {
            saveRows.run();
            String cur = sp.getString("bazar_rows", "");
            sp.edit().putString("bazar_rows", cur.isEmpty() ? "\t" : cur + "\n\t").apply();
            renderKeepScroll();
        });
        LinearLayout.LayoutParams ap = lp(-1, dp(50)); ap.topMargin = dp(10);
        content.addView(add, ap);
        LinearLayout paidCard = card();
        LinearLayout.LayoutParams pcp = lp(-1, -2); pcp.topMargin = dp(12);
        paidCard.setLayoutParams(pcp);
        paidCard.addView(tv("দোকানদারকে দেওয়া টাকা (টাকা)", 12, th.muted, true, Gravity.START));
        EditText paid = toolInput(ex("1000"), false);
        paid.setText(sp.getString("bazar_paid", ""));
        preserveOnType(paid, () -> {
            sp.edit().putString("bazar_paid", paid.getText().toString().trim()).apply(); flushPrefsSoon();
            if (bazarAutoRef[0] != null) {
                handler.removeCallbacksAndMessages("autocalc");
                handler.postDelayed(bazarAutoRef[0], "autocalc", 200);
            }
        });
        paidCard.addView(paid, lp(-1, dp(54)));
        content.addView(paidCard);
        Button calc = pillBtn("✦  মোট হিসাব", th.eq1, th.eq2, th.eqText, 17, 999);
        calc.setElevation(dp(8));
        LinearLayout.LayoutParams cp = lp(-1, dp(58)); cp.topMargin = dp(12);
        content.addView(calc, cp);
        LinearLayout rc = resultCardView("🛍️  বাজারের মোট");
        TextView result = tv("জিনিস আর দাম বসিয়ে মোট হিসাব চাপুন।",
                16, th.dispText, false, Gravity.START);
        result.setPadding(0, 0, 0, 0);
        rc.addView(result);
        rc.addView(tinyLastUsed("bazar"));
        content.addView(rc);
        LinearLayout actions = row();
        Button copyB = pillBtn("📋  Copy list", th.card, th.card2, th.text, 13, 999);
        copyB.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        Button shareB = pillBtn("↗  Share list", th.op1, th.op2, th.opText, 13, 999);
        java.util.function.Supplier<String> listText = () -> {
            StringBuilder sb = new StringBuilder("🛍️ বাজারের list\n");
            double total = 0; int n = 0;
            for (EditText[] pair : edits) {
                String nm = pair[0].getText().toString().trim();
                String pr = pair[1].getText().toString().trim();
                if (nm.isEmpty() && pr.isEmpty()) continue;
                if (pr.isEmpty()) throw new IllegalStateException(
                        (nm.isEmpty() ? "একটা জিনিস" : nm) + "-এর দাম বসান");
                double v = CalcEngine.parseStrict(pr);
                if (v < 0) throw new IllegalStateException("দাম ঋণাত্মক হতে পারে না");
                total += v; n++;
                sb.append(n).append(". ").append(nm.isEmpty() ? "জিনিস" : nm)
                  .append(" — ").append(fmt2(v)).append(" টাকা\n");
            }
            sb.append("মোট: ").append(fmt2(total)).append(" টাকা");
            return sb.toString();
        };
        copyB.setOnClickListener(v -> { try { copy(listText.get()); }
            catch (Exception e) { toast(e.getMessage()); } });
        shareB.setOnClickListener(v -> {
            String txt; try { txt = listText.get(); }
            catch (Exception e) { toast(e.getMessage()); return; }
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, txt);
            try { startActivity(Intent.createChooser(i, "Share bazar list")); }
            catch (Exception e) { toast("No app found to share"); }
        });
        LinearLayout.LayoutParams a1 = lpw(1); a1.height = dp(50);
        a1.setMargins(0, dp(12), dp(5), 0);
        LinearLayout.LayoutParams a2 = lpw(1); a2.height = dp(50);
        a2.setMargins(dp(5), dp(12), 0, 0);
        actions.addView(copyB, a1); actions.addView(shareB, a2);
        content.addView(actions);
        Button clear = pillBtn("🗑  Clear list", th.danger1, th.danger2, 0xFFFFFFFF, 13, 999);
        clear.setOnClickListener(v -> {
            AlertDialog d = new AlertDialog.Builder(this)
                    .setTitle("Clear bazar list?")
                    .setMessage("List-এর সব জিনিস মুছে যাবে।")
                    .setPositiveButton("Yes, clear", (dd, w) -> {
                        sp.edit().remove("bazar_rows").remove("bazar_paid").apply();
                        renderKeepScroll(); })
                    .setNegativeButton("No", null).create();
            d.show(); styleDialog(d);
        });
        LinearLayout.LayoutParams clp = lp(-1, dp(50));
        clp.setMargins(0, dp(12), 0, dp(10));
        content.addView(clear, clp);
        final boolean[] bazarOk = {false};
        bazarAutoRef[0] = () -> {
            boolean any = !paid.getText().toString().trim().isEmpty();
            for (EditText[] pair : edits)
                if (!pair[0].getText().toString().trim().isEmpty()
                        || !pair[1].getText().toString().trim().isEmpty()) any = true;
            if (!any) return;
            try {
                double total = 0; int n = 0;
                for (EditText[] pair : edits) {
                    String nm = pair[0].getText().toString().trim();
                    String pr = pair[1].getText().toString().trim();
                    if (nm.isEmpty() && pr.isEmpty()) continue;
                    if (pr.isEmpty())
                        throw new CalcEngine.CalcException(
                                (nm.isEmpty() ? "একটা জিনিস" : nm) + "-এর দাম বসান");
                    double val = CalcEngine.parseStrict(pr);
                    if (val < 0) throw new CalcEngine.CalcException("দাম ঋণাত্মক হতে পারে না");
                    total += val; n++;
                }
                if (n == 0) throw new CalcEngine.CalcException("আগে জিনিস যোগ করুন");
                String out = "জিনিস: " + n + "টা\nমোট: " + fmt2(total) + " টাকা";
                String paidS = paid.getText().toString().trim();
                if (!paidS.isEmpty()) {
                    double paidV = CalcEngine.parseStrict(paidS);
                    if (paidV >= total) out += "\nদেওয়া: " + fmt2(paidV)
                            + " টাকা\nফেরত পাবেন: " + fmt2(paidV - total) + " টাকা";
                    else out += "\nদেওয়া: " + fmt2(paidV)
                            + " টাকা\nআরও দিতে হবে: " + fmt2(total - paidV) + " টাকা";
                }
                result.setText(out);
                toolResults.put("bazar", out); bazarOk[0] = true;
                saveState();
            } catch (Exception e) {
                bazarOk[0] = false;
                String prev = toolResults.get("bazar");
                result.setText(isRealResult(prev) ? prev + "\n"
                        + L("দাম ঠিকমতো বসালেই মোট নিজে থেকে বদলাবে।",
                                "Fix the price and the total updates by itself.")
                        : L("জিনিস আর দাম বসালেই মোট আসবে।",
                                "Enter items and prices — the total appears by itself."));
            }
        };
        bazarAutoRef[0].run();
        calc.setOnClickListener(v -> {
            bazarAutoRef[0].run();
            if (bazarOk[0]) {
                markUsed("bazar");
                String be = "বাজারের হিসাব: " + toolResults.get("bazar").replace("\n", " | ");
                java.util.List<String> bh = historyList();
                if (bh.isEmpty() || !histEntryText(bh.get(0)).equals(be)) addHistory(be);
                saveState();
            }
        });
    }

    // ----- Live currency + digital currency -----
    static final String[][] FIAT = {
        {"BDT", "টাকা (Taka)"}, {"USD", "ডলার (US Dollar)"}, {"EUR", "Euro"},
        {"GBP", "Pound"}, {"INR", "রুপি (Rupee)"}, {"SAR", "Saudi Riyal"},
        {"AED", "Dirham"}, {"MYR", "Ringgit"}, {"SGD", "Singapore Dollar"},
        {"JPY", "Yen"}, {"CNY", "Yuan"}, {"AUD", "Australian Dollar"},
        {"CAD", "Canadian Dollar"}, {"KWD", "Kuwaiti Dinar"}, {"QAR", "Qatari Riyal"},
        {"PKR", "Pakistani Rupee"}, {"CHF", "Swiss Franc"}, {"NZD", "NZ Dollar"},
        {"THB", "Baht"}, {"KRW", "Won"}};
    static final String[][] COINS = {
        {"BTC", "Bitcoin বিটকয়েন"}, {"ETH", "Ethereum"}, {"BNB", "BNB"},
        {"USDT", "Tether USDT"}, {"SOL", "Solana"}, {"XRP", "XRP"},
        {"DOGE", "Dogecoin"}, {"ADA", "Cardano"}, {"TRX", "TRON"},
        {"TON", "Toncoin"}, {"LTC", "Litecoin"}, {"LINK", "Chainlink"}};
    boolean fetchingRates = false, fetchingCoins = false;
    String fiatStatus = "", coinStatus = "";

    String httpGet(String url) throws Exception {
        java.net.HttpURLConnection c =
                (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(10000); c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "MyCalculatorPro");
        int code = c.getResponseCode();
        java.io.InputStream in = code >= 200 && code < 300
                ? c.getInputStream() : c.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) {
            java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(in, "UTF-8"));
            String line; int total = 0;
            while ((line = br.readLine()) != null) {
                total += line.length();
                if (total > 5_000_000) throw new Exception("response too large");
                sb.append(line);
            }
            br.close();
        }
        if (code < 200 || code >= 300)
            throw new Exception("HTTP " + code);
        return sb.toString();
    }
    String fmtTime(long ms) {
        return new java.text.SimpleDateFormat("d MMM, h:mm a", Locale.US)
                .format(new java.util.Date(ms));
    }
    /** Cached fiat rates (per 1 USD) or null. */
    org.json.JSONObject fiatCache() {
        try {
            String raw = sp.getString("fiat_rates", "");
            return raw.isEmpty() ? null : new org.json.JSONObject(raw);
        } catch (Exception e) { return null; }
    }
    long lastFetchAttempt = 0;
    void fetchFiat(boolean force) {
        if (force && System.currentTimeMillis() - lastFetchAttempt < 15000
                && sp.getLong("fiat_at", 0) > 0) return;
        lastFetchAttempt = System.currentTimeMillis();
        long cachedAt = sp.getLong("fiat_at", 0);
        if (!force && cachedAt > 0
                && System.currentTimeMillis() - cachedAt < 6L * 3600 * 1000) return;
        if (fetchingRates) return;
        fetchingRates = true;
        fiatStatus = "Rate আনা হচ্ছে…";
        new Thread(() -> {
            try {
                String body = httpGet("https://open.er-api.com/v6/latest/USD");
                org.json.JSONObject o = new org.json.JSONObject(body);
                if (!"success".equals(o.optString("result")))
                    throw new Exception("API error");
                org.json.JSONObject rates = o.getJSONObject("rates");
                org.json.JSONObject keep = new org.json.JSONObject();
                java.util.Iterator<String> rit = rates.keys();
                while (rit.hasNext()) { String k = rit.next();
                    double rv = rates.optDouble(k, 0);
                    if (rv > 0 && !Double.isInfinite(rv)) keep.put(k, rv); }
                if (keep.length() < 50 || !keep.has("BDT")) throw new Exception("bad rates");
                long updated = o.optLong("time_last_update_unix", 0) * 1000L;
                sp.edit().putString("fiat_rates", keep.toString())
                        .putLong("fiat_at", System.currentTimeMillis())
                        .putLong("fiat_updated", updated).apply();
                fiatStatus = "✓ Live rate — " + updatedLine(updated > 0 ? updated : System.currentTimeMillis());
            } catch (Exception e) {
                fiatStatus = sp.getLong("fiat_at", 0) > 0
                        ? "Internet পাওয়া যায়নি — আগের save করা rate দেখানো হচ্ছে"
                        : "Internet পাওয়া যায়নি — rate আনা যায়নি, manual rate বসাতে পারেন";
            }
            fetchingRates = false;
            handler.post(() -> { if (page.equals("tool:currency") || page.equals("tool:gold") || page.equals("tool:liveprices")) renderKeepScroll(); });
        }).start();
    }
    void fetchCoins(boolean force) {
        long cachedAt = sp.getLong("coin_at", 0);
        if (!force && cachedAt > 0
                && System.currentTimeMillis() - cachedAt < 5L * 60 * 1000) return;
        if (fetchingCoins) return;
        fetchingCoins = true;
        coinStatus = "দাম আনা হচ্ছে…";
        new Thread(() -> {
            try {
                // Top 250 crypto by market cap (CoinGecko public, no key)
                String body = httpGet("https://api.coingecko.com/api/v3/coins/markets"
                        + "?vs_currency=usd&order=market_cap_desc&per_page=250&page=1"
                        + "&price_change_percentage=24h");
                org.json.JSONArray arr = new org.json.JSONArray(body);
                org.json.JSONArray keep = new org.json.JSONArray();
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject t = arr.getJSONObject(i);
                    if (t.isNull("current_price")) continue;
                    org.json.JSONObject v = new org.json.JSONObject();
                    v.put("symbol", t.getString("symbol").toUpperCase(Locale.US));
                    v.put("name", t.optString("name", t.getString("symbol")));
                    v.put("price", String.valueOf(t.getDouble("current_price")));
                    v.put("change", t.isNull("price_change_percentage_24h")
                            ? "0" : String.valueOf(t.getDouble("price_change_percentage_24h")));
                    v.put("rank", t.optInt("market_cap_rank", i + 1));
                    keep.put(v);
                }
                if (keep.length() == 0) throw new Exception("empty");
                org.json.JSONArray oldCoins = coinList();
                java.util.Set<String> have = new HashSet<>();
                for (int i = 0; i < keep.length(); i++) have.add(keep.getJSONObject(i).optString("symbol"));
                for (int i = 0; i < oldCoins.length(); i++) {
                    org.json.JSONObject oc = oldCoins.optJSONObject(i);
                    if (oc != null && oc.optInt("rank", 0) >= 9999
                            && !have.contains(oc.optString("symbol"))) keep.put(oc);
                }
                sp.edit().putString("coin_list", keep.toString())
                        .putLong("coin_at", System.currentTimeMillis()).apply();
                coinStatus = "✓ Live দাম আনা হয়েছে — " + keep.length() + "টা crypto, "
                        + fmtTime(System.currentTimeMillis());
            } catch (Exception e) {
                coinStatus = sp.getLong("coin_at", 0) > 0
                        ? "Internet/rate-limit সমস্যা — আগের save করা দাম দেখানো হচ্ছে"
                        : "Internet পাওয়া যায়নি — দাম আনা যায়নি";
            }
            fetchingCoins = false;
            handler.post(() -> { if (page.equals("tool:currency")) renderKeepScroll(); });
        }).start();
    }
    /** Cached coin list (top 250), empty if none. */
    org.json.JSONArray coinList() {
        try {
            String raw = sp.getString("coin_list", "");
            return raw.isEmpty() ? new org.json.JSONArray()
                    : new org.json.JSONArray(raw);
        } catch (Exception e) { return new org.json.JSONArray(); }
    }
    org.json.JSONObject coinBySymbol(String code) {
        org.json.JSONArray list = coinList();
        for (int i = 0; i < list.length(); i++) {
            org.json.JSONObject v = list.optJSONObject(i);
            if (v != null && code.equals(v.optString("symbol"))) return v;
        }
        return null;
    }
    /** All fiat codes from cache: majors first, then alphabetical. */
    java.util.List<String> fiatCodes() {
        java.util.List<String> out = new ArrayList<>();
        org.json.JSONObject c = fiatCache();
        if (c == null) {
            for (String[] f : FIAT) out.add(f[0]);
            return out;
        }
        for (String[] f : FIAT) if (c.has(f[0])) out.add(f[0]);
        java.util.List<String> rest = new ArrayList<>();
        java.util.Iterator<String> it = c.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (!out.contains(k)) rest.add(k);
        }
        java.util.Collections.sort(rest);
        out.addAll(rest);
        return out;
    }
    String fiatName(String code) {
        for (String[] f : FIAT) if (f[0].equals(code)) return f[1];
        try {
            String n = java.util.Currency.getInstance(code)
                    .getDisplayName(Locale.ENGLISH);
            return n == null || n.equals(code) ? code : n;
        } catch (Exception e) { return code; }
    }
    String flagEmoji(String code) {
        if (code.equals("EUR")) return "🇪🇺";
        if (code.length() != 3 || code.startsWith("X")) return "🌐";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 2; i++)
            sb.appendCodePoint(0x1F1E6 + (code.charAt(i) - 'A'));
        return sb.toString();
    }
    /** Custom coin lookup beyond top 250 via Binance public ticker. */
    void lookupCoin(String symbolRaw) {
        String symbol = symbolRaw.trim().toUpperCase(Locale.US)
                .replaceAll("[^A-Z0-9]", "");
        if (symbol.endsWith("USDT") && symbol.length() > 4)
            symbol = symbol.substring(0, symbol.length() - 4);
        final String sym = symbol;
        if (sym.isEmpty()) { toast("Coin-এর sym লিখুন, যেমন PEPE"); return; }
        if (coinBySymbol(sym) != null) {
            sp.edit().putString("any_to", sym).apply();
            toast(sym + " list-এই আছে ✓");
            renderKeepScroll();
            return;
        }
        toast(sym + " খোঁজা হচ্ছে…");
        new Thread(() -> {
            try {
                String body = httpGet("https://data-api.binance.vision/api/v3/ticker/24hr?symbol="
                        + sym + "USDT");
                org.json.JSONObject t = new org.json.JSONObject(body);
                org.json.JSONArray list = coinList();
                org.json.JSONObject v = new org.json.JSONObject();
                v.put("symbol", sym);
                v.put("name", sym);
                v.put("price", t.getString("lastPrice"));
                v.put("change", t.getString("priceChangePercent"));
                v.put("rank", 9999);
                list.put(v);
                sp.edit().putString("coin_list", list.toString())
                        .putString("any_to", sym).apply();
                handler.post(() -> {
                    toast(sym + " পাওয়া গেছে ✓");
                    if (page.equals("tool:currency")) renderKeepScroll();
                });
            } catch (Exception e) {
                handler.post(() -> toast(sym
                        + " পাওয়া যায়নি — sym ঠিক আছে কিনা দেখুন"));
            }
        }).start();
    }
    java.math.BigDecimal fiatRate(String code) {
        org.json.JSONObject c = fiatCache();
        if (c == null || !c.has(code)) {
            // Bundled approximate offline rates (labelled save করা/
            // approximate in UI, never live) so first offline use works.
            java.util.Map<String,Double> off = new java.util.HashMap<>();
            off.put("USD",1.0); off.put("BDT",119.5); off.put("EUR",0.92);
            off.put("GBP",0.79); off.put("INR",83.5); off.put("PKR",278.0);
            off.put("SAR",3.75); off.put("AED",3.67); off.put("JPY",155.0);
            off.put("CNY",7.25); off.put("MYR",4.7); off.put("SGD",1.35);
            off.put("AUD",1.52); off.put("CAD",1.36); off.put("KWD",0.31);
            off.put("QAR",3.64); off.put("CHF",0.88); off.put("NZD",1.64);
            off.put("THB",36.0); off.put("KRW",1370.0);
            Double v = off.get(code);
            return v == null ? null : java.math.BigDecimal.valueOf(v);
        }
        try { return java.math.BigDecimal.valueOf(c.getDouble(code)); }
        catch (Exception e) { return null; }
    }

    /** USD value of 1 unit: fiat = 1/ratePerUsd, crypto = price USD. */
    static final java.util.Set<String> KNOWN_CRYPTO = new HashSet<>(Arrays.asList(
            "BTC","ETH","BNB","USDT","SOL","XRP","DOGE","ADA","TRX","TON","LTC","LINK"));
    java.math.BigDecimal unitUsdValue(String code) {
        org.json.JSONObject c0 = coinBySymbol(code);
        if (c0 != null && (KNOWN_CRYPTO.contains(code) || fiatRate(code) == null)) {
            try { return new java.math.BigDecimal(c0.getString("price")); }
            catch (Exception ignored) {}
        }
        java.math.BigDecimal r = fiatRate(code);
        if (r != null && r.signum() > 0)
            return java.math.BigDecimal.ONE.divide(r, CalcEngine.MC);
        org.json.JSONObject c = coinBySymbol(code);
        if (c == null) return null;
        try {
            return new java.math.BigDecimal(c.getString("price"));
        } catch (Exception e) { return null; }
    }
    boolean isCoin(String code) { return coinBySymbol(code) != null; }
    String unitName(String code) {
        org.json.JSONObject c = coinBySymbol(code);
        if (c != null) return c.optString("name", code);
        return fiatName(code);
    }
    int pickerShown = 24;
    final java.util.Map<String,Integer> pickerShownMap = new java.util.HashMap<>();

    /** ONE any-to-any converter: BDT→ETH, BDT→INR, USD→BTC, ETH→BDT…
     *  Fiat and crypto share the same From/To pickers. */
    /** Refresh live fiat + crypto rates (no duplicate parallel fetch). */
    void refreshRates() {
        if (fetchingRates || fetchingCoins) {
            toast("Refresh চলছে, একটু অপেক্ষা করুন…");
            return;
        }
        toast("🔄 Rate refresh হচ্ছে…");
        fetchFiat(true);
        fetchCoins(true);
        renderKeepScroll();
    }
    void renderAnyConverter() {
        final Runnable[] currAutoRef = new Runnable[1];
        fetchFiat(false);
        fetchCoins(false);
        String from = sp.getString("any_from", "BDT");
        String to = sp.getString("any_to", coinList().length() > 0 ? "ETH" : "USD");
        Set<String> favUnits = new HashSet<>(
                sp.getStringSet("fav_units", new HashSet<>()));
        // status
        LinearLayout status = card();
        LinearLayout.LayoutParams stp = lp(-1, -2); stp.topMargin = dp(12);
        status.setLayoutParams(stp);
        long fiatAt = sp.getLong("fiat_at", 0);
        long coinAt = sp.getLong("coin_at", 0);
        boolean fiatStale = fiatAt == 0
                || System.currentTimeMillis() - fiatAt > 24L * 3600 * 1000;
        boolean coinStale = coinAt == 0
                || System.currentTimeMillis() - coinAt > 30L * 60 * 1000;
        status.addView(tv(((fiatAt > 0 && coinAt > 0 && !fiatStale && !coinStale)
                        ? "✓ Live rate" : "🕘 Save করা rate থাকতে পারে (সময় দেখুন)")
                        + "  •  " + fiatCodes().size() + "টা currency • "
                        + coinList().length() + "টা crypto",
                14, th.text, true, Gravity.START));
        status.addView(tv("Currency rate: "
                        + (fiatAt > 0 ? fmtTime(fiatAt) : "আনা হয়নি")
                        + " (ExchangeRate-API)\nCrypto দাম: "
                        + (coinAt > 0 ? fmtTime(coinAt) : "আনা হয়নি")
                        + " (CoinGecko public data)",
                11, th.muted, false, Gravity.START));
        if (!fiatStatus.isEmpty())
            status.addView(tv(fiatStatus, 12, th.accent, false, Gravity.START));
        if (!coinStatus.isEmpty())
            status.addView(tv(coinStatus, 12, th.accent, false, Gravity.START));
        boolean refreshing = fetchingRates || fetchingCoins;
        Button refresh = pillBtn(refreshing ? "⏳  Refresh হচ্ছে…" : "🔄  Refresh",
                th.op1, th.op2, th.opText, 15, 999);
        refresh.setEnabled(!refreshing);
        refresh.setContentDescription("Refresh live rates");
        refresh.setOnClickListener(v -> refreshRates());
        LinearLayout.LayoutParams rp = lp(-1, dp(48)); rp.topMargin = dp(8);
        status.addView(refresh, rp);
        content.addView(status);
        // favourites
        if (!favUnits.isEmpty()) {
            { TextView ft = sectionTitle("⭐  Favourite  ›"); ft.setOnClickListener(v -> showPage("cat:⭐")); content.addView(ft); }
            LinearLayout favRow = row();
            for (String code : favUnits) {
                Button b = pillBtn(code, th.card, th.card2, th.text, 12, 999);
                b.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
                b.setOnClickListener(v -> {
                    sp.edit().putString("any_from", code).apply();
                    toast(code + " → From"); renderKeepScroll(); });
                b.setOnLongClickListener(v -> {
                    sp.edit().putString("any_to", code).apply();
                    toast(code + " → To"); renderKeepScroll(); return true; });
                LinearLayout.LayoutParams p = lp(-2, dp(42));
                p.setMargins(dp(3), dp(2), dp(3), dp(4));
                favRow.addView(b, p);
            }
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false); hs.addView(favRow);
            content.addView(hs);
        }
        // amount + search
        LinearLayout form = card();
        LinearLayout.LayoutParams fp = lp(-1, -2); fp.topMargin = dp(12);
        form.setLayoutParams(fp);
        form.addView(tv("Amount — " + from + " (" + unitName(from) + ")",
                12, th.muted, true, Gravity.START));
        EditText amount = toolInput(ex("1000"), false);
        amount.setText(sp.getString("any_amount", ""));
        preserveOnType(amount, () -> {
            sp.edit().putString("any_amount", amount.getText().toString().trim()).apply(); flushPrefsSoon();
            if (currAutoRef[0] != null) {
                handler.removeCallbacksAndMessages("autocalc");
                handler.postDelayed(currAutoRef[0], "autocalc", 200);
            }
        });
        form.addView(amount, lp(-1, dp(56)));
        form.addView(tv("খুঁজুন — ডলার, dollar, বিটকয়েন, bitcoin, BDT, ETH…",
                12, th.muted, true, Gravity.START));
        EditText search = toolInput(ex(L("ডলার / BTC", "dollar / BTC")), true);
        search.setText(sp.getString("picker_search", ""));
        form.addView(search, lp(-1, dp(50)));
        content.addView(form);
        LinearLayout selectorBox = col();
        content.addView(selectorBox);
        final Runnable[] buildRef = new Runnable[1];
        Runnable buildSelectors = () -> {
            selectorBox.removeAllViews();
            String qRaw = search.getText().toString().trim();
            String q = qRaw.toLowerCase(Locale.US);
            String[][] sides = {{"From", sp.getString("any_from", "BDT")},
                    {"To", sp.getString("any_to", "ETH")}};
            java.util.List<String[]> fiatUnits = new ArrayList<>();
            for (String code : fiatCodes())
                fiatUnits.add(new String[]{code, fiatName(code)});
            java.util.List<String[]> coinUnits = new ArrayList<>();
            org.json.JSONArray cl = coinList();
            for (int i = 0; i < cl.length(); i++) {
                org.json.JSONObject v = cl.optJSONObject(i);
                if (v != null) coinUnits.add(new String[]{
                        v.optString("symbol"), v.optString("name")});
            }
            for (String[] side : sides) {
                selectorBox.addView(tv(side[0] + " \u2014 " + side[1]
                        + " (" + unitName(side[1]) + ")",
                        13, th.text, true, Gravity.START));
                java.util.List<java.util.List<String[]>> groups =
                        java.util.Arrays.asList(fiatUnits, coinUnits);
                String[] groupNames = {"💱 Currency (" + fiatUnits.size() + "\u099f\u09be)",
                        "🪙 Crypto (" + coinUnits.size() + "\u099f\u09be)"};
                for (int g = 0; g < 2; g++) {
                    selectorBox.addView(tv(groupNames[g], 11, th.muted, true, Gravity.START));
                    LinearLayout r = row();
                    int shown = 0, matched = 0;
                    final String pickerKey = side[0] + "|" + g;
                    int pickerLimit = pickerShownMap.getOrDefault(pickerKey, 24);
                    java.util.List<String[]> ordered = new ArrayList<>(groups.get(g));
                    ordered.sort((x, y) -> Boolean.compare(
                            !side[1].equals(x[0]), !side[1].equals(y[0])));
                    for (String[] unit : ordered) {
                        if (!q.isEmpty() && !(unit[0].toLowerCase(Locale.US).contains(q)
                                || unit[1].toLowerCase(Locale.US).contains(q)
                                || unit[1].contains(qRaw))) continue;
                        matched++;
                        if (shown >= pickerLimit) continue;
                        shown++;
                        boolean sel = side[1].equals(unit[0]);
                        String label = g == 0
                                ? flagEmoji(unit[0]) + " " + unit[0] : unit[0];
                        Button b = sel ? pillBtn(label, th.eq1, th.eq2, th.eqText, 12, 999)
                                : pillBtn(label, th.card, th.card2, th.text, 12, 999);
                        if (!sel) b.setBackground(
                                ripple(grad(th.card, th.card2, 999, th.line), 999));
                        if (g == 1) {
                            android.graphics.drawable.Drawable cd = Icons.drawable(Icons.keyForCoin(unit[0]), th.dark);
                            cd.setBounds(0, 0, dp(28), dp(28));
                            b.setCompoundDrawables(cd, null, null, null);
                            b.setCompoundDrawablePadding(dp(5));
                        }
                        final String code = unit[0], sideLabel = side[0];
                        b.setContentDescription(unit[0] + " " + unit[1]);
                        b.setOnClickListener(v -> {
                            sp.edit().putString(sideLabel.equals("From")
                                    ? "any_from" : "any_to", code).apply();
                            renderKeepScroll();
                        });
                        LinearLayout.LayoutParams p = lp(-2, dp(44));
                        p.setMargins(dp(3), dp(2), dp(3), dp(2));
                        r.addView(b, p);
                    }
                    if (matched == 0)
                        r.addView(tv("\u09aa\u09be\u0993\u09df\u09be \u09af\u09be\u09df\u09a8\u09bf", 12, th.muted, false, Gravity.START));
                    HorizontalScrollView hs = new HorizontalScrollView(this);
                    hs.setHorizontalScrollBarEnabled(false); hs.addView(r);
                    selectorBox.addView(hs);
                    if (matched > shown) {
                        Button more = pillBtn("\u0986\u09b0\u09cb \u09a6\u09c7\u0996\u09c1\u09a8 (\u0986\u09b0\u09cb "
                                        + (matched - shown) + "\u099f\u09be)",
                                th.card, th.card2, th.accent, 12, 999);
                        more.setOnClickListener(v -> {
                            pickerShownMap.put(pickerKey, pickerLimit + 80);
                            buildRef[0].run(); });
                        LinearLayout.LayoutParams mp = lp(-2, dp(40));
                        mp.topMargin = dp(2);
                        selectorBox.addView(more, mp);
                    }
                }
            }
        };
        buildRef[0] = buildSelectors;
        buildSelectors.run();
        preserveOnType(search, () -> { pickerShownMap.clear(); sp.edit().putString("picker_search", search.getText().toString()).apply(); buildSelectors.run(); });
        // swap + favourite + manual
        LinearLayout actions = row();
        Button swap = pillBtn("⇅  Swap", th.card, th.card2, th.text, 13, 999);
        swap.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
        swap.setOnClickListener(v -> {
            sp.edit().putString("any_from", sp.getString("any_to", "ETH"))
                    .putString("any_to", sp.getString("any_from", "BDT")).apply();
            renderKeepScroll();
        });
        boolean isFav = favUnits.contains(from);
        Button favBtn = pillBtn(isFav ? "★ Favourite" : "☆ Favourite করো",
                isFav ? 0xFFFFD54F : (th.dark ? 0xFF1E5B3B : 0xFFFFF0C2),
                isFav ? 0xFFE0AC33 : (th.dark ? 0xFF0E3B27 : 0xFFF5D67A),
                isFav ? 0xFF6B4E00 : (th.dark ? 0xFFF2D98C : 0xFF9C6D00), 13, 999);
        favBtn.setBackground(keyFace(isFav ? 0xFFFFD54F : (th.dark ? 0xFF1E5B3B : 0xFFFFF0C2),
                isFav ? 0xFFE0AC33 : (th.dark ? 0xFF0E3B27 : 0xFFF5D67A), 999));
        favBtn.setOnClickListener(v -> {
            Set<String> f = new HashSet<>(sp.getStringSet("fav_units", new HashSet<>()));
            if (f.contains(from)) f.remove(from); else f.add(from);
            sp.edit().putStringSet("fav_units", f).apply();
            renderKeepScroll();
        });
        favBtn.setOnLongClickListener(v -> {
            Set<String> f = new HashSet<>(sp.getStringSet("fav_units", new HashSet<>()));
            if (f.contains(to)) f.remove(to); else f.add(to);
            sp.edit().putStringSet("fav_units", f).apply();
            toast(to + L(" favourite বদলানো হয়েছে", " favourite toggled"));
            renderKeepScroll(); return true;
        });
        LinearLayout.LayoutParams a1 = lpw(1); a1.height = dp(50);
        a1.setMargins(0, dp(12), dp(5), 0);
        LinearLayout.LayoutParams a2 = lpw(1); a2.height = dp(50);
        a2.setMargins(dp(5), dp(12), 0, 0);
        actions.addView(swap, a1); actions.addView(favBtn, a2);
        content.addView(actions);
        LinearLayout manualCard = card();
        LinearLayout.LayoutParams mcp = lp(-1, -2); mcp.topMargin = dp(12);
        manualCard.setLayoutParams(mcp);
        manualCard.addView(tv("Manual rate (optional) — 1 " + from + " = কত " + to
                + " ? বসালে live rate-এর বদলে এটাই চলবে",
                12, th.muted, true, Gravity.START));
        EditText manual = toolInput(ex("0.85"), false);
        final String manualKey = "any_manual_" + from + "_" + to;
        manual.setText(sp.getString(manualKey, ""));
        preserveOnType(manual, () -> {
            sp.edit().putString(manualKey, manual.getText().toString().trim()).apply(); flushPrefsSoon();
            if (currAutoRef[0] != null) {
                handler.removeCallbacksAndMessages("autocalc");
                handler.postDelayed(currAutoRef[0], "autocalc", 200);
            }
        });
        manualCard.addView(manual, lp(-1, dp(54)));
        content.addView(manualCard);
        // custom coin lookup beyond top 250
        LinearLayout lookupCard = card();
        LinearLayout.LayoutParams lcp = lp(-1, -2); lcp.topMargin = dp(12);
        lookupCard.setLayoutParams(lcp);
        lookupCard.addView(tv("অন্য coin খুঁজুন — list-এ না থাকলে symbol লিখুন (যেমন PEPE)",
                12, th.muted, true, Gravity.START));
        LinearLayout lookupRow = row();
        EditText symbolIn = toolInput(ex("PEPE"), true);
        symbolIn.setSingleLine(true);
        symbolIn.setText(sp.getString("any_symbol", ""));
        preserveOnType(symbolIn, () -> {
            sp.edit().putString("any_symbol", symbolIn.getText().toString()).apply();
            flushPrefsSoon();
        });
        Button lookupBtn = pillBtn("🔍 খুঁজুন", th.op1, th.op2, th.opText, 14, 999);
        lookupBtn.setOnClickListener(v -> lookupCoin(symbolIn.getText().toString()));
        LinearLayout.LayoutParams lip = lpw(1); lip.height = dp(52);
        lookupRow.addView(symbolIn, lip);
        LinearLayout.LayoutParams lbp = lp(dp(120), dp(52)); lbp.leftMargin = dp(8);
        lookupRow.addView(lookupBtn, lbp);
        lookupCard.addView(lookupRow);
        content.addView(lookupCard);
        // recent pairs
        String pairs = sp.getString("pair_history", "");
        if (!pairs.isEmpty()) {
            content.addView(sectionTitle("🕘  Recent pair"));
            LinearLayout pairRow = row();
            for (String pair : pairs.split(",")) {
                String[] ab = pair.split(">");
                if (ab.length != 2) continue;
                Button pb = pillBtn(ab[0] + " → " + ab[1],
                        th.card, th.card2, th.text, 12, 999);
                pb.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
                pb.setOnClickListener(v -> {
                    sp.edit().putString("any_from", ab[0])
                            .putString("any_to", ab[1]).apply();
                    renderKeepScroll();
                });
                LinearLayout.LayoutParams pp = lp(-2, dp(42));
                pp.setMargins(dp(3), dp(2), dp(3), dp(4));
                pairRow.addView(pb, pp);
            }
            HorizontalScrollView phs = new HorizontalScrollView(this);
            phs.setHorizontalScrollBarEnabled(false); phs.addView(pairRow);
            content.addView(phs);
        }
        Button calc = pillBtn("✦  Convert  " + from + " → " + to,
                th.eq1, th.eq2, th.eqText, 17, 999);
        calc.setElevation(dp(8));
        LinearLayout.LayoutParams cp = lp(-1, dp(58)); cp.topMargin = dp(14);
        content.addView(calc, cp);
        LinearLayout rc = resultCardView("💱  RESULT");
        TextView result = tv("Amount বসিয়ে Convert চাপুন — যেমন BDT → ETH, BDT → INR।",
                16, th.dispText, false, Gravity.START);
        result.setPadding(0, 0, 0, 0);
        rc.addView(result);
        rc.addView(tinyLastUsed("currency"));
        content.addView(rc);
        // compact secondary rate list
        java.math.BigDecimal bdtRate = fiatRate("BDT");
        org.json.JSONArray coins = coinList();
        if (bdtRate != null || coins.length() > 0) {
            content.addView(sectionTitle("📋  Rate list (ছোট করে)"));
            if (bdtRate != null) {
                for (String[] f : FIAT) {
                    if (f[0].equals("BDT")) continue;
                    java.math.BigDecimal r = fiatRate(f[0]);
                    if (r == null) continue;
                    java.math.BigDecimal inBdt = ExtraTools.convertRate(
                            java.math.BigDecimal.ONE, r, bdtRate);
                    content.addView(rateRow(f[0] + " " + f[1],
                            "1 " + f[0] + " = ৳" + fmt2(inBdt.doubleValue()), null, f[0]));
                }
            }
            if (coins.length() > 0) {
                for (int ci = 0; ci < Math.min(20, coins.length()); ci++) {
                    try {
                        org.json.JSONObject v = coins.getJSONObject(ci);
                        String[] coin = {v.optString("symbol"),
                                v.optString("name")};
                        java.math.BigDecimal price =
                                new java.math.BigDecimal(v.getString("price"));
                        double change = Double.parseDouble(v.getString("change"));
                        String bdtText = bdtRate == null ? ""
                                : " • ৳" + fmt2(price.multiply(bdtRate, CalcEngine.MC).doubleValue());
                        content.addView(rateRow(coin[0] + " " + coin[1],
                                "$" + CalcEngine.format(price) + bdtText,
                                change, coin[0]));
                    } catch (Exception ignored) {}
                }
            }
        }
        content.addView(tv("দাম/rate বদলাতে পারে। Bank-এর rate আলাদা হতে পারে। এটা শুধু তথ্যের জন্য — কেনা-বেচা বা আর্থিক পরামর্শ নয়।",
                11, th.muted, false, Gravity.CENTER));
        final boolean[] currOk = {false};
        currAutoRef[0] = () -> {
            if (amount.getText().toString().trim().isEmpty()) return;
            try {
                java.math.BigDecimal amt = new java.math.BigDecimal(
                        ExtraTools.banglaDigitsToAscii(amount.getText().toString().trim()));
                if (amt.signum() < 0)
                    throw new CalcEngine.CalcException("Amount cannot be negative");
                String f = sp.getString("any_from", "BDT");
                String t = sp.getString("any_to", "ETH");
                String manualS = manual.getText().toString().trim();
                java.math.BigDecimal out;
                if (f.equals(t) && manualS.isEmpty()) {
                    out = amt;
                    result.setText(CalcEngine.format(amt) + " " + f + " = "
                            + CalcEngine.format(out) + " " + t);
                    currOk[0] = true; toolResults.put("currency", result.getText().toString()); saveState(); return;
                }
                String rateNote;
                if (!manualS.isEmpty()) {
                    java.math.BigDecimal mr = new java.math.BigDecimal(manualS);
                    if (mr.signum() <= 0)
                        throw new CalcEngine.CalcException("Manual rate must be greater than 0");
                    out = amt.multiply(mr, CalcEngine.MC);
                    rateNote = "Manual rate: 1 " + f + " = " + manualS + " " + t;
                } else {
                    java.math.BigDecimal fv = unitUsdValue(f);
                    java.math.BigDecimal tv2 = unitUsdValue(t);
                    if (fv == null || tv2 == null)
                        throw new CalcEngine.CalcException(
                                "Live rate এখনো আসেনি — Refresh চাপুন বা manual rate বসান");
                    out = ExtraTools.convertAny(amt, fv, tv2);
                    java.math.BigDecimal one = ExtraTools.convertAny(
                            java.math.BigDecimal.ONE, fv, tv2);
                    rateNote = "1 " + f + " = " + CalcEngine.format(one) + " " + t;
                }
                String outS = (isCoin(t) || out.abs().compareTo(new java.math.BigDecimal("0.01")) < 0)
                        ? CalcEngine.format(out) : fmt2(out.doubleValue());
                String text = CalcEngine.format(amt) + " " + f + " = "
                        + outS + " " + t + "\n" + rateNote
                        + "\n" + (Math.max(sp.getLong("fiat_at",0), sp.getLong("coin_at",0)) > 0
                            ? updatedLine(Math.max(sp.getLong("fiat_at",0), sp.getLong("coin_at",0)))
                            : L("সর্বশেষ হালনাগাদ: offline approximate rate", "Last updated: offline approximate rate"));
                result.setText(text);
                String pair = f + ">" + t;
                java.util.List<String> ph = new ArrayList<>();
                ph.add(pair);
                for (String old : sp.getString("pair_history", "").split(","))
                    if (!old.isEmpty() && !old.equals(pair) && ph.size() < 5)
                        ph.add(old);
                sp.edit().putString("pair_history",
                        String.join(",", ph)).apply();
                toolResults.put("currency", text); currOk[0] = true; saveState();
            } catch (Exception e) {
                currOk[0] = false;
                String prev = toolResults.get("currency");
                result.setText(isRealResult(prev) ? prev + "\n"
                        + L("amount/rate ঠিকমতো বসালেই result নিজে থেকে বদলাবে।",
                                "Fix the amount/rate and the result updates by itself.")
                        : "⚠️ " + (e.getMessage() == null
                                ? "Please check the amount" : e.getMessage()));
            }
        };
        currAutoRef[0].run();
        calc.setOnClickListener(v -> {
            currAutoRef[0].run();
            if (currOk[0]) {
                markUsed("currency");
                String ce = "Currency Converter: "
                        + toolResults.get("currency").replace("\n", " | ");
                java.util.List<String> ch = historyList();
                if (ch.isEmpty() || !histEntryText(ch.get(0)).equals(ce)) addHistory(ce);
                saveState();
            }
        });
    }
    View rateRow(String left, String right, Double change, String code) {
        LinearLayout rowL = row(); rowL.setGravity(Gravity.CENTER_VERTICAL);
        rowL.setBackground(ripple(grad(th.card, th.card2, 18, th.line), 18));
        rowL.setPadding(dp(12), dp(9), dp(12), dp(9));
        rowL.addView(tv(left, 13, th.text, true, Gravity.START), lpw(1));
        if (change != null) {
            rowL.addView(tv((change >= 0 ? "▲ +" : "▼ ")
                            + String.format(Locale.US, "%.2f", change) + "%  ",
                    12, change >= 0 ? 0xFF2ECC71 : 0xFFF26D6D, true, Gravity.END));
        }
        rowL.addView(tv(right, 13, th.accent, true, Gravity.END));
        rowL.setContentDescription(code + L(" — চাপলে From হবে", " — tap to set as From"));
        rowL.setOnClickListener(v -> {
            sp.edit().putString("any_from", code).apply();
            toast(code + " → From");
            renderKeepScroll();
        });
        LinearLayout.LayoutParams p = lp(-1, -2);
        p.setMargins(0, dp(3), 0, dp(3));
        rowL.setLayoutParams(p);
        return rowL;
    }

    // ---------- history ----------
    List<String> historyList() {
        String h = sp.getString("history", "");
        List<String> o = new ArrayList<>();
        if (!h.isEmpty()) o.addAll(Arrays.asList(h.split("\n")));
        return o;
    }
    /** Stored as "id<TAB>entry" so deleting one of two identical
     *  entries always removes exactly the tapped one. Old entries
     *  without an id still display normally. */
    String histEntryText(String stored) {
        int tab = stored.indexOf('\t');
        return tab > 0 && stored.substring(0, tab).matches("[0-9]+")
                ? stored.substring(tab + 1) : stored;
    }
    void addHistory(String entry) {
        List<String> h = historyList();
        h.add(0, System.currentTimeMillis() + "\t" + entry);
        while (h.size() > 200) h.remove(h.size() - 1);
        sp.edit().putString("history", String.join("\n", h)).apply();
    }
    void renderHistory() {
        LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("🕘  History", 22, th.text, true, Gravity.START);
        title.setPadding(dp(2), dp(6), dp(2), dp(6));
        head.addView(title);
        head.addView(hSpacer());
        List<String> h = historyList();
        head.addView(chip(h.size() + " saved", th.eq1, th.eq2, th.eqText));
        content.addView(head);
        // Search history
        LinearLayout hSearchBox = row(); hSearchBox.setGravity(Gravity.CENTER_VERTICAL);
        hSearchBox.setBackground(grad(th.card, th.card2, 999, th.line));
        hSearchBox.setElevation(dp(4));
        hSearchBox.setPadding(dp(16), 0, dp(8), 0);
        hSearchBox.addView(tv("🔍", 15, th.muted, false, Gravity.CENTER));
        EditText hSearch = new EditText(this);
        hSearch.setHint(L("খুঁজুন — উদাহরণ: 50", "Search history — example: 50")); hSearch.setText(historySearch);
        hSearch.setTextColor(th.text); hSearch.setHintTextColor(th.muted);
        hSearch.setBackground(null); hSearch.setSingleLine(true); hSearch.setTextSize(14);
        hSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            public void onTextChanged(CharSequence a, int b, int c, int d) {
                historySearch = a.toString(); historyShown = 30; focusHistorySearch = true; saveState();
                handler.removeCallbacksAndMessages("histsearch");
                handler.postDelayed(() -> { renderKeepScroll(); }, "histsearch", 600);
            }
            public void afterTextChanged(Editable a) {}
        });
        hSearchBox.addView(hSearch, lpw(1));
        Button hClear = circleBtn("✕", th.card2, th.card2, th.muted, 13);
        hClear.setContentDescription("Clear history search");
        hClear.setOnClickListener(v -> { historySearch = ""; focusHistorySearch = true; renderKeepScroll(); });
        hSearchBox.addView(hClear, lp(dp(48), dp(48)));
        if (focusHistorySearch) { focusHistorySearch = false;
            hSearch.post(() -> { hSearch.requestFocus();
                hSearch.setSelection(hSearch.getText().length());
                android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(hSearch, 0); }); }
        LinearLayout.LayoutParams hsp = lp(-1, dp(52));
        hsp.setMargins(0, dp(8), 0, dp(4));
        content.addView(hSearchBox, hsp);
        String hq = historySearch.trim().toLowerCase(Locale.US);
        java.util.List<String> shownH = new ArrayList<>();
        for (String stored : h)
            if (hq.isEmpty() || histEntryText(stored).toLowerCase(Locale.US).contains(hq))
                shownH.add(stored);
        if (h.isEmpty()) {
            LinearLayout empty = card(); empty.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams ep = lp(-1, -2); ep.topMargin = dp(16);
            empty.setLayoutParams(ep);
            TextView icon = tv("🧮", 30, th.text, false, Gravity.CENTER);
            icon.setBackground(ovalGrad(th.eq1, th.eq2, 0));
            icon.setPadding(0, dp(14), 0, dp(14));
            empty.addView(icon, lp(dp(72), dp(72)));
            empty.addView(tv("No calculation yet", 16, th.text, true, Gravity.CENTER));
            empty.addView(tv("Your results will appear here as cards.\nTap a card to reuse its result.",
                    13, th.muted, false, Gravity.CENTER));
            content.addView(empty);
            return;
        }
        Button clear = pillBtn("🗑  Clear all history", th.danger1, th.danger2, 0xFFFFFFFF, 13, 999);
        clear.setOnClickListener(v -> {
            AlertDialog d = new AlertDialog.Builder(this)
                    .setTitle("Clear history?")
                    .setMessage("All saved calculations will be deleted.")
                    .setPositiveButton("Yes, clear", (dd, w) -> { sp.edit().remove("history").apply(); render(); })
                    .setNegativeButton("No", null).create();
            d.show(); styleDialog(d);
        });
        LinearLayout.LayoutParams clp = lp(-1, dp(48));
        clp.setMargins(0, dp(4), 0, dp(10));
        content.addView(clear, clp);
        if (!h.isEmpty() && shownH.isEmpty())
            content.addView(tv("No history matches your search.", 14, th.muted, false, Gravity.CENTER));
        // Paginated: only historyShown cards are built at a time.
        int limit = Math.min(historyShown, shownH.size());
        for (int i = 0; i < limit; i++) {
            final String stored = shownH.get(i);
            final String entry = histEntryText(stored);
            LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(ripple(grad(th.card, th.card2, 22, th.line), 22));
            r.setElevation(dp(4));
            r.setPadding(dp(12), dp(10), dp(10), dp(10));
            TextView icon = tv(i == 0 ? "✦" : "🧮", 16, th.eqText, true, Gravity.CENTER);
            icon.setBackground(ovalGrad(th.eq1, th.eq2, 0));
            icon.setPadding(0, dp(9), 0, dp(9));
            r.addView(icon, lp(dp(44), dp(44)));
            LinearLayout mid = col();
            String reusable = CalcEngine.reusableResult(entry);
            boolean isCalc = reusable != null;
            TextView main = tv(entry, 14, th.text, isCalc, Gravity.START);
            main.setPadding(dp(10), 0, dp(6), 0);
            main.setMaxLines(3);
            main.setEllipsize(android.text.TextUtils.TruncateAt.END);
            mid.addView(main);
            long hts = 0; int htab = stored.indexOf('\t');
            if (htab > 0) try { hts = Long.parseLong(stored.substring(0, htab)); } catch (Exception ignored) {}
            if (hts > 0) { TextView ht = tv(updatedLine(hts),
                    10, th.muted, false, Gravity.START);
                ht.setPadding(dp(10), dp(1), dp(6), 0); mid.addView(ht); }
            TextView hint = tv(isCalc ? "Tap to reuse result" : "Tap to copy",
                    11, th.muted, false, Gravity.START);
            hint.setPadding(dp(10), dp(1), dp(6), 0);
            mid.addView(hint);
            r.addView(mid, lpw(1));
            Button cp = circleBtn("📋", th.util1, th.util2, th.utilText, 14);
            cp.setOnClickListener(v -> copy(entry));
            cp.setContentDescription("Copy history entry");
            r.addView(cp, lp(dp(48), dp(48)));
            Button del = circleBtn("🗑", th.danger1, th.danger2, 0xFFFFFFFF, 14);
            del.setContentDescription("Delete this history entry");
            del.setOnClickListener(v -> {
                List<String> cur = historyList();
                int at = cur.indexOf(stored);
                cur.remove(stored);
                sp.edit().putString("history", String.join("\n", cur)).apply();
                renderKeepScroll();
                AlertDialog ud = new AlertDialog.Builder(this)
                    .setTitle(L("মুছে ফেলা হয়েছে", "Deleted"))
                    .setMessage(L("ভুল করে মুছলে ফিরিয়ে আনা যাবে।", "Undo if this was a mistake."))
                    .setPositiveButton(L("ফিরিয়ে আনুন", "Undo"), (dd, w) -> {
                        List<String> c2 = historyList();
                        c2.add(Math.min(Math.max(at, 0), c2.size()), stored);
                        sp.edit().putString("history", String.join("\n", c2)).apply();
                        renderKeepScroll(); })
                    .setNegativeButton("OK", null).create();
                ud.show(); styleDialog(ud);
            });
            LinearLayout.LayoutParams dlp = lp(dp(48), dp(48)); dlp.leftMargin = dp(7);
            r.addView(del, dlp);
            r.setOnClickListener(v -> {
                // Only a plain-number calculator result is loaded back;
                // tool entries (units, fractions, %) copy instead of
                // putting invalid text into the calculator.
                if (reusable != null) { expr = reusable; ans = new java.math.BigDecimal(reusable); showPage("home"); }
                else copy(entry);
            });
            pressFx(r);
            LinearLayout.LayoutParams p = lp(-1, -2);
            p.setMargins(0, dp(4), 0, dp(4));
            content.addView(r, p);
        }
        if (shownH.size() > limit) {
            Button more = pillBtn("Show more (" + (shownH.size() - limit) + " left)",
                    th.card, th.card2, th.text, 13, 999);
            more.setBackground(ripple(grad(th.card, th.card2, 999, th.line), 999));
            more.setOnClickListener(v -> { historyShown += 30; renderKeepScroll(); });
            LinearLayout.LayoutParams mp = lp(-1, dp(50));
            mp.setMargins(0, dp(10), 0, dp(10));
            content.addView(more, mp);
        }
    }

    // ---------- settings / menu / developer ----------
    View settingRow(String icon, int[] cc, String title, String sub, String right, Runnable action) {
        LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(6), dp(compact() ? 7 : 10), dp(6), dp(compact() ? 7 : 10));
        String low = title.toLowerCase(java.util.Locale.ROOT);
        String ik = low.contains("formula") || title.contains("সূত্র") ? "formula"
                : low.contains("privacy") || title.contains("গোপনীয়তা") ? "privacy"
                : low.contains("developer") ? "developer"
                : low.contains("feature") ? "features"
                : low.contains("notification") || title.contains("নোটিফিকেশন") ? "bell"
                : low.contains("bug") || title.contains("সমস্যা") ? "bug"
                : low.contains("clear") || title.contains("মুছুন") ? "clear"
                : low.contains("refresh") || title.contains("হালনাগাদ") ? "refresh"
                : low.contains("update") || title.contains("আপডেট") ? "update" : "settings";
        View ic;
        if (ik.equals("developer")) {
            // Developer's real photo, not a blank/dark placeholder.
            FrameLayout ring = new FrameLayout(this);
            ring.setBackground(ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
            ImageView photo = new ImageView(this);
            photo.setImageResource(R.drawable.dev_photo);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setClipToOutline(true);
            photo.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
            FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(40), dp(40));
            pp.gravity = Gravity.CENTER;
            ring.addView(photo, pp);
            ic = ring;
        } else {
            ic = Icons.make(this, ik, 42, th.dark);
        }
        ic.setContentDescription(title + " icon");
        r.addView(ic, lp(dp(46), dp(46)));
        LinearLayout mid = col();
        TextView t1 = tv(title, 14, th.text, true, Gravity.START);
        t1.setPadding(dp(12), 0, 0, 0); mid.addView(t1);
        if (sub != null && !sub.isEmpty()) {
            TextView t2 = tv(sub, 11, th.muted, false, Gravity.START);
            t2.setPadding(dp(12), dp(1), 0, 0); mid.addView(t2);
        }
        r.addView(mid, lpw(1));
        if (right != null) r.addView(tv(right, 16, th.muted, true, Gravity.CENTER));
        if (action != null) { r.setOnClickListener(v -> action.run()); pressFx(r); }
        return r;
    }
    View divider() {
        View v = new View(this);
        v.setBackgroundColor(th.line);
        LinearLayout.LayoutParams p = lp(-1, Math.max(1, dp(1)));
        p.setMargins(dp(58), 0, dp(6), 0);
        v.setLayoutParams(p);
        return v;
    }

    void renderSettings() {
        TextView title = tv(L("⚙️  সেটিংস", "⚙️  Settings"), 22, th.text, true, Gravity.START);
        title.setPadding(dp(2), dp(6), dp(2), dp(10));
        content.addView(title);
        // app identity card
        LinearLayout idCard = row(); idCard.setGravity(Gravity.CENTER_VERTICAL);
        idCard.setBackground(grad3(0xFF0A3D28, 0xFF116B42, 0xFF0E5A63, 26, 0xFFD9A62E));
        idCard.setElevation(dp(8));
        idCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        FrameLayout ring = new FrameLayout(this);
        ring.setBackground(ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
        ImageView iv = new ImageView(this); iv.setImageResource(R.mipmap.ic_launcher);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(48), dp(48));
        ip.gravity = Gravity.CENTER; ring.addView(iv, ip);
        idCard.addView(ring, lp(dp(58), dp(58)));
        LinearLayout mid = col();
        TextView n1 = tv("My Calculator Pro", 17, 0xFFFFF8E7, true, Gravity.START);
        n1.setPadding(dp(14), 0, 0, 0); mid.addView(n1);
        TextView n2 = tv(L("সংস্করণ ", "Version ") + Lang.num(VERSION)
                + "  •  Md. Mashrafe Fardoush", 12, 0xFFF2D98C, false, Gravity.START);
        n2.setPadding(dp(14), dp(2), 0, 0); mid.addView(n2);
        idCard.addView(mid, lpw(1));
        idCard.addView(chip("PRO", th.eq1, th.eq2, th.eqText));
        content.addView(idCard);

        // 1) Language
        content.addView(sectionTitle(L("🌐  ভাষা", "🌐  Language")));
        LinearLayout langCard = card();
        LinearLayout langs = row();
        String[][] lg = {{"bn", "বাংলা"}, {"en", "English"},
                {"system", L("সিস্টেম", "System")}};
        for (String[] o : lg) {
            boolean sel = langMode.equals(o[0]);
            Button b = sel ? pillBtn(o[1], th.eq1, th.eq2, th.eqText, 13, 999)
                    : pillBtn(o[1], th.card2, th.card, th.text, 13, 999);
            b.setContentDescription(L("ভাষা ", "Language ") + o[1]
                    + (sel ? L(" বাছাই করা", " selected") : ""));
            b.setOnClickListener(v -> {
                langMode = o[0]; Lang.setMode(langMode); sp.edit().putString("lang", langMode).apply();
                captureScroll(); buildMain();
                toast(L("ভাষা বদলানো হয়েছে ✓", "Language changed ✓"));
            });
            LinearLayout.LayoutParams lp2 = lpw(1); lp2.height = dp(48);
            lp2.setMargins(dp(3), 0, dp(3), 0);
            langs.addView(b, lp2);
        }
        langCard.addView(langs);
        content.addView(langCard);

        // 2) Appearance
        content.addView(sectionTitle(L("🎨  চেহারা", "🎨  Appearance")));
        LinearLayout themeCard = card();
        LinearLayout themes = row();
        String[][] tm = {{"light", L("সাদা", "White"), "☀️"},
                {"dark", L("গাঢ়", "Dark"), "🌙"},
                {"system", L("সিস্টেম", "System"), "📱"}};
        int[][] swatches = {{0xFFFFFFFF, 0xFFDDF0DF},
                {0xFF06301F, 0xFF0A3D28}, {0xFF4CC9E8, 0xFF6D4AC8}};
        for (int i = 0; i < tm.length; i++) {
            final String mode = tm[i][0];
            boolean sel = themeMode.equals(mode);
            LinearLayout item = col(); item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setBackground(ripple(grad(th.card2, th.card, 20,
                    sel ? 0xFFD9A62E : th.line), 20));
            if (sel) item.setElevation(dp(5));
            item.setPadding(dp(4), dp(12), dp(4), dp(10));
            TextView sw = tv(tm[i][2], 17, 0xFFFFFFFF, false, Gravity.CENTER);
            sw.setBackground(ovalGrad(swatches[i][0], swatches[i][1], sel ? 0xFFD9A62E : 0));
            sw.setPadding(0, dp(11), 0, dp(11));
            item.addView(sw, lp(dp(48), dp(48)));
            item.addView(tv(tm[i][1], 12, th.text, sel, Gravity.CENTER));
            item.addView(tv(sel ? L("● বাছাই করা", "● Selected") : "○", 10,
                    sel ? th.accent : th.muted, true, Gravity.CENTER));
            item.setOnClickListener(v -> {
                themeMode = mode; sp.edit().putString("theme", themeMode).apply();
                th = makeTheme(themeMode); buildMain();
            });
            pressFx(item);
            LinearLayout.LayoutParams p = lpw(1);
            p.setMargins(dp(3), 0, dp(3), 0);
            themes.addView(item, p);
        }
        themeCard.addView(themes);
        content.addView(themeCard);

        // 3) Refresh / update (notifications live with this group)
        content.addView(sectionTitle(L("🔄  হালনাগাদ ও আপডেট", "🔄  Refresh & update")));
        LinearLayout updateCard = card();
        updateCard.setPadding(dp(10), dp(6), dp(10), dp(6));
        boolean auto = sp.getBoolean("auto_update", true);
        updateCard.addView(settingRow("🔄", catColors("📱 ডিজিটাল"),
                L("নিজে থেকে আপডেট যাচাই", "Check update automatically"),
                L("অ্যাপ খুললেই নতুন সংস্করণ খুঁজবে", "Look for a new version on open"),
                auto ? L("চালু ●", "ON ●") : L("○ বন্ধ", "○ OFF"),
                () -> { UpdateChecker.setAutoUpdate(this, !auto); renderKeepScroll(); }));
        updateCard.addView(divider());
        updateCard.addView(settingRow("🔄", catColors("📱 ডিজিটাল"),
                L("দাম হালনাগাদ ও আপডেট যাচাই", "Refresh rates + update check"),
                L("মুদ্রা ও ক্রিপ্টোর লাইভ দাম এবং অ্যাপ আপডেট একসঙ্গে",
                        "Currency/crypto live rates and app update together"), "›",
                () -> { refreshRates(); checkUpdate(true); }));
        updateCard.addView(divider());
        updateCard.addView(settingRow("⬆️", catColors("💰 টাকা ও বাজার"),
                L("এখনই আপডেট যাচাই করুন", "Check for update now"),
                L("সংস্করণ ", "Version ") + Lang.num(VERSION)
                        + L(" ইনস্টল করা আছে", " installed")
                        + (UpdateChecker.lastChecked(this) > 0
                            ? " • " + updatedLine(UpdateChecker.lastChecked(this)) : ""),
                "›", () -> checkUpdate(true)));
        updateCard.addView(divider());
        boolean notifOn = android.os.Build.VERSION.SDK_INT < 33
                || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        updateCard.addView(settingRow("🔔", catColors("❤️ শরীর"),
                L("আপডেট নোটিফিকেশন", "Update notifications"),
                notifOn ? L("চালু আছে — নতুন সংস্করণ এলে জানতে পারবেন",
                            "Allowed — you will hear about new versions")
                        : L("বন্ধ আছে — চালু করতে চাপুন",
                            "Not allowed — tap to allow update notifications"),
                notifOn ? L("চালু ●", "ON ●") : "›", () -> {
                    if (android.os.Build.VERSION.SDK_INT >= 33 && !notifOn)
                        requestPermissions(new String[]{
                            android.Manifest.permission.POST_NOTIFICATIONS}, 3);
                    else UpdateChecker.openNotificationSettings(this);
                }));
        content.addView(updateCard);

        // 4) Formula + all features
        content.addView(sectionTitle(L("📐  সূত্র ও ফিচার", "📐  Formulas & features")));
        LinearLayout featureCard = card();
        featureCard.setPadding(dp(10), dp(6), dp(10), dp(6));
        featureCard.addView(settingRow("📐", catColors("🧮 গণিত"),
                L("সূত্রের তালিকা", "Formula list"),
                L("সব টুলের সূত্র, উদাহরণসহ", "Every tool formula with examples"), "›",
                () -> { sp.edit().putLong("formula_page_at", System.currentTimeMillis()).apply();
                        showPage("formulas"); }));
        featureCard.addView(divider());
        featureCard.addView(settingRow("🌟", catColors("🧮 গণিত"),
                L("সব ফিচার", "All Features"),
                L("মূল ক্যালকুলেটর ও ", "Basic calculator + ")
                        + Lang.num(String.valueOf(tools().size()))
                        + L("টি টুল", " tools"), "›", this::showFeatures));
        content.addView(featureCard);

        // 5) Clear history / favourites
        content.addView(sectionTitle(L("🧹  মোছা", "🧹  Clear")));
        LinearLayout clearCard = card();
        clearCard.setPadding(dp(10), dp(6), dp(10), dp(6));
        clearCard.addView(settingRow("🗑", catColors("💰 টাকা ও বাজার"),
                L("ইতিহাস মুছুন", "Clear history"),
                Lang.num(String.valueOf(historyList().size()))
                        + L("টি সংরক্ষিত হিসাব", " saved calculations"), "›", () -> {
                    AlertDialog d = new AlertDialog.Builder(this)
                            .setTitle(L("ইতিহাস মুছবেন?", "Clear history?"))
                            .setMessage(L("সব সংরক্ষিত হিসাব মুছে যাবে।",
                                    "All saved calculations will be deleted."))
                            .setPositiveButton(L("হ্যাঁ, মুছুন", "Yes, clear"), (dd, w) -> {
                                sp.edit().remove("history").apply(); renderKeepScroll(); })
                            .setNegativeButton(L("না", "No"), null).create();
                    d.show(); styleDialog(d);
                }));
        clearCard.addView(divider());
        clearCard.addView(settingRow("🗑", catColors("📱 ডিজিটাল"),
                L("প্রিয় টুল মুছুন", "Clear favourites"),
                Lang.num(String.valueOf(favSet().size()))
                        + L("টি প্রিয় টুল", " favourite tools"), "›", () -> {
                    AlertDialog d = new AlertDialog.Builder(this)
                        .setTitle(L("প্রিয় টুল মুছবেন?", "Clear favourites?"))
                        .setMessage(L("সব প্রিয় টুল মুছে যাবে।",
                                "All favourite tools will be removed."))
                        .setPositiveButton(L("হ্যাঁ, মুছুন", "Yes, clear"), (dd, w) -> {
                            sp.edit().remove("favs").apply(); renderKeepScroll();
                            toast(L("প্রিয় টুল মোছা হয়েছে", "Favourites cleared")); })
                        .setNegativeButton(L("না", "No"), null).create();
                    d.show(); styleDialog(d);
                }));
        content.addView(clearCard);

        // 6) Privacy + bug report, 7) Developer Info last
        content.addView(sectionTitle(L("ℹ️  আরও", "ℹ️  More")));
        LinearLayout moreCard = card();
        moreCard.setPadding(dp(10), dp(6), dp(10), dp(6));
        moreCard.addView(settingRow("🔒", catColors("📱 ডিজিটাল"),
                L("গোপনীয়তা", "Privacy"),
                L("অফলাইন • আপনার তথ্য ফোনেই থাকে",
                        "Offline • your data stays on your phone"), "›", () -> {
                    AlertDialog d = new AlertDialog.Builder(this)
                            .setTitle(L("🔒 গোপনীয়তা", "🔒 Privacy"))
                            .setMessage(L("বেশিরভাগ হিসাব অফলাইনে হয়। হিসাবের তথ্য ও ফলাফল মনে থাকে না — অ্যাপ থেকে বের হয়ে আবার খুললে মূল ক্যালকুলেটর ও সব টুল নতুন করে শুরু হবে, শুধু উদাহরণ দেখা যাবে। অ্যাপ খোলা থাকা অবস্থায় পাতা বদলালে এখনকার হিসাব থাকবে। ইতিহাস, টেপ, প্রিয় টুল, সেটিংস ও নিজের বসানো দাম ফোনেই থাকে। ইন্টারনেট ব্যবহার হয় আপডেট যাচাই এবং মুদ্রা, ক্রিপ্টো, সোনা ও রুপার লাইভ দাম আনতে। কণ্ঠের হিসাব ফোনের নিজের বক্তব্য শনাক্তকরণ দিয়ে হয়, কোনো ফোনে ইন্টারনেট লাগতে পারে। টাইমার ও আপডেট নোটিফিকেশন ফোনেই তৈরি হয়। এই অ্যাপ আপনার ব্যক্তিগত তথ্য সংগ্রহ করে না বা কোথাও পাঠায় না।",
                                    "Most calculations work offline. Calculation inputs and results are not remembered — exiting and reopening the app starts the Basic Calculator and every tool fresh, with example placeholders only. While the app stays open, moving between pages keeps the current calculation. History, tape, favourites, settings and your manual prices/rates stay on your phone. Internet is used for update checks and live currency, crypto, gold and silver prices. Voice uses your phone speech recognition, which may use internet on some phones. Timer and update notifications are created on-device. This app does not collect or send personal data."))
                            .setPositiveButton(L("ঠিক আছে", "OK"), null).create();
                    d.show(); styleDialog(d);
                }));
        moreCard.addView(divider());
        moreCard.addView(settingRow("🐞", catColors("🧮 গণিত"),
                L("সমস্যা জানান", "Bug Report"),
                L("সমস্যার কথা ডেভেলপারকে জানান",
                        "Tell the developer about a problem"), "›", () -> {
                    Intent i = new Intent(Intent.ACTION_SENDTO,
                            Uri.parse("mailto:whyitworks.science@gmail.com"));
                    i.putExtra(Intent.EXTRA_SUBJECT,
                            "My Calculator Pro v" + VERSION + " — Bug Report");
                    i.putExtra(Intent.EXTRA_TEXT,
                            "Assalamu alaikum, I found a problem:\n\n"
                            + "What happened:\n\nPhone: "
                            + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
                            + "\nAndroid: " + android.os.Build.VERSION.RELEASE
                            + "\nApp version: " + VERSION + "\n");
                    try { startActivity(i); }
                    catch (Exception e) { toast(L("ইমেইল অ্যাপ পাওয়া যায়নি",
                            "No email app found")); }
                }));
        moreCard.addView(divider());
        moreCard.addView(settingRow("👨‍💻", catColors("❤️ শরীর"), "Developer Info",
                L("Md. Mashrafe Fardoush • আমার অন্য অ্যাপগুলো",
                        "Md. Mashrafe Fardoush • My other apps"),
                "›", this::showDeveloper));
        content.addView(moreCard);
        TextView foot = tv("My Calculator Pro • " + L("সংস্করণ ", "Version ")
                + Lang.num(VERSION) + " • © "
                + Lang.num(String.valueOf(Calendar.getInstance().get(Calendar.YEAR))),
                11, th.muted, false, Gravity.CENTER);
        foot.setPadding(0, dp(18), 0, 0);
        content.addView(foot);
    }

    AlertDialog featuresDialog;
    void showFeatures() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = col(); l.setPadding(dp(18), dp(16), dp(18), dp(10));
        l.addView(tv(L("🌟  সব ফিচার", "🌟  All Features"), 19, th.text, true, Gravity.START));
        l.addView(tv("🧮 Basic calculator — big keys, brackets, %, ANS, memory (MC/MR/M+/M−), voice হিসাব, calculation tape",
                13, th.muted, false, Gravity.START));
        for (String c : CATS) {
            int[] cc = catColors(c);
            LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(tv(catIcon(c) + "  " + c, 15, th.text, true, Gravity.START));
            head.addView(hSpacer());
            int cnt = 0;
            for (Tool t : tools()) if (t.cat.equals(c)) cnt++;
            head.addView(chip(cnt + "", cc[0], cc[1], 0xFFFFFFFF));
            LinearLayout.LayoutParams hp = lp(-1, -2); hp.setMargins(0, dp(14), 0, dp(6));
            l.addView(head, hp);
            LinearLayout wrap = col();
            LinearLayout r = null; int inRow = 0;
            for (Tool t : tools()) {
                if (!t.cat.equals(c)) continue;
                if (inRow == 0) { r = row(); wrap.addView(r); }
                Button chipTv = pillBtn(t.name, th.card2, th.card, th.text, 11, 999);
                chipTv.setBackground(ripple(grad(th.card2, th.card, 999, cc[0]), 999));
                android.graphics.drawable.Drawable idr = Icons.drawable(Icons.keyForTool(t.id), th.dark);
                idr.setBounds(0, 0, dp(26), dp(26));
                chipTv.setCompoundDrawables(idr, null, null, null);
                chipTv.setCompoundDrawablePadding(dp(6));
                final Tool ft = t;
                chipTv.setOnClickListener(v -> {
                    if (featuresDialog != null) featuresDialog.dismiss();
                    openTool(ft);
                });
                chipTv.setMaxLines(2);
                LinearLayout.LayoutParams p = lpw(1);
                p.height = -2; chipTv.setMinHeight(dp(48));
                p.setMargins(dp(3), dp(3), dp(3), dp(3));
                r.addView(chipTv, p);
                inRow = (inRow + 1) % 2;
            }
            l.addView(wrap);
        }
        l.addView(tv("\n⭐ Favourite • 🕘 Recent • 🔍 Search (সব category)\n🕘 History cards with copy/delete\n🎨 White / Dark / System\n🔄 In-app update\n🧮 টাকার হিসাব 2 decimal পর্যন্ত, HALF_UP rounding (2.675 → 2.68)",
                13, th.muted, false, Gravity.START));
        sv.addView(l); dialogScroll("features", sv);
        AlertDialog d = new AlertDialog.Builder(this).setView(sv)
                .setPositiveButton("OK", null).create();
        featuresDialog = d;
        d.show(); styleDialog(d);
    }

    // id, formula, explanation BN, explanation EN, example — every tool
    static final String[][] FORMULAS = {
        {"emi", "EMI = P × r(1+r)ⁿ ÷ ((1+r)ⁿ − 1)", "P = ঋণ, r = মাসিক সুদের হার, n = মাস", "P loan, r monthly rate, n months", "1,00,000 টাকা, 12%, 12 মাস → EMI 8,884.88"},
        {"sinterest", "সুদ = P × R × T ÷ 100", "সরল সুদ: মূল টাকা × হার × বছর", "Simple interest: principal × rate × years", "10,000 × 10% × 2 বছর = 2,000"},
        {"cinterest", "A = P × (1 + R/100)ᵀ", "চক্রবৃদ্ধি: সুদের ওপর সুদ", "Compound: interest on interest", "10,000, 10%, 2 বছর = 12,100"},
        {"discount", "দিতে হবে = দাম × (100 − ছাড়%) ÷ 100", "ছাড় বাদে আসল দেওয়ার টাকা", "Price after discount", "1,000 টাকায় 20% ছাড় = 800"},
        {"profit", "লাভ% = (বিক্রি − কেনা) ÷ কেনা × 100", "কেনা দামের ওপর লাভের শতাংশ", "Profit percent on cost price", "কেনা 800, বিক্রি 1,000 → লাভ 25%"},
        {"zakat", "যাকাত = মোট সম্পদ × 2.5%", "নিসাব পূর্ণ হলে সম্পদের 2.5%", "2.5% of wealth above nisab", "4,00,000 টাকায় যাকাত 10,000"},
        {"tax", "VAT = দাম × হার% ÷ 100", "দামের ওপর করের পরিমাণ", "Tax amount on price", "1,000 টাকায় 15% VAT = 150"},
        {"split", "প্রতি জন = (বিল + টিপ) ÷ জনসংখ্যা", "বিল ভাগ করে প্রতি জনের অংশ", "Bill plus tip divided by people", "1,000 টাকা 4 জনে = 250 করে"},
        {"electricity", "বিল = Σ(ধাপের unit × ধাপের দর) + চার্জ", "সরকারি ধাপ অনুযায়ী unit-এর দাম", "Slab-wise unit price plus charges", "100 unit ≈ 543.50 টাকা (চার্জ ছাড়া)"},
        {"fuel", "খরচ = দূরত্ব ÷ mileage × তেলের দাম", "কত লিটার লাগবে, তার দাম", "Litres needed times fuel price", "100 km, 20 km/L, 120 টাকা/L = 600"},
        {"salary", "দৈনিক = মাসিক ÷ কর্মদিবস", "মাসের বেতন থেকে দিন/ঘণ্টার হিসাব", "Daily and hourly pay from monthly", "30,000 ÷ 26 দিন = 1,153.85/দিন"},
        {"unitprice", "একক দাম = মোট দাম ÷ পরিমাণ", "কোনটা সস্তা, একক দামে তুলনা", "Compare price per unit", "500g 100 টাকা বনাম 1kg 180 → 1kg সস্তা"},
        {"land", "1 বিঘা = 20 কাঠা = 33 শতাংশ", "জমির একক বদল: কাঠা, বিঘা, একর", "Land units: katha, bigha, acre", "2 বিঘা = 40 কাঠা = 66 শতাংশ"},
        {"construction", "ইট ≈ দেয়ালের আয়তন ÷ ইটের আয়তন", "দেয়াল অনুযায়ী ইট, সিমেন্ট, বালি (আনুমানিক)", "Bricks, cement, sand estimate", "10×10 ft দেয়ালে আনুমানিক হিসাব"},
        {"percent", "শতাংশ = মান × % ÷ 100", "কোনো মানের শতকরা অংশ", "Percent of a value", "200-এর 15% = 30"},
        {"average", "গড় = সব সংখ্যার যোগ ÷ কয়টা সংখ্যা", "সব যোগ করে সংখ্যা দিয়ে ভাগ", "Sum divided by count", "10, 20, 30 → গড় 20"},
        {"ratio", "অনুপাত = a÷g : b÷g (g = GCD)", "দুই সংখ্যাকে ছোট অনুপাতে আনা", "Simplify ratio by GCD", "12:18 = 2:3"},
        {"gpa", "CGPA = Σ(point × credit) ÷ Σcredit", "credit অনুযায়ী ওজন দিয়ে গড়", "Credit-weighted grade average", "3.75 (3cr) + 4.00 (3cr) = 3.88"},
        {"marks", "শতাংশ = পাওয়া নম্বর ÷ মোট নম্বর × 100", "নম্বর থেকে শতাংশ ও grade", "Marks percent and grade", "450/500 = 90% → A+"},
        {"bmi", "BMI = ওজন(kg) ÷ উচ্চতা(m)²", "উচ্চতা অনুযায়ী ওজন ঠিক আছে কি না", "Weight for height check", "70kg, 170cm → BMI 24.22"},
        {"bmr", "BMR = 10×ওজন + 6.25×উচ্চতা − 5×বয়স + ধ্রুবক", "বিশ্রামে শরীরের calorie খরচ (Mifflin–St Jeor)", "Resting calorie burn", "70kg, 170cm, 25 বছর (পুরুষ) ≈ 1,668"},
        {"age", "বয়স = এখন − জন্মতারিখ ও জন্মের সময়", "বছর, মাস, দিন, ঘণ্টা, মিনিট, সেকেন্ড পর্যন্ত live বয়স", "Exact live age to the second", "জন্ম 1 Jan 2000, সকাল 10:30:45 → এখন পর্যন্ত প্রতি সেকেন্ডে হিসাব"},
        {"water", "পানি = ওজন × 35 ml + ব্যায়ামে বাড়তি", "দিনে কত পানি পান করা উচিত", "Daily water need", "70kg → প্রায় 2.45 লিটার"},
        {"birthday", "বাকি দিন = পরের জন্মদিন − আজ", "পরের জন্মদিন আসতে কত দিন", "Days to next birthday", "জন্মদিন 15 Aug → বাকি দিন গোনা"},
        {"sleep", "ঘুমের cycle = 90 মিনিট করে", "90 মিনিটের cycle শেষে উঠলে সতেজ লাগে", "Wake at end of 90-min cycles", "11:00 pm ঘুম → 6:30 am ওঠা ভালো"},
        {"petage", "কুকুর: 15 + 9 + (বছর−2)×5", "পোষা প্রাণীর বয়স মানুষের বছরে", "Pet age in human years", "5 বছরের কুকুর ≈ 39 মানুষ-বছর"},
        {"steps", "দূরত্ব = step × ধাপের দৈর্ঘ্য", "step থেকে km ও calorie", "Steps to distance and calories", "10,000 step ≈ 7.6 km"},
        {"conv1", "1 kg = 1,000 g = 2.20462 lb", "ওজনের একক বদল", "Weight units", "50 kg = 110.23 lb"},
        {"planet", "ওজন₂ = ওজন₁ × g₂ ÷ g₁", "গ্রহের মাধ্যাকর্ষণ অনুযায়ী ওজন", "Weight by planet gravity", "পৃথিবীতে 50kg → Mars-এ 18.92kg"},
        {"cooking", "1 cup = 236.59 ml, 1 tbsp = 14.79 ml", "রান্নার মাপ: cup, চামচ, ml", "Cooking measures", "2 cup = 473 ml"},
        {"gold", "দাম = gram × (spot $/oz ÷ 31.1034768 × USD rate × karat ÷ 24)", "সোনার ওজন ও live দামে আনুমানিক মূল্য", "Gold weight and estimated live price", "2 ভরি 22K = 23.328 g, খাঁটি 21.384 g"},
        {"conv0", "1 km = 1,000 m, 1 mile = 1.609 km", "দৈর্ঘ্যের একক বদল", "Length units", "5 km = 3.11 mile"},
        {"conv3", "1 acre = 4,046.86 m²", "ক্ষেত্রফলের একক বদল", "Area units", "1 acre = 100 শতাংশ"},
        {"conv4", "1 litre = 1,000 ml, 1 gallon = 3.785 L", "আয়তনের একক বদল", "Volume units", "2 L = 0.53 gallon"},
        {"conv2", "°F = °C × 9/5 + 32", "তাপমাত্রার একক বদল", "Temperature units", "37°C = 98.6°F"},
        {"energy", "1 kWh = 3.6 MJ, 1 hp = 745.7 W", "শক্তি ও ক্ষমতার একক বদল", "Energy and power units", "1 kWh = 3,600 kJ"},
        {"pressure", "1 atm = 101.325 kPa = 14.696 psi", "চাপের একক বদল", "Pressure units", "1 atm = 760 mmHg"},
        {"shoe", "UK size ≈ পায়ের দৈর্ঘ্য(cm) থেকে table", "পায়ের মাপ থেকে জুতার size", "Shoe size from foot length", "26 cm পা → UK 8 প্রায়"},
        {"clothing", "বুকের মাপ inch → S/M/L/XL table", "শরীরের মাপ থেকে জামার size", "Clothing size chart", "বুক 40 inch → L প্রায়"},
        {"ring", "US size = (পরিধি mm − 36.54) ÷ 2.55", "আঙুলের পরিধি থেকে আংটির size", "Ring size from circumference", "54 mm পরিধি → US 7 প্রায়"},
        {"screen", "PPI = √(w² + h²) ÷ diagonal inch", "screen কতটা sharp, তার মাপ", "Screen sharpness", "1080×2400, 6.5 inch → 405 PPI"},
        {"gcdlcm", "GCD × LCM = a × b", "সবচেয়ে বড় সাধারণ গুণনীয়ক ও ছোট গুণিতক", "Greatest common divisor, least multiple", "12 ও 18 → GCD 6, LCM 36"},
        {"prime", "√n পর্যন্ত ভাগ যায় কি না দেখা", "সংখ্যাটা মৌলিক কি না যাচাই", "Prime number check", "97 মৌলিক, 91 = 7×13"},
        {"fraction", "a/b + c/d = (ad + bc) ÷ bd", "ভগ্নাংশ যোগ, বিয়োগ, গুণ, ভাগ", "Fraction arithmetic", "1/2 + 1/3 = 5/6"},
        {"power", "xⁿ, √x, x^(1/n)", "ঘাত ও বর্গমূল/ঘনমূল", "Power and root", "2¹⁰ = 1,024, √144 = 12"},
        {"factorial", "n! = 1 × 2 × 3 × … × n", "1 থেকে n পর্যন্ত সব গুণ", "Product 1 to n", "5! = 120"},
        {"words", "সংখ্যা → স্থানমান অনুযায়ী কথায়", "চেকের জন্য সংখ্যা কথায় লেখা", "Number in words", "12,500 = বারো হাজার পাঁচ শত"},
        {"roman", "I=1, V=5, X=10, L=50, C=100, D=500, M=1000", "রোমান সংখ্যায় বদল", "Roman numerals", "2026 = MMXXVI"},
        {"datecalc", "পার্থক্য = শেষ তারিখ − শুরুর তারিখ", "দুই তারিখের মাঝে কত দিন", "Days between dates", "1 Jan থেকে 31 Dec = 364 দিন"},
        {"timecalc", "1 ঘণ্টা = 60 মিনিট = 3,600 সেকেন্ড", "সময় যোগ-বিয়োগ", "Add and subtract time", "1:30 + 0:45 = 2:15"},
        {"stopwatch", "elapsed = এখন − শুরুর সময়", "lapসহ সময় মাপা, timer countdown", "Measure elapsed time", "lap 1: 00:32.5"},
        {"conv6", "1 দিন = 24 ঘণ্টা = 1,440 মিনিট", "সময়ের একক বদল", "Time units", "2.5 ঘণ্টা = 150 মিনিট"},
        {"conv5", "km/h ÷ 3.6 = m/s", "গতির একক বদল", "Speed units", "72 km/h = 20 m/s"},
        {"speedtime", "সময় = দূরত্ব ÷ গতি", "কতক্ষণে পৌঁছাবেন তার হিসাব", "Travel time", "120 km, 40 km/h → 3 ঘণ্টা"},
        {"tape", "মোট = সব হিসাবের result যোগ", "কাগজের tape-এর মতো পরপর হিসাব", "Running total of calculations", "100 + 250 + 75 = 425"},
        {"voice", "কথা → সংখ্যা ও চিহ্ন → হিসাব", "মুখে বললেই হিসাব হয়ে যায়", "Speak a calculation", "“পাঁচশো পঞ্চাশ যোগ দশ” = 560"},
        {"bazar", "মোট = Σ(জিনিসের দাম), বাকি = দেওয়া − মোট", "বাজারের list-এর মোট ও ফেরত", "Market list total and change", "মোট 850, দেওয়া 1,000 → ফেরত 150"},
        {"thunder", "দূরত্ব(km) = সেকেন্ড × 343 ÷ 1,000", "বজ্রের শব্দ আসতে দেরি থেকে দূরত্ব", "Lightning distance from delay", "3 সেকেন্ড → প্রায় 1.03 km"},
        {"quake", "শক্তির অনুপাত = 10^(1.5 × magnitude পার্থক্য)", "দুই ভূমিকম্পের শক্তির তুলনা", "Earthquake energy comparison", "M7 বনাম M6 → 31.6 গুণ শক্তি"},
        {"planetage", "বয়স₂ = বয়স₁ × পৃথিবীর বছর ÷ গ্রহের বছর", "অন্য গ্রহে আপনার বয়স কত", "Age on other planets", "পৃথিবীতে 20 → Mars-এ 10.6 বছর"},
        {"currency", "পাবেন = পরিমাণ × হার(to) ÷ হার(from)", "যেকোনো মুদ্রা/crypto থেকে যেকোনোটায়", "Any currency to any currency", "100 USD → BDT live rate-এ"},
        {"data", "1 GB = 1,024 MB, download সময় = size ÷ speed", "data-র একক ও download সময়", "Data units and download time", "1 GB, 10 Mbps → প্রায় 13.7 মিনিট"},
        {"liveprices", "ভরি দাম = gram দাম × 11.664", "সোনা-রুপার live দাম থেকে ভরির দাম", "Live gold/silver price per vori", "gram 12,000 → ভরি 1,39,968"},
    };

    void renderFormulas() {
        LinearLayout l = col(); l.setPadding(dp(0), dp(4), dp(0), dp(20));
        l.addView(tv(L("📐 সূত্রের তালিকা", "📐 Formula List"), 20, th.text, true, Gravity.START));
        long at = sp.getLong("formula_page_at", 0);
        l.addView(tv(L("সব tool-এর সূত্র এক জায়গায় — চাপলেই সেই tool খুলবে।",
                "Every tool formula in one place — tap to open that tool.")
                + (at > 0 ? "\n" + updatedLine(at) : ""),
                12, th.muted, false, Gravity.START));
        EditText search = new EditText(this);
        search.setHint(L("সূত্র খুঁজুন — উদাহরণ: BMI", "Search formulas — example: BMI"));
        search.setText(formulaSearch);
        search.setSelection(formulaSearch.length());
        search.setTextColor(th.text); search.setHintTextColor(th.muted);
        search.setBackground(grad(th.card2, th.card, 999, th.line));
        search.setPadding(dp(16), dp(6), dp(16), dp(6)); search.setSingleLine(true);
        LinearLayout.LayoutParams sp2 = lp(-1, dp(48)); sp2.topMargin = dp(10);
        l.addView(search, sp2);
        preserveOnType(search, () -> {
            formulaSearch = search.getText().toString();
            focusFormulaSearch = true; renderKeepScroll();
        });
        if (focusFormulaSearch) {
            focusFormulaSearch = false;
            search.post(() -> { search.requestFocus();
                android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(search,
                    android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT); });
        }
        String q = formulaSearch.trim();
        int serial = 0, shown = 0;
        for (int ci = 0; ci < CATS.length; ci++) {
            String c = CATS[ci];
            java.util.List<Tool> inCat = new ArrayList<>();
            for (Tool t : tools()) if (t.cat.equals(c)) inCat.add(t);
            boolean headShown = false;
            for (Tool t : inCat) {
                serial++;
                String[] f = null;
                for (String[] e : FORMULAS) if (e[0].equals(t.id)) f = e;
                if (f == null) continue;
                String hay = t.name + " " + f[1] + " " + f[2] + " " + f[3];
                if (!q.isEmpty() && !SearchEngine.matches(q, hay)
                        && !SearchEngine.matches(q, toolKeywords(t))) continue;
                if (!headShown) {
                    headShown = true;
                    LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
                    head.setPadding(dp(2), dp(16), dp(2), dp(6));
                    View civ = Icons.make(this, Icons.keyForCategory14(ci), 26, th.dark);
                    LinearLayout.LayoutParams cip = lp(dp(26), dp(26)); cip.rightMargin = dp(8);
                    head.addView(civ, cip);
                    head.addView(tv(tr(c) + "  (" + inCat.size() + ")", 14, th.accent, true, Gravity.START));
                    l.addView(head);
                }
                shown++;
                LinearLayout card = row(); card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackground(ripple(grad(th.card, th.card2, 18, th.line), 18));
                card.setElevation(dp(3)); card.setPadding(dp(12), dp(10), dp(12), dp(10));
                TextView badge = tv(Lang.num(serial), 12, 0xFF1A1206, true, Gravity.CENTER);
                badge.setBackground(ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
                LinearLayout.LayoutParams bp = lp(dp(30), dp(30)); bp.rightMargin = dp(10);
                card.addView(badge, bp);
                View iv = Icons.make(this, Icons.keyForTool(t.id), 36, th.dark);
                iv.setContentDescription(t.name + " icon");
                LinearLayout.LayoutParams ivp = lp(dp(36), dp(36)); ivp.rightMargin = dp(10);
                card.addView(iv, ivp);
                LinearLayout tx = col();
                tx.addView(tv(tr(t.name), 14, th.text, true, Gravity.START));
                TextView fv = tv(f[1], 13, th.accent, true, Gravity.START);
                fv.setTypeface(Typeface.MONOSPACE); fv.setPadding(0, dp(3), 0, dp(2));
                tx.addView(fv);
                tx.addView(tv(L(f[2], f[3]), 12, th.muted, false, Gravity.START));
                tx.addView(tv(L("উদাহরণ: ", "Example: ") + f[4], 12, th.muted, false, Gravity.START));
                card.addView(tx, lpw(1));
                card.addView(tv("›", 17, th.muted, true, Gravity.CENTER));
                final Tool ft = t;
                card.setOnClickListener(v -> openTool(ft));
                pressFx(card);
                LinearLayout.LayoutParams cp = lp(-1, -2); cp.setMargins(0, dp(3), 0, dp(3));
                l.addView(card, cp);
            }
        }
        if (shown == 0)
            l.addView(tv(L("কিছু পাওয়া যায়নি", "Nothing found"), 14, th.muted, false, Gravity.CENTER));
        content.addView(l);
    }

    void showMenu() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = col(); l.setPadding(dp(16), dp(14), dp(16), dp(8));
        // Smooth expand/collapse without flicker or overlap.
        android.animation.LayoutTransition lt = new android.animation.LayoutTransition();
        lt.setDuration(180);
        lt.enableTransitionType(android.animation.LayoutTransition.CHANGING);
        l.setLayoutTransition(lt);
        l.addView(tv(L("☰  মেনু — সব ফিচার", "☰  Menu — all features"),
                18, th.text, true, Gravity.START));
        EditText menuSearch = new EditText(this);
        menuSearch.setHint(L("মেনুতে খুঁজুন — উদাহরণ: সূত্র",
                "Search menu — example: Formula"));
        menuSearch.setTextColor(th.text); menuSearch.setHintTextColor(th.muted);
        menuSearch.setBackground(grad(th.card2, th.card, 999, th.line));
        menuSearch.setPadding(dp(16), dp(6), dp(16), dp(6)); menuSearch.setSingleLine(true);
        LinearLayout.LayoutParams msp = lp(-1, dp(48)); msp.topMargin = dp(10);
        l.addView(menuSearch, msp);
        final AlertDialog[] holder = new AlertDialog[1];

        // One menu row into any parent; tag carries searchable text.
        java.util.function.BiConsumer<LinearLayout, Object[]> addRow = (parent, spec) -> {
            String label = (String) spec[0];
            Runnable action = (Runnable) spec[1];
            String keywords = spec.length > 2 ? (String) spec[2] : label;
            LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(ripple(grad(th.card2, th.card, 16, th.line), 16));
            r.setPadding(dp(12), dp(8), dp(12), dp(8));
            int spIdx = label.indexOf("  ");
            String text = spIdx > 0 ? label.substring(spIdx + 2) : label;
            String menuKey = "calculator";
            for (Tool mt : tools()) if (mt.name.equals(text)) menuKey = Icons.keyForTool(mt.id);
            if (text.contains("Search") || text.contains("খুঁজুন")) menuKey = "search";
            else if (text.contains("History") || text.contains("ইতিহাস")) menuKey = "history";
            else if (text.contains("Settings") || text.contains("সেটিংস")) menuKey = "settings";
            else if (text.contains("Developer")) menuKey = "developer";
            else if (text.contains("Formula") || text.contains("সূত্র")) menuKey = "formula";
            else if (text.contains("Feature") || text.contains("ফিচার")) menuKey = "features";
            View iv = Icons.make(this, menuKey, 34, th.dark);
            iv.setContentDescription(text + " icon");
            LinearLayout.LayoutParams ivp = lp(dp(34), dp(34));
            ivp.rightMargin = dp(10);
            r.addView(iv, ivp);
            r.addView(tv(text, 14, th.text, false, Gravity.START), lpw(1));
            r.addView(tv("›", 17, th.muted, true, Gravity.CENTER));
            r.setTag(keywords);
            r.setContentDescription(text);
            r.setOnClickListener(v -> { if (holder[0] != null) holder[0].dismiss(); action.run(); });
            pressFx(r);
            LinearLayout.LayoutParams rp = lp(-1, -2); rp.setMargins(0, dp(3), 0, dp(3));
            parent.addView(r, rp);
        };

        // Home / Formula / Settings at the top.
        addRow.accept(l, new Object[]{"🧮  " + L("ক্যালকুলেটর (হোম)", "Calculator (Home)"),
                (Runnable) () -> showPage("home")});
        addRow.accept(l, new Object[]{"📐  " + L("সূত্রের তালিকা", "Formula list"),
                (Runnable) () -> {
                    sp.edit().putLong("formula_page_at", System.currentTimeMillis()).apply();
                    showPage("formulas"); }});
        addRow.accept(l, new Object[]{"⚙️  " + L("সেটিংস", "Settings"),
                (Runnable) () -> showPage("settings")});
        addRow.accept(l, new Object[]{"🔍  " + L("খুঁজুন", "Search"),
                (Runnable) () -> { focusToolSearch = true; showPage("tools"); }});

        // 14 categories, collapsed by default. Tap a category row to
        // expand its tools; tap again to collapse.
        final java.util.List<View> catHeaders = new ArrayList<>();
        final java.util.List<LinearLayout> catBodies = new ArrayList<>();
        final java.util.List<String> catNames = new ArrayList<>();
        final java.util.Set<Integer> expanded = new java.util.HashSet<>();
        for (int ci = 0; ci < CATS.length; ci++) {
            final String c = CATS[ci];
            final int catIndex = ci;
            int cnt = 0;
            for (Tool t : tools()) if (t.cat.equals(c)) cnt++;
            LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
            head.setBackground(ripple(grad(th.card, th.card2, 18, th.line), 18));
            head.setElevation(dp(3));
            head.setPadding(dp(12), dp(9), dp(12), dp(9));
            View icon = Icons.make(this, Icons.keyForCategory14(ci), 40, th.dark);
            icon.setContentDescription(c + " icon");
            LinearLayout.LayoutParams icp = lp(dp(40), dp(40)); icp.rightMargin = dp(10);
            head.addView(icon, icp);
            LinearLayout mid = col();
            mid.addView(tv(c, 15, th.text, true, Gravity.START));
            mid.addView(tv(Lang.num(String.valueOf(cnt)) + L("টি টুল", " tools"),
                    11, th.muted, false, Gravity.START));
            head.addView(mid, lpw(1));
            int[] cc = catColors(c);
            head.addView(chip(Lang.num(String.valueOf(cnt)), cc[0], cc[1], 0xFFFFFFFF));
            TextView arrow = tv("▼", 15, th.accent, true, Gravity.CENTER);
            arrow.setPadding(dp(10), 0, dp(2), 0);
            head.addView(arrow);
            head.setTag(c);
            head.setContentDescription(c + ", " + cnt + " tools, "
                    + L("বন্ধ আছে, খুলতে চাপুন", "collapsed, tap to expand"));
            LinearLayout.LayoutParams hp = lp(-1, -2); hp.setMargins(0, dp(6), 0, dp(2));
            l.addView(head, hp);

            LinearLayout body = col();
            body.setPadding(dp(18), 0, 0, dp(4));
            body.setVisibility(View.GONE);
            android.animation.LayoutTransition bt = new android.animation.LayoutTransition();
            bt.setDuration(160);
            body.setLayoutTransition(bt);
            for (Tool t : tools()) {
                if (!t.cat.equals(c)) continue;
                final Tool ft = t;
                addRow.accept(body, new Object[]{t.icon + "  " + t.name,
                        (Runnable) () -> openTool(ft), toolKeywords(t)});
            }
            l.addView(body);
            catHeaders.add(head); catBodies.add(body); catNames.add(c);
            head.setOnClickListener(v -> {
                boolean open = !expanded.contains(catIndex);
                if (open) expanded.add(catIndex); else expanded.remove(catIndex);
                body.setAlpha(0f); body.setTranslationY(open ? -dp(8) : 0);
                body.setVisibility(open ? View.VISIBLE : View.GONE);
                if (open && !reducedMotion())
                    body.animate().alpha(1f).translationY(0f).setDuration(170).start();
                else { body.setAlpha(1f); body.setTranslationY(0f); }
                arrow.animate().rotation(open ? 180f : 0f)
                        .setDuration(reducedMotion() ? 0 : 170).start();
                head.setContentDescription(c + ", "
                        + L(open ? "খোলা আছে, বন্ধ করতে চাপুন"
                                 : "বন্ধ আছে, খুলতে চাপুন",
                            open ? "expanded, tap to collapse"
                                 : "collapsed, tap to expand"));
            });
            pressFx(head);
        }

        addRow.accept(l, new Object[]{"🕘  " + L("ইতিহাস", "History"),
                (Runnable) () -> showPage("history")});
        addRow.accept(l, new Object[]{"🌟  " + L("সব ফিচার", "All Features"),
                (Runnable) this::showFeatures});
        addRow.accept(l, new Object[]{"👨‍💻  Developer Info",
                (Runnable) this::showDeveloper});

        menuSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int e) {}
            public void onTextChanged(CharSequence a, int b, int c, int e) {
                String q = a.toString().trim();
                // Top/bottom rows: direct label match.
                for (int i = 0; i < l.getChildCount(); i++) {
                    View child = l.getChildAt(i);
                    if (catHeaders.contains(child) || catBodies.contains(child)) continue;
                    Object tag = child.getTag();
                    if (tag instanceof String)
                        child.setVisibility(q.isEmpty()
                                || SearchEngine.matches(q, (String) tag)
                                ? View.VISIBLE : View.GONE);
                }
                // Categories: search auto-expands matching tools directly.
                for (int ci = 0; ci < catBodies.size(); ci++) {
                    LinearLayout body = catBodies.get(ci);
                    View head = catHeaders.get(ci);
                    if (q.isEmpty()) {
                        head.setVisibility(View.VISIBLE);
                        body.setVisibility(expanded.contains(ci)
                                ? View.VISIBLE : View.GONE);
                        for (int j = 0; j < body.getChildCount(); j++)
                            body.getChildAt(j).setVisibility(View.VISIBLE);
                        continue;
                    }
                    boolean catMatch = SearchEngine.matches(q, catNames.get(ci));
                    int shown = 0;
                    for (int j = 0; j < body.getChildCount(); j++) {
                        View rowV = body.getChildAt(j);
                        Object tag = rowV.getTag();
                        boolean match = catMatch || (tag instanceof String
                                && SearchEngine.matches(q, (String) tag));
                        rowV.setVisibility(match ? View.VISIBLE : View.GONE);
                        if (match) shown++;
                    }
                    head.setVisibility(shown > 0 ? View.VISIBLE : View.GONE);
                    body.setVisibility(shown > 0 ? View.VISIBLE : View.GONE);
                    body.setAlpha(1f); body.setTranslationY(0f);
                }
            }
            public void afterTextChanged(Editable e) {}
        });
        sv.addView(l); dialogScroll("menu", sv);
        AlertDialog d = new AlertDialog.Builder(this).setView(sv)
                .setNegativeButton(L("বন্ধ করুন", "Close"), null).create();
        holder[0] = d;
        d.show(); styleDialog(d);
    }

    void showDeveloper() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = col(); l.setPadding(dp(18), dp(16), dp(18), dp(12));
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        // gradient identity header
        LinearLayout head = col(); head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setBackground(grad3(0xFF0A3D28, 0xFF116B42, 0xFF0E5A63, 26, 0xFFD9A62E));
        head.setElevation(dp(8));
        head.setPadding(dp(16), dp(18), dp(16), dp(16));
        ImageView iv = new ImageView(this);
        try { iv.setImageResource(R.drawable.dev_photo); } catch (Exception ignored) {}
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setClipToOutline(true);
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        FrameLayout ring = new FrameLayout(this);
        ring.setBackground(ovalGrad(0xFFF6DE9C, 0xFFD9A62E, 0));
        ring.setElevation(dp(6));
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(92), dp(92));
        ip.gravity = Gravity.CENTER; ring.addView(iv, ip);
        head.addView(ring, lp(dp(104), dp(104)));
        TextView cap = tv("DESIGNED & DEVELOPED BY", 10, 0xFFF2D98C, true, Gravity.CENTER);
        cap.setLetterSpacing(0.22f); cap.setPadding(0, dp(12), 0, 0);
        head.addView(cap);
        head.addView(tv("Md. Mashrafe Fardoush", 20, 0xFFFFF8E7, true, Gravity.CENTER));
        head.addView(tv("My Calculator Pro • Version " + VERSION + "\nPlatform: Android  •  © " + Calendar.getInstance().get(Calendar.YEAR) + "\n" + L("এই app-টা ৮ নম্বর, তাই list-এ ৭-এর পর ৯", "This app is No. 8, so the list jumps 7 to 9"),
                12, 0xFFC9D8C5, false, Gravity.CENTER));
        l.addView(head, lp(-1, -2));
        TextView appsTitle = tv("📱  আমার অন্য Appগুলো", 15, th.text, true, Gravity.START);
        appsTitle.setPadding(dp(2), dp(16), dp(2), dp(6));
        l.addView(appsTitle);
        String[][] apps = {
            {"1", "My Strength Builder", "You are stronger than the urge.", "https://github.com/Mashrafe0274/my-strength-builder-updates/releases/latest/download/My-Strength-Builder.apk", "Open Now"},
            {"2", "My Step Counter", "Walk daily, stay healthy.", "https://github.com/Mashrafe0274/MyStepCounter/releases/latest/download/MyStepCounter.apk", "Open Now"},
            {"3", "My Expense", "Track easily, spend wisely.", "https://github.com/Mashrafe0274/MyExpense/releases/latest/download/MyExpense.apk", "Open Now"},
            {"4", "My Social Tracker", "All your social followers in one place.", "https://github.com/Mashrafe0274/MySocialTracker/releases/latest/download/MySocialTracker.apk", "Open Now"},
            {"5", "My Gaming App", "Play, win, level up.", "https://github.com/Mashrafe0274/MyGamingApp/releases/latest/download/MyGamingApp.apk", "Play Now"},
            {"6", "My GK Master", "Grow knowledge, be a Master.", "https://github.com/Mashrafe0274/MyGKMaster/releases/latest/download/MyGKMaster.apk", "Open Now"},
            {"7", "My Weather App", "Weather, alerts and disasters.", "https://github.com/Mashrafe0274/MyWeatherApp/releases/latest/download/MyWeatherApp.apk", "Open Now"},
            {"9", "My Ramadan", "Sehri, Iftar, Quran and duas.", "https://github.com/Mashrafe0274/MyRamadan/releases/latest/download/MyRamadan.apk", "Open Now"},
        };
        int[] logos = {R.drawable.promo_strength_builder, R.drawable.promo_step_counter,
            R.drawable.promo_expense, R.drawable.promo_social_tracker, R.drawable.promo_gaming_app,
            R.drawable.promo_gk_master, R.drawable.promo_weather_app, R.drawable.promo_ramadan};
        for (int i = 0; i < apps.length; i++) {
            String[] a = apps[i];
            LinearLayout r = row(); r.setGravity(Gravity.CENTER_VERTICAL);
            r.setBackground(grad(th.card, th.card2, 20, th.line));
            r.setElevation(dp(4));
            r.setPadding(dp(12), dp(10), dp(12), dp(10));
            // Actual app logo, prominent; serial is only a small corner badge.
            FrameLayout logoBox = new FrameLayout(this);
            ImageView logo = new ImageView(this);
            logo.setImageResource(logos[i]);
            logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            logo.setContentDescription(a[1] + " logo");
            logo.setClipToOutline(true);
            logo.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(14));
                }
            });
            logo.setElevation(dp(3));
            FrameLayout.LayoutParams logoLp = new FrameLayout.LayoutParams(dp(56), dp(56));
            logoLp.gravity = Gravity.TOP | Gravity.START;
            logoBox.addView(logo, logoLp);
            TextView num = tv(a[0], 10, 0xFFFFFFFF, true, Gravity.CENTER);
            num.setBackground(ovalGrad(th.accent, th.accent2, 0));
            num.setPadding(0, 0, 0, 0);
            num.setElevation(dp(5));
            FrameLayout.LayoutParams numLp = new FrameLayout.LayoutParams(dp(20), dp(20));
            numLp.gravity = Gravity.BOTTOM | Gravity.END;
            logoBox.addView(num, numLp);
            r.addView(logoBox, lp(dp(62), dp(62)));
            LinearLayout mid = col();
            TextView t1 = tv(a[1], 14, th.text, true, Gravity.START);
            t1.setPadding(dp(12), 0, 0, 0); mid.addView(t1);
            TextView t2 = tv(a[2], 11, th.muted, false, Gravity.START);
            t2.setPadding(dp(12), dp(1), 0, 0); mid.addView(t2);
            r.addView(mid, lpw(1));
            Button open = a[4].equals("Play Now")
                    ? pillBtn(a[4], th.eq1, th.eq2, th.eqText, 12, 999)
                    : pillBtn(a[4], th.op1, th.op2, th.opText, 12, 999);
            final String url = a[3];
            Runnable openUrl = () -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
                catch (Exception e) { toast("No browser found to open the link"); }
            };
            open.setOnClickListener(v -> openUrl.run());
            r.setOnClickListener(v -> openUrl.run());
            pressFx(r);
            r.addView(open, lp(dp(88), dp(42)));
            LinearLayout.LayoutParams p = lp(-1, -2); p.setMargins(0, dp(4), 0, dp(4));
            l.addView(r, p);
        }
        sv.addView(l); dialogScroll("developer", sv);
        AlertDialog d = new AlertDialog.Builder(this).setView(sv)
                .setPositiveButton("Close", null).create();
        d.show(); styleDialog(d);
    }

    // ---------- live prices (silver live; others honest manual) ----------
    boolean fetchingSilver = false; String silverStatus = "";
    void fetchSilver(boolean force) {
        if (fetchingSilver) return;
        if (!force && System.currentTimeMillis() - sp.getLong("silver_time", 0) < 3600_000L) return;
        fetchingSilver = true;
        new Thread(() -> {
            try {
                String body = httpGet("https://api.gold-api.com/price/XAG");
                org.json.JSONObject o = new org.json.JSONObject(body);
                double price = o.optDouble("price", 0);
                if (!(price > 0)) throw new Exception("bad");
                sp.edit().putLong("silver_oz_bits", Double.doubleToLongBits(price))
                        .putLong("silver_time", System.currentTimeMillis()).apply();
                silverStatus = L("✓ রুপার live দাম আনা হয়েছে", "✓ Live silver price fetched");
            } catch (Exception e) {
                silverStatus = L("Internet পাওয়া যায়নি — save করা দাম", "No internet — saved price");
            }
            fetchingSilver = false;
            handler.post(() -> { if (mainBuilt && (page.equals("tool:liveprices") || page.equals("tool:gold"))) renderKeepScroll(); });
        }).start();
    }
    void liveSection(String title, String body, long updated, String source) {
        LinearLayout c = card();
        LinearLayout.LayoutParams p = lp(-1, -2); p.topMargin = dp(10);
        c.setLayoutParams(p);
        c.addView(tv(title, 15, th.text, true, Gravity.START));
        if (body != null && !body.isEmpty())
            c.addView(tv(body, 13, th.text, false, Gravity.START));
        c.addView(lastLine((updated > 0 ? updatedLine(updated)
                        : L("সর্বশেষ হালনাগাদ: এখনো বসানো হয়নি", "Last updated: not set yet"))
                + (source == null ? "" : " • " + source)));
        content.addView(c);
    }
    void manualPriceRow(String key, String label, String unit) {
        LinearLayout c = card();
        LinearLayout.LayoutParams p = lp(-1, -2); p.topMargin = dp(8);
        c.setLayoutParams(p);
        c.addView(tv(label, 14, th.text, true, Gravity.START));
        String val = sp.getString("lp_" + key, "");
        long at = sp.getLong("lp_" + key + "_at", 0);
        c.addView(tv(val.isEmpty()
                ? L("দাম বসানো হয়নি — নিচে আজকের দাম বসান।", "No price set — enter today's price below.")
                : "৳" + val + " " + unit, 15, th.accent, true, Gravity.START));
        c.addView(lastLine((at > 0 ? updatedLine(at) : L("সর্বশেষ হালনাগাদ: এখনো বসানো হয়নি", "Last updated: not set yet"))
                + " • " + L("নিজে বসানো (last-known), live নয়", "manual last-known, not live")));
        LinearLayout r = row();
        String priceEx;
        switch (key) {
            case "petrol": case "octane": priceEx = "125"; break;
            case "diesel": case "kerosene": priceEx = "105"; break;
            case "elec_unit": priceEx = "8"; break;
            case "lpg12": priceEx = "1450"; break;
            case "dse": priceEx = "5200"; break;
            case "rice": priceEx = "65"; break;
            case "dal": priceEx = "120"; break;
            case "oil": priceEx = "180"; break;
            case "sugar": priceEx = "140"; break;
            case "cement": priceEx = "550"; break;
            case "rod": priceEx = "95000"; break;
            default: priceEx = "100"; break;
        }
        EditText in = toolInput(ex(priceEx), false);
        // Unsaved draft survives exit too; Save promotes it to the price.
        in.setText(sp.getString("lp_" + key + "_draft", val));
        preserveOnType(in, () -> {
            sp.edit().putString("lp_" + key + "_draft",
                    in.getText().toString()).apply();
            flushPrefsSoon();
        });
        Button save = pillBtn(L("Save", "Save"), th.eq1, th.eq2, th.eqText, 13, 999);
        save.setOnClickListener(v -> {
            String t = ExtraTools.banglaDigitsToAscii(in.getText().toString().trim());
            try {
                double dv = Double.parseDouble(t);
                if (!(dv > 0)) throw new Exception();
                sp.edit().putString("lp_" + key, t)
                        .remove("lp_" + key + "_draft")
                        .putLong("lp_" + key + "_at", System.currentTimeMillis()).commit();
                markUsed("liveprices"); toast(L("Save হয়েছে ✓", "Saved ✓"));
                renderKeepScroll();
            } catch (Exception e) { toast(L("সঠিক দাম বসান", "Enter a valid price")); }
        });
        LinearLayout.LayoutParams ip = lpw(1); ip.height = dp(50);
        LinearLayout.LayoutParams bp = lp(dp(96), dp(50)); bp.leftMargin = dp(8);
        r.addView(in, ip); r.addView(save, bp);
        c.addView(r);
        content.addView(c);
    }
    void renderLivePrices() {
        fetchGold(false); fetchSilver(false); fetchFiat(false);
        Button refresh = pillBtn("🔄  Refresh", th.op1, th.op2, th.opText, 15, 999);
        refresh.setOnClickListener(v -> refreshAll());
        LinearLayout.LayoutParams rp = lp(-1, dp(48)); rp.topMargin = dp(8);
        content.addView(refresh, rp);
        // 1 silver live + gold live summary
        double silverOz = Double.longBitsToDouble(sp.getLong("silver_oz_bits", 0));
        double goldOz = Double.longBitsToDouble(sp.getLong("gold_oz_bits", 0));
        double usdBdt = 0;
        try { usdBdt = fiatRate("BDT").doubleValue(); } catch (Exception ignored) {}
        String silverBody = (silverOz > 0 && usdBdt > 0)
                ? "৳" + fmt2(silverOz / 31.1034768 * usdBdt) + "/gram • ৳"
                    + fmt2(silverOz / 31.1034768 * usdBdt * 11.664) + "/ভরি  ($"
                    + fmt2(silverOz) + "/oz)"
                : L("Refresh চাপলে live দাম আসবে।", "Tap Refresh for the live price.");
        liveSection(L("🥈 রুপার live দাম", "🥈 Live silver price"), silverBody
                + (silverStatus.isEmpty() ? "" : "\n" + silverStatus),
                sp.getLong("silver_time", 0), "Gold-API.com");
        String goldBody = (goldOz > 0 && usdBdt > 0)
                ? "24K ৳" + fmt2(goldOz / 31.1034768 * usdBdt) + "/gram • ৳"
                    + fmt2(goldOz / 31.1034768 * usdBdt * 11.664) + "/ভরি"
                : L("Refresh চাপলে live দাম আসবে।", "Tap Refresh for the live price.");
        liveSection(L("🪙 সোনার live দাম", "🪙 Live gold price"), goldBody,
                sp.getLong("gold_time", 0), "Gold-API.com");
        // 5 remittance: live fiat rates to BDT
        StringBuilder rem = new StringBuilder();
        String[] remCodes = {"USD", "SAR", "AED", "GBP", "EUR", "MYR", "KWD", "QAR"};
        java.math.BigDecimal bdt = fiatRate("BDT");
        if (bdt != null) for (String code : remCodes) {
            java.math.BigDecimal r = fiatRate(code);
            if (r == null) continue;
            rem.append("1 ").append(code).append(" = ৳")
               .append(fmt2(ExtraTools.convertRate(java.math.BigDecimal.ONE, r, bdt).doubleValue()))
               .append("\n");
        }
        liveSection(L("💸 Remittance rate (প্রবাসী)", "💸 Remittance rate"),
                rem.length() == 0 ? L("Refresh চাপলে rate আসবে।", "Tap Refresh for rates.")
                        : rem.toString().trim()
                            + "\n" + L("Bank/exchange house-এর rate আলাদা হতে পারে।", "Bank/exchange rates may differ."),
                sp.getLong("fiat_updated", sp.getLong("fiat_at", 0)), "ExchangeRate-API");
        // 2,3,4,6,7,8 manual last-known (no reliable free live source)
        content.addView(sectionTitle(L("⛽ জ্বালানির দাম (বাংলাদেশ)", "⛽ Fuel prices (Bangladesh)")));
        manualPriceRow("petrol", L("পেট্রোল", "Petrol"), "/litre");
        manualPriceRow("octane", L("অকটেন", "Octane"), "/litre");
        manualPriceRow("diesel", L("ডিজেল", "Diesel"), "/litre");
        manualPriceRow("kerosene", L("কেরোসিন", "Kerosene"), "/litre");
        content.addView(sectionTitle(L("💡 বিদ্যুৎ tariff", "💡 Electricity tariff")));
        manualPriceRow("elec_unit", L("প্রতি unit দাম", "Price per unit"), "/unit");
        content.addView(sectionTitle(L("🔥 LPG সিলিন্ডার", "🔥 LPG cylinder")));
        manualPriceRow("lpg12", L("LPG 12kg সিলিন্ডার", "LPG 12kg cylinder"), "");
        content.addView(sectionTitle(L("📊 DSE index", "📊 DSE index")));
        manualPriceRow("dse", "DSEX index", "");
        content.addView(sectionTitle(L("🛒 নিত্যপণ্যের দাম", "🛒 Essential commodity prices")));
        manualPriceRow("rice", L("চাল", "Rice"), "/kg");
        manualPriceRow("dal", L("ডাল", "Lentils"), "/kg");
        manualPriceRow("oil", L("তেল", "Oil"), "/litre");
        manualPriceRow("sugar", L("চিনি", "Sugar"), "/kg");
        content.addView(sectionTitle(L("🏗️ সিমেন্ট / রড", "🏗️ Cement / rod")));
        manualPriceRow("cement", L("সিমেন্ট (বস্তা)", "Cement (bag)"), "/bag");
        manualPriceRow("rod", L("রড", "Rod"), "/ton");
        content.addView(tv(L("যেখানে নির্ভরযোগ্য free live source নেই, সেখানে দাম নিজে বসাতে হবে — app ভুয়া live দাম দেখাবে না।",
                "Where no reliable free live source exists, enter the price yourself — the app never fakes a live price."),
                11, th.muted, false, Gravity.CENTER));
    }
    // ---------- live gold price ----------
    View goldLiveCard() {
        LinearLayout c = card();
        LinearLayout.LayoutParams p = lp(-1, -2); p.topMargin = dp(10);
        c.setLayoutParams(p);
        double oz = Double.longBitsToDouble(sp.getLong("gold_oz_bits", 0));
        long gt = sp.getLong("gold_time", 0);
        boolean goldLive = gt > 0
                && System.currentTimeMillis() - gt <= 65L * 60 * 1000
                && sp.getLong("fiat_at", 0) > 0;
        c.addView(tv(goldLive
                ? L("🪙 সোনার live দাম", "🪙 Live gold price")
                : L("🪙 সোনার save করা দাম (live নয়)",
                        "🪙 Saved gold price (not live)"),
                15, th.text, true, Gravity.START));
        double usdBdt = 0;
        try { usdBdt = fiatRate("BDT").doubleValue(); } catch (Exception ignored) {}
        if (oz > 0 && usdBdt > 0) {
            double perGram24 = oz / 31.1034768 * usdBdt;
            StringBuilder sb = new StringBuilder();
            String[] karats = {"24K", "22K", "21K", "18K"};
            double[] purity = {1.0, 22.0/24, 21.0/24, 18.0/24};
            for (int i = 0; i < 4; i++) {
                double g = perGram24 * purity[i];
                sb.append(karats[i]).append(": ৳").append(fmt2(g)).append("/gram • ৳")
                  .append(fmt2(g * 11.664)).append("/ভরি");
                if (i < 3) sb.append("\n");
            }
            c.addView(tv(sb.toString(), 13, th.text, false, Gravity.START));
            c.addView(lastLine(updatedLine(gt)
                    + " • Source: Gold-API.com"));
        } else {
            c.addView(tv(L("Live দাম এখনো আনা হয়নি — Refresh চাপুন।", "Live price not fetched yet — tap Refresh."),
                    12, th.muted, false, Gravity.START));
        }
        if (!goldStatus.isEmpty()) c.addView(lastLine(goldStatus));
        c.addView(tv(L("বাংলাদেশের জুয়েলারি সমিতির দাম আলাদা হতে পারে; মজুরি ও VAT ধরা নেই।",
                "Bangladesh jeweller association price may differ; making charge and VAT not included."),
                11, th.muted, false, Gravity.START));
        Button rb = pillBtn(fetchingGold ? "⏳ Refresh…" : "🔄 Refresh",
                th.op1, th.op2, th.opText, 13, 999);
        rb.setEnabled(!fetchingGold);
        rb.setOnClickListener(v -> fetchGold(true));
        LinearLayout.LayoutParams rp = lp(-1, dp(46)); rp.topMargin = dp(8);
        c.addView(rb, rp);
        if (gt == 0 || System.currentTimeMillis() - gt > 3600_000L) fetchGold(false);
        return c;
    }
    void fetchGold(boolean force) {
        fetchFiat(force);
        if (fetchingGold) return;
        if (!force && System.currentTimeMillis() - sp.getLong("gold_time", 0) < 3600_000L) return;
        fetchingGold = true;
        new Thread(() -> {
            try {
                String body = httpGet("https://api.gold-api.com/price/XAU");
                org.json.JSONObject o = new org.json.JSONObject(body);
                double price = o.optDouble("price", 0);
                if (!(price > 0)) throw new Exception("bad price");
                sp.edit().putLong("gold_oz_bits", Double.doubleToLongBits(price))
                        .putLong("gold_time", System.currentTimeMillis()).apply();
                goldStatus = L("✓ Live দাম আনা হয়েছে", "✓ Live price fetched");
            } catch (Exception e) {
                goldStatus = L("Internet পাওয়া যায়নি — save করা দাম দেখাচ্ছে",
                        "No internet — showing saved price");
            }
            fetchingGold = false;
            handler.post(() -> { if (mainBuilt && (page.equals("tool:gold") || page.equals("tool:liveprices"))) renderKeepScroll(); });
        }).start();
    }
    // ---------- update ----------
    String updatePopupShownFor=null;
    boolean updateCheckInFlight=false;
    void checkUpdateNow(){
        if(!sp.getBoolean("auto_update",true))return;
        if(updateCheckInFlight)return; // onCreate+onResume double-fire guard
        updateCheckInFlight=true;
        UpdateChecker.check(this,(status,msg,version,changelog,url)->{
            updateCheckInFlight=false;
            // No snooze: Cancel only dismisses, so the popup returns
            // on the next open/resume until the update is installed.
            if(status.equals("update"))
                showUpdatePopup(version,changelog,url);
        });
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        // Notification tap: check again and pop up immediately, even
        // if auto-update is off or a popup was shown earlier.
        if (intent != null && intent.getBooleanExtra("open_update", false)) {
            updatePopupShownFor = null;
            checkUpdate(true);
        }
    }
    /** Serial changelog fallback when the release carried no readable
     *  MSC1 text — Bangla in Bangla mode, English otherwise. */
    String updateFallbackLog(){
        return L("১. নতুন Version তৈরি হয়েছে।\n"
                +"২. App আরও ভালো ও স্থিরভাবে চলবে।\n"
                +"৩. Update শেষ হলে নতুন সুবিধাগুলো ব্যবহার করতে পারবেন।",
                 "1. A new version is ready.\n"
                +"2. The app runs better and more reliably.\n"
                +"3. Update to use the newest improvements.");
    }
    void showUpdatePopup(String version,String changelog,String url){
        if (version == null || version.equals(updatePopupShownFor)) return;
        if (!mainBuilt) { // splash still up: show the moment main UI is ready
            pendingUpdVersion = version; pendingUpdLog = changelog; pendingUpdUrl = url;
            return;
        }
        if (isFinishing() || isDestroyed()) return;
        updatePopupShownFor = version;
        String log=(changelog==null||changelog.trim().isEmpty()
                ||changelog.trim().equals("New version is ready."))
            ? updateFallbackLog() : changelog.trim();
        // Custom layout: Bangla title/buttons and an Update/Cancel
        // row that stays side-by-side on small screens / large fonts
        // (equal weights, no min width, text may wrap to two lines).
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(18),dp(20),dp(16));
        TextView title=new TextView(this);
        title.setText(L("🔄 নতুন আপডেট এসেছে: Version "+version,
                        "🔄 Update available: Version "+version));
        title.setTextColor(th.text); title.setTextSize(18);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        box.addView(title);
        TextView msg=new TextView(this);
        msg.setText(L("এই Version-এ নতুন যা এসেছে","What Is New In This Version")
                +"\n\n"+log);
        msg.setTextColor(th.text); msg.setTextSize(14);
        msg.setPadding(0,dp(10),0,dp(6));
        ScrollView sv=new ScrollView(this); sv.addView(msg);
        float scrH=getResources().getDisplayMetrics().heightPixels
                /getResources().getDisplayMetrics().density;
        box.addView(sv,new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp((int)Math.max(120,Math.min(340,scrH*0.45f)))));
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0,dp(10),0,0);
        float btnSize=getResources().getConfiguration().fontScale>1.3f?13:15;
        Button cancel=pillBtn(L("বাতিল","Cancel"),th.card2,th.card,th.muted,btnSize,16);
        Button update=pillBtn(L("আপডেট করুন","Update"),th.accent,th.accent2,th.accentText,btnSize,16);
        for(Button b:new Button[]{cancel,update}){
            b.setSingleLine(false); b.setMaxLines(2);
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(48)); b.setMinimumHeight(dp(48));
            b.setPadding(dp(4),dp(6),dp(4),dp(6));
        }
        LinearLayout.LayoutParams half=new LinearLayout.LayoutParams(
                0,ViewGroup.LayoutParams.WRAP_CONTENT,1f);
        half.rightMargin=dp(5);
        LinearLayout.LayoutParams half2=new LinearLayout.LayoutParams(
                0,ViewGroup.LayoutParams.WRAP_CONTENT,1f);
        half2.leftMargin=dp(5);
        row.addView(cancel,half); row.addView(update,half2);
        box.addView(row);
        AlertDialog d=new AlertDialog.Builder(this).setView(box).create();
        cancel.setOnClickListener(v->{
            // Cancel, not Later: no 24-hour snooze. The popup comes
            // back on the next open/resume.
            UpdateChecker.clearSnooze(this);
            d.dismiss();
        });
        update.setOnClickListener(v->{
            d.dismiss();
            UpdateChecker.downloadAndInstall(this,url,version,m->toast(m));
        });
        // Any dismissal (Cancel, Update, Back, outside tap) re-arms
        // the popup for the next open/resume check.
        d.setOnDismissListener(dd->updatePopupShownFor=null);
        d.show();styleDialog(d);
    }
    void checkUpdate(boolean manual) {
        if (manual) updatePopupShownFor = null; // manual check always answers
        UpdateChecker.check(this, (status, msg, version, changelog, url) -> {
            if (status.equals("update")) {
                showUpdatePopup(version,changelog,url);
            } else if (manual) {
                toast(msg);
            }
        });
    }
    @Override protected void onResume() {
        super.onResume(); inForeground = true;
        // Restart Age live ticking if we paused on that page
        // (tick stops itself while backgrounded).
        if (page.equals("tool:age") && ageTickRunnable != null) {
            handler.removeCallbacksAndMessages("agetick");
            handler.postDelayed(ageTickRunnable, "agetick", 60);
        }
        if (themeMode.equals("system")) {
            Th fresh = makeTheme(themeMode);
            if (fresh.dark != th.dark) { th = fresh; if (mainBuilt) buildMain(); }
        }
        boolean resumedInstall=false;
        if (mainBuilt && (android.os.Build.VERSION.SDK_INT < 26
                || getPackageManager().canRequestPackageInstalls())) {
            String pending = UpdateChecker.consumePendingInstall(this);
            if (pending != null && !pending.isEmpty()) {
                resumedInstall=true;
                UpdateChecker.downloadAndInstall(this, pending, m -> toast(m));
            }
        }
        // Immediate check on every resume (no waiting period): if an
        // update is waiting and no popup is up, it pops up right away.
        if (mainBuilt && !resumedInstall) checkUpdateNow();
    }
    @Override public void onBackPressed() {
        if (splashShowing) {
            handler.removeCallbacksAndMessages("splash");
            splashShowing = false; transitionDir = 2; buildMain(); return;
        }
        // Back returns to the exact previous page — including from a
        // Home reached via a tab. The app exits only from Home when
        // the history stack is empty (dialogs dismiss themselves
        // first via their own window dispatcher).
        if (!goBack()) {
            handler.removeCallbacksAndMessages(null);
            super.onBackPressed();
        }
    }
    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
