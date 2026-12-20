package wfcloud;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ApiHandler implements HttpHandler {
    static final String VER = "1.3.0";

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String m = ex.getRequestMethod();
        try {
            if (path.equals("/dav") || path.startsWith("/dav/")) return;
            if (path.equals("/") || path.equals("/index.html")) { dashboard(ex); return; }
            if (path.equals("/cloud")) { send(ex, 200, "text/html; charset=utf-8", CloudPage.HTML.getBytes(StandardCharsets.UTF_8)); return; }
            if (path.equals("/install")) { send(ex, 200, "text/html; charset=utf-8", InstallPage.html(nav("install")).getBytes(StandardCharsets.UTF_8)); return; }
            if (path.equals("/bugs")) { send(ex, 200, "text/html; charset=utf-8", Bugs.html(nav("bugs")).getBytes(StandardCharsets.UTF_8)); return; }
            if (path.equals("/api/bug") && m.equals("POST")) { Bugs.submit(ex); return; }
            if (path.equals("/api/bugs")) { Bugs.list(ex); return; }
            if (path.equals("/api/bug/status")) { Bugs.status(ex); return; }
            if (path.equals("/settings")) { send(ex, 200, "text/html; charset=utf-8", SettingsPage.html(Main.cfg, nav("set")).getBytes(StandardCharsets.UTF_8)); return; }
            if (path.equals("/api/settings")) { settings(ex, m); return; }
            if (path.equals("/photos")) { photosPage(ex); return; }
            if (path.equals("/drive")) { drivePage(ex); return; }
            if (path.equals("/thumb")) { thumb(ex); return; }
            if (path.equals("/api/months")) { months(ex); return; }
            if (path.equals("/api/photos")) { photosApi(ex); return; }
            if (path.equals("/api/delete")) { delete(ex, m); return; }
            if (path.equals("/api/mkdir")) { mkdir(ex, m); return; }
            if (path.equals("/api/ping")) { ping(ex); return; }
            if (path.equals("/api/register")) { register(ex); return; }
            if (path.equals("/api/upload")) { upload(ex, m); return; }
            if (path.equals("/api/list")) { list(ex); return; }
            if (path.equals("/api/stats")) { stats(ex); return; }
            if (path.equals("/api/recent")) { recent(ex); return; }
            if (path.startsWith("/files/")) { file(ex, Util.urlDec(path.substring(7))); return; }
            if (path.equals("/favicon.ico")) { send(ex, 204, "text/plain", new byte[0]); return; }
            send(ex, 404, "text/plain; charset=utf-8", "404".getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.write("http error " + path + " " + e);
            try { send(ex, 500, "text/plain; charset=utf-8", ("error: " + e.getMessage()).getBytes(StandardCharsets.UTF_8)); } catch (Exception ignored) {}
        }
    }

    static void send(HttpExchange ex, int code, String ct, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", ct);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
        if (body.length > 0) try (OutputStream o = ex.getResponseBody()) { o.write(body); }
        ex.close();
    }

    static void json(HttpExchange ex, String s) throws IOException {
        send(ex, 200, "application/json; charset=utf-8", s.getBytes(StandardCharsets.UTF_8));
    }

    void ping(HttpExchange ex) throws IOException {
        String dev = q(ex, "dev"), plat = q(ex, "plat");
        if (dev != null && !dev.isBlank()) {
            Store.Dev d = Main.store.devices.getOrDefault(dev, new Store.Dev());
            d.id = dev; d.plat = plat == null ? "" : plat;
            Main.store.note(d, ip(ex));
        }
        json(ex, "{\"ok\":true,\"name\":\"" + Util.esc(Main.cfg.name) + "\",\"port\":" + Main.cfg.port
                + ",\"ver\":\"" + VER + "\",\"ip\":\"" + Util.localIp() + "\"}");
    }

    void register(HttpExchange ex) throws IOException {
        String dev = q(ex, "dev");
        if (dev == null || dev.isBlank()) { send(ex, 400, "text/plain", "dev required".getBytes()); return; }
        Store.Dev d = Main.store.devices.getOrDefault(dev, new Store.Dev());
        d.id = dev; d.plat = nz(q(ex, "plat"));
        Main.store.note(d, ip(ex));
        Log.write("device online: " + dev + " (" + d.plat + ") " + ip(ex));
        json(ex, "{\"ok\":true}");
    }

    void upload(HttpExchange ex, String m) throws IOException {
        if (!m.equals("PUT") && !m.equals("POST")) { send(ex, 405, "text/plain", "PUT".getBytes()); return; }
        String dev = nz(q(ex, "dev"));
        String cat = nz(q(ex, "cat"));
        String rel = nz(q(ex, "path"));
        String mtime = nz(q(ex, "mtime"));
        if (dev.isBlank()) dev = "unknown";
        Path target;
        if (cat.equals("photo")) {
            String name = rel.contains("/") ? rel.substring(rel.lastIndexOf('/') + 1) : rel;
            if (name.isBlank()) { send(ex, 400, "text/plain", "path required".getBytes()); return; }
            target = Main.store.photoTarget(dev, name, mtime);
        } else {
            if (rel.isBlank()) rel = "upload_" + System.currentTimeMillis() + ".bin";
            target = Main.store.fileTarget(dev, rel);
        }
        long size = 0;
        try (InputStream in = ex.getRequestBody(); OutputStream out = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
            byte[] buf = new byte[262144];
            int n;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); size += n; }
        } catch (IOException e) {
            try { Files.deleteIfExists(target); } catch (IOException ignored) {}
            throw e;
        }
        if (mtime.length() >= 10) {
            try {
                long t = Long.parseLong(mtime.substring(0, 10));
                if (t > 1000000000L) Files.setLastModifiedTime(target, FileTime.fromMillis(t * 1000));
            } catch (Exception ignored) {}
        }
        Store.Dev d = Main.store.devices.getOrDefault(dev, new Store.Dev());
        d.id = dev;
        Main.store.note(d, ip(ex));
        Main.store.addRecent(target, dev, size);
        Log.write("upload " + dev + " " + target.getFileName() + " " + Util.human(size));
        json(ex, "{\"ok\":true,\"size\":" + size + ",\"name\":\"" + Util.esc(target.getFileName().toString()) + "\"}");
    }

    void list(HttpExchange ex) throws IOException {
        String dir = nz(q(ex, "dir"));
        Path p = Main.store.davResolve(dir);
        StringBuilder b = new StringBuilder("{\"ok\":true,\"dir\":\"" + Util.esc(dir) + "\",\"items\":[");
        if (Files.isDirectory(p)) {
            List<Path> kids = new ArrayList<>();
            try (var s = Files.list(p)) { s.forEach(kids::add); }
            kids.sort(Comparator.comparing((Path x) -> !Files.isDirectory(x)).thenComparing(x -> x.getFileName().toString().toLowerCase()));
            boolean first = true;
            for (Path k : kids) {
                if (k.getFileName().toString().equals(".wfcloud")) continue;
                if (!first) b.append(',');
                first = false;
                boolean isDir = Files.isDirectory(k);
                long size = isDir ? 0 : Files.size(k);
                b.append("{\"name\":\"").append(Util.esc(k.getFileName().toString())).append("\",\"dir\":").append(isDir)
                        .append(",\"size\":").append(size).append(",\"sizeText\":\"").append(Util.human(size))
                        .append("\",\"mtime\":").append(Files.getLastModifiedTime(k).toMillis()).append('}');
            }
        }
        b.append("]}");
        json(ex, b.toString());
    }

    void stats(HttpExchange ex) throws IOException {
        Main.store.rescan();
        StringBuilder b = new StringBuilder();
        b.append("{\"ok\":true,\"name\":\"").append(Util.esc(Main.cfg.name)).append("\",\"ver\":\"").append(VER)
                .append("\",\"ip\":\"").append(Util.localIp()).append("\",\"port\":").append(Main.cfg.port)
                .append(",\"root\":\"").append(Util.esc(Main.cfg.root)).append("\",\"files\":").append(Main.store.totalFiles)
                .append(",\"bytes\":").append(Main.store.totalBytes).append(",\"devices\":[");
        boolean first = true;
        for (Store.Dev d : Main.store.devices.values()) {
            if (!first) b.append(',');
            first = false;
            b.append("{\"id\":\"").append(Util.esc(d.id)).append("\",\"plat\":\"").append(Util.esc(d.plat))
                    .append("\",\"ip\":\"").append(Util.esc(d.ip)).append("\",\"last\":").append(d.last)
                    .append(",\"count\":").append(d.count).append(",\"bytes\":").append(d.bytes).append('}');
        }
        b.append("]}");
        json(ex, b.toString());
    }

    void recent(HttpExchange ex) throws IOException {
        StringBuilder b = new StringBuilder("{\"ok\":true,\"items\":[");
        boolean first = true;
        synchronized (Main.store.recent) {
            for (String[] r : Main.store.recent) {
                if (!first) b.append(',');
                first = false;
                b.append("{\"name\":\"").append(Util.esc(r[0])).append("\",\"dev\":\"").append(Util.esc(r[1]))
                        .append("\",\"size\":\"").append(Util.esc(r[2])).append("\",\"time\":").append(r[3])
                        .append(",\"path\":\"").append(Util.esc(r[4])).append("\"}");
            }
        }
        b.append("]}");
        json(ex, b.toString());
    }

    void file(HttpExchange ex, String rel) throws IOException {
        Path p = Main.store.davResolve(rel);
        if (!Files.isRegularFile(p)) { send(ex, 404, "text/plain", "not found".getBytes()); return; }
        long size = Files.size(p);
        ex.getResponseHeaders().set("Content-Type", guess(p.getFileName().toString()));
        ex.sendResponseHeaders(200, size);
        try (OutputStream o = ex.getResponseBody()) { Files.copy(p, o); }
        ex.close();
    }

    static String guess(String n) {
        String s = n.toLowerCase();
        if (s.endsWith(".jpg") || s.endsWith(".jpeg")) return "image/jpeg";
        if (s.endsWith(".png")) return "image/png";
        if (s.endsWith(".gif")) return "image/gif";
        if (s.endsWith(".webp")) return "image/webp";
        if (s.endsWith(".mp4")) return "video/mp4";
        if (s.endsWith(".mp3")) return "audio/mpeg";
        if (s.endsWith(".pdf")) return "application/pdf";
        if (s.endsWith(".txt") || s.endsWith(".md")) return "text/plain; charset=utf-8";
        if (s.endsWith(".html")) return "text/html; charset=utf-8";
        return "application/octet-stream";
    }

    void dashboard(HttpExchange ex) throws IOException {
        Main.store.rescan();
        StringBuilder devRows = new StringBuilder();
        for (Store.Dev d : Main.store.devices.values()) {
            devRows.append("<tr><td>").append(Util.html(d.id)).append("</td><td>").append(Util.html(d.plat))
                    .append("</td><td>").append(Util.html(d.ip)).append("</td><td>").append(d.count)
                    .append("</td><td>").append(Util.human(d.bytes)).append("</td></tr>");
        }
        if (devRows.length() == 0) devRows.append("<tr><td colspan=\"5\" class=\"muted\">还没有设备连接</td></tr>");
        StringBuilder recRows = new StringBuilder();
        synchronized (Main.store.recent) {
            int i = 0;
            for (String[] r : Main.store.recent) {
                if (i++ >= 60) break;
                recRows.append("<tr><td><a href=\"/files/").append(Util.urlEnc(r[4].replace('\\', '/')))
                        .append("\" target=\"_blank\">").append(Util.html(r[0])).append("</a></td><td>")
                        .append(Util.html(r[1])).append("</td><td>").append(Util.html(r[2])).append("</td><td class=\"muted\">")
                        .append(new java.text.SimpleDateFormat("MM-dd HH:mm").format(new Date(Long.parseLong(r[3]))))
                        .append("</td></tr>");
            }
        }
        if (recRows.length() == 0) recRows.append("<tr><td colspan=\"4\" class=\"muted\">暂无上传记录</td></tr>");
        String ip = Util.localIp();
        String html = Html.DASH
                .replace("{{NAV}}", nav("dash"))
                .replace("{{NAVCSS}}", WebPages.NAVCSS)
                .replace("{{NAME}}", Util.html(Main.cfg.name))
                .replace("{{VER}}", VER)
                .replace("{{IP}}", ip)
                .replace("{{PORT}}", String.valueOf(Main.cfg.port))
                .replace("{{ROOT}}", Util.html(Main.cfg.root))
                .replace("{{FILES}}", String.valueOf(Main.store.totalFiles))
                .replace("{{SIZE}}", Util.human(Main.store.totalBytes))
                .replace("{{DEVS}}", devRows.toString())
                .replace("{{RECENT}}", recRows.toString())
                .replace("{{DAV}}", "\\\\" + ip + "@" + Main.cfg.port + "\\dav")
                .replace("{{DRIVE}}", Main.cfg.drive + ":")
                .replace("{{USER}}", Util.html(Main.cfg.user));
        send(ex, 200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    static java.util.List<Path> photoCache;
    static long photoCacheAt;

    static boolean isImage(Path p) {
        String n = p.getFileName().toString().toLowerCase();
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".webp") || n.endsWith(".bmp") || n.endsWith(".heic");
    }

    static long mt(Path p) {
        try { return Files.getLastModifiedTime(p).toMillis(); } catch (IOException e) { return 0; }
    }

    static synchronized java.util.List<Path> allPhotos() {
        if (photoCache != null && System.currentTimeMillis() - photoCacheAt < 20000) return photoCache;
        java.util.List<Path> list = new ArrayList<>();
        Path base = Main.store.photos;
        if (Files.isDirectory(base)) {
            try (var s = Files.walk(base, 4)) {
                s.filter(Files::isRegularFile).filter(ApiHandler::isImage).forEach(list::add);
            } catch (IOException ignored) {}
        }
        list.sort((a, b) -> Long.compare(mt(b), mt(a)));
        photoCache = list;
        photoCacheAt = System.currentTimeMillis();
        return list;
    }

    static String rel(Path p) {
        return Main.store.root.relativize(p).toString().replace('\\', '/');
    }

    static String devOf(Path p) {
        Path base = Main.store.photos;
        if (!p.startsWith(base)) return "";
        Path r = base.relativize(p);
        return r.getNameCount() > 2 ? r.getName(0).toString() : "";
    }

    void settings(HttpExchange ex, String m) throws IOException {
        if (m.equals("GET")) {
            json(ex, "{\"ok\":true,\"root\":\"" + Util.json(Main.store.root.toString()) + "\",\"port\":" + Main.cfg.port + "}");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String root = "";
        boolean move = false;
        for (String kv : body.split("&")) {
            int i = kv.indexOf('=');
            if (i < 0) continue;
            String k = kv.substring(0, i), v = Util.urlDec(kv.substring(i + 1));
            if (k.equals("root")) root = v;
            if (k.equals("move")) move = v.equals("1") || v.equals("true");
        }
        String err = Main.switchRoot(root, move);
        if (err == null) json(ex, "{\"ok\":true,\"root\":\"" + Util.json(Main.store.root.toString()) + "\",\"msg\":\"已切换到 " + Util.json(Main.store.root.toString()) + "\"}");
        else json(ex, "{\"ok\":false,\"err\":\"" + Util.json(err) + "\"}");
    }
    static String nav(String active) {
        return WebPages.NAV
                .replace("{{NAME}}", Util.html(Main.cfg.name))
                .replace("{{IP}}", Util.localIp())
                .replace("{{PORT}}", String.valueOf(Main.cfg.port))
                .replace("{{DASH}}", active.equals("dash") ? "on" : "")
                .replace("{{PHOTOS}}", active.equals("photos") ? "on" : "")
                .replace("{{DRIVE}}", active.equals("drive") ? "on" : "")
                .replace("{{SET}}", active.equals("set") ? "on" : "");
    }

    void months(HttpExchange ex) throws IOException {
        Map<String, Integer> m = new TreeMap<>(Collections.reverseOrder());
        for (Path p : allPhotos()) {
            Path parent = p.getParent();
            String name = parent == null ? "" : parent.getFileName().toString();
            if (name.matches("\\d{4}-\\d{2}")) m.merge(name, 1, Integer::sum);
        }
        StringBuilder b = new StringBuilder("{\"ok\":true,\"months\":[");
        boolean first = true;
        for (String k : m.keySet()) {
            if (!first) b.append(',');
            first = false;
            b.append('"').append(k).append("\"");
        }
        b.append("]}");
        json(ex, b.toString());
    }

    void photosApi(HttpExchange ex) throws IOException {
        String month = nz(q(ex, "month"));
        int offset = Math.max(0, parseInt(q(ex, "offset"), 0));
        int limit = Math.min(200, Math.max(1, parseInt(q(ex, "limit"), 60)));
        java.util.List<Path> all = allPhotos();
        java.util.List<Path> hit = new ArrayList<>();
        for (Path p : all) {
            Path parent = p.getParent();
            String m = parent == null ? "" : parent.getFileName().toString();
            if (month.isEmpty() || month.equals(m)) hit.add(p);
        }
        int to = Math.min(hit.size(), offset + limit);
        StringBuilder b = new StringBuilder("{\"ok\":true,\"total\":").append(hit.size()).append(",\"items\":[");
        boolean first = true;
        for (int i = offset; i < to; i++) {
            Path p = hit.get(i);
            if (!first) b.append(',');
            first = false;
            long size = 0;
            try { size = Files.size(p); } catch (IOException ignored) {}
            b.append("{\"path\":\"").append(Util.esc(rel(p))).append("\",\"name\":\"")
                    .append(Util.esc(p.getFileName().toString())).append("\",\"size\":").append(size)
                    .append(",\"sizeText\":\"").append(Util.human(size)).append("\",\"mtime\":").append(mt(p))
                    .append(",\"dev\":\"").append(Util.esc(devOf(p))).append("\"}");
        }
        b.append("]}");
        json(ex, b.toString());
    }

    void thumb(HttpExchange ex) throws IOException {
        String p = nz(q(ex, "p"));
        int w = Math.min(1024, Math.max(80, parseInt(q(ex, "w"), 360)));
        Path src = Main.store.davResolve(p);
        if (!p.isEmpty() && Files.isRegularFile(src) && isImage(src)) {
            Path t = Thumbs.get(src, w);
            if (t != null && Files.isRegularFile(t)) {
                byte[] data = Files.readAllBytes(t);
                ex.getResponseHeaders().set("Cache-Control", "max-age=604800");
                send(ex, 200, "image/jpeg", data);
                return;
            }
        }
        send(ex, 404, "text/plain", "no thumb".getBytes(StandardCharsets.UTF_8));
    }

    void delete(HttpExchange ex, String m) throws IOException {
        if (!m.equals("POST") && !m.equals("DELETE")) { send(ex, 405, "text/plain", "POST".getBytes()); return; }
        String p = nz(q(ex, "path"));
        if (p.isEmpty()) { json(ex, "{\"ok\":false,\"error\":\"path required\"}"); return; }
        Path t = Main.store.davResolve(p);
        if (!t.normalize().startsWith(Main.store.root.normalize()) || t.equals(Main.store.root)) {
            json(ex, "{\"ok\":false,\"error\":\"bad path\"}");
            return;
        }
        if (!Files.exists(t)) { json(ex, "{\"ok\":false,\"error\":\"not found\"}"); return; }
        davDelete(t);
        photoCache = null;
        Log.write("delete " + p);
        json(ex, "{\"ok\":true}");
    }

    static void davDelete(Path t) throws IOException {
        if (Files.isDirectory(t)) {
            java.util.List<Path> kids = new ArrayList<>();
            try (var s = Files.list(t)) { s.forEach(kids::add); }
            for (Path k : kids) davDelete(k);
        }
        Files.deleteIfExists(t);
    }

    void mkdir(HttpExchange ex, String m) throws IOException {
        String d = nz(q(ex, "dir"));
        if (d.isEmpty()) { json(ex, "{\"ok\":false,\"error\":\"dir required\"}"); return; }
        Path t = Main.store.davResolve(d);
        Files.createDirectories(t);
        json(ex, "{\"ok\":true}");
    }

    void photosPage(HttpExchange ex) throws IOException {
        String html = GalleryPages.PHOTOS
                .replace("{{NAME}}", Util.html(Main.cfg.name))
                .replace("{{CSS}}", WebPages.CSS)
                .replace("{{NAV}}", nav("photos"));
        send(ex, 200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    void drivePage(HttpExchange ex) throws IOException {
        String dir = nz(q(ex, "dir"));
        Path p = dir.isEmpty() ? Main.store.root : Main.store.davResolve(dir);
        StringBuilder crumb = new StringBuilder("<a href=\"/drive\">全部文件</a>");
        String acc = "";
        for (String seg : dir.split("/")) {
            if (seg.isBlank()) continue;
            acc = acc.isEmpty() ? seg : acc + "/" + seg;
            crumb.append(" <span class=\"muted\">/</span> <a href=\"/drive?dir=")
                    .append(Util.urlEnc(acc)).append("\">").append(Util.html(seg)).append("</a>");
        }
        StringBuilder rows = new StringBuilder();
        if (Files.isDirectory(p)) {
            java.util.List<Path> kids = new ArrayList<>();
            try (var s = Files.list(p)) { s.forEach(kids::add); }
            kids.sort(Comparator.comparing((Path x) -> !Files.isDirectory(x))
                    .thenComparing(x -> x.getFileName().toString().toLowerCase()));
            for (Path k : kids) {
                String name = k.getFileName().toString();
                if (name.equals(".wfcloud")) continue;
                boolean isDir = Files.isDirectory(k);
                long size = isDir ? 0 : Files.size(k);
                String child = dir.isEmpty() ? name : dir + "/" + name;
                rows.append("<tr><td>");
                if (isDir) {
                    rows.append("<a href=\"/drive?dir=").append(Util.urlEnc(child)).append("\">📁 ")
                            .append(Util.html(name)).append("</a>");
                } else {
                    rows.append("<a href=\"/files/").append(Util.urlEnc(child)).append("\" target=\"_blank\">")
                            .append(Util.html(name)).append("</a>");
                }
                rows.append("</td><td class=\"muted\">").append(isDir ? "-" : Util.human(size))
                        .append("</td><td class=\"muted\">")
                        .append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(mt(k))))
                        .append("</td><td>");
                if (!isDir) rows.append("<a href=\"#\" onclick=\"dl('").append(Util.esc(name)).append("');return false\" style=\"color:#5aa9ff;margin-right:10px\">下载</a>");
                rows.append("<a href=\"#\" onclick=\"rm('").append(Util.esc(name)).append("',").append(isDir)
                        .append(");return false\" style=\"color:#e07a72\">删除</a></td></tr>");
            }
        }
        if (rows.length() == 0) rows.append("<tr><td colspan=\"4\" class=\"muted\">空目录</td></tr>");
        String html = GalleryPages.DRIVE
                .replace("{{NAME}}", Util.html(Main.cfg.name))
                .replace("{{CSS}}", WebPages.CSS)
                .replace("{{NAV}}", nav("drive"))
                .replace("{{CRUMB}}", crumb.toString())
                .replace("{{ROWS}}", rows.toString())
                .replace("{{DIR}}", "'" + Util.esc(dir) + "'");
        send(ex, 200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    static String q(HttpExchange ex, String k) {
        return Util.query(ex.getRequestURI().getRawQuery()).get(k);
    }

    static String nz(String s) { return s == null ? "" : s.trim(); }

    static String ip(HttpExchange ex) {
        InetSocketAddress a = ex.getRemoteAddress();
        return a == null ? "" : a.getAddress().getHostAddress().replace("0:0:0:0:0:0:0:1", "127.0.0.1").replace("::1", "127.0.0.1");
    }
}