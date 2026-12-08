package vn.quankhu.baove.app.command;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import vn.quankhu.baove.app.data.BlocklistSyncManager;
import vn.quankhu.baove.app.schedule.WeekendClock;
import vn.quankhu.baove.app.ui.WaitingApprovalActivity;
import vn.quankhu.baove.app.util.Prefs;

public final class CommandHandler {
    private static final String TAG = "CommandHandler";

    public static void handle(Context ctx, String type, String payload) {
        if (type == null) return;
        Log.i(TAG, "Handle command: " + type);
        switch (type) {
            case "SYNC_SCHEDULE":
                WeekendClock.sync(ctx, null);
                break;
            case "UPDATE_BLOCKLIST":
                BlocklistSyncManager.sync(ctx, (ok, v, c, e) -> {});
                break;
            case "RELEASE":
                // Kết thúc quản lý → cho phép gỡ app
                Prefs.setLastStatus(ctx, "RELEASED");
                Prefs.setLastMessage(ctx, "Đã được phép gỡ app");
                Intent i = new Intent(ctx, WaitingApprovalActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                break;
            case "MESSAGE":
                Prefs.setLastMessage(ctx, payload);
                break;
            default:
                Log.w(TAG, "Unknown command: " + type);
        }
    }
}