package wfcloud;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class Gui {
    static final Color BG = new Color(0x0E1218), CARD = new Color(0x161D26), LINE = new Color(0x232D3A),
            TXT = new Color(0xE6EDF3), DIM = new Color(0x8B98A9), BLUE = new Color(0x2F7BFF),
            OK = new Color(0x3DDC84), WARN = new Color(0xFFB74D);
    static JFrame frame;
    static JLabel dot, addr, rootLb, portLb, statLb, footLb;
    static JButton runBtn;
    static JTextArea logArea;

    public static void show() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        frame = new JFrame("文凡云 WenFanCloud " + ApiHandler.VER);
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        frame.setMinimumSize(new Dimension(980, 700));
        JPanel all = new JPanel(new BorderLayout(0, 0));
        all.setBackground(BG);
        all.add(head(), BorderLayout.NORTH);
        all.add(body(), BorderLayout.CENTER);
        all.add(foot(), BorderLayout.SOUTH);
        frame.setContentPane(all);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        Tray.start(Main.cfg);
        timer();
        refresh();
        new Thread(() -> { Main.startServer(); SwingUtilities.invokeLater(Gui::refresh); }).start();
    }

    static JPanel head() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0x131A24));
        p.setBorder(new EmptyBorder(16, 20, 16, 20));
        JPanel l = new JPanel(new GridLayout(2, 1, 0, 4));
        l.setOpaque(false);
        JLabel t = new JLabel("文凡云");
        t.setFont(new Font("Microsoft YaHei", Font.BOLD, 22));
        t.setForeground(TXT);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        row.setOpaque(false);
        dot = new JLabel("●");
        dot.setForeground(DIM);
        addr = new JLabel("正在启动…");
        addr.setForeground(DIM);
        addr.setCursor(new Cursor(Cursor.HAND_CURSOR));
        addr.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent e) { copy(); }
        });
        row.add(dot);
        row.add(addr);
        l.add(t);
        l.add(row);
        p.add(l, BorderLayout.WEST);
        JPanel r = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        r.setOpaque(false);
        runBtn = btn("停止服务", BLUE);
        runBtn.addActionListener(e -> toggle());
        r.add(runBtn);
        r.add(btn("打开网页", CARD));
        p.add(r, BorderLayout.EAST);
        return p;
    }

    static JPanel body() {
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setBackground(BG);
        p.setBorder(new EmptyBorder(16, 20, 8, 20));
        JScrollPane ls = new JScrollPane(left());
        ls.setBorder(null);
        ls.setOpaque(false);
        ls.getViewport().setOpaque(false);
        ls.setPreferredSize(new Dimension(352, 0));
        ls.getVerticalScrollBar().setUnitIncrement(18);
        p.add(ls, BorderLayout.WEST);
        p.add(logPanel(), BorderLayout.CENTER);
        return p;
    }

    static JPanel left() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(BG);


        JPanel info = card("运行状态");
        portLb = kv(info);
        rootLb = kv(info);
        statLb = kv(info);
        p.add(info);
        p.add(Box.createVerticalStrut(12));

        JPanel ops = card("常用操作");
        grid(ops, new String[]{"打开相册", "打开网盘", "问题反馈", "安装助手", "存储文件夹", "更改存储位置", "挂载磁盘", "刷新统计"});
        p.add(ops);
        p.add(Box.createVerticalStrut(12));

        JPanel set = card("设置");
        JTextField fPort = field(set, "端口", "" + Main.cfg.port);
        JTextField fUser = field(set, "账号", Main.cfg.user);
        JTextField fPass = field(set, "密码", Main.cfg.pass);
        JTextField fDrive = field(set, "盘符", Main.cfg.drive);
        JCheckBox autoPort = check(set, "端口被占用时自动换一个", Main.cfg.portAuto);
        JCheckBox autoMount = check(set, "开机自动挂载磁盘", Main.cfg.autoMount);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        bar.setOpaque(false);
        JButton save = btn("保存设置", BLUE);
        save.addActionListener(e -> {
            try {
                Main.cfg.port = Integer.parseInt(fPort.getText().trim());
                Main.cfg.user = fUser.getText().trim();
                Main.cfg.pass = fPass.getText();
                Main.cfg.drive = fDrive.getText().trim().substring(0, 1).toUpperCase();
                Main.cfg.portAuto = autoPort.isSelected();
                Main.cfg.autoMount = autoMount.isSelected();
                Config.save(Main.cfgPath, Main.cfg);
                toast("设置已保存，端口改动需要点「停止服务 → 启动」后生效");
                refresh();
            } catch (Exception ex) { toast("端口要填数字"); }
        });
        bar.add(save);
        set.add(bar);
        p.add(set);
        return p;
    }

    static JPanel logPanel() {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE), new EmptyBorder(12, 14, 12, 14)));
        JLabel t = new JLabel("实时日志");
        t.setForeground(TXT);
        t.setFont(new Font("Microsoft YaHei", Font.BOLD, 13));
        p.add(t, BorderLayout.NORTH);
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setBackground(new Color(0x0B0F14));
        logArea.setForeground(new Color(0x9FE0B0));
        logArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        logArea.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane sp = new JScrollPane(logArea);
        sp.setBorder(BorderFactory.createLineBorder(LINE));
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    static JPanel foot() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(BG);
        p.setBorder(new EmptyBorder(4, 20, 14, 20));
        footLb = new JLabel(" ");
        footLb.setForeground(DIM);
        p.add(footLb, BorderLayout.WEST);
        JLabel v = new JLabel("v" + ApiHandler.VER + " 图形界面版 · 1.x 精简版继续维护");
        v.setForeground(DIM);
        p.add(v, BorderLayout.EAST);
        return p;
    }

    static JPanel card(String title) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(CARD);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE), new EmptyBorder(12, 14, 12, 14)));
        JLabel t = new JLabel(title);
        t.setForeground(TXT);
        t.setFont(new Font("Microsoft YaHei", Font.BOLD, 13));
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(t);
        p.add(Box.createVerticalStrut(6));
        return p;
    }

    static JLabel kv(JPanel p) {
        JLabel l = new JLabel("-");
        l.setForeground(DIM);
        l.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(Box.createVerticalStrut(4));
        return l;
    }

    static void grid(JPanel p, String[] names) {
        JPanel g = new JPanel(new GridLayout(0, 2, 8, 8));
        g.setOpaque(false);
        g.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (String n : names) {
            JButton b = btn(n, CARD);
            b.addActionListener(e -> act(n));
            g.add(b);
        }
        p.add(g);
    }

    static JTextField field(JPanel p, String label, String val) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel l = new JLabel(label);
        l.setForeground(DIM);
        l.setPreferredSize(new Dimension(56, 24));
        JTextField f = new JTextField(val);
        f.setBackground(new Color(0x0B0F14));
        f.setForeground(TXT);
        f.setCaretColor(TXT);
        f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(3, 8, 3, 8)));
        row.add(l, BorderLayout.WEST);
        row.add(f, BorderLayout.CENTER);
        p.add(row);
        p.add(Box.createVerticalStrut(6));
        return f;
    }

    static JCheckBox check(JPanel p, String label, boolean val) {
        JCheckBox c = new JCheckBox(label, val);
        c.setOpaque(false);
        c.setForeground(DIM);
        c.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(c);
        return c;
    }

    static JButton btn(String text, Color bg) {
        return new Btn(text, bg);
    }

    static class Btn extends JButton {
        final Color bg;

        Btn(String text, Color bg) {
            super(text);
            this.bg = bg;
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setForeground(TXT);
            setBorder(new EmptyBorder(9, 12, 9, 12));
            setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getModel().isPressed() ? bg.darker() : getModel().isRollover() ? bg.brighter() : bg);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
            g2.setColor(LINE);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    static void act(String n) {
        int port = Main.port;
        switch (n) {
            case "打开相册" -> open("http://127.0.0.1:" + port + "/photos");
            case "打开网盘" -> open("http://127.0.0.1:" + port + "/drive");
            case "问题反馈" -> open("http://127.0.0.1:" + port + "/bugs");
            case "安装助手" -> open("http://127.0.0.1:" + port + "/install");
            case "存储文件夹" -> open(Main.store.root.toString());
            case "更改存储位置" -> pickRoot();
            case "挂载磁盘" -> {
                new Thread(() -> {
                    Mount.mount(Main.cfg, Main.cfg.drive);
                    SwingUtilities.invokeLater(() -> toast("已请求挂载 " + Main.cfg.drive + ":" + "，资源管理器里看一眼"));
                }).start();
            }
            case "刷新统计" -> {
                new Thread(() -> {
                    try { Main.store.rescan(); } catch (Exception ignored) {}
                    SwingUtilities.invokeLater(Gui::refresh);
                }).start();
            }
        }
    }

    static void pickRoot() {
        JFileChooser fc = new JFileChooser(Main.cfg.root);
        fc.setDialogTitle("选一个文件夹做文凡云的存储位置");
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fc.setAcceptAllFileFilterUsed(false);
        if (fc.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        int r = JOptionPane.showConfirmDialog(frame,
                "把已有照片和文件一起搬到新位置吗？\n新目录：" + fc.getSelectedFile().getAbsolutePath(),
                "更改存储位置", JOptionPane.YES_NO_CANCEL_OPTION);
        if (r == JOptionPane.CANCEL_OPTION || r == JOptionPane.CLOSED_OPTION) return;
        String err = Main.switchRoot(fc.getSelectedFile().getAbsolutePath(), r == JOptionPane.YES_OPTION);
        toast(err == null ? "存储位置已改为 " + Main.store.root : "没改成：" + err);
        refresh();
    }

    static void toggle() {
        if (Main.server != null) {
            Main.stopServer();
            toast("服务已停止");
        } else {
            Main.startServer();
        }
        refresh();
    }

    static void copy() {
        if (Main.port > 0) {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection("http://" + Util.localIp() + ":" + Main.port), null);
            footLb.setText("地址已复制");
        }
    }

    static void open(String target) {
        try { Desktop.getDesktop().browse(URI.create(target)); }
        catch (Exception e) {
            try { Desktop.getDesktop().open(new java.io.File(target)); } catch (Exception ignored) {}
        }
    }

    static void toast(String msg) {
        footLb.setText(msg);
        Log.write("[界面] " + msg);
    }

    static void refresh() {
        boolean on = Main.server != null;
        dot.setForeground(on ? OK : WARN);

        addr.setText(on ? "http://" + Util.localIp() + ":" + Main.port + "   （点一下复制）" : "服务未启动");
        if (runBtn != null) runBtn.setText(on ? "停止服务" : "启动服务");
        portLb.setText("端口：" + (on ? Main.port : "未监听"));
        rootLb.setText("<html>存储：" + Main.store.root + "</html>");
        long gb = Main.store.totalBytes / 1024 / 1024 / 1024;
        long mb = Main.store.totalBytes / 1024 / 1024 - gb * 1024;
        statLb.setText("文件：" + Main.store.totalFiles + " 个 · 占用："
                + (gb > 0 ? gb + "." + (mb * 10 / 1024) + " GB" : mb + " MB")
                + " · 设备：" + Main.store.devices.size() + " 台");
    }

    static void timer() {
        new Timer(1000, e -> {
            try {
                Path p = Paths.get(System.getProperty("wfcloud.home",
                        System.getProperty("user.home") + "\\WenFanCloudData"), "logs", "server.log");
                if (!Files.exists(p)) return;
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                int from = Math.max(0, lines.size() - 200);
                StringBuilder sb = new StringBuilder();
                for (int i = from; i < lines.size(); i++) sb.append(lines.get(i)).append('\n');
                String txt = sb.toString();
                if (!txt.equals(logArea.getText())) {
                    logArea.setText(txt);
                    logArea.setCaretPosition(logArea.getDocument().getLength());
                }
            } catch (IOException ignored) {}
        }) {{ setInitialDelay(800); }}.start();
    }
}
