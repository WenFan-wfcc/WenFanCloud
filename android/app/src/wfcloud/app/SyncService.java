package wfcloud.app;

import android.app.*;
import android.content.*;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;

import java.io.InputStream;

public class SyncService extends Service {
    public static boolean RUNNING = false;
    public static final String ACTION_SCAN = "wfcloud.SCAN";
    private Handler handler = new Handler(Looper.getMainLooper());
    private Prefs pf;
    private ContentObserver observer;
    private volatile boolean busy = false;
    private NotificationManager nm;
    private ConnectivityManager.NetworkCallback netCb;

    private Runnable tick = new Runnable() {
        @Override
        public void run() {
            scan("定时");
            handler.postDelayed(this, 120000);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        pf = new Prefs(this);
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("sync", "相册同步", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        startForeground(1, buildNotify("等待同步", "同一 WiFi 下自动备份相册"));
        RUNNING = true;
        observer = new ContentObserver(handler) {
            @Override
            public void onChange(boolean self) {
                handler.removeCallbacks(tick);
                handler.postDelayed(tick, 4000);
            }
        };
        try {
            getContentResolver().registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer);
            getContentResolver().registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer);
        } catch (Exception e) {
            Logs.add("注册相册监听失败 " + e.getMessage());
        }
        handler.post(tick);
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                netCb = new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(android.net.Network network) {
                        handler.removeCallbacks(tick);
                        handler.postDelayed(tick, 4000);
                    }
                };
                cm.registerDefaultNetworkCallback(netCb);
            }
        } catch (Exception e) {
            Logs.add("网络变化监听未注册 " + e.getMessage());
        }
        Logs.add("自动备份服务已启动");
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_SCAN.equals(intent.getAction())) scan("手动");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        RUNNING = false;
        handler.removeCallbacksAndMessages(null);
        if (observer != null) try { getContentResolver().unregisterContentObserver(observer); } catch (Exception ignored) {}
        if (netCb != null) try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) cm.unregisterNetworkCallback(netCb);
        } catch (Exception ignored) {}
        super.onDestroy();
        Logs.add("自动备份服务已停止");
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private Notification buildNotify(String title, String text) {
        Intent i = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "sync") : new Notification.Builder(this);
        b.setContentTitle(title).setContentText(text)
                .setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentIntent(pi).setOngoing(true);
        return b.build();
    }

    private boolean onWifi() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return true;
        if (Build.VERSION.SDK_INT >= 23) {
            NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        }
        return true;
    }

    private void scan(String why) {
        if (busy) return;
        busy = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    doWork(why);
                } catch (Exception e) {
                    Logs.add("同步异常: " + e.getMessage());
                } finally {
                    busy = false;
                }
            }
        }).start();
    }

    private void autoConnect() {
        if (!pf.ip().isEmpty() && Net.ping(pf.ip(), pf.port())) return;
        Logs.add("正在自动搜索服务器…");
        String[] r = Net.discover();
        if (r != null) {
            try {
                pf.ip(r[0]);
                pf.port(Integer.parseInt(r[1]));
                Logs.add("自动连接 " + r[0] + ":" + r[1]);
            } catch (Exception ignored) {}
        } else if (!pf.ip().isEmpty()) {
            Logs.add("自动搜索没发现，沿用上次地址 " + pf.ip());
        }
    }

    private void doWork(String why) {
        if (pf.autoDiscover()) autoConnect();
        if (pf.ip().isEmpty()) {
            Logs.add("未找到服务器，请确认电脑端已启动且在同一 WiFi");
            return;
        }
        if (pf.wifiOnly() && !onWifi()) {
            Logs.add("当前不是 WiFi，按设置跳过同步");
            return;
        }
        if (!Net.ping(pf.ip(), pf.port())) {
            Logs.add("服务器 " + pf.ip() + ":" + pf.port() + " 不可达，稍后重试");
            try { nm.notify(1, buildNotify("未连接服务器", "访问 " + pf.base() + " 未响应")); } catch (Exception ignored) {}
            return;
        }
        int n = 0;
        int mo = pf.months();
        if (mo > 0) Logs.add("只备份 " + mo + " 个月以前的照片/视频（云归档）");
        long cutoff = mo > 0 ? System.currentTimeMillis() / 1000 - mo * 30L * 86400L : 0;
        n += syncKind("image", MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cutoff);
        n += syncKind("video", MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cutoff);
        pf.lastSync(System.currentTimeMillis());
        if (n > 0) {
            pf.addUploaded(n);
            Logs.add("本次上传 " + n + " 个文件，完成");
            try { nm.notify(1, buildNotify("已备份 " + n + " 个文件", "累计 " + pf.uploadedCount() + " 个")); } catch (Exception ignored) {}
        } else {
            Logs.add("检查完毕，没有新文件");
        }
    }

    private int syncKind(String kind, Uri uri, long cutoff) {
        int done = 0;
        long lastId = pf.lastId(kind);
        boolean hasRel = Build.VERSION.SDK_INT >= 29;
        String[] cols = hasRel
                ? new String[]{"_id", "display_name", "size", "date_modified", "date_added", "relative_path"}
                : new String[]{"_id", "display_name", "size", "date_modified", "date_added"};
        java.util.List<String> sels = new java.util.ArrayList<String>();
        java.util.List<String> argList = new java.util.ArrayList<String>();
        if (cutoff > 0) {
            sels.add("date_added < ?");
            argList.add(String.valueOf(cutoff));
        }
        if (lastId > 0) {
            sels.add("_id > ?");
            argList.add(String.valueOf(lastId));
        } else {
            sels.add("date_added > ?");
            argList.add(String.valueOf(System.currentTimeMillis() / 1000 - 30L * 86400));
        }
        String sel = android.text.TextUtils.join(" AND ", sels);
        String[] args = argList.toArray(new String[0]);
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, cols, sel, args, "_id ASC");
            if (c == null) return 0;
            while (c.moveToNext()) {
                long id = c.getLong(0);
                String name = c.getString(1);
                long size = c.getLong(2);
                long mod = c.getLong(3) > 0 ? c.getLong(3) : c.getLong(4);
                String rel = hasRel ? c.getString(5) : "";
                if (name == null || size <= 0) {
                    pf.lastId(kind, id);
                    continue;
                }
                String path = (rel == null ? "" : rel) + name;
                Uri item = Uri.withAppendedPath(uri, String.valueOf(id));
                InputStream in = null;
                try {
                    in = getContentResolver().openInputStream(item);
                    if (in == null) {
                        pf.lastId(kind, id);
                        continue;
                    }
                    int code = Net.upload(pf.base(), pf.dev(), "photo", path, mod, in, size);
                    if (code == 200 || code == 201) {
                        pf.lastId(kind, id);
                        done++;
                        if (pf.freeSpace()) {
                            pf.addPending(id);
                            Logs.add("↑ " + name + "  已备份，云端有副本（可释放本地）");
                        } else {
                            Logs.add("↑ " + name + "  " + (size / 1024) + "KB");
                        }
                    } else {
                        Logs.add("上传失败(" + code + ") " + name);
                        break;
                    }
                } catch (Exception e) {
                    Logs.add("上传出错 " + name + ": " + e.getMessage());
                    break;
                } finally {
                    if (in != null) try { in.close(); } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) {
            Logs.add("读取相册失败 " + e.getMessage());
        } finally {
            if (c != null) c.close();
        }
        return done;
    }

    public static void start(Context c) {
        Intent i = new Intent(c, SyncService.class);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    public static void scanNow(Context c) {
        Intent i = new Intent(c, SyncService.class);
        i.setAction(ACTION_SCAN);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }
}