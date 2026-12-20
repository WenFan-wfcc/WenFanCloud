package wfcloud;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Store {
    public Path root;
    public Path photos;
    public Path files;
    public static class Dev { public String id, plat, ip; public long last; public long bytes; public int count; }
    public final Map<String, Dev> devices = new ConcurrentHashMap<>();
    public final Deque<String[]> recent = new ArrayDeque<>();
    public long totalBytes, totalFiles;
    private long scanAt;

    public Store(Path root) throws IOException {
        this.root = root;
        this.photos = root.resolve("Photos");
        this.files = root.resolve("Files");
        Files.createDirectories(photos);
        Files.createDirectories(files);
        Files.createDirectories(root.resolve(".wfcloud"));
    }

    public synchronized void setRoot(Path r) throws IOException {
        root = r;
        photos = r.resolve("Photos");
        files = r.resolve("Files");
        Files.createDirectories(photos);
        Files.createDirectories(files);
        Files.createDirectories(r.resolve(".wfcloud"));
        devices.clear();
        synchronized (recent) { recent.clear(); }
    }
    public synchronized Path photoTarget(String dev, String name, String mtime) {
        dev = Util.safeSeg(dev == null || dev.isBlank() ? "phone" : dev);
        String ym = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneId.systemDefault()).format(Instant.now());
        try {
            long t = Long.parseLong(mtime.trim());
            if (t > 100000000000L) t = t / 1000;
            if (t > 100000000L) ym = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ZoneId.systemDefault())
                    .format(Instant.ofEpochSecond(t));
        } catch (Exception ignored) {}
        Path dir = photos.resolve(dev).resolve(ym);
        try { Files.createDirectories(dir); } catch (IOException e) {}
        return unique(dir.resolve(Util.safeSeg(name)));
    }

    public synchronized Path fileTarget(String dev, String rel) {
        dev = Util.safeSeg(dev == null || dev.isBlank() ? "phone" : dev);
        Path p = files.resolve(dev);
        for (String seg : rel.split("[/\\\\]")) {
            if (seg.isBlank() || seg.equals(".") || seg.equals("..")) continue;
            p = p.resolve(Util.safeSeg(seg));
        }
        try { Files.createDirectories(p.getParent()); } catch (IOException e) {}
        return unique(p);
    }

    private Path unique(Path p) {
        if (!Files.exists(p)) return p;
        String n = p.getFileName().toString();
        int dot = n.lastIndexOf('.');
        String base = dot > 0 ? n.substring(0, dot) : n;
        String ext = dot > 0 ? n.substring(dot) : "";
        for (int i = 1; i < 10000; i++) {
            Path q = p.resolveSibling(base + "_" + i + ext);
            if (!Files.exists(q)) return q;
        }
        return p.resolveSibling(base + "_" + System.currentTimeMillis() + ext);
    }

    public void note(Dev d, String ip) {
        d.ip = ip;
        d.last = System.currentTimeMillis();
        devices.put(d.id, d);
    }

    public void addRecent(Path saved, String dev, long size) {
        synchronized (recent) {
            recent.addFirst(new String[]{saved.getFileName().toString(), dev,
                    Util.human(size), String.valueOf(System.currentTimeMillis()), root.relativize(saved).toString()});
            while (recent.size() > 300) recent.removeLast();
        }
        Dev d = devices.get(dev);
        if (d != null) { d.bytes += size; d.count++; }
    }

    public void rescan() {
        if (System.currentTimeMillis() - scanAt < 60000) return;
        scanAt = System.currentTimeMillis();
        long[] acc = new long[2];
        try (var s = Files.walk(root)) {
            s.filter(Files::isRegularFile).filter(p -> !p.startsWith(root.resolve(".wfcloud"))).forEach(p -> {
                acc[0]++;
                try { acc[1] += Files.size(p); } catch (IOException ignored) {}
            });
        } catch (IOException ignored) {}
        totalFiles = acc[0];
        totalBytes = acc[1];
    }

    public Path davResolve(String rel) {
        Path p = root;
        for (String seg : rel.split("/")) {
            if (seg.isBlank() || seg.equals(".")) continue;
            if (seg.equals("..")) continue;
            p = p.resolve(seg);
        }
        return p;
    }
}