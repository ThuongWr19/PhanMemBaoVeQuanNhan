package vn.quankhu.baove.app.api;

import android.content.Context;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import vn.quankhu.baove.app.util.Prefs;

public final class ApiClient {
    private static volatile String cachedUrl;
    private static volatile ApiService cachedService;

    private ApiClient() {}

    public static ApiService get(Context ctx) {
        String url = Prefs.getBaseUrl(ctx);
        if (url == null || url.isEmpty()) {
            throw new IllegalStateException("Chưa cấu hình base URL");
        }
        if (cachedService != null && url.equals(cachedUrl)) {
            return cachedService;
        }
        synchronized (ApiClient.class) {
            if (cachedService != null && url.equals(cachedUrl)) {
                return cachedService;
            }
            HttpLoggingInterceptor log = new HttpLoggingInterceptor();
            log.setLevel(HttpLoggingInterceptor.Level.BASIC);
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .addInterceptor(log)
                    .build();
            Retrofit rf = new Retrofit.Builder()
                    .baseUrl(url + "/")
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            cachedUrl = url;
            cachedService = rf.create(ApiService.class);
            return cachedService;
        }
    }

    public static void invalidate() {
        cachedUrl = null;
        cachedService = null;
    }
}