package wfcloud;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

public class Config {
    public String name = "文凡云";
    public int port = 47880;
    public boolean portAuto = true;
    public String user = "admin";
    public String pass = "wfcloud";
    public String root;
    public String drive = "W";
    public boolean autoMount = false;

    public static Config load(Path p) {
        Config c = new Config();
        Properties pr = new Properties();
        if (Files.exists(p)) {
            try (Reader r = new InputStreamReader(Files.newInputStream(p), StandardCharsets.UTF_8)) {
                pr.load(r);
            } catch (IOException ignored) {}
        }
        c.name = pr.getProperty("server.name", c.name);
        c.port = Integer.parseInt(pr.getProperty("server.port", "" + c.port).trim());
        c.portAuto = Boolean.parseBoolean(pr.getProperty("server.port.auto", "true"));
        c.user = pr.getProperty("auth.user", c.user);
        c.pass = pr.getProperty("auth.pass", c.pass);
        c.drive = pr.getProperty("mount.drive", c.drive).trim().substring(0, 1).toUpperCase();
        c.autoMount = Boolean.parseBoolean(pr.getProperty("mount.auto", "false"));
        Path rootFile = p.resolveSibling("storage-root.txt");
        String r = "";
        if (Files.exists(rootFile)) {
            try { r = Files.readString(rootFile, StandardCharsets.UTF_8).trim(); } catch (IOException ignored) {}
        }
        if (r.isBlank()) r = pr.getProperty("storage.root", "");
        if (r.isBlank()) {
            String home = System.getProperty("user.home");
            for (String cand : new String[]{"D:\\WenFanCloud", "E:\\WenFanCloud", "F:\\WenFanCloud", home + "\\WenFanCloud"}) {
                File f = new File(cand);
                File parent = f.getParentFile();
                if (parent != null && parent.exists()) { r = cand; break; }
            }
            if (r.isBlank()) r = home + "\\WenFanCloud";
        }
        c.root = fix(r);
        try { Files.writeString(rootFile, c.root, StandardCharsets.UTF_8); } catch (IOException ignored) {}
        try {
            Files.createDirectories(p.getParent());
            if (!Files.exists(p)) {
                String txt = "# 文凡云 / WenFanCloud 配置\n"
                        + "server.name=" + c.name + "\n"
                        + "server.port=" + c.port + "\n"
                        + "server.port.auto=" + c.portAuto + "\n"
                        + "auth.user=" + c.user + "\n"
                        + "auth.pass=" + c.pass + "\n"
                        + "storage.root=" + esc(c.root) + "\n"
                        + "mount.drive=" + c.drive + "\n"
                        + "mount.auto=false\n";
                Files.write(p, txt.getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {}
        return c;
    }

    static String fix(String r) {
        r = r.trim();
        if (r.matches("^[A-Za-z]:[^\\\\/].*")) r = r.substring(0, 2) + "\\" + r.substring(2);
        return r;
    }

    static String esc(String r) {
        return r.replace("\\", "\\\\");
    }

    public static void save(Path p, Config c) {
        String txt = "# 文凡云 / WenFanCloud 配置\n"
                + "server.name=" + c.name + "\n"
                + "server.port=" + c.port + "\n"
                + "server.port.auto=" + c.portAuto + "\n"
                + "auth.user=" + c.user + "\n"
                + "auth.pass=" + c.pass + "\n"
                + "storage.root=" + esc(c.root) + "\n"
                + "mount.drive=" + c.drive + "\n"
                + "mount.auto=" + c.autoMount + "\n";
        try {
            Files.createDirectories(p.getParent());
            Files.write(p, txt.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
    }

    public boolean check(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Basic ")) return false;
        try {
            String s = new String(java.util.Base64.getDecoder().decode(authHeader.substring(6)), StandardCharsets.UTF_8);
            int i = s.indexOf(':');
            return i > 0 && s.substring(0, i).equals(user) && s.substring(i + 1).equals(pass);
        } catch (Exception e) { return false; }
    }
}