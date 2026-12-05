package vn.quankhu.baove.app.data;

import android.content.Context;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.BlocklistResponse;
import vn.quankhu.baove.app.util.Prefs;

public final class BlocklistSyncManager {
    private static final String TAG = "BlocklistSync";

    public interface CallbackResult {
        void onDone(boolean ok, int version, int count, String error);
    }

    private BlocklistSyncManager() {}

    public static void sync(Context ctx, CallbackResult cb) {
        try {
            ApiClient.get(ctx).getBlocklist().enqueue(new Callback<BlocklistResponse>() {
                @Override
                public void onResponse(Call<BlocklistResponse> call, Response<BlocklistResponse> res) {
                    if (!res.isSuccessful() || res.body() == null) {
                        cb.onDone(false, Prefs.getBlocklistVersion(ctx), 0,
                                "HTTP " + res.code());
                        return;
                    }
                    BlocklistResponse body = res.body();
                    List<BlockedDomain> list = new ArrayList<>();
                    if (body.domains != null) {
                        for (BlocklistResponse.DomainItem d : body.domains) {
                            if (d.domain != null && !d.domain.isEmpty()) {
                                list.add(new BlockedDomain(d.domain.toLowerCase(), d.category));
                            }
                        }
                    }
                    Executors.newSingleThreadExecutor().execute(() -> {
                        try {
                            BlockedDomainDao dao = AppDatabase.get(ctx).blocklistDao();
                            dao.clearAll();
                            dao.insertAll(list);
                            Prefs.setBlocklistVersion(ctx, body.version);
                            Log.i(TAG, "Synced " + list.size() + " domains, version=" + body.version);
                            cb.onDone(true, body.version, list.size(), null);
                        } catch (Exception e) {
                            Log.e(TAG, "DB error", e);
                            cb.onDone(false, Prefs.getBlocklistVersion(ctx), 0, e.getMessage());
                        }
                    });
                }

                @Override
                public void onFailure(Call<BlocklistResponse> call, Throwable t) {
                    Log.e(TAG, "Sync fail", t);
                    cb.onDone(false, Prefs.getBlocklistVersion(ctx), 0, t.getMessage());
                }
            });
        } catch (Exception e) {
            cb.onDone(false, Prefs.getBlocklistVersion(ctx), 0, e.getMessage());
        }
    }
}