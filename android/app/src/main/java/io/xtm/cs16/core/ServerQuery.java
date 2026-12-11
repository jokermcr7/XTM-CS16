package io.xtm.cs16.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Read-only A2S_INFO query (Source and old GoldSrc replies). Does not touch the game protocol. */
public final class ServerQuery {
    public static final class Info {
        public String name = "", map = "";
        public int players, maxPlayers, bots;
        public long pingMs;
    }

    /** host[:port]; returns null when invalid. */
    public static InetSocketAddress parse(String s) {
        if (s == null) return null;
        String t = s.trim();
        int port = 27015;
        int colon = t.lastIndexOf(':');
        if (colon >= 0) {
            try { port = Integer.parseInt(t.substring(colon + 1)); } catch (NumberFormatException e) { return null; }
            t = t.substring(0, colon);
        }
        if (port < 1 || port > 65535 || !t.matches("[A-Za-z0-9]([A-Za-z0-9.\\-]{0,252})")) return null;
        return InetSocketAddress.createUnresolved(t, port);
    }

    public static Info query(String address, int timeoutMs) throws IOException {
        InetSocketAddress a = parse(address);
        if (a == null) throw new IOException("Invalid address");
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(timeoutMs);
            socket.connect(new InetSocketAddress(a.getHostString(), a.getPort()));
            byte[] challenge = null;
            for (int attempt = 0; attempt < 3; attempt++) {
                ByteArrayOutputStream q = new ByteArrayOutputStream();
                q.write(new byte[]{-1, -1, -1, -1, 'T'});
                q.write("Source Engine Query\0".getBytes(StandardCharsets.US_ASCII));
                if (challenge != null) q.write(challenge);
                byte[] out = q.toByteArray();
                long start = System.nanoTime();
                socket.send(new DatagramPacket(out, out.length));
                DatagramPacket in = new DatagramPacket(new byte[4096], 4096);
                socket.receive(in);
                long ping = (System.nanoTime() - start) / 1_000_000;
                byte[] d = in.getData();
                int len = in.getLength();
                if (len >= 9 && d[4] == 'A') {
                    challenge = java.util.Arrays.copyOfRange(d, 5, 9);
                    continue;
                }
                Info info = parseReply(d, len);
                info.pingMs = ping;
                return info;
            }
            throw new IOException("Server keeps sending challenges");
        }
    }

    static Info parseReply(byte[] d, int len) throws IOException {
        try {
            if (len < 6) throw new IOException("Short reply");
            int[] p = {5};
            Info i = new Info();
            if (d[4] == 'I') {
                p[0]++; // protocol
                i.name = str(d, len, p);
                i.map = str(d, len, p);
                str(d, len, p); // folder
                str(d, len, p); // game
                p[0] += 2;      // app id
                i.players = d[p[0]++] & 255;
                i.maxPlayers = d[p[0]++] & 255;
                i.bots = d[p[0]++] & 255;
            } else if (d[4] == 'm') {
                str(d, len, p); // address
                i.name = str(d, len, p);
                i.map = str(d, len, p);
                str(d, len, p);
                str(d, len, p);
                i.players = d[p[0]++] & 255;
                i.maxPlayers = d[p[0]++] & 255;
            } else throw new IOException("Unknown reply");
            if (p[0] > len) throw new IOException("Truncated reply");
            return i;
        } catch (ArrayIndexOutOfBoundsException e) {
            throw new IOException("Malformed reply");
        }
    }

    private static String str(byte[] d, int len, int[] p) throws IOException {
        int start = p[0];
        while (p[0] < len && d[p[0]] != 0) p[0]++;
        if (p[0] >= len) throw new IOException("Truncated reply");
        String s = new String(d, start, p[0] - start, StandardCharsets.UTF_8);
        p[0]++;
        return s;
    }
}
