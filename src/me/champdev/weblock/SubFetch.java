package me.champdev.weblock;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Turns an OpenSubtitles download (gzip, zip or plain; UTF-8 or a legacy code page) into a local UTF-8 subtitle file the
 * player can load. Android-free. Files are cached in the given folder as sha1(url).ext, so a second call costs nothing.
 */
final class SubFetch {
    static final int MAX = 5 * 1024 * 1024;

    static final class Fetched {
        File file;
        /** "srt", "ass" or "vtt". */
        String ext;
        /** What the bytes were decoded as (a cache hit says UTF-8: the stored file is UTF-8). */
        String charset;
    }

    static Fetched fetch(SubOs.Http http, String url, String encodingHint, String lang, File dir) throws IOException {
        return fetch(http, url, encodingHint, lang, dir, 0, 0);
    }

    /** For an episode (season, episode > 0) a zip holding a whole season gives that episode's file, never another one. */
    static Fetched fetch(SubOs.Http http, String url, String encodingHint, String lang, File dir, int season, int episode) throws IOException {
        String key = sha1(episode > 0 ? url + "#" + season + "x" + episode : url);
        for (String e : new String[]{"srt", "ass", "vtt"}) {
            File f = new File(dir, key + "." + e);
            if (f.length() > 0) return result(f, e, "UTF-8");
        }
        byte[] b;
        try (InputStream in = http.open(url)) {
            b = SubOs.read(in, MAX, "download");
        }
        String entryExt = "";
        if (b.length > 1 && (b[0] & 0xff) == 0x1f && (b[1] & 0xff) == 0x8b) {
            try (InputStream z = new GZIPInputStream(new ByteArrayInputStream(b))) {
                b = SubOs.read(z, MAX, "unpacked subtitle");
            }
        } else if (b.length > 3 && b[0] == 'P' && b[1] == 'K' && b[2] == 3 && b[3] == 4) {
            Object[] best = unzip(b, season, episode);
            b = (byte[]) best[0];
            entryExt = (String) best[1];
        }

        Charset cs = pick(b, encodingHint, lang);
        String t = new String(b, cs);
        if (t.startsWith("﻿")) t = t.substring(1);
        t = t.replace("\r\n", "\n").replace('\r', '\n');
        int end = t.length();
        while (end > 0 && Character.isWhitespace(t.charAt(end - 1))) end--;
        t = t.substring(0, end);

        String ext = t.startsWith("WEBVTT") ? "vtt" : t.contains("[Script Info]") || entryExt.equals("ass") || entryExt.equals("ssa") ? "ass" : "srt";
        // A quota or block page (HTML, plain text) must not be cached as if it were the subtitle
        if (!ext.equals("ass") && !t.contains("-->")) throw new IOException("not a subtitle file");

        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create " + dir);
        File out = new File(dir, key + "." + ext);
        File tmp = File.createTempFile(key, ".tmp", dir);
        try {
            try (OutputStream o = new FileOutputStream(tmp)) {
                o.write(t.getBytes(StandardCharsets.UTF_8));
            }
            out.delete();
            if (!tmp.renameTo(out)) throw new IOException("cannot write " + out);
        } finally {
            tmp.delete();
        }
        return result(out, ext, cs.name());
    }

    private static Fetched result(File f, String ext, String charset) {
        Fetched r = new Fetched();
        r.file = f;
        r.ext = ext;
        r.charset = charset;
        return r;
    }

    /**
     * The best subtitle in a zip: .srt, then .ass/.ssa, then .vtt (nfo, txt, url and the rest are skipped). Names are read for their
     * extension and, for an episode, to find its file in a season's zip (S01E02, 1x02, E02, "02 Title"); none of them fits = an error.
     */
    private static Object[] unzip(byte[] zip, int season, int episode) throws IOException {
        byte[] best = null;
        String bestExt = "";
        int bestRank = 0, left = MAX, subtitles = 0;
        boolean bestFits = false;
        java.util.regex.Pattern ep = episode <= 0 ? null : episodeName(season, episode);
        // Latin-1 names never fail to decode (release names in CP850/CP1252 are common); we only look at the extension
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.ISO_8859_1)) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                // every entry counts against the cap, wanted or not: a zip bomb hides in the unwanted ones
                byte[] d = SubOs.read(z, left, "unpacked subtitle");
                left -= d.length;
                String name = e.getName();
                String x = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
                x = x.lastIndexOf('.') < 0 ? "" : x.substring(x.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
                int rank = x.equals("srt") ? 1 : x.equals("ass") || x.equals("ssa") ? 2 : x.equals("vtt") ? 3 : 0;
                if (e.isDirectory() || rank == 0 || d.length == 0) continue;
                subtitles++;
                String base = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
                boolean fits = ep != null && ep.matcher(base).find();
                if (best == null || fits && !bestFits || fits == bestFits && (rank < bestRank || rank == bestRank && d.length > best.length)) {
                    best = d;
                    bestRank = rank;
                    bestExt = x;
                    bestFits = fits;
                }
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("bad zip: " + e.getMessage()); // a name flagged UTF-8 that is not
        }
        if (best == null) throw new IOException("no subtitle in zip");
        if (ep != null && subtitles > 1 && !bestFits) throw new IOException("episode " + episode + " is not in this zip");
        return new Object[]{best, bestExt};
    }

    /** A file or release name of this episode: S01E02, 1x02, E02 / Ep 2 / Episode 02, or a name that starts with the number ("02 Pilot.srt"). */
    static java.util.regex.Pattern episodeName(int season, int episode) {
        return java.util.regex.Pattern.compile("(?i)s0*" + season + "[ ._-]*e0*" + episode + "(?!\\d)|(?<!\\d)" + season + "x0*" + episode
            + "(?!\\d)|(?:^|[ ._(\\[-])e(?:p(?:isode)?)?[ ._-]*0*" + episode + "(?!\\d)|^0*" + episode + "(?!\\d)[ ._-]");
    }

    /** BOM wins, then strict UTF-8, then the server's encoding hint, then the usual code page of the language. */
    static Charset pick(byte[] b, String hint, String lang) {
        if (b.length > 1 && (b[0] & 0xff) == 0xFF && (b[1] & 0xff) == 0xFE) return StandardCharsets.UTF_16LE;
        if (b.length > 1 && (b[0] & 0xff) == 0xFE && (b[1] & 0xff) == 0xFF) return StandardCharsets.UTF_16BE;
        if (b.length > 2 && (b[0] & 0xff) == 0xEF && (b[1] & 0xff) == 0xBB && (b[2] & 0xff) == 0xBF) return StandardCharsets.UTF_8;
        try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b));
            return StandardCharsets.UTF_8;
        } catch (CharacterCodingException e) {
            // not UTF-8: fall through
        }
        Charset c = charset(hint);
        // These bytes just failed as UTF-8/ASCII, so a hint saying so is wrong
        if (c != null && !c.name().startsWith("UTF-") && !c.equals(StandardCharsets.US_ASCII)) {
            // Latin-1 as the web means it: windows-1252 is the same plus the printable 0x80-0x9F
            return c.equals(StandardCharsets.ISO_8859_1) && charset("windows-1252") != null ? charset("windows-1252") : c;
        }
        return forLang(lang);
    }

    /** "CP1256", "cp1256", "windows-1256", "ISO-8859-6", ...: the matching charset, or null when blank or unsupported here. */
    static Charset charset(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String n = name.trim();
        String m = n.toLowerCase(Locale.ROOT).replaceFirst("^(cp|windows|win)[-_ ]?(\\d{3,4})$", "windows-$2");
        for (String s : new String[]{n, m, "x-" + m}) {
            try {
                if (Charset.isSupported(s)) return Charset.forName(s);
            } catch (IllegalArgumentException e) {
                // illegal charset name: try the next spelling
            }
        }
        return null;
    }

    /** A language code lower-cased and as three letters, like the subtitle sources use: "si", "si-LK" and "sin" are all "sin", "en" is "eng". */
    static String languageCode(String lang) {
        String code = lang == null ? "" : lang.trim().toLowerCase(Locale.ROOT);
        int dash = code.indexOf('-');
        if (dash > 0) code = code.substring(0, dash);
        if (code.length() != 2) return code;
        try { return new Locale(code).getISO3Language(); } catch (java.util.MissingResourceException e) { return code; }
    }

    /** The /T spellings Android uses (deu, fra) as OpenSubtitles' /B ones (ger, fre). */
    static String osCode(String iso3) {
        String c = languageCode(iso3);
        String[] pairs = {"deu ger", "fra fre", "nld dut", "zho chi", "ces cze", "ron rum", "fas per", "slk slo", "msa may", "srp scc",
            "sqi alb", "hye arm", "eus baq", "mya bur", "kat geo", "isl ice", "mkd mac", "cym wel", "gre ell"};
        for (String p : pairs) if (p.startsWith(c + " ")) return p.substring(4);
        return c;
    }

    /**
     * The language a site's own subtitle file is in, as two letters, read off its address: a language's English name anywhere in the
     * file's name ("/subs/English.vtt", "?file=Arabic.srt"), or its code right before the ending ("ep1_en.vtt", "/ara.srt"). Null when it does not say.
     */
    static String fileLanguage(String url) {
        String name = url.toLowerCase(Locale.ROOT).replaceFirst("#.*$", "");
        int q = name.indexOf('?'), slash = name.lastIndexOf('/', q < 0 ? name.length() : q);
        name = name.substring(slash + 1);
        String[] words = name.split("[^a-z]+");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:^|[^a-z])([a-z]{2,3})\\.(?:vtt|srt)(?:$|[?&])").matcher(name);
        String code = m.find() ? m.group(1) : "";
        for (String two : Locale.getISOLanguages()) {
            Locale l = new Locale(two);
            String english = l.getDisplayLanguage(Locale.ENGLISH).toLowerCase(Locale.ROOT);
            for (String w : words) if (w.length() > 3 && w.equals(english)) return two;
            if (code.equals(two) || code.equals(languageCode(two)) || code.equals(osCode(two))) return two;
        }
        return null;
    }

    private static java.util.Set<String> audioWords;

    /**
     * Whether an entry of a page's Sub / Dub or language list is one: a sub / dub word or a language's name in it ("Dub", "Hindi BigBang",
     * "English, Japanese, French", "Latin American Spanish"). A server ("Tsuki"), a button ("Check more") or a quality ("1080p", "Auto") is not.
     */
    static boolean audioLabel(String label) {
        if (audioWords == null) {
            java.util.Set<String> w = new java.util.HashSet<>(java.util.Arrays.asList("sub", "subs", "subbed", "dub", "dubs", "dubbed", "raw",
                "original", "multi", "dual", "softsub", "hardsub"));
            for (String two : Locale.getISOLanguages()) {
                Locale l = new Locale(two);
                for (String n : new String[]{l.getDisplayLanguage(Locale.ENGLISH), l.getDisplayLanguage(l)}) if (n.length() > 3) w.add(n.toLowerCase(Locale.ROOT));
            }
            audioWords = w;
        }
        for (String word : label.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}]+")) if (audioWords.contains(word)) return true;
        return false;
    }

    /** The body of a GET; HTTP 202 (an addon still working on the file) is a RetryLaterException, any other failure an IOException. */
    static InputStream openDownload(java.net.HttpURLConnection connection) throws IOException {
        try {
            if (connection.getResponseCode() == java.net.HttpURLConnection.HTTP_ACCEPTED)
                throw new RetryLaterException();
            return new java.io.FilterInputStream(connection.getInputStream()) {
                @Override public void close() throws IOException {
                    try { super.close(); } finally { connection.disconnect(); }
                }
            };
        } catch (IOException e) {
            connection.disconnect();
            throw e;
        }
    }

    /** Legacy code page by OpenSubtitles language code (ISO 639-2/B); Latin languages and unknown codes get windows-1252. */
    static Charset forLang(String lang) {
        String n;
        switch (languageCode(lang)) {
            case "ara": case "per": case "fas": case "urd": n = "windows-1256"; break;
            case "heb": n = "windows-1255"; break;
            case "rus": case "bul": case "ukr": case "srp": case "scc": case "mkd": case "mac": case "bel": n = "windows-1251"; break;
            case "ell": case "gre": n = "windows-1253"; break;
            case "tur": case "aze": n = "windows-1254"; break;
            case "pol": case "cze": case "slo": case "slv": case "hun": case "rum": case "rom": case "hrv": case "alb": case "bos": n = "windows-1250"; break;
            case "est": case "lav": case "lit": n = "windows-1257"; break;
            case "vie": n = "windows-1258"; break;
            case "tha": n = "windows-874"; break;
            case "kor": n = "EUC-KR"; break;
            case "chi": case "zho": case "zhe": n = "GB18030"; break;
            case "zht": n = "Big5"; break;
            case "jpn": n = "Shift_JIS"; break;
            // Sinhala and Indian scripts have no legacy code page in use: their files come as UTF-8 (the BOM is stripped in fetch)
            case "sin": case "hin": case "ben": case "tam": case "tel": case "mal": case "kan": case "mar": case "guj": case "pan": n = "UTF-8"; break;
            default: n = "windows-1252";
        }
        Charset c = charset(n);
        return c != null ? c : StandardCharsets.ISO_8859_1;
    }

    /** A 202 from a subtitle addon: the file is being made, ask again shortly. */
    static class RetryLaterException extends IOException {
        RetryLaterException() { super("Subtitle not ready yet (HTTP 202)"); }
    }

    static String sha1(String s) throws IOException {
        try {
            StringBuilder h = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-1").digest(s.getBytes(StandardCharsets.UTF_8))) h.append(String.format("%02x", x & 0xff));
            return h.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
