package wfcloud.app;

import java.io.*;
import java.net.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Net {
    public static final int UDP_PORT = 47823;
    public static final String MAGIC = "WENFANCLOUD_DISCOVER";

    static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); }
        catch (Exception e) { return s; }
    }

    public static boolean ping(String ip, int port) {
        HttpURLConnection c = null;
        try {
            URL u = new URL("http://" + ip + ":" + port + "/api/ping");
            c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(3000);
            c.setReadTimeout(3000);
            return c.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static boolean bug(String ip, int port, String dev, String ver, String os, String text) {
        HttpURLConnection c = null;
        try {
            URL u = new URL("http://" + ip + ":" + port + "/api/bug");
            c = (HttpURLConnection) u.openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(5000);
            c.setReadTimeout(20000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "text/plain;charset=utf-8");
            String body = "dev=" + dev + "\nos=" + os + "\nver=" + ver + "\n---\n" + text;
            OutputStream o = c.getOutputStream();
            o.write(body.getBytes("UTF-8"));
            o.close();
            return c.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static int upload(String base, String dev, String cat, String rel, long mtime,
                             InputStream in, long size) throws IOException {
        HttpURLConnection c = null;
        try {
            URL u = new URL(base + "/api/upload?dev=" + enc(dev) + "&cat=" + cat + "&path=" + enc(rel) + "&mtime=" + mtime);
            c = (HttpURLConnection) u.openConnection();
            c.setRequestMethod("PUT");
            c.setConnectTimeout(5000);
            c.setReadTimeout(180000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/octet-stream");
            if (size > 0) c.setFixedLengthStreamingMode(size);
            else c.setChunkedStreamingMode(262144);
            OutputStream o = c.getOutputStream();
            byte[] buf = new byte[131072];
            int n;
            while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            o.flush();
            o.close();
            int code = c.getResponseCode();
            InputStream es = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (es != null) {
                byte[] b = new byte[512];
                int k = es.read(b);
                es.close();
            }
            return code;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static String get(String url) throws IOException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(20000);
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (in != null) {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                in.close();
            }
            return bo.toString("UTF-8");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static boolean download(String url, OutputStream out) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(120000);
            if (c.getResponseCode() != 200) return false;
            InputStream in = c.getInputStream();
            byte[] b = new byte[131072];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            in.close();
            out.flush();
            return true;
        } catch (Exception e) {
            Logs.add("下载失败 " + e.getMessage());
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static String post(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setConnectTimeout(5000);
            c.setReadTimeout(20000);
            c.getOutputStream().close();
            return get(url);
        } catch (Exception e) {
            return "{\"ok\":false}";
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static String[] discover() {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setBroadcast(true);
            s.setSoTimeout(3000);
            byte[] out = MAGIC.getBytes("UTF-8");
            s.send(new DatagramPacket(out, out.length, InetAddress.getByName("255.255.255.255"), UDP_PORT));
            long end = System.currentTimeMillis() + 2500;
            byte[] buf = new byte[1024];
            while (System.currentTimeMillis() < end) {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                s.receive(p);
                String msg = new String(p.getData(), 0, p.getLength(), "UTF-8");
                String ip = field(msg, "ip");
                String port = field(msg, "port");
                if (ip != null && port != null) return new String[]{ip, port};
            }
        } catch (Exception e) {
            Logs.add("发现服务器失败: " + e.getMessage());
        } finally {
            if (s != null) s.close();
        }
        return null;
    }

    static String field(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"?([^\",}]+)\"?").matcher(json);
        return m.find() ? m.group(1).trim() : null;
    }
}