package vn.quankhu.baove.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Lưu trữ mã hóa bằng Android Keystore (AES/GCM), không cần thư viện ngoài.
 * Có cache bộ nhớ để tránh thao tác Keystore lặp lại (OfficerAlertService gọi JWT rất thường xuyên).
 */
public final class SecureStore {

    private static final String TAG = "SecureStore";
    private static final String PREF = "baove_secure";
    private static final String ALIAS = "baove_secure_v1";
    private static final String TRANSFORM = "AES/GCM/NoPadding";
    private static final int IV_LEN = 12;
    private static final int TAG_LEN = 128;

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    private SecureStore() {}

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String get(Context ctx, String key) {
        String cached = CACHE.get(key);
        if (cached != null) return cached;

        String raw = sp(ctx).getString(key, null);
        if (raw == null) return null;

        try {
            byte[] all = Base64.decode(raw, Base64.NO_WRAP);
            if (all.length <= IV_LEN) return null;

            byte[] iv = new byte[IV_LEN];
            System.arraycopy(all, 0, iv, 0, IV_LEN);
            byte[] cipherBytes = new byte[all.length - IV_LEN];
            System.arraycopy(all, IV_LEN, cipherBytes, 0, cipherBytes.length);

            Cipher cipher = Cipher.getInstance(TRANSFORM);
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(TAG_LEN, iv));
            String value = new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);

            CACHE.put(key, value);
            return value;
        } catch (Exception e) {
            Log.w(TAG, "Giải mã thất bại cho key=" + key + ": " + e.getMessage());
            sp(ctx).edit().remove(key).apply();
            return null;
        }
    }

    public static void put(Context ctx, String key, String value) {
        if (value == null) {
            remove(ctx, key);
            return;
        }
        try {
            byte[] iv = new byte[IV_LEN];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORM);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(), new GCMParameterSpec(TAG_LEN, iv));
            byte[] enc = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));

            byte[] all = new byte[iv.length + enc.length];
            System.arraycopy(iv, 0, all, 0, iv.length);
            System.arraycopy(enc, 0, all, iv.length, enc.length);

            sp(ctx).edit().putString(key, Base64.encodeToString(all, Base64.NO_WRAP)).apply();
            CACHE.put(key, value);
        } catch (Exception e) {
            Log.e(TAG, "Mã hóa thất bại key=" + key, e);
        }
    }

    public static void remove(Context ctx, String key) {
        CACHE.remove(key);
        sp(ctx).edit().remove(key).apply();
    }

    private static SecretKey secretKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);

        if (ks.containsAlias(ALIAS)) {
            return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
        }

        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(false)
                .build());
        return kg.generateKey();
    }
}