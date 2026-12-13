package wfcloud.app;

import java.util.ArrayList;
import java.util.List;

public class Logs {
    public static final List<String> LINES = new ArrayList<>();
    public static long version = 0;

    public static synchronized void add(String s) {
        LINES.add(0, new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()) + "  " + s);
        while (LINES.size() > 120) LINES.remove(LINES.size() - 1);
        version++;
    }

    public static synchronized String text() {
        StringBuilder b = new StringBuilder();
        for (String s : LINES) b.append(s).append('\n');
        return b.toString();
    }
}