package pl.dom.arc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One bounded check per physical wake. Discard the instance on sleep. */
final class WakeCheck {
    enum Action { WAIT, KEEP, REFRESH, RECOVERED, SKIP, UNCONFIRMED }
    static final long LIMIT_MS = 65_000;

    private Action done;
    private boolean wasSpeaker;
    private boolean requested;
    private int readings;

    boolean handled() {
        return requested || done != null;
    }

    boolean expired(long ageMs) {
        if (ageMs < LIMIT_MS) return false;
        if (done == null) done = requested ? Action.UNCONFIRMED : Action.SKIP;
        return true;
    }

    static String id(int bootCount, String power) {
        if (bootCount < 0 || !power.contains("mWakefulness=Awake\n")) return "";
        Matcher last = Pattern.compile("(?m)^ *mLastWakeTime=(\\d+) ").matcher(power);
        if (!last.find()) return "";
        String time = last.group(1);
        return last.find() ? "" : bootCount + "-" + time;
    }

    Action observe(Route output) {
        if (done != null) return done;
        if (output == Route.ARC) {
            done = requested ? Action.RECOVERED : Action.KEEP;
            return done;
        }
        if (!requested && wasSpeaker && output == Route.SPEAKER) {
            requested = true;
            readings = 0;
            return Action.REFRESH;
        }
        wasSpeaker = output == Route.SPEAKER;
        if (++readings >= (requested ? 2 : 4)) {
            done = requested ? Action.UNCONFIRMED : Action.SKIP;
            return done;
        }
        return Action.WAIT;
    }
}
