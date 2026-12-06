package vn.quankhu.baove.app;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;

import vn.quankhu.baove.app.rule.Rule2Min;

public class Rule2MinTest {

    private AtomicLong now;
    private Rule2Min rule;

    @Before
    public void setUp() {
        now = new AtomicLong(1_000_000L);
        rule = new Rule2Min(now::get);
    }

    @After
    public void tearDown() {
        rule.reset();
    }

    private void advance(long ms) { now.addAndGet(ms); }

    @Test
    public void firstVisit_isBlockedVisit() {
        assertEquals(Rule2Min.Result.BLOCKED_VISIT, rule.onBlockedQuery("w1"));
    }

    @Test
    public void repeatWithin15s_isMergedToNone() {
        rule.onBlockedQuery("w1");
        advance(10_000);
        assertEquals(Rule2Min.Result.NONE, rule.onBlockedQuery("w1"));
    }

    @Test
    public void repeatAfter16s_inSession_isDeliberateAccess() {
        rule.onBlockedQuery("w1");
        advance(16_000);
        assertEquals(Rule2Min.Result.DELIBERATE_ACCESS, rule.onBlockedQuery("w1"));
    }

    @Test
    public void deliberateAccess_firesOnlyOncePerSession() {
        rule.onBlockedQuery("w1");
        advance(16_000);
        assertEquals(Rule2Min.Result.DELIBERATE_ACCESS, rule.onBlockedQuery("w1"));
        advance(16_000);
        assertEquals(Rule2Min.Result.NONE, rule.onBlockedQuery("w1"));
        advance(16_000);
        assertEquals(Rule2Min.Result.NONE, rule.onBlockedQuery("w1"));
    }

    @Test
    public void threeReturnsInSameWindow_triggersNaiveRepeat3() {
        assertEquals(Rule2Min.Result.BLOCKED_VISIT, rule.onBlockedQuery("w1"));
        advance(130_000);   // return #1
        assertEquals(Rule2Min.Result.BLOCKED_VISIT, rule.onBlockedQuery("w1"));
        advance(130_000);   // return #2
        assertEquals(Rule2Min.Result.BLOCKED_VISIT, rule.onBlockedQuery("w1"));
        advance(130_000);   // return #3 → YELLOW
        assertEquals(Rule2Min.Result.NAIVE_REPEAT_3, rule.onBlockedQuery("w1"));
        advance(130_000);   // sau đó không được spam
        assertEquals(Rule2Min.Result.BLOCKED_VISIT, rule.onBlockedQuery("w1"));
    }

    @Test
    public void newWindow_resetsNaiveCount() {
        rule.onBlockedQuery("w1"); // Lần đầu (không tính naive)
        advance(130_000); rule.onBlockedQuery("w1"); // naive=1
        advance(130_000); rule.onBlockedQuery("w1"); // naive=2

        // Đổi sang window mới (ví dụ: sang giờ khác)
        advance(130_000); rule.onBlockedQuery("w2"); // naive=1 (do có session cũ)
        advance(130_000); rule.onBlockedQuery("w2"); // naive=2

        advance(130_000);
        // Lần này là lần vào nhầm thứ 3 trong window mới -> Phải báo động
        assertEquals(Rule2Min.Result.NAIVE_REPEAT_3, rule.onBlockedQuery("w2"));

        // Kiểm tra xem sau khi báo động có bị spam tiếp không
        advance(130_000);
        assertEquals(Rule2Min.Result.BLOCKED_VISIT, rule.onBlockedQuery("w2"));
    }
}