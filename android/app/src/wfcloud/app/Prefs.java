package wfcloud.app;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("wfcloud", Context.MODE_PRIVATE);
    }

    public String ip() { return sp.getString("ip", ""); }
    public void ip(String v) { sp.edit().putString("ip", v).apply(); }
    public int port() { return sp.getInt("port", 47880); }
    public void port(int v) { sp.edit().putInt("port", v).apply(); }
    public String dev() {
        String d = sp.getString("dev", "");
        if (d.isEmpty()) {
            d = "phone-" + android.os.Build.MODEL.replace(' ', '-');
            sp.edit().putString("dev", d).apply();
        }
        return d;
    }
    public void dev(String v) { sp.edit().putString("dev", v).apply(); }
    public boolean auto() { return sp.getBoolean("auto", false); }
    public void auto(boolean v) { sp.edit().putBoolean("auto", v).apply(); }
    public boolean wifiOnly() { return sp.getBoolean("wifiOnly", true); }
    public void wifiOnly(boolean v) { sp.edit().putBoolean("wifiOnly", v).apply(); }
    public boolean autoDiscover() { return sp.getBoolean("autoDiscover", true); }
    public void autoDiscover(boolean v) { sp.edit().putBoolean("autoDiscover", v).apply(); }
    public long lastId(String kind) { return sp.getLong("lastId_" + kind, 0); }
    public void lastId(String kind, long v) { sp.edit().putLong("lastId_" + kind, v).apply(); }
    public long lastSync() { return sp.getLong("lastSync", 0); }
    public void lastSync(long v) { sp.edit().putLong("lastSync", v).apply(); }
    public int uploadedCount() { return sp.getInt("upCount", 0); }
    public void addUploaded(int n) { sp.edit().putInt("upCount", uploadedCount() + n).apply(); }
    public String base() { return "http://" + ip() + ":" + port(); }
    public int months() { return sp.getInt("months", 12); }
    public void months(int v) { sp.edit().putInt("months", v).apply(); }
    public boolean freeSpace() { return sp.getBoolean("freeSpace", false); }
    public void freeSpace(boolean v) { sp.edit().putBoolean("freeSpace", v).apply(); }
    public java.util.Set<String> pending() {
        return new java.util.HashSet<String>(sp.getStringSet("pending", new java.util.HashSet<String>()));
    }
    public void addPending(long id) {
        java.util.Set<String> s = pending();
        s.add(String.valueOf(id));
        sp.edit().putStringSet("pending", s).apply();
    }
    public void removePending(java.util.Set<String> ids) {
        java.util.Set<String> s = pending();
        s.removeAll(ids);
        sp.edit().putStringSet("pending", s).apply();
    }
}