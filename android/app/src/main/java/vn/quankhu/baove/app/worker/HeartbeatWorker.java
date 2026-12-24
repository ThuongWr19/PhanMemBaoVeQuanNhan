package vn.quankhu.baove.app.worker;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.admin.AdminManager;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.HeartbeatRequest;
import vn.quankhu.baove.app.api.dto.HeartbeatResponse;
import vn.quankhu.baove.app.command.CommandHandler;
import vn.quankhu.baove.app.data.EventQueue;
import vn.quankhu.baove.app.schedule.ProtectionScheduler;
import vn.quankhu.baove.app.schedule.WeekendClock;
import vn.quankhu.baove.app.util.DeviceInfo;
import vn.quankhu.baove.app.util.Prefs;

public class HeartbeatWorker extends Worker {
    private static final String TAG = "HeartbeatWorker";

    public HeartbeatWorker(@NonNull Context ctx, @NonNull WorkerParameters p) {
        super(ctx, p);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        String machineCode = Prefs.getMachineCode(ctx);
        String qrSig = Prefs.getQrSignature(ctx);
        if (machineCode == null || qrSig == null) {
            return Result.success();
        }

        // Lưới an toàn cho báo thức 00:00 thứ Bảy: cập nhật lịch rồi bật bảo vệ nếu đang trong khung
        CountDownLatch synced = new CountDownLatch(1);
        WeekendClock.sync(ctx, synced::countDown);
        try {
            synced.await(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        ProtectionScheduler.ensureRunning(ctx);

        // Thử đẩy events tồn trước
        EventQueue.flush(ctx);

        HeartbeatRequest req = new HeartbeatRequest(
                machineCode, qrSig,
                DeviceInfo.battery(ctx),
                DeviceInfo.network(ctx),
                vn.quankhu.baove.app.BuildConfig.VERSION_NAME,
                Prefs.getBlocklistVersion(ctx),
                Prefs.isVpnRunning(ctx) ? "ON" : "OFF",
                AdminManager.isActive(ctx) ? "ON" : "OFF"
        );

        try {
            ApiClient.get(ctx).postHeartbeat(req).enqueue(new Callback<HeartbeatResponse>() {
                @Override
                public void onResponse(Call<HeartbeatResponse> call, Response<HeartbeatResponse> res) {
                    if (!res.isSuccessful() || res.body() == null) return;
                    HeartbeatResponse body = res.body();
                    if (body.commands != null) {
                        for (HeartbeatResponse.Command cmd : body.commands) {
                            CommandHandler.handle(ctx, cmd.type, cmd.payload);
                        }
                    }
                }

                @Override
                public void onFailure(Call<HeartbeatResponse> call, Throwable t) {
                    Log.w(TAG, "heartbeat fail " + t.getMessage());
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "heartbeat crash", e);
        }
        return Result.success();
    }
}