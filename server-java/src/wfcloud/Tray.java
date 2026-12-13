package wfcloud;

import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import java.nio.file.Paths;

public class Tray {
    public static Tray instance;
    private TrayIcon icon;
    private CheckboxMenuItem autoItem;

    public static void start(Config cfg) {
        if (GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) {
            Log.write("tray not supported, console mode");
            return;
        }
        try {
            instance = new Tray();
            instance.build(cfg);
        } catch (Exception e) {
            Log.write("tray error " + e);
        }
    }

    static Image iconImage() {
        int s = 64;
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(s, s, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        GradientPaint gp = new GradientPaint(0, 0, new Color(0x2F7BFF), s, s, new Color(0x1B4FD8));
        g.setPaint(gp);
        g.fillRoundRect(0, 0, s, s, 18, 18);
        g.setColor(Color.WHITE);
        g.fillOval(14, 30, 22, 22);
        g.fillOval(26, 22, 26, 26);
        g.fillOval(38, 32, 16, 18);
        g.fillRect(18, 40, 30, 12);
        g.dispose();
        return img;
    }

    void build(Config cfg) {
        PopupMenu m = new PopupMenu();
        MenuItem open = new MenuItem("打开控制台");
        open.addActionListener(e -> browse("http://127.0.0.1:" + cfg.port));
        MenuItem folder = new MenuItem("打开存储文件夹");
        folder.addActionListener(e -> {
            try { Desktop.getDesktop().open(Paths.get(cfg.root).toFile()); } catch (Exception ex) { toast("打开失败: " + ex.getMessage()); }
        });
        MenuItem mount = new MenuItem("挂载为磁盘 " + cfg.drive + ":");
        mount.addActionListener(e -> {
            if (Mount.admin()) Mount.mount(cfg, cfg.drive);
            else Mount.selfElevate(new String[]{"--mount", cfg.drive});
        });
        MenuItem unmount = new MenuItem("卸载磁盘 " + cfg.drive + ":");
        unmount.addActionListener(e -> Mount.unmount(cfg.drive));
        autoItem = new CheckboxMenuItem("开机自动启动", isAuto());
        autoItem.addActionListener(e -> Mount.autostart(autoItem.getState()));
        MenuItem quit = new MenuItem("退出");
        quit.addActionListener(e -> { SystemTray.getSystemTray().remove(icon); System.exit(0); });
        m.add(open);
        m.add(folder);
        m.addSeparator();
        m.add(mount);
        m.add(unmount);
        m.addSeparator();
        m.add(autoItem);
        m.addSeparator();
        m.add(quit);
        icon = new TrayIcon(iconImage(), cfg.name + " · 家庭云", m);
        icon.setImageAutoSize(true);
        icon.addActionListener(e -> browse("http://127.0.0.1:" + cfg.port));
        try {
            SystemTray.getSystemTray().add(icon);
        } catch (AWTException e) {
            Log.write("tray add failed " + e);
            return;
        }
        icon.displayMessage(cfg.name + " 已启动", "访问 http://" + Util.localIp() + ":" + cfg.port + "  手机同一 WiFi 下自动同步",
                TrayIcon.MessageType.INFO);
        if (cfg.autoMount) new Thread(() -> {
            try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
            if (Mount.admin()) Mount.mount(cfg, cfg.drive);
        }).start();
    }

    static boolean isAuto() {
        String r = Mount.run("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", "WenFanCloud");
        return r.contains("WenFanCloud");
    }

    static void browse(String url) {
        try { Desktop.getDesktop().browse(new URI(url)); } catch (Exception ignored) {}
    }

    public void toast(String msg) {
        if (icon != null) icon.displayMessage("文凡云", msg, TrayIcon.MessageType.INFO);
    }
}