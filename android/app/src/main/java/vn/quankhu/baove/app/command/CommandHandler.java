package vn.quankhu.baove.app.command;

import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.HashMap;
import java.util.Map;

import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.data.BlocklistSyncManager;
import vn.quankhu.baove.app.schedule.WeekendClock;
import vn.quankhu.baove.app.ui.WaitingApprovalActivity;
import vn.quankhu.baove.app.util.Prefs;
import vn.quankhu.baove.app.vpn.LocalVpnService;

public final class CommandHandler {

    private static final String TAG = "CommandHandler";

    private CommandHandler() {}

    public static void handle(Context ctx, String type, String payload) {
        if (type == null) return;
        Log.i(TAG, "Handle command: " + type);

        switch (type) {
            case "SYNC_SCHEDULE":
                WeekendClock.sync(ctx, null);
                break;

            case "UPDATE_BLOCKLIST":
                BlocklistSyncManager.sync(ctx, (ok, v, c, e) -> { });
                break;

            case "RELEASE":
                handleRelease(ctx.getApplicationContext());
                break;

            case "MESSAGE":
                Prefs.setLastMessage(ctx, payload);
                break;

            default:
                Log.w(TAG, "Unknown command: " + type);
        }
    }

    /**
     * Kết thúc quản lý theo đặc tả 4.3:
     * 1) Ghi trạng thái RELEASED trước (để không sinh cảnh báo đỏ giả)
     * 2) Tắt VPN bảo vệ
     * 3) Tự tắt quyền quản trị thiết bị
     * 4) Báo server đã áp dụng lệnh
     * 5) Mở màn hình thông báo "Đã được phép gỡ"
     */
    private static void handleRelease(Context ctx) {
        boolean already = Prefs.isReleased(ctx);

        Prefs.setLastStatus(ctx, "RELEASED");
        Prefs.setLastMessage(ctx, "Đã được cấp trên cho phép gỡ app. Bạn có thể gỡ cài đặt bình thường.");

        // Tắt VPN (LocalVpnService sẽ bỏ qua cảnh báo vì đã RELEASED)
        try {
            Intent stop = new Intent(ctx, LocalVpnService.class);
            stop.setAction(LocalVpnService.ACTION_STOP);
            ctx.startService(stop);
        } catch (Exception e) {
            Log.w(TAG, "Không dừng được VPN: " + e.getMessage());
        }

        // Tự tắt Device Admin
        try {
            if (AdminManager.isActive(ctx)) {
                DevicePolicyManager dpm =
                        (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (dpm != null) {
                    dpm.removeActiveAdmin(AdminManager.component(ctx));
                    Log.i(TAG, "Đã tự tắt quyền quản trị thiết bị theo lệnh RELEASE");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Không tắt được Device Admin", e);
        }

        if (!already) {
            Prefs.appendPersonalEvent(ctx, "• Kết thúc quản lý: đã được phép gỡ app");
            ackRelease(ctx);
        }

        new Handler(Looper.getMainLooper()).post(() -> {
            try {
                Intent i = new Intent(ctx, WaitingApprovalActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                ctx.startActivity(i);
            } catch (Exception e) {
                Log.w(TAG, "Không mở được màn hình RELEASED: " + e.getMessage());
            }
        });
    }

    private static void ackRelease(Context ctx) {
        String machineCode = Prefs.getMachineCode(ctx);
        String qrSig = Prefs.getQrSignature(ctx);
        if (machineCode == null || qrSig == null) return;

        Map<String, String> body = new HashMap<>();
        body.put("machineCode", machineCode);
        body.put("qrSignature", qrSig);
        body.put("type", "RELEASE");

        try {
            ApiClient.get(ctx).ackCommand(body).enqueue(new retrofit2.Callback<okhttp3.ResponseBody>() {
                @Override
                public void onResponse(retrofit2.Call<okhttp3.ResponseBody> call,
                                       retrofit2.Response<okhttp3.ResponseBody> res) {
                    Log.i(TAG, "Ack RELEASE: HTTP " + res.code());
                }

                @Override
                public void onFailure(retrofit2.Call<okhttp3.ResponseBody> call, Throwable t) {
                    Log.w(TAG, "Ack RELEASE fail: " + t.getMessage());
                }
            });
        } catch (Exception e) {
            Log.w(TAG, "Ack RELEASE crash: " + e.getMessage());
        }
    }
}