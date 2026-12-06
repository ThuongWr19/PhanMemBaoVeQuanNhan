package vn.quankhu.baove.app.rule;

import java.util.function.LongSupplier;

/**
 * Quy tắc 2 phút theo §5.1.
 * - Gộp query trong 15s
 * - Trong phiên 2 phút: vào lại → DELIBERATE_ACCESS (chỉ 1 lần)
 * - 3 lần "vào nhầm" trong cùng khung giờ → NAIVE_REPEAT_3
 */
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

    public static synchronized Rule2Min get() {
        if (instance == null) instance = new Rule2Min(System::currentTimeMillis);
        return instance;
    }

    private final LongSupplier clock;

    private long lastAnyQueryMs = 0;
    private long firstVisitInSessionMs = 0;
    private boolean deliberateReported = false;
    private int naiveCountInWindow = 0;
    private String windowKey = null;

    /** package-private để test inject clock. */
    public Rule2Min(LongSupplier clock) {
        this.clock = clock;
    }

    public synchronized Result onBlockedQuery(String windowKey) {
        long now = clock.getAsLong();

        if (windowKey != null && !windowKey.equals(this.windowKey)) {
            this.windowKey = windowKey;
            this.naiveCountInWindow = 0;
        }

        if (now - lastAnyQueryMs <= GAP_MS) {
            lastAnyQueryMs = now;
            return Result.NONE;
        }
        lastAnyQueryMs = now;

        boolean newSession = firstVisitInSessionMs == 0
                || now - firstVisitInSessionMs > SESSION_MS;

        if (newSession) {
            if (firstVisitInSessionMs != 0) {
                naiveCountInWindow++;
                if (naiveCountInWindow >= 3) {
                    firstVisitInSessionMs = now;
                    deliberateReported = false;
                    naiveCountInWindow = 0;   // reset sau khi báo để không spam
                    return Result.NAIVE_REPEAT_3;
                }
            }
            firstVisitInSessionMs = now;
            deliberateReported = false;
            return Result.BLOCKED_VISIT;
        }

        if (!deliberateReported) {
            deliberateReported = true;
            return Result.DELIBERATE_ACCESS;
        }
        return Result.NONE;
    }

    public synchronized void reset() {
        lastAnyQueryMs = 0;
        firstVisitInSessionMs = 0;
        deliberateReported = false;
        naiveCountInWindow = 0;
        windowKey = null;
    }
}