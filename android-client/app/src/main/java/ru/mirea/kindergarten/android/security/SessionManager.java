package ru.mirea.kindergarten.android.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SessionManager {
    private static final String PREFERENCES = "kindergarten_encrypted_session";
    private static final String REFRESH_TOKEN = "refresh_token";
    private static final String KEY_ALIAS = "kindergarten.refresh.aes";
    private static final byte[] AAD = "kindergarten.refresh.v1".getBytes(StandardCharsets.UTF_8);

    private final SharedPreferences preferences;
    private volatile String accessToken;
    private volatile Runnable expiredListener;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    public String accessToken() {
        return accessToken;
    }

    public void setExpiredListener(Runnable listener) {
        expiredListener = listener;
    }

    public synchronized void expire() {
        clear();
        Runnable listener = expiredListener;
        if (listener != null) listener.run();
    }

    public synchronized boolean hasRefreshToken() {
        return preferences.contains(REFRESH_TOKEN);
    }

    public synchronized String refreshToken() {
        String encoded = preferences.getString(REFRESH_TOKEN, null);
        if (encoded == null) return null;
        try {
            String[] parts = encoded.split(":", 2);
            if (parts.length != 2) throw new GeneralSecurityException("Invalid encrypted session format");
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] ciphertext = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, loadKey(), new GCMParameterSpec(128, iv));
            cipher.updateAAD(AAD);
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            clear();
            throw new SessionStorageException("Не удалось расшифровать сохранённую сессию. Войдите снова.", error);
        }
    }

    public synchronized void saveTokens(String access, String refresh) {
        if (isBlank(access) || isBlank(refresh)) {
            throw new IllegalArgumentException("Сервер вернул неполную сессию");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, loadKey());
            cipher.updateAAD(AAD);
            byte[] encrypted = cipher.doFinal(refresh.getBytes(StandardCharsets.UTF_8));
            String value = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
                    + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP);
            if (!preferences.edit().putString(REFRESH_TOKEN, value).commit()) {
                throw new IllegalStateException("Не удалось сохранить зашифрованную сессию");
            }
            accessToken = access;
        } catch (GeneralSecurityException error) {
            throw new SessionStorageException("Не удалось безопасно сохранить сессию", error);
        }
    }

    public synchronized void clear() {
        accessToken = null;
        if (!preferences.edit().remove(REFRESH_TOKEN).commit()) {
            throw new IllegalStateException("Не удалось очистить сохранённую сессию");
        }
    }

    private SecretKey loadKey() throws GeneralSecurityException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        try {
            keyStore.load(null);
        } catch (IOException error) {
            throw new GeneralSecurityException("Не удалось открыть Android Keystore", error);
        }
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey secretKey) return secretKey;

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static final class SessionStorageException extends RuntimeException {
        public SessionStorageException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
