package io.github.seandettmann.schoolbag.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * T195: when the app sends the mod the game's words: the first connection, the id the mod reports, a language
 * change, an old mod with none and with some, a send with no answer, the waits after failures and what starts the
 * count again, never two at once, and an id that doesn't depend on the order the words are read in.
 *
 *   java -cp <classes> io.github.seandettmann.schoolbag.core.WordsSendCheck
 */
public final class WordsSendCheck {
    static int failures = 0;
    static int reads = 0;

    static void is(String what, Object got, Object want) {
        if (want.equals(got)) return;
        failures++;
        System.out.println("FAIL " + what + ": " + got + " (wanted " + want + ")");
    }

    static Map<String, String> words(String code) {
        reads++;
        Map<String, String> w = new HashMap<>();
        w.put("A_NAME", "one " + code);
        w.put("B_NAME", "two \"quoted\"\n");
        return w;
    }

    /** A state: in a run or not, the words the mod holds, their id (null: none) and its session. */
    static Json.J state(boolean inRun, int strings, String id, String session, String game) throws Exception {
        return Json.parse("{\"inRun\":" + inRun + ",\"strings\":" + strings + ",\"session\":\"" + session + "\""
                + (id == null ? "" : ",\"wordsId\":\"" + id + "\"")
                + (game == null ? "" : ",\"options\":{\"language\":\"" + game + "\"}") + "}");
    }

    static Json.J run(int strings, String id) throws Exception { return state(true, strings, id, "s1", null); }

    static final class App {
        final Language language = new Language("en");
        final WordsSend send = new WordsSend(language, WordsSendCheck::words);

        WordsSend.Job at(Json.J state, long now) {
            language.read(state);
            return send.next(state, now);
        }

        boolean sends(Json.J state, long now) { return at(state, now) != null; }
    }

    static final String EN = WordsSend.id("en", words("en")), DE = WordsSend.id("de", words("de"));

    static void first() throws Exception {
        App a = new App();
        is("out of a run nothing is sent", a.sends(state(false, 0, null, "s1", null), 0), false);
        WordsSend.Job j = a.at(run(0, null), 0);
        is("the first connection sends", j != null, true);
        is("...with the id", j.id, EN);
        is("...which is language-8 hex", j.id.matches("en-[0-9a-f]{8}"), true);
        is("...and the words", Json.parse(new String(j.body, "UTF-8")).get("B_NAME").str(), "two \"quoted\"\n");
        is("never two at once", a.sends(run(0, null), 100_000), false);
        is("...nor for another language meanwhile", a.sends(state(true, 0, null, "s1", "de"), 100_000), false);
        a.send.done(j, true, true, 100_000);
        is("a state from before the mod took them", a.sends(state(true, 0, null, "s1", "en"), 100_100), false);
        is("the mod has them: nothing", a.sends(run(2, EN), 110_000), false);
        is("the game restarted, none held", a.sends(state(true, 0, null, "s2", null), 120_000), true);
    }

    static void ids() throws Exception {
        App a = new App();
        is("the id matches: nothing, even from a fresh app", a.sends(run(2, EN), 0), false);
        is("...not on a later state either", a.sends(run(2, null), 10_000), false);
        App b = new App();
        WordsSend.Job j = b.at(run(2, "en-00000000"), 0);
        is("the id differs: sent", j != null && j.id.equals(EN), true);
        b.send.done(j, true, true, 0);
        reads = 0;
        j = b.at(state(true, 2, EN, "s1", "de"), 10_000);
        is("a language change sends", j != null && j.id.equals(DE), true);
        b.send.done(j, true, true, 10_000);
        is("...and back again", b.sends(state(true, 2, DE, "s1", "en"), 20_000), true);
        is("each language is read once", reads, 1);

        Map<String, String> one = new LinkedHashMap<>(), other = new LinkedHashMap<>();
        for (int i = 0; i < 50; i++) one.put("K" + i, "v" + i);
        for (int i = 49; i >= 0; i--) other.put("K" + i, "v" + i);
        is("the id whatever the order", WordsSend.id("en", one), WordsSend.id("en", other));
        other.put("K0", "changed");
        is("...and not for other texts", WordsSend.id("en", one).equals(WordsSend.id("en", other)), false);

        App none = new App();
        WordsSend empty = new WordsSend(none.language, code -> new HashMap<>());
        is("no words in the app: nothing", empty.next(run(0, null), 0) == null, true);
    }

    static void oldMod() throws Exception {
        App a = new App();
        WordsSend.Job j = a.at(run(2000, null), 0);
        is("an old mod with words, not sent since the app opened", j != null, true);
        a.send.done(j, true, true, 0);
        is("...then not again", a.sends(run(2000, null), 60_000), false);
        is("...until it has none", a.sends(run(0, null), 70_000), true);
    }

    static void noAnswer() throws Exception {
        App a = new App();
        a.send.done(a.at(run(0, null), 0), false, false, 20_000);
        is("no answer, then words held: arrived", a.sends(run(2000, null), 21_000), false);
        is("...and stays so", a.sends(run(2000, null), 100_000), false);
        is("...and none again sends", a.sends(run(0, null), 101_000), true);

        App b = new App();
        b.send.done(b.at(run(0, null), 0), false, true, 0);
        is("a refusal isn't taken as arrived", b.sends(run(2000, null), 10_000), true);

        App c = new App();   // the app stopped mid-send
        WordsSend.Job j = c.at(run(0, null), 0);
        c.send.drop(j, true);
        c.send.done(j, false, false, 5);
        is("given up, then words held: arrived", c.sends(run(2000, null), 10), false);
        App d = new App();
        d.send.drop(d.at(run(0, null), 0), true);
        is("given up and still none: sent at once", d.sends(run(0, null), 10), true);
    }

    /** Fails every send and returns the time of the fourth failure. */
    static long fail4(App a) throws Exception {
        long t = 0;
        a.send.done(a.at(run(0, null), t), false, false, t);
        for (long wait : new long[]{10_000, 30_000, 60_000}) {
            is("not before " + wait, a.sends(run(0, null), t + wait - 1), false);
            t += wait;
            WordsSend.Job j = a.at(run(0, null), t);
            is("again after " + wait, j != null, true);
            a.send.done(j, false, false, t);
        }
        is("after the fourth, nothing", a.sends(run(0, null), t + 1_000_000), false);
        return t;
    }

    static void backOff() throws Exception {
        App a = new App();
        long t = fail4(a);
        a.at(state(false, 0, null, "s1", null), t);
        is("a new run starts again", a.sends(run(0, null), t), true);
        a = new App();
        t = fail4(a);
        a.at(Json.parse("{\"loading\":true,\"session\":\"s1\"}"), t);
        is("loading starts again", a.sends(run(0, null), t), true);
        a = new App();
        t = fail4(a);
        is("a new session starts again", a.sends(state(true, 0, null, "s2", null), t), true);
        a = new App();
        t = fail4(a);
        is("other words start again", a.sends(state(true, 0, null, "s1", "de"), t), true);
    }

    /** Runs the states of a mod that answers 200 and never holds anything; the sends made. */
    static int neverHolds(App a, long from, long to, String session) throws Exception {
        int sends = 0;
        for (long t = from; t < to; t += 100) {
            WordsSend.Job j = a.at(state(true, 0, null, session, null), t);
            if (j == null) continue;
            sends++;
            a.send.done(j, true, true, t);
        }
        return sends;
    }

    static void notHeld() throws Exception {
        App a = new App();
        is("200 but never held: four sends in a run", neverHolds(a, 0, 600_000, "s1"), 4);
        a.at(state(false, 0, null, "s1", null), 600_000);
        is("...and four in the next", neverHolds(a, 600_100, 1_200_000, "s1"), 4);
        is("a restarted game gets them at once", a.sends(state(true, 0, null, "s2", null), 1_200_000), true);

        App b = new App();   // the id shows while it reads, then it gives up
        int sends = 0;
        for (long t = 0; t < 600_000; t += 100) {
            WordsSend.Job j = b.at(run(0, null), t);
            if (j == null) continue;
            sends++;
            b.send.done(j, true, true, t);
            b.at(run(1, j.id), t + 50);
        }
        is("an id seen only while reading doesn't start the count again", sends, 4);
    }

    public static void main(String[] args) throws Exception {
        first();
        ids();
        oldMod();
        noAnswer();
        backOff();
        notHeld();
        System.out.println(failures == 0 ? "WordsSendCheck ok" : failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
