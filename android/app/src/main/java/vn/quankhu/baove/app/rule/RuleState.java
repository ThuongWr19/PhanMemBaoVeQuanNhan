package vn.quankhu.baove.app.rule;

public class RuleState {

    public String windowKey;
    public long lastAnyQueryMs;
    public long firstVisitInSessionMs;
    public boolean deliberateReported;
    public boolean lastSessionDeliberate;
    public int naiveCountInWindow;
}