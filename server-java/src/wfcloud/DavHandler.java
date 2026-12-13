package wfcloud;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DavHandler implements HttpHandler {
    private static final Map<String, String> LOCKS = new ConcurrentHashMap<>();
    private static final String ALLOW = "OPTIONS, GET, HEAD, PUT, POST, DELETE, PROPFIND, PROPPATCH, MKCOL, COPY, MOVE, LOCK, UNLOCK";

    @Override
    public void handle(HttpExchange ex) throws IOException {
        try {
            if (!Main.cfg.check(ex.getRequestHeaders().getFirst("Authorization"))) {
                ex.getResponseHeaders().set("WWW-Authenticate", "Basic realm=\"WenFanCloud\"");
                ApiHandler.send(ex, 401, "text/plain; charset=utf-8", "auth required".getBytes(StandardCharsets.UTF_8));
                return;
            }
            String m = ex.getRequestMethod().toUpperCase();
            String raw = ex.getRequestURI().getPath();
            String rel = raw.length() > 4 ? raw.substring(4) : "";
            rel = Util.urlDec(rel);
            Path p = Main.store.davResolve(rel);
            Log.write("DAV " + m + " " + rel);
            switch (m) {
                case "OPTIONS" -> options(ex);
                case "PROPFIND" -> propfind(ex, p, rel);
                case "PROPPATCH" -> propPatch(ex, rel);
                case "GET" -> get(ex, p);
                case "HEAD" -> head(ex, p);
                case "PUT" -> put(ex, p);
                case "MKCOL" -> mkcol(ex, p);
                case "DELETE" -> del(ex, p);
                case "MOVE" -> moveCopy(ex, p, true);
                case "COPY" -> moveCopy(ex, p, false);
                case "LOCK" -> lock(ex, rel);
                case "UNLOCK" -> unlock(ex);
                case "POST" -> ApiHandler.send(ex, 405, "text/plain", new byte[0]);
                default -> ApiHandler.send(ex, 405, "text/plain", new byte[0]);
            }
        } catch (Exception e) {
            Log.write("DAV error " + e);
            try { ApiHandler.send(ex, 500, "text/plain; charset=utf-8", ("dav error: " + e.getMessage()).getBytes(StandardCharsets.UTF_8)); } catch (Exception ignored) {}
        }
    }

    void options(HttpExchange ex) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("DAV", "1, 2");
        h.set("Public", ALLOW);
        h.set("Allow", ALLOW);
        h.set("MS-Author-Via", "DAV");
        h.set("Accept-Ranges", "bytes");
        h.set("Content-Length", "0");
        ex.sendResponseHeaders(200, -1);
        ex.close();
    }

    static String encPath(String rel) {
        StringBuilder b = new StringBuilder("/dav");
        for (String seg : rel.split("/")) {
            if (seg.isEmpty()) continue;
            b.append('/');
            for (byte x : seg.getBytes(StandardCharsets.UTF_8)) {
                int c = x & 0xff;
                if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                        || c == '-' || c == '_' || c == '.' || c == '~' || c == '+') b.append((char) c);
                else b.append('%').append(String.format("%02X", c));
            }
        }
        if (rel.isEmpty()) b.append('/');
        return b.toString();
    }

    void propfind(HttpExchange ex, Path p, String rel) throws IOException {
        String depth = ex.getRequestHeaders().getFirst("Depth");
        if (depth == null) depth = "1";
        boolean exists = Files.exists(p);
        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<D:multistatus xmlns:D=\"DAV:\">\n");
        if (!exists) {
            x.append("<D:response><D:href>").append(encPath(rel)).append("</D:href><D:status>HTTP/1.1 404 Not Found</D:status></D:response>");
        } else {
            entry(x, p, rel);
            if (Files.isDirectory(p) && !depth.equals("0")) {
                List<Path> kids = new ArrayList<>();
                try (var s = Files.list(p)) { s.forEach(kids::add); }
                kids.sort(Comparator.comparing(a -> a.getFileName().toString().toLowerCase()));
                for (Path k : kids) {
                    if (k.getFileName().toString().equals(".wfcloud")) continue;
                    entry(x, k, rel.isEmpty() ? k.getFileName().toString() : rel + "/" + k.getFileName());
                }
            }
        }
        x.append("</D:multistatus>");
        byte[] body = x.toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/xml; charset=utf-8");
        ex.getResponseHeaders().set("DAV", "1, 2");
        ex.sendResponseHeaders(exists ? 207 : 404, body.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(body); }
        ex.close();
    }

    void entry(StringBuilder x, Path p, String rel) {
        boolean dir = Files.isDirectory(p);
        String href = encPath(rel);
        if (dir && !href.endsWith("/")) href += "/";
        x.append("<D:response><D:href>").append(href).append("</D:href><D:propstat><D:prop>");
        if (dir) {
            x.append("<D:resourcetype><D:collection/></D:resourcetype>");
            x.append("<D:getcontenttype>httpd/unix-directory</D:getcontenttype>");
        } else {
            x.append("<D:resourcetype/>");
            try { x.append("<D:getcontentlength>").append(Files.size(p)).append("</D:getcontentlength>"); } catch (IOException ignored) {}
            x.append("<D:getcontenttype>").append(ApiHandler.guess(p.getFileName().toString())).append("</D:getcontenttype>");
        }
        long t = System.currentTimeMillis();
        try { t = Files.getLastModifiedTime(p).toMillis(); } catch (IOException ignored) {}
        x.append("<D:getlastmodified>").append(Util.rfc1123(t)).append("</D:getlastmodified>");
        x.append("<D:creationdate>").append(new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'") {{ setTimeZone(TimeZone.getTimeZone("GMT")); }}.format(new Date(t))).append("</D:creationdate>");
        x.append("<D:getetag>\"").append(Long.toHexString(t)).append('-').append(Integer.toHexString(p.getFileName().toString().hashCode())).append("\"</D:getetag>");
        x.append("<D:supportedlock><D:lockentry><D:lockscope><D:exclusive/></D:lockscope><D:locktype><D:write/></D:locktype></D:lockentry></D:supportedlock>");
        x.append("<D:iscollection>").append(dir ? 1 : 0).append("</D:iscollection>");
        x.append("</D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>\n");
    }

    void propPatch(HttpExchange ex, String rel) throws IOException {
        try { ex.getRequestBody().readAllBytes(); } catch (IOException ignored) {}
        String href = encPath(rel);
        String body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<D:multistatus xmlns:D=\"DAV:\"><D:response><D:href>"
                + href + "</D:href><D:propstat><D:prop/><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response></D:multistatus>";
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/xml; charset=utf-8");
        ex.sendResponseHeaders(207, b.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        ex.close();
    }

    void get(HttpExchange ex, Path p) throws IOException {
        if (!Files.isRegularFile(p)) { ApiHandler.send(ex, 404, "text/plain", "not found".getBytes()); return; }
        long size = Files.size(p);
        String range = ex.getRequestHeaders().getFirst("Range");
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", ApiHandler.guess(p.getFileName().toString()));
        h.set("Accept-Ranges", "bytes");
        h.set("ETag", "\"" + Long.toHexString(Files.getLastModifiedTime(p).toMillis()) + "\"");
        if (range != null && range.startsWith("bytes=")) {
            String spec = range.substring(6).split(",")[0].trim();
            long start = 0, end = size - 1;
            int dash = spec.indexOf('-');
            try {
                if (dash == 0) { start = Math.max(0, size - Long.parseLong(spec.substring(1))); }
                else {
                    start = Long.parseLong(spec.substring(0, dash));
                    if (dash < spec.length() - 1) end = Math.min(size - 1, Long.parseLong(spec.substring(dash + 1)));
                }
            } catch (NumberFormatException ignored) {}
            long len = Math.max(0, end - start + 1);
            h.set("Content-Range", "bytes " + start + "-" + end + "/" + size);
            ex.sendResponseHeaders(206, len);
            try (OutputStream o = ex.getResponseBody(); RandomAccessFile raf = new RandomAccessFile(p.toFile(), "r")) {
                raf.seek(start);
                byte[] buf = new byte[262144];
                long left = len;
                while (left > 0) {
                    int n = raf.read(buf, 0, (int) Math.min(buf.length, left));
                    if (n <= 0) break;
                    o.write(buf, 0, n);
                    left -= n;
                }
            }
        } else {
            ex.sendResponseHeaders(200, size);
            try (OutputStream o = ex.getResponseBody()) { Files.copy(p, o); }
        }
        ex.close();
    }

    void head(HttpExchange ex, Path p) throws IOException {
        if (!Files.isRegularFile(p)) { ApiHandler.send(ex, 404, "text/plain", new byte[0]); return; }
        ex.getResponseHeaders().set("Content-Type", ApiHandler.guess(p.getFileName().toString()));
        ex.getResponseHeaders().set("Accept-Ranges", "bytes");
        ex.sendResponseHeaders(200, -1);
        ex.close();
    }

    void put(HttpExchange ex, Path p) throws IOException {
        String expect = ex.getRequestHeaders().getFirst("Expect");
        if (expect != null) Log.write("DAV Expect: " + expect);
        Files.createDirectories(p.getParent());
        try (InputStream in = ex.getRequestBody(); OutputStream out = Files.newOutputStream(p)) {
            byte[] buf = new byte[262144];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        Main.store.addRecent(p, "dav", Files.size(p));
        ex.getResponseHeaders().set("ETag", "\"" + Long.toHexString(Files.getLastModifiedTime(p).toMillis()) + "\"");
        ex.sendResponseHeaders(201, -1);
        ex.close();
    }

    void mkcol(HttpExchange ex, Path p) throws IOException {
        if (Files.exists(p)) { ApiHandler.send(ex, 405, "text/plain", "exists".getBytes()); return; }
        Files.createDirectories(p);
        ex.sendResponseHeaders(201, -1);
        ex.close();
    }

    void del(HttpExchange ex, Path p) throws IOException {
        if (!Files.exists(p)) { ApiHandler.send(ex, 404, "text/plain", "not found".getBytes()); return; }
        deleteRec(p);
        ex.sendResponseHeaders(204, -1);
        ex.close();
    }

    void deleteRec(Path p) throws IOException {
        if (Files.isDirectory(p)) {
            List<Path> kids = new ArrayList<>();
            try (var s = Files.list(p)) { s.forEach(kids::add); }
            for (Path k : kids) deleteRec(k);
        }
        Files.deleteIfExists(p);
    }

    void moveCopy(HttpExchange ex, Path src, boolean move) throws IOException {
        String dest = ex.getRequestHeaders().getFirst("Destination");
        if (dest == null) { ApiHandler.send(ex, 400, "text/plain", "no destination".getBytes()); return; }
        String dp = URI.create(dest.replace(" ", "%20")).getPath();
        if (dp.startsWith("/dav")) dp = dp.substring(4);
        Path target = Main.store.davResolve(Util.urlDec(dp));
        boolean overwrite = !"F".equalsIgnoreCase(ex.getRequestHeaders().getFirst("Overwrite"));
        if (Files.exists(target)) {
            if (!overwrite) { ApiHandler.send(ex, 412, "text/plain", "exists".getBytes()); return; }
            deleteRec(target);
        }
        Files.createDirectories(target.getParent());
        if (move) Files.move(src, target, StandardCopyOption.REPLACE_EXISTING);
        else {
            if (Files.isDirectory(src)) copyRec(src, target);
            else Files.copy(src, target, StandardCopyOption.REPLACE_EXISTING);
        }
        ex.sendResponseHeaders(201, -1);
        ex.close();
    }

    void copyRec(Path src, Path dst) throws IOException {
        Files.createDirectories(dst);
        List<Path> kids = new ArrayList<>();
        try (var s = Files.list(src)) { s.forEach(kids::add); }
        for (Path k : kids) {
            Path t = dst.resolve(k.getFileName().toString());
            if (Files.isDirectory(k)) copyRec(k, t);
            else Files.copy(k, t, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    void lock(HttpExchange ex, String rel) throws IOException {
        try { ex.getRequestBody().readAllBytes(); } catch (IOException ignored) {}
        String token = "opaquelocktoken:" + UUID.randomUUID();
        LOCKS.put(encPath(rel), token);
        String body = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<D:prop xmlns:D=\"DAV:\"><D:lockdiscovery><D:activelock>"
                + "<D:locktype><D:write/></D:locktype><D:lockscope><D:exclusive/></D:lockscope><D:depth>infinity</D:depth>"
                + "<D:timeout>Second-3600</D:timeout><D:locktoken><D:href>" + token + "</D:href></D:locktoken>"
                + "<D:lockroot><D:href>" + encPath(rel) + "</D:href></D:lockroot></D:activelock></D:lockdiscovery></D:prop>";
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/xml; charset=utf-8");
        ex.getResponseHeaders().set("Lock-Token", "<" + token + ">");
        ex.sendResponseHeaders(200, b.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(b); }
        ex.close();
    }

    void unlock(HttpExchange ex) throws IOException {
        ex.sendResponseHeaders(204, -1);
        ex.close();
    }
}