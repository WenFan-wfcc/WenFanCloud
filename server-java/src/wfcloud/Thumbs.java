package wfcloud;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class Thumbs {
    static Path cacheDir;

    public static void init(Path root) {
        cacheDir = root.resolve(".wfcloud").resolve("thumbs");
        try { Files.createDirectories(cacheDir); } catch (IOException ignored) {}
    }

    public static Path get(Path src, int width) {
        String key = Util.sha1(src.toString() + "|" + width + "|" + fileStamp(src));
        Path out = cacheDir.resolve(key + ".jpg");
        if (Files.exists(out)) return out;
        try {
            BufferedImage img = ImageIO.read(src.toFile());
            if (img == null) return null;
            int orient = exifOrientation(src);
            img = applyOrientation(img, orient);
            int w = Math.min(width, img.getWidth());
            int h = Math.max(1, (int) (img.getHeight() * (w * 1.0 / img.getWidth())));
            BufferedImage s = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = s.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.drawImage(img, 0, 0, w, h, null);
            g.dispose();
            ImageIO.write(s, "jpg", out.toFile());
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    static long fileStamp(Path p) {
        try { return Files.getLastModifiedTime(p).toMillis(); } catch (IOException e) { return 0; }
    }

    static BufferedImage applyOrientation(BufferedImage img, int o) {
        if (o <= 1 || o > 8) return img;
        int w = img.getWidth(), h = img.getHeight();
        boolean swap = o >= 5;
        BufferedImage r = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = r.createGraphics();
        switch (o) {
            case 2 -> { g.translate(w, 0); g.scale(-1, 1); }
            case 3 -> { g.translate(w, h); g.rotate(Math.PI); }
            case 4 -> { g.translate(0, h); g.scale(1, -1); }
            case 5 -> { g.rotate(-Math.PI / 2); g.scale(-1, 1); }
            case 6 -> { g.translate(h, 0); g.rotate(Math.PI / 2); }
            case 7 -> { g.translate(0, w); g.rotate(-Math.PI / 2); g.scale(-1, 1); }
            case 8 -> { g.translate(0, w); g.rotate(-Math.PI / 2); }
        }
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return r;
    }

    static int exifOrientation(Path p) {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(p), 65536)) {
            byte[] head = in.readNBytes(2);
            if (head.length < 2 || (head[0] & 0xff) != 0xFF || (head[1] & 0xff) != 0xD8) return 1;
            byte[] buf = in.readNBytes(128 * 1024);
            String s = new String(buf, StandardCharsets.ISO_8859_1);
            int idx = s.indexOf("Exif\0\0");
            if (idx < 0) return 1;
            int b = idx + 6;
            boolean le = buf[b] == 'I' && buf[b + 1] == 'I';
            int ifdOff = rd(buf, b + 4, le);
            int n = rd(buf, b + ifdOff, le);
            for (int i = 0; i < n && i < 200; i++) {
                int e = b + ifdOff + 2 + i * 12;
                if (e + 12 > buf.length) break;
                int tag = rd(buf, e, le);
                if (tag == 0x0112) return rd(buf, e + 8, le);
            }
        } catch (Exception ignored) {}
        return 1;
    }

    static int rd(byte[] b, int off, boolean le) {
        if (off < 0 || off + 4 > b.length) return 0;
        int b0 = b[off] & 0xff, b1 = b[off + 1] & 0xff, b2 = b[off + 2] & 0xff, b3 = b[off + 3] & 0xff;
        return le ? (b0 | (b1 << 8) | (b2 << 16) | (b3 << 24)) : ((b0 << 24) | (b1 << 16) | (b2 << 8) | b3);
    }
}