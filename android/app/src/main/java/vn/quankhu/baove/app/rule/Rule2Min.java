package vn.quankhu.baove.app.rule;

import android.content.Context;

import java.util.function.LongSupplier;

public final class Rule2Min {

    public enum Result {
        NONE,
        BLOCKED_VISIT,
        DELIBERATE_ACCESS,
        NAIVE_REPEAT_3
    }

    private static final long GAP_MS = 15_000L;
    private static final long SESSION_MS = 120_000L;

    private static Rule2Min instance;

    private final LongSupplier clock;
    private RuleStateStore store;
    private RuleState st = new RuleState();

    public Rule2Min(LongSupplier clock) {
        this.clock = clock;
    }

    public static synchronized void init(Context ctx) {
        get(ctx);
    }

    public static synchronized Rule2Min get(Context ctx) {
        if (instance == null) {
            instance = new Rule2Min(System::currentTimeMillis);
        }

        if (instance.store == null) {
            instance.attachStore(new PrefsRuleStateStore(ctx.getApplicationContext()));
        }

        return instance;
    }

    public static synchronized Rule2Min get() {
        if (instance == null) {
            instance = new Rule2Min(System::currentTimeMillis);
        }

        return instance;
    }

    public void attachStore(RuleStateStore store) {
        this.store = store;

        RuleState loaded = store.load();

        if (loaded != null) {
            this.st = loaded;
        }
    }

    public synchronized Result onBlockedQuery(String windowKey) {
        long now = clock.getAsLong();

        if (now < st.lastAnyQueryMs || now < st.firstVisitInSessionMs) {
            st = new RuleState();
        }

        if (windowKey != null && (st.windowKey == null || !windowKey.equals(st.windowKey))) {
            st.windowKey = windowKey;
            st.naiveCountInWindow = 0;
        }

        if (now - st.lastAnyQueryMs <= GAP_MS) {
            st.lastAnyQueryMs = now;
            save();
            return Result.NONE;
        }

        st.lastAnyQueryMs = now;

        boolean newSession =
                st.firstVisitInSessionMs == 0
                        || now - st.firstVisitInSessionMs > SESSION_MS;

        if (newSession) {

            if (st.firstVisitInSessionMs != 0 && !st.lastSessionDeliberate) {
                st.naiveCountInWindow++;

                if (st.naiveCountInWindow >= 3) {
                    st.firstVisitInSessionMs = now;
                    st.deliberateReported = false;
                    st.lastSessionDeliberate = false;
                    st.naiveCountInWindow = 0;

                    save();
                    return Result.NAIVE_REPEAT_3;
                }
            }

            st.firstVisitInSessionMs = now;
            st.deliberateReported = false;
            st.lastSessionDeliberate = false;

            save();
            return Result.BLOCKED_VISIT;
        }

        if (!st.deliberateReported) {
            st.deliberateReported = true;
            st.lastSessionDeliberate = true;

            save();
            return Result.DELIBERATE_ACCESS;
        }

        save();
        return Result.NONE;
    }

    public synchronized void reset() {
        st = new RuleState();
        save();
    }

    private void save() {
        if (store != null) {
            store.save(st);
        }
    }
}