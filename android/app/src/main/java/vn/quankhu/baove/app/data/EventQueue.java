package vn.quankhu.baove.app.data;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.util.Log;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.EventBatchRequest;
import vn.quankhu.baove.app.api.dto.EventBatchResponse;
import vn.quankhu.baove.app.api.dto.EventItemDto;
import vn.quankhu.baove.app.util.Prefs;

public final class EventQueue {
    private static final String TAG = "EventQueue";
    private static final int BATCH = 20;
    private static final long TTL_MS = 7L * 24 * 3600 * 1000;
    private static final AtomicBoolean uploading = new AtomicBoolean(false);

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static boolean networkCallbackRegistered = false;

    private EventQueue() {}

    public static String enqueue(Context ctx, String eventType, String severity,
                                 String domain, String category, String detail) {
        try {
            String code = UUID.randomUUID().toString();
            EventEntity e = new EventEntity(
                    code, eventType, severity,
                    domain, category,
                    Instant.now().toString(), detail,
                    System.currentTimeMillis());
            executor.execute(() -> {
                try {
                    AppDatabase.get(ctx).eventDao().insert(e);
                    Log.i(TAG, "enqueued " + eventType + " code=" + code);
                    flush(ctx);
                } catch (Exception ex) {
                    Log.e(TAG, "enqueue fail", ex);
                }
            });
            return code;
        } catch (Exception ex) {
            Log.e(TAG, "enqueue sync fail", ex);
            return null;
        }
    }

    public static void flush(Context ctx) {
        if (!uploading.compareAndSet(false, true)) return;
        String machineCode = Prefs.getMachineCode(ctx);
        String qrSig = Prefs.getQrSignature(ctx);
        if (machineCode == null || qrSig == null) {
            uploading.set(false);
            return;
        }

        executor.execute(() -> {
            try {
                EventDao dao = AppDatabase.get(ctx).eventDao();
                dao.deleteOlderThan(System.currentTimeMillis() - TTL_MS);

                List<EventEntity> pending = dao.oldest(BATCH);
                if (pending.isEmpty()) {
                    uploading.set(false);
                    return;
                }

                List<EventItemDto> items = new ArrayList<>();
                List<String> codes = new ArrayList<>();
                for (EventEntity p : pending) {
                    items.add(new EventItemDto(p.eventCode, p.eventType, p.severity,
                            p.domain, p.category, p.occurredAt, p.detail));
                    codes.add(p.eventCode);
                }

                EventBatchRequest req = new EventBatchRequest(machineCode, qrSig, items);
                ApiClient.get(ctx).postEvents(req).enqueue(new Callback<EventBatchResponse>() {
                    @Override
                    public void onResponse(Call<EventBatchResponse> call, Response<EventBatchResponse> res) {
                        executor.execute(() -> {
                            try {
                                if (res.isSuccessful()) {
                                    dao.deleteByCodes(codes);
                                    Log.i(TAG, "flushed " + codes.size() + " events OK");
                                    uploading.set(false);
                                    flush(ctx); // Gửi tiếp lô sau nếu thành công
                                } else {
                                    dao.incrementAttempts(codes);
                                    Log.w(TAG, "flush HTTP " + res.code());
                                    uploading.set(false);
                                    // FIX: KHÔNG gọi lại flush(ctx) ở đây để tránh vòng lặp vô tận
                                }
                            } catch (Exception ex) {
                                Log.e(TAG, "DB error in onResponse", ex);
                                uploading.set(false);
                            }
                        });
                    }

                    @Override
                    public void onFailure(Call<EventBatchResponse> call, Throwable t) {
                        executor.execute(() -> {
                            try {
                                dao.incrementAttempts(codes);
                                Log.w(TAG, "flush fail: " + t.getMessage());
                                uploading.set(false);
                                // FIX: KHÔNG gọi lại flush(ctx) ở đây. Chờ đến khi có mạng lại.
                            } catch (Exception ex) {
                                Log.e(TAG, "DB error in onFailure", ex);
                                uploading.set(false);
                            }
                        });
                    }
                });
            } catch (Exception ex) {
                Log.e(TAG, "flush crash", ex);
                uploading.set(false);
            }
        });
    }

    public static void enqueueSync(Context ctx,
                                   String eventType,
                                   String severity,
                                   String domain,
                                   String category,
                                   String detail) {
        try {
            String code = java.util.UUID.randomUUID().toString();

            EventEntity e = new EventEntity(
                    code,
                    eventType,
                    severity,
                    domain,
                    category,
                    java.time.Instant.now().toString(),
                    detail,
                    System.currentTimeMillis()
            );

            AppDatabase.get(ctx).eventDao().insert(e);

        } catch (Exception ex) {
            android.util.Log.e(TAG, "enqueueSync fail", ex);
        }
    }

    public static void flushSync(Context ctx) {
        String machineCode = vn.quankhu.baove.app.util.Prefs.getMachineCode(ctx);
        String qrSig = vn.quankhu.baove.app.util.Prefs.getQrSignature(ctx);

        if (machineCode == null || qrSig == null) {
            return;
        }

        try {
            EventDao dao = AppDatabase.get(ctx).eventDao();

            dao.deleteOlderThan(System.currentTimeMillis() - TTL_MS);

            java.util.List<EventEntity> pending = dao.oldest(BATCH);

            if (pending.isEmpty()) {
                return;
            }

            java.util.List<vn.quankhu.baove.app.api.dto.EventItemDto> items = new java.util.ArrayList<>();
            java.util.List<String> codes = new java.util.ArrayList<>();

            for (EventEntity p : pending) {
                items.add(new vn.quankhu.baove.app.api.dto.EventItemDto(
                        p.eventCode,
                        p.eventType,
                        p.severity,
                        p.domain,
                        p.category,
                        p.occurredAt,
                        p.detail
                ));

                codes.add(p.eventCode);
            }

            vn.quankhu.baove.app.api.dto.EventBatchRequest req =
                    new vn.quankhu.baove.app.api.dto.EventBatchRequest(machineCode, qrSig, items);

            retrofit2.Response<vn.quankhu.baove.app.api.dto.EventBatchResponse> res =
                    ApiClient.get(ctx).postEvents(req).execute();

            if (res.isSuccessful()) {
                dao.deleteByCodes(codes);
            } else {
                dao.incrementAttempts(codes);
            }

        } catch (Exception e) {
            android.util.Log.e(TAG, "flushSync fail", e);
        }
    }

    public static void registerNetworkCallback(Context ctx) {
        if (networkCallbackRegistered) return;

        ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;

        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();

        cm.registerNetworkCallback(request, new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                Log.i(TAG, "Network restored, triggering flush immediately");
                // Tự động đẩy hàng đợi lên server ngay khi có mạng
                flush(ctx.getApplicationContext());
            }
        });

        networkCallbackRegistered = true;
    }
}