package vn.quankhu.baove.app.rule;

public interface RuleStateStore {

    RuleState load();

    void save(RuleState state);
}