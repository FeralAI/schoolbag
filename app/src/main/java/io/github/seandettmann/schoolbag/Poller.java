package io.github.seandettmann.schoolbag;

import android.os.Process;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.PortUnreachableException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import io.github.seandettmann.schoolbag.core.Json;
import io.github.seandettmann.schoolbag.core.Language;
import io.github.seandettmann.schoolbag.core.WordsSend;

/**
 * Reads the mod's state on its own low-priority thread.
 *
 * The mod sends the state over UDP when something in it changes (and once a
 * second anyway); the app says "hello" once a second so the mod knows where to
 * send it. If no UDP comes for a moment and the mod answers HTTP instead (an
 * older mod, or UDP not working), the app reads GET /state ten times a second
 * (twice a second while the game is paused) over one
 * kept-open connection, and tries UDP again every 30 seconds. A state too big
 * for one UDP message is read over HTTP the same way.
 *
 * When the mod lacks the words it should have, it gets them with POST /strings, from a thread of their own
 * (WordsSend says when).
 */
final class Poller extends Thread {
    interface Listener {
        /** A reply from the Schoolbag mod, how it came, and how long an HTTP read took (-1 for UDP). */
        void onState(Json.J state, String raw, String transport, float readMs);
        /** No answer. */
        void onSilence();
        /** Something answered on the port that isn't the Schoolbag mod (another mod there). */
        void onForeign();
    }

    static final String HOST = "127.0.0.1";
    static final int PORT = 8089;
    static final String BASE = "http://" + HOST + ":" + PORT;
    static final int PROTOCOL = 1;

    static final long HELLO_EVERY = 1_000;
    static final long UDP_QUIET = 1_500;     // no UDP for this long: see if HTTP answers
    static final long HTTP_FOR = 30_000;     // HTTP answering: keep to it this long, then try UDP again
    static final long OLD_MOD_FOR = 300_000; // a mod from before UDP: HTTP for 5 minutes
    static final long FAST = 100, SLOW = 500;
    static final int WORDS_ANSWER = 20_000;  // a mod before 0.8.5 reads the words before it answers

    static final String UDP = "UDP (sent on changes)";
    static final String HTTP = "HTTP";

    private final Listener listener;
    private volatile boolean running = true;
    volatile boolean keepHud = false;
    /** Fewer HTTP reads: the game is on its pause menu. */
    volatile boolean slow = false;
    private final Language language;
    private final WordsSend words;
    private volatile DatagramSocket udp;
    private WordsSend.Job job;            // the words being sent; guarded by this
    private HttpURLConnection sending;    // its connection; guarded by this

    Poller(Listener listener, Language language, WordsSend words) {
        super("schoolbag-poller");
        this.listener = listener;
        this.language = language;
        this.words = words;
        setDaemon(true);
    }

    void finish() {
        running = false;
        interrupt();
        closeUdp();
        HttpURLConnection c;
        synchronized (this) {
            if (job != null) words.drop(job, true);
            job = null;
            c = sending;
            sending = null;
        }
        if (c != null) drop(c);   // on the main thread: never fatal
    }

    @Override public void run() {
        // the game needs the fast cores far more than this does
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        byte[] buf = new byte[65536];
        DatagramPacket packet = new DatagramPacket(buf, buf.length);
        InetAddress host = null;
        try { host = InetAddress.getByName(HOST); } catch (Exception ignored) { }
        long lastHello = 0, lastUdp = System.currentTimeMillis(), lastProbe = 0, httpUntil = 0, udpTrialUntil = 0;

        while (running) {
            long now = System.currentTimeMillis();

            if (now < httpUntil) {
                long t0 = System.nanoTime();
                String mod = readHttp(t0);
                if (mod == null) {
                    httpUntil = 0;                  // stopped answering: back to UDP
                    lastProbe = System.currentTimeMillis();
                } else if (olderThanUdp(mod)) {
                    httpUntil = Math.max(httpUntil, now + OLD_MOD_FOR);
                }
                pause(now + (slow ? SLOW : FAST) - System.currentTimeMillis());
                if (System.currentTimeMillis() >= httpUntil) lastUdp = System.currentTimeMillis(); // UDP's turn again
                continue;
            }

            try {
                DatagramSocket u = udp;
                if (u == null) {
                    u = new DatagramSocket(0, host);
                    u.setSoTimeout(250);
                    udp = u;
                    if (!running) { closeUdp(); break; }
                }
                if (now - lastHello >= HELLO_EVERY) {
                    byte[] h = (keepHud ? "hello keep" : "hello").getBytes(StandardCharsets.UTF_8);
                    u.send(new DatagramPacket(h, h.length, host, PORT));
                    lastHello = now;
                }
                packet.setLength(buf.length);
                u.receive(packet);
                String raw = new String(buf, 0, packet.getLength(), StandardCharsets.UTF_8);
                if (raw.length() < 40 && raw.contains("\"tooBig\"")) {
                    httpUntil = System.currentTimeMillis() + HTTP_FOR;
                    continue;
                }
                if (deliver(raw, UDP, -1) != null) {
                    lastUdp = System.currentTimeMillis();
                    udpTrialUntil = 0;
                }
            } catch (SocketTimeoutException | PortUnreachableException e) {
                // nothing this time
            } catch (Exception e) {
                // the socket broke: a new one next time round
                closeUdp();
                pause(250);
            }

            now = System.currentTimeMillis();
            if (now - lastUdp > UDP_QUIET && now - lastProbe > UDP_QUIET) {
                lastProbe = now;
                String mod = readHttp(System.nanoTime());
                if (mod == null) {
                    udpTrialUntil = 0;
                } else if (olderThanUdp(mod)) {
                    httpUntil = now + OLD_MOD_FOR;
                } else if (udpTrialUntil == 0) {
                    // the mod has just come up: say hello now and give UDP two seconds
                    udpTrialUntil = now + 2_000;
                    lastHello = 0;
                } else if (now >= udpTrialUntil) {
                    httpUntil = now + HTTP_FOR;     // HTTP answers and UDP doesn't
                    udpTrialUntil = 0;
                }
            }
        }
        closeUdp();
    }

    /** One GET /state, handed on. The mod's version, or null when nothing answered. */
    private String readHttp(long t0) {
        try {
            String raw = get("/state" + (keepHud ? "?hud=keep" : ""));
            return deliver(raw, HTTP, (System.nanoTime() - t0) / 1e6f);
        } catch (Answered e) {
            listener.onForeign(); // something's there, but it isn't the Schoolbag mod
            return null;
        } catch (Exception e) {
            listener.onSilence();
            return null;
        }
    }

    /** Hands a state on. The mod's version, or null if it wasn't Schoolbag's. */
    private String deliver(String raw, String transport, float readMs) {
        Json.J s;
        try { s = Json.parse(raw); } catch (Exception e) { listener.onForeign(); return null; }
        if (!"Schoolbag".equals(s.get("mod").get("name").str())) {
            listener.onForeign();
            return null;
        }
        language.read(s);
        listener.onState(s, raw, transport, readMs);
        sendWords(s);
        return s.get("mod").get("version").str();
    }

    /** True for a mod before 0.3.0, which has no UDP. */
    static boolean olderThanUdp(String version) {
        String[] v = version.split("\\.");
        try {
            int major = Integer.parseInt(v[0]), minor = v.length > 1 ? Integer.parseInt(v[1]) : 0;
            return major == 0 && minor < 3;
        } catch (Exception e) {
            return false;
        }
    }

    private void closeUdp() {
        DatagramSocket u = udp;
        udp = null;
        if (u != null) u.close();
    }

    private static void pause(long ms) {
        if (ms <= 0) return;
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    private static HttpURLConnection open(String path) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setConnectTimeout(1500);
        c.setReadTimeout(1500);
        c.setUseCaches(false);
        return c;
    }

    /** An HTTP answer that isn't a state: something other than the Schoolbag mod is on the port. */
    static final class Answered extends Exception {
        Answered(String why) { super(why); }
    }

    /**
     * A GET whose connection is kept for the next one: reading the answer to
     * its end and closing the stream hands the connection back to be reused.
     */
    private static String get(String path) throws Exception {
        HttpURLConnection c = open(path);
        boolean ok = false;
        try {
            int code = c.getResponseCode();
            // the Schoolbag mod answers 500 when its state fails: that's still no answer, not another mod
            if (code >= 500) throw new IllegalStateException("HTTP " + code);
            if (code != 200) throw new Answered("HTTP " + code);
            String body;
            try (InputStream in = c.getInputStream()) { body = App.read(in); }
            ok = true;
            return body;
        } finally {
            if (!ok) c.disconnect();
        }
    }

    /** POST /restart, once; true only if the mod answered 200. Blocks: not for the main thread. */
    static boolean postRestart() {
        HttpURLConnection c = null;
        try {
            c = open("/restart");
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setFixedLengthStreamingMode(0);   // no silent retry: one hold, one post
            c.getOutputStream().close();
            boolean ok = c.getResponseCode() == 200;
            if (ok) try (InputStream in = c.getInputStream()) { App.read(in); }
            return ok;
        } catch (Exception e) {
            if (c != null) c.disconnect();
            return false;
        }
    }

    /** Starts sending the words if this state calls for it. */
    private void sendWords(Json.J state) {
        final WordsSend.Job j = words.next(state, now());
        if (j == null) return;
        synchronized (this) {
            if (!running) { words.drop(j, false); return; }
            job = j;
        }
        Thread t = new Thread(() -> postWords(j), "schoolbag-words");
        t.setDaemon(true);
        t.start();
    }

    private void postWords(WordsSend.Job j) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        HttpURLConnection c = null;
        boolean ok = false, answered = false;
        try {
            c = open("/strings?id=" + j.id);
            c.setReadTimeout(WORDS_ANSWER);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setFixedLengthStreamingMode(j.body.length);   // and no silent retry
            synchronized (this) {
                if (job != j) return;   // finished already
                sending = c;
            }
            OutputStream out = c.getOutputStream();
            boolean givenUp;
            synchronized (this) { givenUp = job != j; }   // finish() before the connection was open
            if (givenUp) {
                c.disconnect();
                return;
            }
            try (OutputStream o = out) { o.write(j.body); }
            ok = c.getResponseCode() == 200;
            answered = true;
            if (ok) try (InputStream in = c.getInputStream()) { App.read(in); }
        } catch (Exception ignored) { }
        if (!ok && c != null) drop(c);
        synchronized (this) {
            if (job != j) return;
            job = null;
            sending = null;
            words.done(j, ok, answered, now());
        }
    }

    private static void drop(HttpURLConnection c) {
        try { c.disconnect(); } catch (RuntimeException ignored) { }
    }

    private static long now() { return System.nanoTime() / 1_000_000; }
}
