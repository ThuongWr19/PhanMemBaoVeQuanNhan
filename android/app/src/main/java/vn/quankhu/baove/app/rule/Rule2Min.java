package vn.quankhu.baove.app.rule;

/** Xét quy tắc 2 phút theo §5.1. Singleton trong process. */
public final class Rule2Min {

    public enum Result {
        NONE,               // trong 15s gộp, không tính
        BLOCKED_VISIT,      // lần đầu → RECORD
        DELIBERATE_ACCESS,  // vào lại trong 2 phút → RED
        NAIVE_REPEAT_3      // vào nhầm 3 lần trong khung → YELLOW
    }

    private static final long GAP_MS = 15_000L;
    private static final long SESSION_MS = 120_000L;

    private static Rule2Min instance;
    public static synchronized Rule2Min get() {
        if (instance == null) instance = new Rule2Min();
        return instance;
    }

    private long lastAnyQueryMs = 0;
    private long firstVisitInSessionMs = 0;
    private boolean deliberateReported = false;
    private int naiveCountInWindow = 0;
    private String windowKey = null;

    public synchronized Result onBlockedQuery(String windowKey) {
        long now = System.currentTimeMillis();

        // Sang khung mới → reset bộ đếm vào nhầm
        if (windowKey != null && !windowKey.equals(this.windowKey)) {
            this.windowKey = windowKey;
            this.naiveCountInWindow = 0;
        }

        // Gộp 15s
        if (now - lastAnyQueryMs <= GAP_MS) {
            lastAnyQueryMs = now;
            return Result.NONE;
        }
        lastAnyQueryMs = now;

        // Visit mới
        boolean newSession = firstVisitInSessionMs == 0
                || now - firstVisitInSessionMs > SESSION_MS;

        if (newSession) {
            // Phiên cũ kết thúc → coi là "vào nhầm"
            if (firstVisitInSessionMs != 0) {
                naiveCountInWindow++;
                if (naiveCountInWindow >= 3) {
                    firstVisitInSessionMs = now;
                    deliberateReported = false;
                    return Result.NAIVE_REPEAT_3;
                }
            }
            firstVisitInSessionMs = now;
            deliberateReported = false;
            return Result.BLOCKED_VISIT;
        }

        // Trong phiên 2 phút → đỏ (chỉ phát 1 lần)
        if (!deliberateReported) {
            deliberateReported = true;
            return Result.DELIBERATE_ACCESS;
        }
        return Result.NONE;
    }

    /** Reset khi VPN tắt hoặc app restart (dùng cho dev). */
    public synchronized void reset() {
        lastAnyQueryMs = 0;
        firstVisitInSessionMs = 0;
        deliberateReported = false;
        naiveCountInWindow = 0;
        windowKey = null;
    }
}