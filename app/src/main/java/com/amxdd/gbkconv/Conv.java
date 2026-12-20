package com.amxdd.gbkconv;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;

public class Conv {
    private static final Charset GBK = Charset.forName("GBK");
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static final Charset LATIN1 = Charset.forName("ISO-8859-1");
    // Unmappable bytes are kept as U+E000+byte (private use area) instead of
    // being replaced by U+FFFD, so no byte is ever lost and the mojibake can
    // always be converted back, even after two (deep) layers.
    private static final int PUA_BASE = 0xE000;

    // UTF-8 bytes misread as GBK, byte-preserving: valid GBK pairs become
    // mojibake characters, leftover bytes become private-use placeholders.
    public static String toMojibake(String s) {
        byte[] b = s.getBytes(UTF8);
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < b.length) {
            int b0 = b[i] & 0xFF;
            if (b0 < 0x80) {
                out.append((char) b0);
                i++;
                continue;
            }
            if (i + 1 < b.length) {
                int b1 = b[i + 1] & 0xFF;
                if (b0 >= 0x81 && b0 <= 0xFE && b1 >= 0x40 && b1 <= 0xFE && b1 != 0x7F) {
                    String pair = new String(b, i, 2, GBK);
                    byte[] back = pair.getBytes(GBK);
                    // Reject pairs decoding to ASCII/latin/private-use chars:
                    // GBK maps some pairs into the PUA itself, which would
                    // collide with our placeholders, and latin chars do not
                    // reliably re-encode to the same GBK bytes.
                    if (pair.length() == 1 && pair.charAt(0) >= 0x2000
                            && !(pair.charAt(0) >= 0xE000 && pair.charAt(0) <= 0xF8FF)
                            && pair.charAt(0) != 0xFFFD
                            && back.length == 2 && back[0] == b[i] && back[1] == b[i + 1]) {
                        out.append(pair);
                        i += 2;
                        continue;
                    }
                }
            }
            out.append((char) (PUA_BASE + b0));
            i++;
        }
        return out.toString();
    }

    // Reverse of toMojibake; also handles old-style mojibake without placeholders.
    public static String fixUtf8AsGbk(String s) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= PUA_BASE && c <= PUA_BASE + 0xFF) {
                bytes.write(c - PUA_BASE);
            } else if (c < 0x80) {
                bytes.write(c);
            } else {
                byte[] enc = String.valueOf(c).getBytes(GBK);
                if (enc.length == 1 && enc[0] == (byte) '?') {
                    // Not representable in GBK (e.g. latin-1 mojibake): keep its
                    // UTF-8 bytes so nothing is silently dropped.
                    byte[] u = String.valueOf(c).getBytes(UTF8);
                    bytes.write(u, 0, u.length);
                } else {
                    bytes.write(enc, 0, enc.length);
                }
            }
        }
        return new String(bytes.toByteArray(), UTF8);
    }

    // GBK bytes were decoded as UTF-8/latin -> fix back
    public static String fixGbkAsUtf8(String s) {
        try { return new String(s.getBytes(UTF8), GBK); }
        catch (Exception e) { return s; }
    }
    // latin1 mojibake: ä¸­æ–‡
    public static String fixLatin1(String s) {
        try { return new String(s.getBytes(LATIN1), UTF8); }
        catch (Exception e) { return s; }
    }
    private static int score(String s) {
        int sc = 0;
        for (char c : s.toCharArray()) {
            if (c >= 0x4E00 && c <= 0x9FFF) sc += 3;
            else if (c == 0xFFFD) sc -= 5;
            else if (c >= PUA_BASE && c <= PUA_BASE + 0xFF) sc -= 5;
            else if (c < 0x20 && c != '\n' && c != '\t') sc -= 2;
        }
        return sc;
    }

    public static String toMojibakeLossless(String s) {
        try { return new String(s.getBytes(UTF8), LATIN1); }
        catch (Exception e) { return s; }
    }
    public static int countBad(String s){ int n=0; for(char c:s.toCharArray()) if(c==0xFFFD) n++; return n; }

    public static boolean hasPlaceholder(String s) {
        for (char c : s.toCharArray())
            if (c >= PUA_BASE && c <= PUA_BASE + 0xFF) return true;
        return false;
    }

    public static String restore(String s) {
        // Our own byte-preserving mojibake always restores via the GBK path.
        if (hasPlaceholder(s)) return fixUtf8AsGbk(s);
        String a = fixUtf8AsGbk(s);
        String b = fixLatin1(s);
        int ba = countBad(a), bb = countBad(b);
        if (ba == 0 && !a.equals(s)) return a;
        if (bb == 0 && !b.equals(s) && score(b) > score(s)) return b;
        return ba <= bb ? a : b;
    }

    public static boolean isMojibake(String s) {
        if (s.contains("\uFFFD") || hasPlaceholder(s)) return true;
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
