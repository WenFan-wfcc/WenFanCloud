package wfcloud.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        try {
            Prefs p = new Prefs(c);
            if (p.auto() && !p.ip().isEmpty()) SyncService.start(c);
        } catch (Exception e) {
            Logs.add("开机启动失败（系统限制）: " + e.getMessage());
        }
    }
}