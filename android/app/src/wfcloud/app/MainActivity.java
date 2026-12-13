package wfcloud.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class MainActivity extends Activity {
    private Prefs pf;
    private EditText etIp, etPort, etDev;
    private TextView tvLog, tvStatus;
    private Switch swAuto;
    private CheckBox cbWifi;
    private Handler ui = new Handler(Looper.getMainLooper());
    private long logVer = -1;

    private final int REQ_FILE = 11, REQ_TREE = 12, REQ_PERM = 21, REQ_DEL = 31;
    private EditText etMonths;
    private java.util.List<String> pendingSnapshot;

    private Runnable refresh = new Runnable() {
        @Override
        public void run() {
            if (Logs.version != logVer) {
                logVer = Logs.version;
                tvLog.setText(Logs.text());
            }
            long t = pf.lastSync();
            tvStatus.setText((SyncService.RUNNING ? "● 自动备份运行中" : "○ 自动备份已停止")
                    + "   累计 " + pf.uploadedCount() + " 个文件"
                    + (t > 0 ? "\n上次同步 " + new SimpleDateFormat("MM-dd HH:mm").format(new Date(t)) : ""));
            ui.postDelayed(this, 1200);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pf = new Prefs(this);
        setContentView(buildUi());
        askPermissions();
        if (pf.auto() && !pf.ip().isEmpty()) SyncService.start(this);
        ui.post(refresh);
        ui.postDelayed(new Runnable() {
            @Override
            public void run() { autoConnect(); }
        }, 600);
    }

    private void autoConnect() {
        if (!pf.autoDiscover()) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                if (!pf.ip().isEmpty() && Net.ping(pf.ip(), pf.port())) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() { Logs.add("已连接 " + pf.base()); }
                    });
                    return;
                }
                Logs.add("正在自动搜索服务器…");
                final String[] r = Net.discover();
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        if (r == null) {
                            Logs.add("没发现服务器，确认电脑端已启动且在同一 WiFi");
                            return;
                        }
                        etIp.setText(r[0]);
                        etPort.setText(r[1]);
                        try { pf.port(Integer.parseInt(r[1])); } catch (Exception ignored) {}
                        pf.ip(r[0]);
                        Logs.add("自动连接 " + r[0] + ":" + r[1]);
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacks(refresh);
        super.onDestroy();
    }

    private View buildUi() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Color.parseColor("#0E1218"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        root.setPadding(pad, dp(24), pad, dp(28));
        sc.addView(root);

        TextView title = new TextView(this);
        title.setText("文凡云");
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        title.setTypeface(null, 1);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("家庭云 · 局域网自动备份相册与文件");
        sub.setTextColor(Color.parseColor("#8B98A9"));
        sub.setTextSize(12.5f);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);

        LinearLayout card = card();
        card.addView(label("服务器 IP"));
        etIp = input(pf.ip(), "例如 192.168.31.219", InputType.TYPE_CLASS_TEXT);
        card.addView(etIp);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout portBox = new LinearLayout(this);
        portBox.setOrientation(LinearLayout.VERTICAL);
        portBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        portBox.addView(label("端口"));
        etPort = input(String.valueOf(pf.port()), "47880", InputType.TYPE_CLASS_NUMBER);
        portBox.addView(etPort);
        LinearLayout devBox = new LinearLayout(this);
        devBox.setOrientation(LinearLayout.VERTICAL);
        devBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f));
        devBox.setPadding(dp(12), 0, 0, 0);
        devBox.addView(label("设备名"));
        etDev = input(pf.dev(), "phone", InputType.TYPE_CLASS_TEXT);
        devBox.addView(etDev);
        row.addView(portBox);
        row.addView(devBox);
        card.addView(row);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.setPadding(0, dp(12), 0, 0);
        Button find = btn("自动发现");
        find.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Logs.add("正在局域网搜索服务器…");
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final String[] r = Net.discover();
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                if (r == null) {
                                    Logs.add("没找到服务器，请确认电脑端已启动且在同一 WiFi");
                                } else {
                                    etIp.setText(r[0]);
                                    etPort.setText(r[1]);
                                    pf.ip(r[0]);
                                    pf.port(Integer.parseInt(r[1]));
                                    Logs.add("已发现服务器 " + r[0] + ":" + r[1]);
                                }
                            }
                        });
                    }
                }).start();
            }
        });
        Button test = btn("测试连接");
        test.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final boolean ok = Net.ping(pf.ip(), pf.port());
                        ui.post(new Runnable() {
                            @Override
                            public void run() { Logs.add(ok ? "连接成功 " + pf.base() : "连接失败，检查 IP 与电脑防火墙"); }
                        });
                    }
                }).start();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        find.setLayoutParams(lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp2.leftMargin = dp(10);
        test.setLayoutParams(lp2);
        btns.addView(find);
        btns.addView(test);
        card.addView(btns);
        root.addView(card);

        LinearLayout card2 = card();
        swAuto = new Switch(this);
        swAuto.setText("自动备份相册（新增照片自动上传）");
        swAuto.setTextColor(Color.parseColor("#E6EDF3"));
        swAuto.setTextSize(14);
        swAuto.setChecked(pf.auto());
        swAuto.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) {
                pf.auto(on);
                if (on) {
                    save();
                    if (pf.ip().isEmpty()) {
                        Logs.add("请先填写服务器 IP");
                        return;
                    }
                    SyncService.start(MainActivity.this);
                } else {
                    stopService(new Intent(MainActivity.this, SyncService.class));
                }
            }
        });
        card2.addView(swAuto);
        cbWifi = new CheckBox(this);
        cbWifi.setText("仅 WiFi 下同步");
        cbWifi.setTextColor(Color.parseColor("#A9B6C7"));
        cbWifi.setTextSize(13.5f);
        cbWifi.setChecked(pf.wifiOnly());
        cbWifi.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) { pf.wifiOnly(on); }
        });
        card2.addView(cbWifi);
        CheckBox cbAuto = new CheckBox(this);
        cbAuto.setText("启动时自动连接服务器（不用手填 IP）");
        cbAuto.setTextColor(Color.parseColor("#A9B6C7"));
        cbAuto.setTextSize(13.5f);
        cbAuto.setChecked(pf.autoDiscover());
        cbAuto.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) { pf.autoDiscover(on); }
        });
        card2.addView(cbAuto);

        LinearLayout btns2 = new LinearLayout(this);
        btns2.setOrientation(LinearLayout.HORIZONTAL);
        btns2.setPadding(0, dp(12), 0, 0);
        Button sync = btn("立即同步");
        sync.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                if (pf.ip().isEmpty()) { Logs.add("请先填写服务器 IP"); return; }
                SyncService.scanNow(MainActivity.this);
                Logs.add("已触发同步…");
            }
        });
        Button upFile = btn("上传文件");
        upFile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickFiles(); }
        });
        Button upDir = btn("上传文件夹");
        upDir.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { pickFolder(); }
        });
        for (Button x : new Button[]{sync, upFile, upDir}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (x != sync) p.leftMargin = dp(10);
            x.setLayoutParams(p);
            btns2.addView(x);
        }
        card2.addView(btns2);
        root.addView(card2);

        LinearLayout cardBug = card();
        TextView hB = new TextView(this);
        hB.setText("反馈与日志");
        hB.setTextColor(Color.parseColor("#E6EDF3"));
        hB.setTextSize(14);
        hB.setTypeface(null, 1);
        cardBug.addView(hB);
        TextView dB = new TextView(this);
        dB.setText("遇到闪退、传不上去、找不到服务器，点一下把当前日志发到电脑上，我在 /bugs 页面统一看和修。");
        dB.setTextColor(Color.parseColor("#8B98A9"));
        dB.setTextSize(12);
        dB.setPadding(0, dp(5), 0, dp(8));
        cardBug.addView(dB);
        LinearLayout rowB = new LinearLayout(this);
        rowB.setOrientation(LinearLayout.HORIZONTAL);
        Button bBug = btn("报 Bug 上传日志");
        bBug.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                if (pf.ip().isEmpty()) { Logs.add("先填服务器 IP 再报 Bug"); return; }
                final String text = Logs.text();
                Logs.add("正在上传日志…");
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final boolean ok = Net.bug(pf.ip(), pf.port(), pf.dev() + " " + Build.MODEL,
                                "1.3.0", "Android " + Build.VERSION.RELEASE + " / " + Oem.name(), text);
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                Logs.add(ok ? "日志已上传，编号可在电脑 /bugs 查看" : "上传失败，检查连接");
                            }
                        });
                    }
                }).start();
            }
        });
        Button bBugs = btn("在电脑上查看");
        bBugs.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pf.ip().isEmpty()) { Logs.add("先填服务器 IP"); return; }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pf.base() + "/bugs")));
                } catch (Exception e) { Logs.add("打不开浏览器"); }
            }
        });
        LinearLayout.LayoutParams pb1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f);
        LinearLayout.LayoutParams pb2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        pb2.leftMargin = dp(10);
        bBug.setLayoutParams(pb1);
        bBugs.setLayoutParams(pb2);
        rowB.addView(bBug);
        rowB.addView(bBugs);
        cardBug.addView(rowB);
        root.addView(cardBug);

        LinearLayout cardO = card();
        TextView hO = new TextView(this);
        hO.setText("后台保活 · " + Oem.name());
        hO.setTextColor(Color.parseColor("#E6EDF3"));
        hO.setTextSize(14);
        hO.setTypeface(null, 1);
        cardO.addView(hO);
        TextView dO = new TextView(this);
        dO.setText(Oem.ignoringBattery(this) ? "电池优化已放行，再把自启动打开就稳了。" : "国产系统默认会杀后台，按下面三步设置一次就长期有效。");
        dO.setTextColor(Color.parseColor(Oem.ignoringBattery(this) ? "#3DDC84" : "#FFB74D"));
        dO.setTextSize(12);
        dO.setPadding(0, dp(5), 0, dp(6));
        cardO.addView(dO);
        TextView sO = new TextView(this);
        sO.setText(Oem.steps());
        sO.setTextColor(Color.parseColor("#A9B6C7"));
        sO.setTextSize(12);
        sO.setLineSpacing(dp(3), 1f);
        cardO.addView(sO);
        LinearLayout rowO = new LinearLayout(this);
        rowO.setOrientation(LinearLayout.HORIZONTAL);
        rowO.setPadding(0, dp(12), 0, 0);
        Button bAuto = btn("开自启动");
        bAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { Oem.openAutoStart(MainActivity.this); }
        });
        Button bBat = btn("免电池优化");
        bBat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { Oem.askBattery(MainActivity.this); }
        });
        Button bDetail = btn("应用设置");
        bDetail.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { Oem.openAppDetail(MainActivity.this); }
        });
        Button[] bs = new Button[]{bAuto, bBat, bDetail};
        for (int i = 0; i < bs.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) p.leftMargin = dp(8);
            bs[i].setLayoutParams(p);
            rowO.addView(bs[i]);
        }
        cardO.addView(rowO);
        root.addView(cardO);

        LinearLayout card3 = card();
        TextView h3 = new TextView(this);
        h3.setText("云归档（类似 iCloud 优化存储）");
        h3.setTextColor(Color.parseColor("#E6EDF3"));
        h3.setTextSize(14);
        h3.setTypeface(null, 1);
        card3.addView(h3);
        TextView d3 = new TextView(this);
        d3.setText("只把较早的照片传到电脑，长期不用的可以从手机删掉，想看再从云端取回。");
        d3.setTextColor(Color.parseColor("#8B98A9"));
        d3.setTextSize(12);
        d3.setPadding(0, dp(5), 0, 0);
        card3.addView(d3);

        LinearLayout rowM = new LinearLayout(this);
        rowM.setOrientation(LinearLayout.HORIZONTAL);
        rowM.setGravity(Gravity.CENTER_VERTICAL);
        rowM.setPadding(0, dp(10), 0, 0);
        LinearLayout mBox = new LinearLayout(this);
        mBox.setOrientation(LinearLayout.VERTICAL);
        mBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        mBox.addView(label("只备份多少个月以前的照片（0=全部）"));
        etMonths = input(String.valueOf(pf.months()), "12", InputType.TYPE_CLASS_NUMBER);
        mBox.addView(etMonths);
        rowM.addView(mBox);
        Button gal = btn("云相册");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        gp.leftMargin = dp(10);
        gal.setLayoutParams(gp);
        gal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                startActivity(new Intent(MainActivity.this, GalleryActivity.class));
            }
        });
        rowM.addView(gal);
        card3.addView(rowM);

        final CheckBox cbFree = new CheckBox(this);
        cbFree.setText("上传成功后记录为\"可释放\"，由我手动确认删除");
        cbFree.setTextColor(Color.parseColor("#A9B6C7"));
        cbFree.setTextSize(13.5f);
        cbFree.setChecked(pf.freeSpace());
        cbFree.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton v, boolean on) { pf.freeSpace(on); }
        });
        card3.addView(cbFree);

        LinearLayout btns3 = new LinearLayout(this);
        btns3.setOrientation(LinearLayout.HORIZONTAL);
        btns3.setPadding(0, dp(12), 0, 0);
        Button rel = btn("释放已备份空间");
        rel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { releaseSpace(); }
        });
        Button chk = btn("检查云端连接");
        chk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        final boolean ok = Net.ping(pf.ip(), pf.port());
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                Logs.add(ok ? "云端在线，可在\"云相册\"查看照片" : "连不上电脑，先在首页点自动发现");
                            }
                        });
                    }
                }).start();
            }
        });
        LinearLayout.LayoutParams r1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        rel.setLayoutParams(r1);
        LinearLayout.LayoutParams r2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        r2.leftMargin = dp(10);
        chk.setLayoutParams(r2);
        btns3.addView(rel);
        btns3.addView(chk);
        card3.addView(btns3);
        root.addView(card3);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(Color.parseColor("#7FD6A1"));
        tvStatus.setTextSize(12.5f);
        tvStatus.setPadding(dp(2), dp(6), 0, dp(10));
        root.addView(tvStatus);

        TextView logTitle = new TextView(this);
        logTitle.setText("运行日志");
        logTitle.setTextColor(Color.parseColor("#8B98A9"));
        logTitle.setTextSize(12);
        root.addView(logTitle);

        tvLog = new TextView(this);
        tvLog.setTextColor(Color.parseColor("#9FE0B0"));
        tvLog.setTextSize(11.5f);
        tvLog.setTypeface(android.graphics.Typeface.MONOSPACE);
        tvLog.setText(Logs.text());
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#0B0F14"));
        g.setCornerRadius(dp(12));
        g.setStroke(1, Color.parseColor("#232D3A"));
        tvLog.setBackground(g);
        tvLog.setPadding(dp(12), dp(10), dp(12), dp(10));
        tvLog.setTextIsSelectable(true);
        root.addView(tvLog, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));
        return sc;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#161D26"));
        g.setCornerRadius(dp(14));
        g.setStroke(1, Color.parseColor("#232D3A"));
        l.setBackground(g);
        l.setPadding(dp(16), dp(14), dp(16), dp(16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(14);
        l.setLayoutParams(p);
        return l;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.parseColor("#8B98A9"));
        t.setTextSize(11.5f);
        t.setPadding(0, dp(6), 0, dp(4));
        return t;
    }

    private EditText input(String value, String hint, int type) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setHintTextColor(Color.parseColor("#4E5B6B"));
        e.setTextColor(Color.parseColor("#E6EDF3"));
        e.setTextSize(14.5f);
        e.setInputType(type);
        e.setSingleLine(true);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#0B0F14"));
        g.setCornerRadius(dp(10));
        g.setStroke(1, Color.parseColor("#232D3A"));
        e.setBackground(g);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        return e;
    }

    private Button btn(String s) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(13.5f);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#2F7BFF"));
        g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setPadding(0, dp(8), 0, dp(8));
        return b;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void save() {
        pf.ip(etIp.getText().toString().trim());
        try { pf.port(Integer.parseInt(etPort.getText().toString().trim())); } catch (Exception ignored) {}
        pf.dev(etDev.getText().toString().trim());
        if (etMonths != null) {
            try { pf.months(Integer.parseInt(etMonths.getText().toString().trim())); } catch (Exception ignored) {}
        }
    }

    private void releaseSpace() {
        java.util.Set<String> pend = pf.pending();
        if (pend.isEmpty()) {
            Logs.add("没有可释放的照片：先勾选\"上传成功后记录为可释放\"并同步一次");
            return;
        }
        if (Build.VERSION.SDK_INT < 30) {
            Logs.add("系统低于 Android 11，请到相册里手动删除已备份的照片");
            return;
        }
        pendingSnapshot = new ArrayList<>(pend);
        List<Uri> uris = new ArrayList<>();
        for (String s : pendingSnapshot) {
            uris.add(Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, s));
        }
        try {
            PendingIntent pi = MediaStore.createDeleteRequest(getContentResolver(), uris);
            startIntentSenderForResult(pi.getIntentSender(), REQ_DEL, null, 0, 0, 0);
            Logs.add("已弹出系统确认框，确认后释放 " + uris.size() + " 张照片的本地空间（云端保留）");
        } catch (Exception e) {
            Logs.add("发起释放失败 " + e.getMessage());
        }
    }

    private void askPermissions() {
        List<String> need = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33) {
            need.add("android.permission.READ_MEDIA_IMAGES");
            need.add("android.permission.READ_MEDIA_VIDEO");
            need.add("android.permission.POST_NOTIFICATIONS");
        } else {
            need.add("android.permission.READ_EXTERNAL_STORAGE");
        }
        List<String> ask = new ArrayList<>();
        for (String p : need) if (checkSelfPermission(p) != 0) ask.add(p);
        if (!ask.isEmpty()) requestPermissions(ask.toArray(new String[0]), REQ_PERM);
    }

    private void pickFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_FILE);
    }

    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(i, REQ_TREE);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_DEL) {
            if (res == RESULT_OK && pendingSnapshot != null) {
                pf.removePending(new java.util.HashSet<>(pendingSnapshot));
                Logs.add("已释放 " + pendingSnapshot.size() + " 张照片的本地空间，需要时可在云相册重新下载");
                Toast.makeText(this, "本地空间已释放，云端完好", Toast.LENGTH_LONG).show();
            } else {
                Logs.add("已取消释放");
            }
            pendingSnapshot = null;
            return;
        }
        if (res != RESULT_OK || data == null) return;
        save();
        if (pf.ip().isEmpty()) { Logs.add("请先填写服务器 IP"); return; }
        if (req == REQ_FILE) {
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int k = 0; k < data.getClipData().getItemCount(); k++) uris.add(data.getClipData().getItemAt(k).getUri());
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            for (final Uri u : uris) uploadUri(u);
        } else if (req == REQ_TREE) {
            final Uri tree = data.getData();
            Logs.add("开始上传文件夹…");
            new Thread(new Runnable() {
                @Override
                public void run() { walkTree(tree, DocumentsContract.getTreeDocumentId(tree), ""); }
            }).start();
        }
    }

    private void uploadUri(final Uri u) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                String name = u.getLastPathSegment();
                long size = 0;
                try {
                    Cursor c = getContentResolver().query(u, null, null, null, null);
                    if (c != null) {
                        if (c.moveToFirst()) {
                            int i = c.getColumnIndex("_display_name");
                            if (i >= 0) name = c.getString(i);
                            int j = c.getColumnIndex("_size");
                            if (j >= 0) size = c.getLong(j);
                        }
                        c.close();
                    }
                    if (name == null) name = "file_" + System.currentTimeMillis();
                    InputStream in = getContentResolver().openInputStream(u);
                    if (in == null) { Logs.add("无法读取文件"); return; }
                    int code = Net.upload(pf.base(), pf.dev(), "file", name, System.currentTimeMillis(), in, size);
                    in.close();
                    if (code == 200 || code == 201) {
                        pf.addUploaded(1);
                        Logs.add("↑ " + name + " 完成");
                    } else {
                        Logs.add("上传失败(" + code + ") " + name);
                    }
                } catch (Exception e) {
                    Logs.add("上传出错 " + name + ": " + e.getMessage());
                }
            }
        }).start();
    }

    private void walkTree(Uri tree, String parentId, String prefix) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId);
        Cursor c = null;
        try {
            c = getContentResolver().query(children, new String[]{
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE}, null, null, null);
            if (c == null) return;
            while (c.moveToNext()) {
                String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                long size = c.getLong(3);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walkTree(tree, id, prefix + name + "/");
                } else {
                    Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                    InputStream in = null;
                    try {
                        in = getContentResolver().openInputStream(doc);
                        if (in == null) continue;
                        int code = Net.upload(pf.base(), pf.dev(), "file", prefix + name, System.currentTimeMillis(), in, size);
                        if (code == 200 || code == 201) {
                            pf.addUploaded(1);
                            Logs.add("↑ " + prefix + name);
                        } else {
                            Logs.add("失败(" + code + ") " + name);
                        }
                    } catch (Exception e) {
                        Logs.add("出错 " + name + ": " + e.getMessage());
                    } finally {
                        if (in != null) try { in.close(); } catch (Exception ignored) {}
                    }
                }
            }
        } catch (Exception e) {
            Logs.add("遍历目录失败 " + e.getMessage());
        } finally {
            if (c != null) c.close();
        }
    }
}