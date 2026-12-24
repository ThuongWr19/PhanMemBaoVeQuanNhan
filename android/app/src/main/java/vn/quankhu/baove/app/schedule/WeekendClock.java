package vn.quankhu.baove.app.schedule;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.http.GET;

import vn.quankhu.baove.app.BuildConfig;
import vn.quankhu.baove.app.util.Prefs;

public final class WeekendClock {

    private static final String TAG = "WeekendClock";

    private static volatile Instant cachedStart;
    private static volatile Instant cachedEnd;

    private static volatile long serverTimeAtSyncMs = 0L;
    private static volatile long elapsedRealtimeAtSyncMs = 0L;

    private static volatile boolean loaded = false;

    public interface WeekendApi {
        @GET("/api/public/weekend/active")
        Call<WeekendResponse> getActive(@retrofit2.http.Query("machineCode") String machineCode);
    }

    public static class WeekendResponse {
        public boolean active;
        public String serverTime;
        public String startAt;
        public String endAt;
        public String timezone;
    }

    private WeekendClock() {}

    /**
     * Gọi sớm trong MainActivity, BootReceiver, LocalVpnService, ProtectionWatchService.
     */
    public static synchronized void init(Context ctx) {
        if (loaded) {
            return;
        }

        try {
            String startIso = Prefs.getWeekendStartIso(ctx);
            String endIso = Prefs.getWeekendEndIso(ctx);
            long serverTimeMs = Prefs.getWeekendServerTimeMs(ctx);
            long elapsedMs = Prefs.getWeekendElapsedRealtimeMs(ctx);

            if (startIso != null
                    && endIso != null
                    && serverTimeMs > 0L
                    && elapsedMs > 0L
                    && elapsedMs <= SystemClock.elapsedRealtime()) {

                cachedStart = Instant.parse(startIso);
                cachedEnd = Instant.parse(endIso);
                serverTimeAtSyncMs = serverTimeMs;
                elapsedRealtimeAtSyncMs = elapsedMs;
            } else {
                cachedStart = null;
                cachedEnd = null;
                serverTimeAtSyncMs = 0L;
                elapsedRealtimeAtSyncMs = 0L;
            }
        } catch (Exception e) {
            Log.e(TAG, "init cache fail", e);
        }

        loaded = true;
    }

    public static void sync(Context ctx, Runnable onDone) {
        init(ctx);

        try {
            retrofit2.Retrofit rf = new retrofit2.Retrofit.Builder()
                    .baseUrl(Prefs.getBaseUrl(ctx) + "/")
                    .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                    .build();

            String machineCode = Prefs.getMachineCode(ctx);
            rf.create(WeekendApi.class).getActive(machineCode)
                    .enqueue(new Callback<WeekendResponse>() {
                        @Override
                        public void onResponse(Call<WeekendResponse> call,
                                               Response<WeekendResponse> res) {
                            if (res.isSuccessful() && res.body() != null) {
                                WeekendResponse b = res.body();

                                try {
                                    Instant serverTime = Instant.parse(b.serverTime);
                                    Instant startAt = Instant.parse(b.startAt);
                                    Instant endAt = Instant.parse(b.endAt);

                                    cachedStart = startAt;
                                    cachedEnd = endAt;
                                    serverTimeAtSyncMs = serverTime.toEpochMilli();
                                    elapsedRealtimeAtSyncMs = SystemClock.elapsedRealtime();

                                    Prefs.saveWeekendCache(
                                            ctx,
                                            startAt.toString(),
                                            endAt.toString(),
                                            serverTimeAtSyncMs,
                                            elapsedRealtimeAtSyncMs
                                    );

                                    ProtectionScheduler.scheduleNext(ctx.getApplicationContext());

                                    Log.i(TAG, "Weekend sync OK, active=" + b.active);
                                } catch (Exception e) {
                                    Log.e(TAG, "parse weekend response fail", e);
                                }
                            }

                            if (onDone != null) {
                                onDone.run();
                            }
                        }

                        @Override
                        public void onFailure(Call<WeekendResponse> call, Throwable t) {
                            Log.w(TAG, "Weekend sync fail: " + t.getMessage());

                            if (onDone != null) {
                                onDone.run();
                            }
                        }
                    });
        } catch (Exception e) {
            Log.e(TAG, "sync crash", e);

            if (onDone != null) {
                onDone.run();
            }
        }
    }

    public static boolean isActive() {
        if (cachedStart == null || cachedEnd == null) {
            return fallbackActive();
        }

        long serverNowMs = currentServerNowMs();

        if (serverNowMs == 0L) {
            return fallbackActive();
        }

        Instant now = Instant.ofEpochMilli(serverNowMs);
        return !now.isBefore(cachedStart) && !now.isAfter(cachedEnd);
    }

    /** Số ms tới lúc khung đã lưu bắt đầu; <= 0 nếu đã bắt đầu hoặc chưa có lịch. */
    public static long msUntilStart() {
        long now = currentServerNowMs();
        return cachedStart == null || now == 0L ? 0L : cachedStart.toEpochMilli() - now;
    }

    public static String getCurrentWindowKey() {
        if (cachedStart == null) {
            return null;
        }

        return "FRAME_" + cachedStart.toEpochMilli();
    }

    private static long currentServerNowMs() {
        if (serverTimeAtSyncMs == 0L || elapsedRealtimeAtSyncMs == 0L) {
            return 0L;
        }

        long currentElapsed = SystemClock.elapsedRealtime();

        if (currentElapsed < elapsedRealtimeAtSyncMs) {
            return 0L;
        }

        return serverTimeAtSyncMs + (currentElapsed - elapsedRealtimeAtSyncMs);
    }

    /**
     * Fallback chỉ dùng trong DEBUG để tránh trường hợp chưa sync được server.
     * Bản release nên ưu tiên giờ server.
     */
    private static boolean fallbackActive() {
        if (!BuildConfig.DEBUG) {
            return false;
        }

        try {
            ZonedDateTime now = ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
            DayOfWeek dow = now.getDayOfWeek();
            return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        } catch (Exception e) {
            return false;
        }
    }
}