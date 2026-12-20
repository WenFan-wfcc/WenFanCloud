package wfcloud;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

public class Util {
    public static String localIp() {
        try {
            Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces();
            String best = null;
            while (e.hasMoreElements()) {
                NetworkInterface ni = e.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress a = ia.getAddress();
                    if (a instanceof Inet4Address) {
                        String ip = a.getHostAddress();
                        if (ip.startsWith("169.254.")) continue;
                        if (best == null) best = ip;
                        if (ip.startsWith("192.168.") || ip.startsWith("10.")) return ip;
                    }
                }
            }
            if (best != null) return best;
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    public static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.toString();
    }

    public static String json(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.toString();
    }
    public static String html(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static String rfc1123(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("GMT"));
        return f.format(new Date(millis));
    }

    public static long parseDate(String s) {
        if (s == null || s.isBlank()) return -1;
        for (String p : new String[]{"EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, dd-MMM-yy HH:mm:ss zzz", "EEE MMM d HH:mm:ss yyyy"}) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(p, Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("GMT"));
                return f.parse(s.trim()).getTime();
            } catch (Exception ignored) {}
        }
        return -1;
    }

    public static String urlEnc(String s) {
        try { return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20"); }
        catch (Exception e) { return s; }
    }

    public static String urlDec(String s) {
        try { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
        catch (Exception e) { return s; }
    }

    public static Map<String, String> query(String raw) {
        Map<String, String> m = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return m;
        for (String kv : raw.split("&")) {
            int i = kv.indexOf('=');
            if (i < 0) m.put(urlDec(kv), "");
            else m.put(urlDec(kv.substring(0, i)), urlDec(kv.substring(i + 1)));
        }
        return m;
    }

    public static String safeSeg(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if ("\\/:*?\"<>|\r\n\t".indexOf(c) >= 0) b.append('_');
            else b.append(c);
        }
        String r = b.toString().trim();
        if (r.isEmpty() || r.equals(".") || r.equals("..")) r = "_";
        return r.length() > 180 ? r.substring(0, 180) : r;
    }

    public static String human(long n) {
        if (n < 1024) return n + " B";
        String[] u = {"KB", "MB", "GB", "TB"};
        double d = n / 1024.0;
        int i = 0;
        while (d >= 1024 && i < u.length - 1) { d /= 1024; i++; }
        return String.format(Locale.US, "%.1f %s", d, u[i]);
    }

    public static byte[] readAll(InputStream in, long max) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        long total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > max) throw new IOException("too large");
            bo.write(buf, 0, n);
        }
        return bo.toByteArray();
    }

    public static String readAllText(InputStream in) throws IOException {
        return new String(readAll(in, 4L * 1024 * 1024), StandardCharsets.UTF_8);
    }

    public static String sha1(String s) {
        try {
            java.security.MessageDigest d = java.security.MessageDigest.getInstance("SHA-1");
            byte[] h = d.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : h) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) { return Integer.toHexString(s.hashCode()); }
    }

    public static String fmtSize(long n) { return human(n); }
}