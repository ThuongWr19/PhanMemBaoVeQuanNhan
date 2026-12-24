package vn.quankhu.baove.app.util;

import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import vn.quankhu.baove.app.BuildConfig;
import vn.quankhu.baove.app.api.ApiClient;
import vn.quankhu.baove.app.api.dto.AppVersionDto;

/** Hỏi server có bản mới không; việc tải và cài do người dùng tự bấm. */
public final class UpdateChecker {

    private UpdateChecker() {}

    public static void check(AppCompatActivity act) {
        ApiClient.get(act).latestAppVersion().enqueue(new Callback<AppVersionDto>() {
            @Override
            public void onResponse(Call<AppVersionDto> call, Response<AppVersionDto> res) {
                AppVersionDto v = res.body();
                if (act.isFinishing() || act.isDestroyed() || v == null
                        || v.versionCode == null || v.downloadUrl == null
                        || v.versionCode <= BuildConfig.VERSION_CODE) return;
                show(act, v);
            }

            @Override
            public void onFailure(Call<AppVersionDto> call, Throwable t) {
                // mất mạng: lần mở app sau hỏi lại
            }
        });
    }

    private static void show(AppCompatActivity act, AppVersionDto v) {
        boolean mandatory = Boolean.TRUE.equals(v.mandatory);
        String note = v.releaseNote == null || v.releaseNote.isEmpty() ? "" : "\n\n" + v.releaseNote;
        AlertDialog.Builder b = new AlertDialog.Builder(act)
                .setTitle("Có bản cập nhật " + v.versionName)
                .setMessage((mandatory ? "Đây là bản bắt buộc cập nhật." : "Nên cập nhật để được bảo vệ tốt nhất.") + note)
                .setCancelable(!mandatory)
                .setPositiveButton("Tải bản mới", (d, w) -> {
                    String url = v.downloadUrl.startsWith("http") ? v.downloadUrl
                            : Prefs.getBaseUrl(act) + v.downloadUrl;
                    try {
                        act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                    } catch (Exception e) {
                        Toast.makeText(act, "Không mở được trình duyệt", Toast.LENGTH_SHORT).show();
                    }
                });
        if (!mandatory) b.setNegativeButton("Để sau", null);
        b.show();
    }
}
