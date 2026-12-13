package wfcloud;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class Log {
    private static Path file;
    private static final Object LOCK = new Object();

    public static void init(Path p) {
        file = p;
        try { Files.createDirectories(p.getParent()); } catch (IOException ignored) {}
    }

    public static void write(String msg) {
        String line = new SimpleDateFormat("MM-dd HH:mm:ss").format(new Date()) + "  " + msg;
        System.out.println(line);
        if (file == null) return;
        synchronized (LOCK) {
            try (Writer w = new OutputStreamWriter(Files.newOutputStream(file,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND), StandardCharsets.UTF_8)) {
                w.write(line + "\n");
            } catch (IOException ignored) {}
        }
    }
}