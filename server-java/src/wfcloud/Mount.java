package wfcloud;

import java.io.*;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

public class Mount {
    static String run(String... cmd) {
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            String out = new String(p.getInputStream().readAllBytes(), Charset.defaultCharset());
            p.waitFor();
            return out.trim();
        } catch (Exception e) {
            return "ERR " + e.getMessage();
        }
    }

    static boolean admin() {
        String r = run("cmd", "/c", "net session >nul 2>&1 && echo YES || echo NO");
        return r.contains("YES");
    }

    static void selfElevate(String[] args) {
        try {
            String exe = ProcessHandle.current().info().command().orElse("");
            String cp = System.getProperty("java.class.path");
            StringBuilder ps = new StringBuilder("Start-Process -Verb RunAs -FilePath ");
            if (exe.toLowerCase().endsWith(".exe") && !exe.toLowerCase().endsWith("java.exe") && !exe.toLowerCase().endsWith("javaw.exe")) {
                ps.append("'").append(exe).append("' -ArgumentList '").append(String.join("','", args)).append("'");
            } else {
                String javaw = exe.replace("java.exe", "javaw.exe");
                ps.append("'").append(javaw).append("' -ArgumentList '-cp','").append(cp.replace("\"", "")).append("','wfcloud.Main','")
                        .append(String.join("','", args)).append("'");
            }
            run("powershell", "-NoProfile", "-Command", ps.toString());
        } catch (Exception e) {
            Log.write("elevate failed " + e);
        }
    }

    public static void mount(Config cfg, String drive) {
        Log.write("mount " + drive + ": start");
        String out = run("cmd", "/c", "sc query WebClient");
        if (out.contains("STOPPED")) {
            run("cmd", "/c", "sc config WebClient start= auto");
            run("cmd", "/c", "net start WebClient");
        }
        run("reg", "add", "HKLM\\SYSTEM\\CurrentControlSet\\Services\\WebClient\\Parameters",
                "/v", "BasicAuthLevel", "/t", "REG_DWORD", "/d", "2", "/f");
        run("reg", "add", "HKLM\\SYSTEM\\CurrentControlSet\\Services\\WebClient\\Parameters",
                "/v", "FileSizeLimitInBytes", "/t", "REG_DWORD", "/d", "4294967295", "/f");
        run("cmd", "/c", "net stop WebClient & net start WebClient");
        String url = "http://127.0.0.1:" + cfg.port + "/dav";
        String r = run("cmd", "/c", "net use " + drive + ": /delete /y");
        r = run("cmd", "/c", "net use " + drive + ": " + url + " /user:" + cfg.user + " " + cfg.pass + " /persistent:yes");
        Log.write("mount result: " + r);
        if (r.contains("成功") || r.toLowerCase().contains("success")) {
            run("cmd", "/c", "start \"\" " + drive + ":\\");
        }
        if (Tray.instance != null) Tray.instance.toast("挂载" + (r.isEmpty() ? "完成" : "：" + r));
    }

    public static void unmount(String drive) {
        String r = run("cmd", "/c", "net use " + drive + ": /delete /y");
        Log.write("unmount: " + r);
        if (Tray.instance != null) Tray.instance.toast("已卸载 " + drive + ":");
    }

    public static void autostart(boolean on) {
        String exe = ProcessHandle.current().info().command().orElse("");
        List<String> cmd = new ArrayList<>();
        cmd.add("reg");
        cmd.add(on ? "add" : "delete");
        cmd.add("HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run");
        cmd.add("/v");
        cmd.add("WenFanCloud");
        if (on) {
            String val = exe.toLowerCase().contains("java") ? "\"" + exe + "\" -cp \"" + System.getProperty("java.class.path") + "\" wfcloud.Main --tray" : "\"" + exe + "\" --tray";
            cmd.add("/t");
            cmd.add("REG_SZ");
            cmd.add("/d");
            cmd.add(val);
        }
        cmd.add("/f");
        run(cmd.toArray(new String[0]));
    }
}