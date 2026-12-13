package wfcloud;

import java.net.*;
import java.nio.charset.StandardCharsets;

public class Discovery {
    public static final int PORT = 47823;
    public static final String MAGIC = "WENFANCLOUD_DISCOVER";

    public static void start(Config cfg) {
        Thread t = new Thread(() -> {
            try (DatagramSocket s = new DatagramSocket(null)) {
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(PORT));
                s.setBroadcast(true);
                byte[] buf = new byte[512];
                while (true) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    s.receive(p);
                    String msg = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8).trim();
                    if (!msg.startsWith(MAGIC)) continue;
                    String payload = "{\"wfcloud\":1,\"name\":\"" + Util.esc(cfg.name) + "\",\"port\":" + cfg.port
                            + ",\"ip\":\"" + Util.localIp() + "\",\"root\":\"" + Util.esc(cfg.root) + "\"}";
                    byte[] out = payload.getBytes(StandardCharsets.UTF_8);
                    s.send(new DatagramPacket(out, out.length, p.getAddress(), p.getPort()));
                }
            } catch (Exception e) {
                Log.write("discovery stopped: " + e.getMessage());
            }
        }, "wfcloud-discovery");
        t.setDaemon(true);
        t.start();

        Thread ann = new Thread(() -> {
            try (DatagramSocket s = new DatagramSocket()) {
                s.setBroadcast(true);
                while (true) {
                    String payload = "{\"wfcloud\":1,\"announce\":1,\"name\":\"" + Util.esc(cfg.name) + "\",\"port\":"
                            + cfg.port + ",\"ip\":\"" + Util.localIp() + "\"}";
                    byte[] out = payload.getBytes(StandardCharsets.UTF_8);
                    s.send(new DatagramPacket(out, out.length, InetAddress.getByName("255.255.255.255"), PORT));
                    Thread.sleep(5000);
                }
            } catch (Exception ignored) {}
        }, "wfcloud-announce");
        ann.setDaemon(true);
        ann.start();
    }
}