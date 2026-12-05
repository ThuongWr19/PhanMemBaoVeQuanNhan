package vn.quankhu.baove.app.data;

import android.content.Context;
import android.util.Log;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
            Executors.newSingleThreadExecutor().execute(() -> {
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

        Executors.newSingleThreadExecutor().execute(() -> {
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
                        // ⬇️ CHUYỂN SANG BACKGROUND THREAD ĐỂ GỌI ROOM
                        Executors.newSingleThreadExecutor().execute(() -> {
                            try {
                                if (res.isSuccessful()) {
                                    dao.deleteByCodes(codes);
                                    Log.i(TAG, "flushed " + codes.size() + " events OK");
                                } else {
                                    dao.incrementAttempts(codes);
                                    Log.w(TAG, "flush HTTP " + res.code());
                                }
                            } catch (Exception ex) {
                                Log.e(TAG, "DB error in onResponse", ex);
                            } finally {
                                uploading.set(false);
                            }
                        });
                    }

                    @Override
                    public void onFailure(Call<EventBatchResponse> call, Throwable t) {
                        // ⬇️ CHUYỂN SANG BACKGROUND THREAD ĐỂ GỌI ROOM
                        Executors.newSingleThreadExecutor().execute(() -> {
                            try {
                                dao.incrementAttempts(codes);
                                Log.w(TAG, "flush fail: " + t.getMessage());
                            } catch (Exception ex) {
                                Log.e(TAG, "DB error in onFailure", ex);
                            } finally {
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
}