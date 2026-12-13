package wfcloud.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GalleryActivity extends Activity {
    private Prefs pf;
    private Handler ui = new Handler(Looper.getMainLooper());
    private ExecutorService pool = Executors.newFixedThreadPool(4);
    private LinearLayout grid, monthBar, moreBox;
    private TextView tvCount, tvEmpty;
    private String month = "";
    private int offset = 0;
    private final int PAGE = 60;

    private static class Item {
        String path, name, size;
        boolean video;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pf = new Prefs(this);
        if (pf.ip().isEmpty()) {
            Toast.makeText(this, "请先在首页连接服务器", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        setContentView(build());
        loadMonths();
        reload(null);
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }

    private View build() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Color.parseColor("#0E1218"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(20), dp(14), dp(28));
        sc.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = new TextView(this);
        back.setText("‹ 返回");
        back.setTextColor(Color.parseColor("#7FB2FF"));
        back.setTextSize(15);
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        top.addView(back);
        TextView title = new TextView(this);
        title.setText("  云相册");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(null, 1);
        top.addView(title);
        TextView refresh = new TextView(this);
        refresh.setText("刷新");
        refresh.setTextColor(Color.parseColor("#8B98A9"));
        refresh.setTextSize(13);
        refresh.setPadding(dp(10), dp(4), 0, dp(4));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadMonths(); reload(null); }
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.leftMargin = dp(12);
        top.addView(refresh, rp);
        root.addView(top);

        tvCount = new TextView(this);
        tvCount.setTextColor(Color.parseColor("#8B98A9"));
        tvCount.setTextSize(12);
        tvCount.setPadding(0, dp(6), 0, dp(8));
        root.addView(tvCount);

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        monthBar = new LinearLayout(this);
        monthBar.setOrientation(LinearLayout.HORIZONTAL);
        hs.addView(monthBar);
        root.addView(hs);

        tvEmpty = new TextView(this);
        tvEmpty.setText("正在读取云端相册…");
        tvEmpty.setTextColor(Color.parseColor("#66748A"));
        tvEmpty.setTextSize(13);
        tvEmpty.setPadding(dp(2), dp(24), 0, dp(24));
        root.addView(tvEmpty);

        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        root.addView(grid);

        moreBox = new LinearLayout(this);
        moreBox.setOrientation(LinearLayout.HORIZONTAL);
        moreBox.setGravity(Gravity.CENTER);
        Button more = new Button(this);
        more.setText("加载更多");
        more.setAllCaps(false);
        more.setTextColor(Color.WHITE);
        more.setTextSize(13.5f);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#2F7BFF"));
        g.setCornerRadius(dp(10));
        more.setBackground(g);
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { loadMore(); }
        });
        moreBox.addView(more, new LinearLayout.LayoutParams(dp(160), ViewGroup.LayoutParams.WRAP_CONTENT));
        moreBox.setVisibility(View.GONE);
        root.addView(moreBox);
        return sc;
    }

    private void loadMonths() {
        new Thread(new Runnable() {
            @Override public void run() {
                final List<String> ms = new ArrayList<String>();
                try {
                    String s = Net.get(pf.base() + "/api/months");
                    Matcher m = Pattern.compile("\"(\\d{4}-\\d{2})\"").matcher(s);
                    while (m.find()) ms.add(m.group(1));
                } catch (Exception e) {
                    Logs.add("读取月份失败 " + e.getMessage());
                }
                ui.post(new Runnable() {
                    @Override public void run() {
                        monthBar.removeAllViews();
                        addChip("全部", "");
                        for (String x : ms) addChip(x, x);
                    }
                });
            }
        }).start();
    }

    private void addChip(final String label, final String value) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setPadding(dp(13), dp(6), dp(13), dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(16));
        g.setColor(Color.parseColor(value.equals(month) ? "#2F7BFF" : "#1B2330"));
        t.setBackground(g);
        t.setTextColor(Color.parseColor(value.equals(month) ? "#FFFFFF" : "#9AA7B7"));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { reload(value); }
        });
        monthBar.addView(t);
    }

    private void reload(String m) {
        month = m == null ? month : m;
        offset = 0;
        grid.removeAllViews();
        tvEmpty.setText("正在读取云端相册…");
        tvEmpty.setVisibility(View.VISIBLE);
        loadMonths();
        loadMore();
    }

    private void loadMore() {
        moreBox.setVisibility(View.GONE);
        final int off = offset;
        new Thread(new Runnable() {
            @Override public void run() {
                final List<Item> got = new ArrayList<Item>();
                int total = 0;
                try {
                    String s = Net.get(pf.base() + "/api/photos?month=" + Net.enc(month) + "&offset=" + off + "&limit=" + PAGE);
                    Matcher mt = Pattern.compile("\"total\"\\s*:\\s*(\\d+)").matcher(s);
                    if (mt.find()) total = Integer.parseInt(mt.group(1));
                    Matcher ob = Pattern.compile("\\{[^{}]*\\}").matcher(s);
                    while (ob.find()) {
                        String o = ob.group();
                        Item it = new Item();
                        it.path = field(o, "path");
                        it.name = field(o, "name");
                        it.size = field(o, "sizeText");
                        if (it.path == null) continue;
                        String low = it.path.toLowerCase();
                        it.video = low.endsWith(".mp4") || low.endsWith(".mov") || low.endsWith(".3gp");
                        got.add(it);
                    }
                } catch (Exception e) {
                    Logs.add("读取相册失败 " + e.getMessage());
                }
                final int tot = total;
                ui.post(new Runnable() {
                    @Override public void run() {
                        offset = off + got.size();
                        if (tvEmpty.getVisibility() == View.VISIBLE) tvEmpty.setVisibility(View.GONE);
                        renderGrid(got);
                        tvCount.setText(month.isEmpty() ? ("云端共 " + tot + " 张") : (month + " · 共 " + tot + " 张"));
                        if (tot == 0) {
                            tvEmpty.setText("云端还没有照片。确认手机已开启自动备份，或把电脑端存储目录设为相册。");
                            tvEmpty.setVisibility(View.VISIBLE);
                        }
                        moreBox.setVisibility(offset < tot ? View.VISIBLE : View.GONE);
                    }
                });
            }
        }).start();
    }

    private String field(String o, String k) {
        Matcher m = Pattern.compile("\"" + k + "\"\\s*:\\s*\"([^\"]*)\"").matcher(o);
        return m.find() ? m.group(1) : null;
    }

    private void renderGrid(List<Item> got) {
        int cols = 3;
        int w = (getResources().getDisplayMetrics().widthPixels - dp(28) - dp(2) * (cols - 1) * 3) / cols;
        LinearLayout row = null;
        for (int i = 0; i < got.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = dp(3);
                grid.addView(row, rlp);
            }
            final Item it = got.get(i);
            FrameLayout cell = new FrameLayout(this);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(w, w);
            clp.rightMargin = dp(3);
            cell.setLayoutParams(clp);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.parseColor("#161D26"));
            g.setCornerRadius(dp(6));
            iv.setBackground(g);
            cell.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (it.video) {
                TextView tag = new TextView(this);
                tag.setText("▶ 视频");
                tag.setTextSize(9.5f);
                tag.setTextColor(Color.WHITE);
                tag.setPadding(dp(4), dp(1), dp(4), dp(1));
                GradientDrawable tg = new GradientDrawable();
                tg.setColor(Color.parseColor("#B0000000"));
                tg.setCornerRadius(dp(3));
                tag.setBackground(tg);
                FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tp.leftMargin = dp(5);
                tp.topMargin = dp(5);
                cell.addView(tag, tp);
            }
            cell.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { open(it); }
            });
            row.addView(cell);
            loadThumb(iv, it.path);
        }
    }

    private void loadThumb(final ImageView iv, final String path) {
        pool.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bm;
                try {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    boolean ok = Net.download(pf.base() + "/thumb?w=400&p=" + Net.enc(path), bo);
                    byte[] data = bo.toByteArray();
                    bm = ok && data.length > 0 ? BitmapFactory.decodeByteArray(data, 0, data.length) : null;
                } catch (Exception e) {
                    return;
                }
                if (bm == null) return;
                ui.post(new Runnable() {
                    @Override public void run() { iv.setImageBitmap(bm); }
                });
            }
        });
    }

    private void open(final Item it) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#0E1218"));
        box.setPadding(dp(12), dp(12), dp(12), dp(16));

        final ImageView big = new ImageView(this);
        big.setAdjustViewBounds(true);
        big.setMinimumHeight(dp(200));
        big.setBackgroundColor(Color.parseColor("#0B0F14"));
        FrameLayout fl = new FrameLayout(this);
        fl.addView(big, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360)));
        ProgressBar pb = new ProgressBar(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.gravity = Gravity.CENTER;
        fl.addView(pb, plp);
        box.addView(fl);

        TextView info = new TextView(this);
        info.setText(it.name + "  " + (it.size == null ? "" : it.size));
        info.setTextColor(Color.parseColor("#8B98A9"));
        info.setTextSize(12);
        info.setPadding(0, dp(8), 0, dp(8));
        box.addView(info);

        final AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();
        Window w = dlg.getWindow();
        if (w != null) w.setBackgroundDrawableResource(android.R.color.transparent);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button dl = new Button(this);
        dl.setText("下载到手机");
        dl.setAllCaps(false);
        dl.setTextColor(Color.WHITE);
        GradientDrawable g1 = new GradientDrawable();
        g1.setColor(Color.parseColor("#2F7BFF"));
        g1.setCornerRadius(dp(10));
        dl.setBackground(g1);
        dl.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dlg.dismiss();
                downloadToPhone(it);
            }
        });
        Button rm = new Button(this);
        rm.setText("云端删除");
        rm.setAllCaps(false);
        rm.setTextColor(Color.WHITE);
        GradientDrawable g2 = new GradientDrawable();
        g2.setColor(Color.parseColor("#8E3B36"));
        g2.setCornerRadius(dp(10));
        rm.setBackground(g2);
        rm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                dlg.dismiss();
                confirmDelete(it);
            }
        });
        Button close = new Button(this);
        close.setText("关闭");
        close.setAllCaps(false);
        close.setTextColor(Color.parseColor("#A9B6C7"));
        GradientDrawable g3 = new GradientDrawable();
        g3.setColor(Color.parseColor("#1B2330"));
        g3.setCornerRadius(dp(10));
        close.setBackground(g3);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        dl.setLayoutParams(p);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p2.leftMargin = dp(8);
        rm.setLayoutParams(p2);
        LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f);
        p3.leftMargin = dp(8);
        close.setLayoutParams(p3);
        btns.addView(dl);
        btns.addView(rm);
        btns.addView(close);
        box.addView(btns);
        dlg.show();

        if (it.video) {
            info.setText(it.name + "  " + (it.size == null ? "" : it.size) + "（视频，点下载可在手机上播放）");
            pb.setVisibility(View.GONE);
            return;
        }
        pool.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bm;
                try {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    boolean ok = Net.download(pf.base() + "/files/" + Net.enc(it.path), bo);
                    byte[] data = bo.toByteArray();
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inSampleSize = 2;
                    bm = ok && data.length > 0 ? BitmapFactory.decodeByteArray(data, 0, data.length, o) : null;
                } catch (Exception e) {
                    return;
                }
                ui.post(new Runnable() {
                    @Override public void run() {
                        pb.setVisibility(View.GONE);
                        if (bm != null) big.setImageBitmap(bm);
                        else info.setText(it.name + "  原图加载失败，可直接下载");
                    }
                });
            }
        });
    }

    private void confirmDelete(final Item it) {
        new AlertDialog.Builder(this)
                .setTitle("删除云端文件？")
                .setMessage(it.name + "\n云端删除后不可恢复（手机本地不受影响）")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) { doDelete(it); }
                }).show();
    }

    private void doDelete(final Item it) {
        new Thread(new Runnable() {
            @Override public void run() {
                final String r = Net.post(pf.base() + "/api/delete?path=" + Net.enc(it.path));
                ui.post(new Runnable() {
                    @Override public void run() {
                        if (r != null && r.contains("\"ok\":true")) {
                            Toast.makeText(GalleryActivity.this, "已删除", Toast.LENGTH_SHORT).show();
                            reload(month);
                        } else {
                            Toast.makeText(GalleryActivity.this, "删除失败", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }).start();
    }

    private void downloadToPhone(final Item it) {
        Toast.makeText(this, "开始下载…", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = false;
                try {
                    String name = it.name != null ? it.name : ("wf_" + System.currentTimeMillis() + ".jpg");
                    String mime = name.toLowerCase().endsWith(".png") ? "image/png"
                            : name.toLowerCase().endsWith(".mp4") ? "video/mp4" : "image/jpeg";
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                        v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                                it.video ? Environment.DIRECTORY_MOVIES + "/WenFanCloud" : Environment.DIRECTORY_PICTURES + "/WenFanCloud");
                        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                        Uri coll = it.video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                        Uri u = getContentResolver().insert(coll, v);
                        if (u != null) {
                            OutputStream o = getContentResolver().openOutputStream(u);
                            ok = Net.download(pf.base() + "/files/" + Net.enc(it.path), o);
                            if (o != null) o.close();
                            ContentValues done = new ContentValues();
                            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                            getContentResolver().update(u, done, null, null);
                        }
                    } else {
                        File dir = new File(Environment.getExternalStoragePublicDirectory(
                                it.video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES), "WenFanCloud");
                        if (!dir.exists()) dir.mkdirs();
                        File f = new File(dir, name);
                        ok = Net.download(pf.base() + "/files/" + Net.enc(it.path), new FileOutputStream(f));
                        if (ok) android.media.MediaScannerConnection.scanFile(GalleryActivity.this,
                                new String[]{f.getAbsolutePath()}, new String[]{mime}, null);
                    }
                } catch (Exception e) {
                    Logs.add("回传失败 " + e.getMessage());
                }
                final boolean f = ok;
                ui.post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(GalleryActivity.this, f ? "已保存到手机相册 Pictures/WenFanCloud" : "下载失败", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}