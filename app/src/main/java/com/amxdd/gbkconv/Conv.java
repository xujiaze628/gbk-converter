package com.amxdd.gbkconv;

import java.nio.charset.Charset;

public class Conv {
    // UTF-8 bytes were decoded as GBK -> garbled like 涓枃 ; fix back
    public static String fixUtf8AsGbk(String s) {
        try { return new String(s.getBytes(Charset.forName("GBK")), Charset.forName("UTF-8")); }
        catch (Exception e) { return s; }
    }
    // GBK bytes were decoded as UTF-8/latin -> fix back
    public static String fixGbkAsUtf8(String s) {
        try { return new String(s.getBytes(Charset.forName("UTF-8")), Charset.forName("GBK")); }
        catch (Exception e) { return s; }
    }
    // latin1 mojibake: ä¸­æ–‡
    public static String fixLatin1(String s) {
        try { return new String(s.getBytes(Charset.forName("ISO-8859-1")), Charset.forName("UTF-8")); }
        catch (Exception e) { return s; }
    }
    private static int score(String s) {
        int sc = 0;
        for (char c : s.toCharArray()) {
            if (c >= 0x4E00 && c <= 0x9FFF) sc += 3;
            else if (c == 0xFFFD) sc -= 5;
            else if (c < 0x20 && c != '\n' && c != '\t') sc -= 2;
        }
        return sc;
    }
    // Chinese -> mojibake (UTF-8 bytes shown as GBK)
    public static String toMojibake(String s) {
        try { return new String(s.getBytes(Charset.forName("UTF-8")), Charset.forName("GBK")); }
        catch (Exception e) { return s; }
    }

    public static String toMojibakeLossless(String s) {
        try { return new String(s.getBytes(Charset.forName("UTF-8")), Charset.forName("ISO-8859-1")); }
        catch (Exception e) { return s; }
    }
    public static int countBad(String s){ int n=0; for(char c:s.toCharArray()) if(c==0xFFFD) n++; return n; }

    public static String restore(String s) {
        String a = fixUtf8AsGbk(s);
        String b = fixLatin1(s);
        int ba = countBad(a), bb = countBad(b);
        if (ba == 0 && !a.equals(s)) return a;
        if (bb == 0 && !b.equals(s) && score(b) > score(s)) return b;
        return ba <= bb ? a : b;
    }

    public static boolean isMojibake(String s) {
        if (s.contains("\uFFFD")) return true;
        int weird = 0, total = 0;
        for (char c : s.toCharArray()) {
            if (c > 127) {
                total++;
                // latin-1 supplement mojibake chars
                if (c >= 0xC0 && c <= 0xFF) weird++;
            }
        }
        if (total > 0 && weird * 2 >= total) return true;
        String r = restore(s);
        // mojibake restores to shorter text with common punctuation and no bad chars
        return !r.equals(s) && countBad(r) == 0 && r.length() < s.length()
                && score(r) >= score(s);
    }
    public static String autoFix(String s) {
        return isMojibake(s) ? restore(s) : toMojibake(s);
    }
    public static String auto(String s) {
        String[] cands = { fixUtf8AsGbk(s), fixGbkAsUtf8(s), fixLatin1(s), s };
        String best = s; int bs = score(s);
        for (String c : cands) { int v = score(c); if (v > bs) { bs = v; best = c; } }
        return best;
    }
}
