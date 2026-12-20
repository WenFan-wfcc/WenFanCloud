package wfcloud;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.concurrent.Executors;

public class Main {
    public static Config cfg;
    public static Store store;
    static Path cfgPath;
    public static volatile HttpServer server;
    public static volatile int port;
    public static volatile String lastError;

    public static void main(String[] a) throws Exception {
        Path home = Paths.get(System.getProperty("wfcloud.home",
                System.getProperty("user.home") + "\\WenFanCloudData"));
        Files.createDirectories(home);
        cfgPath = home.resolve("config.properties");
        Log.init(home.resolve("logs").resolve("server.log"));
        cfg = Config.load(cfgPath);
        Files.createDirectories(Paths.get(cfg.root));
        store = new Store(Paths.get(cfg.root));
        Thumbs.init(Paths.get(cfg.root));

        if (a.length >= 1 && a[0].equals("--mount")) { Mount.mount(cfg, a.length > 1 ? a[1] : cfg.drive); return; }
        if (a.length >= 1 && a[0].equals("--unmount")) { Mount.unmount(cfg.drive); return; }

        boolean console = false, noGui = false;
        int forced = -1;
        for (int i = 0; i < a.length; i++) {
            if (a[i].equals("--console")) console = true;
            if (a[i].equals("--tray") || a[i].equals("--nogui")) noGui = true;
            if (a[i].equals("--port") && i + 1 < a.length) {
                try { forced = Integer.parseInt(a[i + 1].trim()); } catch (Exception ignored) {}
            }
        }

        if (console) {
            String err = start(forced);
            System.out.println(err == null
                    ? "WenFanCloud listening: http://" + Util.localIp() + ":" + port
                    : err);
            Thread.currentThread().join();
            return;
        }

        if (!noGui && !java.awt.GraphicsEnvironment.isHeadless()) {
            Gui.show();
            return;
        }

        String err = start(forced);
        if (err != null) Tray.start(cfg);
    }

    public static synchronized String startServer() {
        String err = start(-1);
        if (err != null) Log.write("启动失败：" + err);
        return err;
    }

    public static synchronized void stopServer() {
        if (server != null) {
            server.stop(0);
            Log.write("服务已停止（端口 " + port + " 释放）");
            server = null;
            port = 0;
        }
    }

    static synchronized String start(int forced) {
        if (server != null) return null;
        int want = forced > 0 ? forced : cfg.port;
        boolean auto = forced < 0 && cfg.portAuto;
        Log.write("WenFanCloud start  want port=" + want + "  auto=" + auto + "  root=" + cfg.root);
        HttpServer s = tryBind(want);
        if (s == null && forced > 0) {
            Log.write("端口 " + forced + " 已被占用；你指定了固定端口，所以不自动更换。");
            lastError = "端口 " + forced + " 被占用，换个端口或允许自动选择";
            return lastError;
        }
        if (s == null && auto) {
            for (int p = want + 1; p <= want + 200 && s == null; p++) s = tryBind(p);
            if (s != null) {
                int old = cfg.port;
                cfg.port = s.getAddress().getPort();
                Config.save(cfgPath, cfg);
                Log.write("端口 " + old + " 被占用，已自动改用唯一端口 " + cfg.port + " 并写回配置");
            }
        }
        if (s == null) {
            Log.write("找不到可用端口，启动失败（可改 server.port 或加 --port N）");
            lastError = "找不到可用端口，改一下端口再启动";
            return lastError;
        }
        port = s.getAddress().getPort();
        cfg.port = port;
        s.createContext("/dav", new DavHandler());
        s.createContext("/", new ApiHandler());
        s.setExecutor(Executors.newFixedThreadPool(24));
        s.start();
        server = s;
        Discovery.start(cfg);
        Log.write("locked port=" + port + "  http://" + Util.localIp() + ":" + port + "  dav=/dav  user=" + cfg.user);
        lastError = null;
        return null;
    }


    public static synchronized String switchRoot(String newRoot, boolean moveData) {
        if (newRoot == null || newRoot.isBlank()) return "目录不能为空";
        String raw = newRoot.trim().replace('/', '\\');
        if (raw.matches("^[A-Za-z]:$")) raw = raw + "\\WenFanCloud";
        Path target;
        try { target = Paths.get(raw).toAbsolutePath().normalize(); }
        catch (Exception e) { return "路径不合法：" + raw; }
        Path cur = store.root.toAbsolutePath().normalize();
        if (target.equals(cur)) return "已经是这个目录了";
        if (target.startsWith(cur)) return "不能放在当前目录里面，换一个盘吧";
        try {
            Files.createDirectories(target);
            if (!Files.isWritable(target)) return "这个目录没有写权限";
            if (moveData) {
                for (String sub : new String[]{"Photos", "Files"}) {
                    Path to = target.resolve(sub);
                    if (Files.exists(to)) return "新目录里已经有 " + sub + " 文件夹，为免覆盖请选一个空目录";
                }
                for (String sub : new String[]{"Photos", "Files"}) {
                    Path from = cur.resolve(sub);
                    if (Files.isDirectory(from)) moveTree(from, target.resolve(sub));
                }
            }
            store.setRoot(target);
            Thumbs.init(target);
            cfg.root = target.toString();
            Config.save(cfgPath, cfg);
            store.rescan();
            Log.write("存储目录改到 " + target + " 迁移=" + moveData);
            return null;
        } catch (Exception e) {
            Log.write("切换目录失败 " + e);
            return "切换失败：" + e.getMessage();
        }
    }

    static void moveTree(Path from, Path to) throws IOException {
        Files.createDirectories(to);
        try (var walk = Files.walk(from)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                Path dst = to.resolve(from.relativize(p));
                if (Files.isDirectory(p)) { Files.createDirectories(dst); continue; }
                Files.createDirectories(dst.getParent());
                try {
                    Files.move(p, dst, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ex) {
                    Files.copy(p, dst, StandardCopyOption.REPLACE_EXISTING);
                    Files.deleteIfExists(p);
                }
            }
        }
        try { Files.deleteIfExists(from); } catch (IOException ignored) {}
    }

    private static HttpServer tryBind(int port) {
        try {
            return HttpServer.create(new InetSocketAddress(port), 100);
        } catch (BindException e) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
