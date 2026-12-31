package com.mashrafe.mycalculatorpro;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Language helper for My Calculator Pro: Bangla / English / System.
 *
 * Simple static API — the parent activity only has to:
 *   Lang.init(this);                 // reads SharedPreferences "calc" key "lang"
 *   Lang.setMode("bn"|"en"|"system");// when the user changes the setting
 *   Lang.t("হোম", "Home")            // pick by current language
 *   Lang.s("home")                   // dictionary lookup by key
 *   Lang.toolName("land")            // translated tool name (all 63 tools)
 *   Lang.catName(0) / Lang.catName("💰 টাকা ও বাজার")  // old 8 categories
 *   Lang.catName14(4) / Lang.catName("weight")          // new 14 categories
 * Default mode is "system": Bangla when the device language is Bangla,
 * English otherwise, until the user picks বাংলা/English explicitly.
 * Terms that read better in English stay English even in Bangla mode
 * (Loan / EMI, Currency Converter, BMI, GPA / CGPA, Stopwatch & Timer,
 * Length/Weight/Temperature Converter, …) — that is deliberate, do not
 * "translate" them.
 *   Lang.num("123")                  // digits in current language
 *   Lang.fmtDateTime(millis)         // Asia/Dhaka, 12-hour, bn/en
 *   Lang.lastUpdated(millis)
 *
 * Every method also has an overload taking an explicit mode/lang
 * ("bn", "en" or "system") in case the caller prefers passing the pref in.
 */
public final class Lang {

    public static final String MODE_BN = "bn";
    public static final String MODE_EN = "en";
    public static final String MODE_SYSTEM = "system";

    /** SharedPreferences file + key (same file the app already uses). */
    public static final String PREF_FILE = "calc";
    public static final String PREF_KEY = "lang";

    public static final TimeZone DHAKA = TimeZone.getTimeZone("Asia/Dhaka");

    private static String mode = MODE_SYSTEM;

    private Lang() {}

    // ------------------------------------------------------------------ mode

    /** Read the saved preference ("lang", default "system") and apply it. */
    public static String init(Context ctx) {
        if (ctx != null) {
            SharedPreferences sp = ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE);
            mode = normaliseMode(sp.getString(PREF_KEY, MODE_SYSTEM));
        }
        return mode;
    }

    /** Apply a mode without persisting (caller persists if it wants to). */
    public static void setMode(String m) { mode = normaliseMode(m); }

    /** Apply + persist a mode in one call. */
    public static void saveMode(Context ctx, String m) {
        setMode(m);
        if (ctx != null) {
            ctx.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
               .edit().putString(PREF_KEY, mode).apply();
        }
    }

    public static String mode() { return mode; }

    public static String normaliseMode(String m) {
        if (m == null) return MODE_SYSTEM;
        m = m.trim().toLowerCase(Locale.US);
        if (m.equals("bn") || m.startsWith("bn-") || m.startsWith("bn_")
                || m.equals("bangla") || m.equals("bengali")
                || m.equals("বাংলা")) return MODE_BN;
        if (m.equals("en") || m.startsWith("en-") || m.startsWith("en_")
                || m.equals("english")) return MODE_EN;
        // "system", "auto", "default" and anything unknown: follow device.
        return MODE_SYSTEM;
    }

    /**
     * Device language: "bn" when the system locale is Bangla, else "en".
     * Reads the system configuration (not the app locale, which the app
     * itself may have overridden), falling back to Locale.getDefault().
     */
    public static String systemLang() {
        try {
            android.content.res.Configuration cfg =
                android.content.res.Resources.getSystem().getConfiguration();
            Locale loc = cfg.getLocales().isEmpty()
                ? Locale.getDefault() : cfg.getLocales().get(0);
            if (loc != null && "bn".equals(loc.getLanguage())) return MODE_BN;
            if (loc != null) return MODE_EN;
        } catch (Throwable ignored) {
            // Non-Android / unit-test environment: fall through.
        }
        return "bn".equals(Locale.getDefault().getLanguage()) ? MODE_BN : MODE_EN;
    }

    /** Resolve a mode to a concrete language: "bn" or "en". */
    public static String resolve(String m) {
        m = normaliseMode(m);
        if (m.equals(MODE_BN) || m.equals(MODE_EN)) return m;
        return systemLang();
    }

    /** True when the current mode follows the device language. */
    public static boolean isSystemMode() { return MODE_SYSTEM.equals(mode); }

    /** Current concrete language: "bn" or "en". */
    public static String lang() { return resolve(mode); }

    public static boolean isBn() { return MODE_BN.equals(lang()); }
    public static boolean isBn(String m) { return MODE_BN.equals(resolve(m)); }

    /** Display name of a mode, in the current language. */
    public static String modeLabel(String m) {
        m = normaliseMode(m);
        if (m.equals(MODE_BN)) return "বাংলা";
        if (m.equals(MODE_EN)) return "English";
        return t("সিস্টেম অনুযায়ী", "Follow system");
    }

    // ------------------------------------------------------------------ pick

    /** Pick Bangla or English by the current language. */
    public static String t(String bn, String en) { return isBn() ? bn : en; }

    /** Pick Bangla or English by an explicit mode/lang passed in. */
    public static String t(String modeOrLang, String bn, String en) {
        return isBn(modeOrLang) ? bn : en;
    }

    // ---------------------------------------------------------------- digits

    private static final char[] BN_DIGITS = {'০','১','২','৩','৪','৫','৬','৭','৮','৯'};

    /** "123.45" -> "১২৩.৪৫" (only ASCII digits are touched). */
    public static String toBn(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '0' && c <= '9' ? BN_DIGITS[c - '0'] : c);
        }
        return b.toString();
    }

    /** "১২৩.৪৫" -> "123.45" (only Bangla digits are touched). */
    public static String toEn(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(c >= '০' && c <= '৯' ? (char) ('0' + (c - '০')) : c);
        }
        return b.toString();
    }

    /** Digits converted to the current language. */
    public static String num(String s) { return isBn() ? toBn(s) : toEn(s); }
    public static String num(String modeOrLang, String s) {
        return isBn(modeOrLang) ? toBn(s) : toEn(s);
    }
    public static String num(long v) { return num(Long.toString(v)); }
    public static String num(int v) { return num(Integer.toString(v)); }

    /**
     * Number with lakh-style grouping (12,34,567) used in Bangladesh,
     * in the current language's digits. decimals < 0 means "trim zeros".
     */
    public static String fmtNum(double v, int decimals) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.US);
        String pattern;
        if (decimals < 0) pattern = "0.########";
        else if (decimals == 0) pattern = "0";
        else {
            StringBuilder p = new StringBuilder("0.");
            for (int i = 0; i < decimals; i++) p.append('0');
            pattern = p.toString();
        }
        DecimalFormat df = new DecimalFormat(pattern, sym);
        df.setGroupingUsed(false);
        // Group by hand: a "#,##,##0" pattern alone still produces
        // western grouping (12,345,678) on the JVM/Android, whereas
        // Bangladesh uses lakh grouping (1,23,45,678).
        return num(lakhGroup(df.format(v)));
    }

    /** "12345678.5" -> "1,23,45,678.5"; "-1234" -> "-1,234". */
    static String lakhGroup(String plain) {
        String sign = "";
        if (plain.startsWith("-") || plain.startsWith("+")) {
            sign = plain.substring(0, 1);
            plain = plain.substring(1);
        }
        int dot = plain.indexOf('.');
        String ip = dot >= 0 ? plain.substring(0, dot) : plain;
        String fp = dot >= 0 ? plain.substring(dot) : "";
        if (ip.length() <= 3) return sign + ip + fp;
        StringBuilder b = new StringBuilder(sign);
        int head = ip.length() - 3;          // part before last 3 digits
        int first = head % 2 == 0 ? 2 : 1;   // then groups of 2
        b.append(ip, 0, first);
        for (int i = first; i < head; i += 2)
            b.append(',').append(ip, i, i + 2);
        b.append(',').append(ip.substring(head)).append(fp);
        return b.toString();
    }

    public static String fmtNum(double v) { return fmtNum(v, -1); }

    // ------------------------------------------------------------- date/time

    private static final String[] MONTH_BN = {
        "জানুয়ারি","ফেব্রুয়ারি","মার্চ","এপ্রিল","মে","জুন",
        "জুলাই","আগস্ট","সেপ্টেম্বর","অক্টোবর","নভেম্বর","ডিসেম্বর"};
    private static final String[] MONTH_EN = {
        "Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"};
    private static final String[] MONTH_EN_FULL = {
        "January","February","March","April","May","June",
        "July","August","September","October","November","December"};
    // Calendar.DAY_OF_WEEK: 1 = Sunday
    private static final String[] DAY_BN = {
        "রবিবার","সোমবার","মঙ্গলবার","বুধবার","বৃহস্পতিবার","শুক্রবার","শনিবার"};
    private static final String[] DAY_EN = {
        "Sunday","Monday","Tuesday","Wednesday","Thursday","Friday","Saturday"};

    private static Calendar dhaka(long millis) {
        Calendar c = Calendar.getInstance(DHAKA, Locale.US);
        c.setTimeInMillis(millis);
        return c;
    }

    public static String monthName(int month1to12) {
        int i = Math.max(1, Math.min(12, month1to12)) - 1;
        return isBn() ? MONTH_BN[i] : MONTH_EN_FULL[i];
    }

    public static String weekdayName(long millis) {
        int i = dhaka(millis).get(Calendar.DAY_OF_WEEK) - 1;
        return isBn() ? DAY_BN[i] : DAY_EN[i];
    }

    /** Bangla part-of-day word for an hour (0-23), e.g. বিকেল. */
    public static String dayPartBn(int hour24) {
        if (hour24 < 5) return "রাত";
        if (hour24 < 12) return "সকাল";
        if (hour24 < 15) return "দুপুর";
        if (hour24 < 18) return "বিকেল";
        if (hour24 < 20) return "সন্ধ্যা";
        return "রাত";
    }

    /** "৩১ ডিসেম্বর ২০২৬" / "31 Dec 2026" (Asia/Dhaka). */
    public static String fmtDate(long millis) { return fmtDate(mode, millis); }

    public static String fmtDate(String modeOrLang, long millis) {
        Calendar c = dhaka(millis);
        int d = c.get(Calendar.DAY_OF_MONTH), m = c.get(Calendar.MONTH), y = c.get(Calendar.YEAR);
        if (isBn(modeOrLang)) return toBn(d + " " + MONTH_BN[m] + " " + y);
        return d + " " + MONTH_EN[m] + " " + y;
    }

    /** 12-hour time: "বিকেল ৪:৪৮" / "4:48 pm" (Asia/Dhaka). */
    public static String fmtTime(long millis) { return fmtTime(mode, millis, false); }
    public static String fmtTime(long millis, boolean withSeconds) {
        return fmtTime(mode, millis, withSeconds);
    }

    public static String fmtTime(String modeOrLang, long millis, boolean withSeconds) {
        Calendar c = dhaka(millis);
        int h24 = c.get(Calendar.HOUR_OF_DAY);
        int h = h24 % 12; if (h == 0) h = 12;
        String min = String.format(Locale.US, "%02d", c.get(Calendar.MINUTE));
        String sec = withSeconds
            ? ":" + String.format(Locale.US, "%02d", c.get(Calendar.SECOND)) : "";
        if (isBn(modeOrLang)) return toBn(dayPartBn(h24) + " " + h + ":" + min + sec);
        return h + ":" + min + sec + (h24 < 12 ? " am" : " pm");
    }

    /** "৩১ ডিসেম্বর ২০২৬, বিকেল ৪:৪৮" / "31 Dec 2026, 4:48 pm". */
    public static String fmtDateTime(long millis) { return fmtDateTime(mode, millis); }

    public static String fmtDateTime(String modeOrLang, long millis) {
        return fmtDate(modeOrLang, millis) + ", " + fmtTime(modeOrLang, millis, false);
    }

    public static String today() { return fmtDate(System.currentTimeMillis()); }
    public static String nowTime() { return fmtTime(System.currentTimeMillis()); }

    /** Professional relative date+time: "আজ, বিকেল ৫:১২" /
     *  "গতকাল, বিকেল ৫:১২" / "৩১ ডিসেম্বর ২০২৬, বিকেল ৫:১২";
     *  English "Today, 5:12 pm" / "Yesterday, 5:12 pm" /
     *  "31 Dec 2026, 5:12 pm". Asia/Dhaka, 12-hour, Bangla numerals. */
    public static String fmtRelativeDateTime(long millis) {
        return fmtRelativeDateTime(mode, millis);
    }
    public static String fmtRelativeDateTime(String modeOrLang, long millis) {
        Calendar c = dhaka(millis), now = dhaka(System.currentTimeMillis());
        long dayMs = 86400000L;
        long cDay = (millis + DHAKA.getOffset(millis)) / dayMs;
        long nDay = (now.getTimeInMillis() + DHAKA.getOffset(now.getTimeInMillis())) / dayMs;
        String day;
        if (cDay == nDay) day = t(modeOrLang, "আজ", "Today");
        else if (cDay == nDay - 1) day = t(modeOrLang, "গতকাল", "Yesterday");
        else day = fmtDate(modeOrLang, millis);
        return day + ", " + fmtTime(modeOrLang, millis, false);
    }

    /** "সর্বশেষ হালনাগাদ: আজ, বিকেল ৫:১২" / "Last updated: Today, 5:12 pm". */
    public static String lastUpdated(long millis) { return lastUpdated(mode, millis); }

    public static String lastUpdated(String modeOrLang, long millis) {
        if (millis <= 0) return t(modeOrLang, "সর্বশেষ হালনাগাদ: এখনো হয়নি", "Last updated: not yet");
        return t(modeOrLang, "সর্বশেষ হালনাগাদ: ", "Last updated: ")
             + fmtRelativeDateTime(modeOrLang, millis);
    }

    /** Relative: "এইমাত্র" / "৫ মিনিট আগে" / "just now" / "5 min ago". */
    public static String ago(long millis) { return ago(mode, millis); }

    public static String ago(String modeOrLang, long millis) {
        long diff = System.currentTimeMillis() - millis;
        boolean bn = isBn(modeOrLang);
        if (diff < 60_000L) return bn ? "এইমাত্র" : "just now";
        long min = diff / 60_000L;
        if (min < 60) return bn ? toBn(min + " মিনিট আগে") : min + " min ago";
        long hr = min / 60;
        if (hr < 24) return bn ? toBn(hr + " ঘণ্টা আগে") : hr + (hr == 1 ? " hour ago" : " hours ago");
        long day = hr / 24;
        if (day < 30) return bn ? toBn(day + " দিন আগে") : day + (day == 1 ? " day ago" : " days ago");
        return fmtDate(modeOrLang, millis);
    }

    // ------------------------------------------------------------ dictionary

    private static final Map<String, String[]> STR = new HashMap<>();
    private static void put(String key, String bn, String en) { STR.put(key, new String[]{bn, en}); }

    static {
        // navigation / chrome
        put("app_name", "মাই ক্যালকুলেটর প্রো", "My Calculator Pro");
        put("home", "হোম", "Home");
        put("tools", "টুলস", "Tools");
        put("all_tools", "সব টুলস", "All Tools");
        put("history", "ইতিহাস", "History");
        put("settings", "সেটিংস", "Settings");
        put("search", "খুঁজুন", "Search");
        put("search_tools", "টুল খুঁজুন…", "Search tools…");
        put("category", "ক্যাটাগরি", "Category");
        put("categories", "ক্যাটাগরি", "Categories");
        put("recent", "সাম্প্রতিক", "Recent");
        put("favourite", "পছন্দের", "Favourite");
        put("favorite", "পছন্দের", "Favorite");
        put("all", "সব", "All");
        put("menu", "মেনু", "Menu");
        put("back", "ফিরে যান", "Back");
        put("more", "আরও", "More");
        put("close", "বন্ধ করুন", "Close");
        put("cancel", "বাতিল", "Cancel");
        put("ok", "ঠিক আছে", "OK");
        put("yes", "হ্যাঁ", "Yes");
        put("no", "না", "No");
        put("done", "সম্পন্ন", "Done");
        put("save", "সংরক্ষণ করুন", "Save");
        put("delete", "মুছে ফেলুন", "Delete");
        put("edit", "সম্পাদনা", "Edit");
        put("add", "যোগ করুন", "Add");
        put("remove", "বাদ দিন", "Remove");
        put("clear", "পরিষ্কার করুন", "Clear");
        put("clear_all", "সব পরিষ্কার করুন", "Clear all");
        put("refresh", "রিফ্রেশ", "Refresh");
        put("retry", "আবার চেষ্টা করুন", "Retry");
        put("loading", "লোড হচ্ছে…", "Loading…");
        put("please_wait", "অপেক্ষা করুন…", "Please wait…");

        // calculator / tool actions
        put("calculator", "ক্যালকুলেটর", "Calculator");
        put("basic_calculator", "বেসিক ক্যালকুলেটর", "Basic Calculator");
        put("calculate", "হিসাব করুন", "Calculate");
        put("result", "ফলাফল", "Result");
        put("answer", "উত্তর", "Answer");
        put("total", "মোট", "Total");
        put("copy", "কপি করুন", "Copy");
        put("copied", "কপি হয়েছে", "Copied");
        put("share", "শেয়ার করুন", "Share");
        put("paste", "পেস্ট করুন", "Paste");
        put("from", "থেকে", "From");
        put("to", "তে", "To");
        put("swap", "অদলবদল", "Swap");
        put("value", "মান", "Value");
        put("amount", "পরিমাণ", "Amount");
        put("enter_value", "মান লিখুন", "Enter value");
        put("invalid_input", "সঠিক সংখ্যা লিখুন", "Please enter a valid number");
        put("no_result", "এখনো কোনো ফলাফল নেই", "No result yet");
        put("no_history", "এখনো কোনো ইতিহাস নেই", "No history yet");
        put("no_favourite", "এখনো পছন্দের টুল নেই", "No favourite tools yet");
        put("not_found", "পাওয়া যায়নি", "Not found");
        put("start", "শুরু করুন", "Start");
        put("stop", "থামুন", "Stop");
        put("pause", "বিরতি", "Pause");
        put("resume", "আবার শুরু", "Resume");
        put("reset", "রিসেট", "Reset");
        put("lap", "ল্যাপ", "Lap");
        put("male", "পুরুষ", "Male");
        put("female", "মহিলা", "Female");
        put("optional", "ঐচ্ছিক", "optional");

        // settings / about
        put("language", "ভাষা", "Language");
        put("theme", "থিম", "Theme");
        put("dark", "ডার্ক", "Dark");
        put("light", "লাইট", "Light");
        put("system", "সিস্টেম অনুযায়ী", "Follow system");
        put("bangla", "বাংলা", "Bangla");
        put("english", "English", "English");
        put("developer", "ডেভেলপার", "Developer");
        put("developer_info", "ডেভেলপার তথ্য", "Developer Info");
        put("about", "সম্পর্কে", "About");
        put("about_app", "অ্যাপ সম্পর্কে", "About this app");
        put("version", "সংস্করণ", "Version");
        put("all_features", "সব ফিচার", "All Features");
        put("features", "ফিচার", "Features");
        put("check_update", "আপডেট যাচাই করুন", "Check for update");
        put("update_available", "নতুন আপডেট আছে", "Update available");
        put("up_to_date", "আপনি সর্বশেষ সংস্করণ ব্যবহার করছেন", "You are on the latest version");
        put("download", "ডাউনলোড", "Download");
        put("install", "ইনস্টল করুন", "Install");
        put("last_updated", "সর্বশেষ আপডেট", "Last updated");
        put("notifications", "নোটিফিকেশন", "Notifications");
        put("sound", "শব্দ", "Sound");
        put("vibration", "ভাইব্রেশন", "Vibration");
        put("font_size", "লেখার আকার", "Font size");
        put("backup", "ব্যাকআপ", "Backup");
        put("restore", "ফিরিয়ে আনুন", "Restore");
        put("rate_app", "অ্যাপটি রেট করুন", "Rate this app");
        put("share_app", "অ্যাপটি শেয়ার করুন", "Share this app");
        put("privacy", "গোপনীয়তা", "Privacy");
        put("help", "সাহায্য", "Help");

        // misc common
        put("today", "আজ", "Today");
        put("yesterday", "গতকাল", "Yesterday");
        put("tomorrow", "আগামীকাল", "Tomorrow");
        put("date", "তারিখ", "Date");
        put("time", "সময়", "Time");
        put("day", "দিন", "day");
        put("days", "দিন", "days");
        put("month", "মাস", "month");
        put("year", "বছর", "year");
        put("years", "বছর", "years");
        put("hour", "ঘণ্টা", "hour");
        put("minute", "মিনিট", "minute");
        put("second", "সেকেন্ড", "second");
        put("taka", "টাকা", "Taka");
        put("free", "ফ্রি", "Free");
        put("premium", "প্রিমিয়াম", "Premium");
        put("new", "নতুন", "New");
        put("popular", "জনপ্রিয়", "Popular");
        put("error", "সমস্যা হয়েছে", "Something went wrong");
        put("no_internet", "ইন্টারনেট সংযোগ নেই", "No internet connection");
        put("live_rate", "লাইভ রেট", "Live rate");
        put("manual_rate", "নিজে রেট বসান", "Manual rate");

        // categories / converters / units (English kept where it reads
        // better: Converter, Currency, Crypto, BMI, GPA, EMI, …)
        put("converter", "Converter", "Converter");
        put("currency", "Currency", "Currency");
        put("crypto", "Crypto", "Crypto");
        put("live_prices", "লাইভ দাম", "Live Prices");
        put("land", "জমি", "Land");
        put("weight", "ওজন", "Weight");
        put("length", "দৈর্ঘ্য", "Length");
        put("temperature", "তাপমাত্রা", "Temperature");
        put("size", "সাইজ", "Size");
        put("ledger", "হিসাবের খাতা", "Ledger");
        put("science", "বিজ্ঞান", "Science");
        put("digital", "ডিজিটাল", "Digital");
        put("study", "পড়াশোনা", "Study");
        put("body", "শরীর", "Body & Health");
        put("math", "গণিত", "Math");
        put("money_market", "টাকা ও বাজার", "Money & Market");
        put("unit", "একক", "Unit");
        put("gold", "সোনা", "Gold");
        put("silver", "রুপা", "Silver");
        put("gold_price", "সোনার দাম", "Gold price");
        put("per_gram", "প্রতি গ্রাম", "per gram");
        put("per_bhori", "প্রতি ভরি", "per bhori");
        put("exchange_rate", "বিনিময় হার", "Exchange rate");
        put("buy", "কিনুন", "Buy");
        put("sell", "বিক্রি করুন", "Sell");
        put("profit", "লাভ", "Profit");
        put("loss", "ক্ষতি", "Loss");
        put("interest", "সুদ", "Interest");
        put("loan", "ঋণ", "Loan");
        put("emi", "EMI", "EMI");
        put("discount", "ছাড়", "Discount");
        put("age", "বয়স", "Age");
        put("height", "উচ্চতা", "Height");
        put("distance", "দূরত্ব", "Distance");
        put("speed", "গতি", "Speed");
        put("area", "ক্ষেত্রফল", "Area");
        put("volume", "আয়তন", "Volume");
        put("pressure", "চাপ", "Pressure");
        put("energy", "শক্তি", "Energy");
        put("planet", "গ্রহ", "Planet");
        put("unknown", "অজানা", "Unknown");
        put("see_all", "সব দেখুন", "See all");
        put("tap_to_change", "বদলাতে চাপুন", "tap to change");
        put("selected", "নির্বাচিত", "selected");
        put("invalid_amount", "সঠিক পরিমাণ লিখুন", "Please enter a valid amount");
        put("copied_result", "ফলাফল কপি হয়েছে", "Result copied");
    }

    /** Dictionary lookup by key, current language. Unknown key -> the key itself. */
    public static String s(String key) { return s(mode, key); }

    public static String s(String modeOrLang, String key) {
        String[] v = key == null ? null : STR.get(key);
        if (v == null) return key == null ? "" : key;
        return isBn(modeOrLang) ? v[0] : v[1];
    }

    public static boolean has(String key) { return key != null && STR.containsKey(key); }
    public static int stringCount() { return STR.size(); }

    /**
     * Dictionary lookup with an inline fallback pair, for call sites
     * that have their own wording: known key -> dictionary, unknown
     * key -> t(bn, en). Never returns the raw key.
     */
    public static String s(String key, String bn, String en) {
        return has(key) ? s(key) : t(bn, en);
    }

    public static String s(String modeOrLang, String key, String bn, String en) {
        return has(key) ? s(modeOrLang, key) : t(modeOrLang, bn, en);
    }

    /** "৬২টি টুলস" / "62 tools". */
    public static String toolsCount(int n) {
        return isBn() ? toBn(n + "টি টুলস") : n + (n == 1 ? " tool" : " tools");
    }

    // ------------------------------------------------------------- categories

    /** Category keys in the same order as MainActivity.CATS. */
    public static final String[] CAT_KEYS = {
        "money", "home", "study", "body", "converter", "math", "time", "notebook"};

    private static final String[][] CAT_NAMES = {
        {"টাকা ও বাজার", "Money & Market"},
        {"জমি ও নির্মাণ", "Land & Construction"},
        {"পড়াশোনা", "Study"},
        {"শরীর", "Body & Health"},
        {"কনভার্টার", "Converter"},
        {"গণিত", "Math"},
        {"সময়", "Time"},
        {"হিসাবের খাতা", "Notebook"},
    };

    /** Category name by index (0-7, MainActivity.CATS order), no emoji. */
    public static String catName(int index) { return catName(mode, index); }

    public static String catName(String modeOrLang, int index) {
        if (index < 0 || index >= CAT_NAMES.length) return "";
        return isBn(modeOrLang) ? CAT_NAMES[index][0] : CAT_NAMES[index][1];
    }

    /**
     * Category name from a key ("money"), an English/Bangla name, or the
     * exact MainActivity.CATS string (with emoji, e.g. "💰 টাকা ও বাজার").
     * Unknown input is returned unchanged.
     */
    public static String catName(String cat) { return catName(mode, cat); }

    public static String catName(String modeOrLang, String cat) {
        int i = catIndex(cat);
        if (i >= 0) return catName(modeOrLang, i);
        int j = catIndex14(cat); // weight/length/size/ledger/science/…
        if (j >= 0) return catName14(modeOrLang, j);
        return cat == null ? "" : cat;
    }

    /** Index of a category key/name/CATS string, or -1. */
    public static int catIndex(String cat) {
        if (cat == null) return -1;
        String c = cat.trim().toLowerCase(Locale.US);
        for (int i = 0; i < CAT_KEYS.length; i++) {
            if (c.equals(CAT_KEYS[i])
                    || c.contains(CAT_NAMES[i][0])
                    || c.equals(CAT_NAMES[i][1].toLowerCase(Locale.US))) return i;
        }
        return -1;
    }

    public static int categoryCount() { return CAT_NAMES.length; }

    // --------------------------------------------------- 14 categories

    /** New 14 category keys, in display order (Icons.CATEGORY_KEYS_14). */
    public static final String[] CAT_KEYS_14 = {
        "money", "land", "study", "body", "weight", "length",
        "temperature", "size", "math", "time", "ledger", "science",
        "digital", "liveprices"};

    private static final String[][] CAT_NAMES_14 = {
        {"টাকা ও বাজার", "Money & Market"},
        {"জমি ও নির্মাণ", "Land & Construction"},
        {"পড়াশোনা", "Study"},
        {"শরীর", "Body & Health"},
        {"ওজন", "Weight"},
        {"দৈর্ঘ্য", "Length"},
        {"তাপমাত্রা", "Temperature"},
        {"সাইজ", "Size"},
        {"গণিত", "Math"},
        {"সময়", "Time"},
        {"হিসাবের খাতা", "Ledger"},
        {"বিজ্ঞান", "Science"},
        {"ডিজিটাল", "Digital"},
        {"লাইভ দাম", "Live Prices"},
    };

    public static int categoryCount14() { return CAT_NAMES_14.length; }

    /** 14-category name by index 0-13 (CAT_KEYS_14 order), no emoji. */
    public static String catName14(int index) { return catName14(mode, index); }

    public static String catName14(String modeOrLang, int index) {
        if (index < 0 || index >= CAT_NAMES_14.length) return "";
        return isBn(modeOrLang) ? CAT_NAMES_14[index][0] : CAT_NAMES_14[index][1];
    }

    /** Index of a 14-category key/name/title, or -1. */
    public static int catIndex14(String cat) {
        if (cat == null) return -1;
        String c = cat.trim().toLowerCase(Locale.US);
        if (c.startsWith("cat_")) c = c.substring(4);
        for (int i = 0; i < CAT_KEYS_14.length; i++) {
            if (c.equals(CAT_KEYS_14[i])
                    || c.contains(CAT_NAMES_14[i][0])
                    || c.equals(CAT_NAMES_14[i][1].toLowerCase(Locale.US)))
                return i;
        }
        if (c.equals("live prices") || c.equals("live price")) return 13;
        return -1;
    }

    // ------------------------------------------------------------------ tools

    private static final Map<String, String[]> TOOL = new HashMap<>();
    private static void tool(String id, String bn, String en) { TOOL.put(id, new String[]{bn, en}); }

    static {
        // টাকা ও বাজার
        tool("emi", "Loan / EMI", "Loan / EMI");
        tool("sinterest", "সরল সুদ", "Simple Interest");
        tool("cinterest", "চক্রবৃদ্ধি সুদ", "Compound Interest");
        tool("discount", "ছাড় (ডিসকাউন্ট)", "Discount");
        tool("profit", "লাভ / ক্ষতি", "Profit / Loss");
        tool("zakat", "যাকাত (বিস্তারিত)", "Zakat (Detailed)");
        tool("tax", "ট্যাক্স / ভ্যাট", "Tax / VAT");
        tool("currency", "Currency Converter", "Currency Converter");
        tool("split", "টিপ ও বিল ভাগ", "Tip & Split Bill");
        tool("gold", "সোনার হিসাব", "Gold Calculator");
        tool("electricity", "বিদ্যুৎ বিল", "Electricity Bill");
        tool("fuel", "তেলের খরচ", "Fuel Cost");
        tool("salary", "বেতনের হিসাব", "Salary Calculator");
        tool("unitprice", "কোনটা সস্তা?", "Unit Price");
        tool("liveprices", "লাইভ দাম", "Live Prices");
        // শরীর
        tool("bmi", "BMI", "BMI");
        tool("bmr", "BMR ও ক্যালোরি", "BMR & Calories");
        tool("age", "বয়সের হিসাব", "Age Calculator");
        tool("water", "পানি পানের হিসাব", "Water Intake");
        tool("birthday", "জন্মদিন কাউন্টডাউন", "Birthday Countdown");
        tool("sleep", "ঘুমের হিসাব", "Sleep Calculator");
        tool("petage", "কুকুর/বিড়ালের বয়স", "Dog / Cat Age");
        tool("steps", "হাঁটার হিসাব", "Steps Calculator");
        // Converter
        tool("conv0", "Length Converter", "Length Converter");
        tool("conv1", "Weight Converter", "Weight Converter");
        tool("conv2", "Temperature Converter", "Temperature Converter");
        tool("conv3", "Area Converter", "Area Converter");
        tool("conv4", "Volume Converter", "Volume Converter");
        tool("conv5", "Speed Converter", "Speed Converter");
        tool("conv6", "Time Converter", "Time Converter");
        tool("data", "ডেটা রূপান্তর + ডাউনলোড সময়", "Data Converter + Download Time");
        tool("cooking", "রান্নার মাপ", "Cooking Measures");
        tool("planet", "গ্রহের ওজন", "Planet Weight");
        tool("shoe", "জুতার সাইজ", "Shoe Size");
        tool("clothing", "জামার সাইজ", "Clothing Size");
        tool("ring", "আংটির সাইজ", "Ring Size");
        tool("screen", "স্ক্রিনের সাইজ", "Screen Size");
        tool("energy", "শক্তি (এনার্জি / পাওয়ার)", "Energy / Power");
        tool("pressure", "চাপ", "Pressure");
        tool("thunder", "বজ্রের দূরত্ব", "Thunder Distance");
        tool("quake", "ভূমিকম্পের শক্তি", "Earthquake Energy");
        tool("planetage", "গ্রহে বয়স", "Planet Age");
        tool("speedtime", "গতি ও সময়", "Speed & Time");
        // পড়াশোনা
        tool("percent", "শতকরা", "Percentage");
        tool("average", "গড়", "Average");
        tool("ratio", "অনুপাত সরলীকরণ", "Ratio Simplify");
        tool("gpa", "GPA / CGPA", "GPA / CGPA");
        tool("marks", "নম্বর ও গ্রেড", "Marks & Grade");
        // গণিত
        tool("gcdlcm", "গ.সা.গু. / ল.সা.গু.", "GCD / LCM");
        tool("prime", "মৌলিক সংখ্যা যাচাই", "Prime Check");
        tool("fraction", "ভগ্নাংশ সরলীকরণ", "Fraction Simplify");
        tool("power", "ঘাত ও মূল", "Power & Root");
        tool("factorial", "ফ্যাক্টোরিয়াল", "Factorial");
        tool("words", "সংখ্যা কথায়", "Number to Words");
        tool("roman", "রোমান সংখ্যা", "Roman Numerals");
        // জমি ও নির্মাণ
        tool("land", "জমির হিসাব", "Land Calculator");
        tool("construction", "নির্মাণের হিসাব (দেয়াল)", "Construction (Wall)");
        // সময়
        tool("datecalc", "তারিখের হিসাব", "Date Calculator");
        tool("timecalc", "সময়ের হিসাব", "Time Calculator");
        tool("stopwatch", "Stopwatch & Timer", "Stopwatch & Timer");
        // হিসাবের খাতা
        tool("tape", "হিসাবের টেপ", "Calculation Tape");
        tool("voice", "ভয়েস হিসাব", "Voice Calculator");
        tool("bazar", "বাজারের হিসাব", "Bazar List");
    }

    /** Translated tool name by tool id, current language. Unknown id -> id. */
    public static String toolName(String id) { return toolName(mode, id); }

    public static String toolName(String modeOrLang, String id) {
        String[] v = id == null ? null : TOOL.get(id);
        if (v == null) return id == null ? "" : id;
        return isBn(modeOrLang) ? v[0] : v[1];
    }

    public static boolean hasTool(String id) { return id != null && TOOL.containsKey(id); }
    public static int toolCount() { return TOOL.size(); }
}
