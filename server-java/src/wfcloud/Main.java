package wfcloud;

import com.sun.net.httpserver.HttpServer;
import java.net.BindException;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.util.concurrent.Executors;

public class Main {
    public static Config cfg;
    public static Store store;

    public static void main(String[] a) throws Exception {
        Path home = Paths.get(System.getProperty("wfcloud.home",
                System.getProperty("user.home") + "\\WenFanCloudData"));
        Files.createDirectories(home);
        Path cfgPath = home.resolve("config.properties");
        Log.init(home.resolve("logs").resolve("server.log"));
        cfg = Config.load(cfgPath);
        Files.createDirectories(Paths.get(cfg.root));
        store = new Store(Paths.get(cfg.root));
        Thumbs.init(Paths.get(cfg.root));

        if (a.length >= 1 && a[0].equals("--mount")) { Mount.mount(cfg, a.length > 1 ? a[1] : cfg.drive); return; }
        if (a.length >= 1 && a[0].equals("--unmount")) { Mount.unmount(a.length > 1 ? a[1] : cfg.drive); return; }

        boolean console = false;
        int forced = -1;
        for (int i = 0; i < a.length; i++) {
            if (a[i].equals("--console")) console = true;
            if (a[i].equals("--port") && i + 1 < a.length) {
                try { forced = Integer.parseInt(a[i + 1].trim()); } catch (Exception ignored) {}
            }
        }

        int port = forced > 0 ? forced : cfg.port;
        Log.write("WenFanCloud start  want port=" + port + "  auto=" + (forced < 0 && cfg.portAuto)
                + "  root=" + cfg.root);

        HttpServer s = tryBind(port);
        if (s == null && forced > 0) {
            Log.write("端口 " + forced + " 已被占用；你指定了固定端口，所以不自动更换，退出。");
            if (!console) Tray.start(cfg);
            return;
        }
        if (s == null && cfg.portAuto) {
            for (int p = port + 1; p <= port + 200 && s == null; p++) s = tryBind(p);
            if (s != null) {
                int old = cfg.port;
                cfg.port = s.getAddress().getPort();
                Config.save(cfgPath, cfg);
                Log.write("端口 " + old + " 被占用，已自动改用唯一端口 " + cfg.port + " 并写回配置");
            }
        }
        if (s == null) {
            Log.write("找不到可用端口，启动失败（可改 server.port 或加 --port N）");
            if (!console) Tray.start(cfg);
            return;
        }
        port = s.getAddress().getPort();
        cfg.port = port;

        s.createContext("/dav", new DavHandler());
        s.createContext("/", new ApiHandler());
        s.setExecutor(Executors.newFixedThreadPool(24));
        s.start();
        Discovery.start(cfg);
        Log.write("locked port=" + port + "  http://" + Util.localIp() + ":" + port + "  dav=/dav  user=" + cfg.user);
        if (!console) Tray.start(cfg);
        if (console) {
            System.out.println("WenFanCloud listening: http://" + Util.localIp() + ":" + port);
            Thread.currentThread().join();
        }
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