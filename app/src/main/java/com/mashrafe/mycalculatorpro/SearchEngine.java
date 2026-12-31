package com.mashrafe.mycalculatorpro;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.Locale;

/**
 * Fuzzy, synonym-friendly search scoring. Pure Java, unit-tested.
 *
 * Synonyms are the caller's job: pass a haystack that already contains the
 * tool name (Bangla + English) plus every synonym keyword, e.g.
 * score(query, nameBn + " " + nameEn + " " + synonyms). An exact word in
 * that haystack always outranks a prefix, substring or fuzzy hit, so a
 * synonym that matches exactly scores exactly like a name that matches
 * exactly.
 *
 * Bangla correctness (the important part): vowel signs and other combining
 * marks (া ি ী ু ূ ৃ ে ৈ ো ৌ ং ঃ ঁ ় ্ — Unicode categories Mn/Mc) are
 * KEPT during normalisation. Stripping them (keeping only \p{L}\p{N})
 * collapses টাকা / টোকা / টিকা all to "ট ক", so every one matched every
 * other. With marks kept they are three different tokens and none of them
 * matches another: exact/prefix/substring compare the marks, and the fuzzy
 * path additionally refuses to substitute one combining mark for another
 * (টাকা -> টোকা would need া -> ো), while still allowing a stray extra
 * mark to be deleted (ওজোন -> ওজন, a common typo) or a missing mark to be
 * inserted.
 */
public final class SearchEngine {
    private SearchEngine() {}

    /**
     * Normalise for comparison: Bangla/Arabic digits -> ASCII, NFC (so a
     * decomposed ো = ে + া or য় = য + ় equals the composed form),
     * lower-case, ZWJ/ZWNJ dropped (typing variants of the same word),
     * everything that is not a letter, combining mark, digit, '%' or space
     * becomes a space. Combining marks are preserved — see class doc.
     */
    public static String norm(String s) {
        if (s == null) return "";
        s = CalcEngine.normalizeDigits(s);
        s = Normalizer.normalize(s, Normalizer.Form.NFC);
        s = s.toLowerCase(Locale.US);
        s = s.replace("\u200c", "").replace("\u200d", "");
        return s.replaceAll("[^\\p{L}\\p{M}\\p{N}% ]", " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static boolean isMark(char c) {
        int t = Character.getType(c);
        return t == Character.NON_SPACING_MARK
            || t == Character.COMBINING_SPACING_MARK
            || t == Character.ENCLOSING_MARK;
    }

    private static boolean isAllAsciiLetters(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 'a' || c > 'z') return false;
        }
        return s.length() > 0;
    }

    private static boolean isAllDigits(String s) {
        for (int i = 0; i < s.length(); i++)
            if (!Character.isDigit(s.charAt(i))) return false;
        return s.length() > 0;
    }

    /**
     * Levenshtein distance, but substituting a combining mark for a
     * different character (or vice versa) is forbidden: that is exactly
     * the টাকা/টোকা/টিকা difference, which is a different word, not a
     * typo. Inserting/deleting a mark costs 1 as usual (ওজোন/ওজন).
     * Returns 99 when the distance is clearly over budget.
     */
    static int lev(String a, String b) {
        int n = a.length(), m = b.length();
        if (Math.abs(n - m) > 2) return 99;
        final int INF = 99;
        int[] prev = new int[m + 1], cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            for (int j = 1; j <= m; j++) {
                char ca = a.charAt(i - 1), cb = b.charAt(j - 1);
                int sub;
                if (ca == cb) sub = prev[j - 1];
                else if (isMark(ca) || isMark(cb)) sub = INF; // া != ো != ি
                else sub = prev[j - 1] + 1;
                cur[j] = Math.min(Math.min(prev[j] + 1, cur[j - 1] + 1), sub);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[m];
    }

    static boolean subseq(String q, String w) {
        int i = 0;
        for (int j = 0; j < w.length() && i < q.length(); j++)
            if (q.charAt(i) == w.charAt(j)) i++;
        return i == q.length();
    }

    /**
     * Safe fuzzy test for one query token against one haystack word.
     * Guards: token at least 4 chars, same first character (a typo almost
     * never changes the first letter, and this stops gold/old, টাকা/ঢাকা
     * style near-words), length difference at most 1 (2 for long words),
     * never for pure numbers, and the mark-substitution ban in lev().
     */
    private static boolean fuzzy(String tok, String w) {
        if (tok.length() < 4 || w.length() < 3) return false;
        if (tok.charAt(0) != w.charAt(0)) return false;
        if (isAllDigits(tok)) return false;
        int maxDist = tok.length() > 7 ? 2 : 1;
        if (Math.abs(tok.length() - w.length()) > maxDist) return false;
        return lev(tok, w) <= maxDist;
    }

    /**
     * 0 = no match. Higher = better. Multi-word: every (distinct) query
     * token must match some word of the haystack.
     *
     * Per token, best applicable tier wins:
     *   120 exact word            (টাকা in "… টাকা …", gold in "gold …")
     *    90 word starts with it   (টাকা in টাকার, gold in golden)
     *    70 safe fuzzy typo       (calculater/calculator, ওজোন/ওজন)
     *    55 substring inside word (verter in converter; never for a
     *                              whole different word like old in gold
     *                              at full score — it ranks far below an
     *                              exact "old" elsewhere)
     *    40 Latin subsequence     (clctr in calculator; Latin only, so a
     *                              Bangla token can never skip vowel
     *                              signs to match a different word)
     * Plus a phrase bonus: +80 when the whole haystack is the query,
     * +50 when it starts with the query as whole words.
     */
    public static int score(String query, String haystack) {
        String q = norm(query), h = norm(haystack);
        if (q.isEmpty()) return 1;          // no query -> show everything
        if (h.isEmpty()) return 0;
        String[] words = h.split(" ");
        int total = 0;
        // Distinct tokens only: "gold gold" must not double-count.
        for (String tok : new LinkedHashSet<>(java.util.Arrays.asList(q.split(" ")))) {
            int best = 0;
            for (String w : words) {
                if (w.equals(tok)) { best = 120; break; }
                else if (w.startsWith(tok)) // search-as-you-type, even 1 char
                    best = Math.max(best, 90);
                else if (fuzzy(tok, w))
                    best = Math.max(best, 70);
                else if (tok.length() >= 3 && w.contains(tok))
                    best = Math.max(best, 55);
                else if (tok.length() >= 3 && isAllAsciiLetters(tok)
                        && tok.charAt(0) == w.charAt(0) && subseq(tok, w))
                    best = Math.max(best, 40);
            }
            if (best == 0) return 0;
            total += best;
        }
        if (h.equals(q)) total += 80;
        else if (h.startsWith(q + " ")) total += 50;
        return total;
    }

    public static boolean matches(String q, String hay) { return score(q, hay) > 0; }
}
