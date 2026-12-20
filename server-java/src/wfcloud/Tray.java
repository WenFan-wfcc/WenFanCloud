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
        MenuItem moveRoot = new MenuItem("更改存储位置…");
        moveRoot.addActionListener(e -> pickRoot(cfg));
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
        m.add(moveRoot);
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

    void pickRoot(Config cfg) {
        javax.swing.JFileChooser fc = new javax.swing.JFileChooser(cfg.root);
        fc.setDialogTitle("选一个文件夹做文凡云的存储位置（会在这个文件夹里建 Photos 和 Files）");
        fc.setFileSelectionMode(javax.swing.JFileChooser.DIRECTORIES_ONLY);
        fc.setAcceptAllFileFilterUsed(false);
        if (fc.showOpenDialog(null) != javax.swing.JFileChooser.APPROVE_OPTION) return;
        String p = fc.getSelectedFile().getAbsolutePath();
        int r = javax.swing.JOptionPane.showConfirmDialog(null,
                "把已有照片和文件一起搬到新位置吗？\n新目录：" + p + "\n\n选“是”会边搬边用，文件多时需要等一会儿；选“否”只换位置，旧文件留在原盘。",
                "更改存储位置", javax.swing.JOptionPane.YES_NO_CANCEL_OPTION);
        if (r == javax.swing.JOptionPane.CANCEL_OPTION || r == javax.swing.JOptionPane.CLOSED_OPTION) return;
        String err = Main.switchRoot(p, r == javax.swing.JOptionPane.YES_OPTION);
        if (err == null) toast("存储位置已改为 " + Main.store.root + "，手机端不用改设置");
        else toast("没改成：" + err);
    }
}