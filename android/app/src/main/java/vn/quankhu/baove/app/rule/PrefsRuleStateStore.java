package vn.quankhu.baove.app.rule;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

public class PrefsRuleStateStore implements RuleStateStore {

    private static final String PREF_NAME = "baove_prefs";
    private static final String KEY = "rule2min_state_v1";

    private final SharedPreferences sp;

    public PrefsRuleStateStore(Context ctx) {
        this.sp = ctx.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public RuleState load() {
        RuleState s = new RuleState();

        try {
            String json = sp.getString(KEY, null);

            if (json == null) {
                return s;
            }

            JSONObject o = new JSONObject(json);

            s.windowKey = o.isNull("windowKey") ? null : o.getString("windowKey");
            s.lastAnyQueryMs = o.optLong("lastAnyQueryMs", 0L);
            s.firstVisitInSessionMs = o.optLong("firstVisitInSessionMs", 0L);
            s.deliberateReported = o.optBoolean("deliberateReported", false);
            s.lastSessionDeliberate = o.optBoolean("lastSessionDeliberate", false);
            s.naiveCountInWindow = o.optInt("naiveCountInWindow", 0);

        } catch (Exception ignored) {
        }

        return s;
    }

    @Override
    public void save(RuleState state) {
        if (state == null) {
            return;
        }

        try {
            JSONObject o = new JSONObject();

            if (state.windowKey != null) {
                o.put("windowKey", state.windowKey);
            }

            o.put("lastAnyQueryMs", state.lastAnyQueryMs);
            o.put("firstVisitInSessionMs", state.firstVisitInSessionMs);
            o.put("deliberateReported", state.deliberateReported);
            o.put("lastSessionDeliberate", state.lastSessionDeliberate);
            o.put("naiveCountInWindow", state.naiveCountInWindow);

            sp.edit().putString(KEY, o.toString()).commit();

        } catch (Exception ignored) {
        }
    }
}