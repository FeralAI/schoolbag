package io.github.seandettmann.schoolbag.core;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

/**
 * T195: whether to send the mod the game's words now. It is given each state and the time; the poller only does
 * what it says. One send at a time; after one that failed (or got a 200 that didn't hold) it waits 10, 30, then 60 s, and after the fourth it
 * stops until a new run, a new session or other words. It outlives the poller, so it is safe to call from the
 * poller's, the sender's and the main thread. Times are in milliseconds from any steady clock.
 */
public final class WordsSend {
    public interface Source { Map<String, String> words(String language); }

    static final long[] WAITS = {10_000, 30_000, 60_000};
    /** After a send the mod took, a state made before it took them may still be on its way. */
    static final long SETTLE = 2_000;

    /** One send: POST /strings?id=<id> with this body. */
    public static final class Job {
        public final String language, id;
        public final byte[] body;
        private final boolean modHadNone;

        private Job(String language, String id, byte[] body, boolean modHadNone) {
            this.language = language;
            this.id = id;
            this.body = body;
            this.modHadNone = modHadNone;
        }
    }

    private final Language language;
    private final Source source;
    private final Map<String, Job> made = new HashMap<>();   // each language's body and id, made once
    private Job flight;       // being sent
    private Job unanswered;   // the last send, if it may have arrived though no answer came
    private String session, counted, took;
    private int failures;
    private long failedAt, tookAt;
    private boolean unconfirmed;   // the mod answered 200 and no later state has shown yet whether it holds them

    public WordsSend(Language language, Source source) {
        this.language = language;
        this.source = source;
    }

    /** What to send now, or null. A job returned is under way until done() or drop(). */
    public synchronized Job next(Json.J state, long now) {
        String s = state.get("session").str("");
        if (!s.isEmpty() && !s.equals(session)) {   // the game was started again
            if (session != null) { failures = 0; unanswered = null; took = null; unconfirmed = false; }
            session = s;
        }
        boolean inRun = state.get("inRun").bool() && !state.get("loading").bool();
        if (!inRun) { failures = 0; unconfirmed = false; }   // a new run starts the count again

        int held = state.get("strings").integer(-1);
        String theirs = state.get("wordsId").str("");
        if (unanswered != null && (theirs.equals(unanswered.id)
                || theirs.isEmpty() && unanswered.modHadNone && held > 0)) {
            language.sent(unanswered.language);
            unanswered = null;
            failures = 0;
        }
        // a 200 counts only if the words are there a while later (0.8.5 answers before it reads them)
        if (unconfirmed && now - tookAt >= SETTLE) {
            if (theirs.equals(took) || theirs.isEmpty() && held > 0) {
                unconfirmed = false;
                failures = 0;
            } else if (theirs.isEmpty() && held == 0) {
                unconfirmed = false;
                failures++;
                failedAt = now;
            }
        }
        if (!inRun || flight != null) return null;

        Job w = prepare(language.mod());
        if (w.body == null) return null;
        if (!w.id.equals(counted)) { counted = w.id; failures = 0; }
        if (theirs.equals(w.id)) {   // the mod has them, whoever sent them
            language.sent(w.language);
            if (!unconfirmed) failures = 0;   // right after a 200 it may still be reading
            return null;
        }
        // no id: a mod before 0.8.5, or one with no words
        if (theirs.isEmpty() && !language.due(held == 0)) return null;
        if (failures > WAITS.length) return null;
        if (failures > 0 && now - failedAt < WAITS[failures - 1]) return null;
        if (w.id.equals(took) && now - tookAt < SETTLE) return null;
        unanswered = null;
        unconfirmed = false;
        flight = new Job(w.language, w.id, w.body, held == 0);
        return flight;
    }

    /** The send ended: took if the mod answered 200, answered if it answered at all. */
    public synchronized void done(Job job, boolean ok, boolean answered, long now) {
        if (job != flight) return;
        flight = null;
        if (ok) {
            language.sent(job.language);
            took = job.id;
            tookAt = now;
            unconfirmed = true;
        } else {
            failures++;
            failedAt = now;
            unanswered = answered ? null : job;
        }
    }

    /** The app gave the send up (no failure is counted); mayArrive if it had left. */
    public synchronized void drop(Job job, boolean mayArrive) {
        if (job != flight) return;
        flight = null;
        unanswered = mayArrive ? job : null;
    }

    private Job prepare(String code) {
        Job w = made.get(code);
        if (w == null) {
            Map<String, String> words = source.words(code);
            boolean none = words.isEmpty();
            w = new Job(code, none ? "" : id(code, words), none ? null : body(words), false);
            made.put(code, w);
        }
        return w;
    }

    /** "<language>-<8 hex>": the CRC32 of the keys and texts in key order. */
    static String id(String code, Map<String, String> words) {
        CRC32 crc = new CRC32();
        for (Map.Entry<String, String> e : new TreeMap<>(words).entrySet()) {
            crc.update(e.getKey().getBytes(StandardCharsets.UTF_8));
            crc.update(0);
            crc.update(e.getValue().getBytes(StandardCharsets.UTF_8));
            crc.update(0);
        }
        return code + "-" + String.format(Locale.ROOT, "%08x", crc.getValue());
    }

    private static byte[] body(Map<String, String> words) {
        StringBuilder b = new StringBuilder("{");
        for (Map.Entry<String, String> e : words.entrySet()) {
            if (b.length() > 1) b.append(',');
            b.append(Json.quote(e.getKey())).append(':').append(Json.quote(e.getValue()));
        }
        return b.append('}').toString().getBytes(StandardCharsets.UTF_8);
    }
}
