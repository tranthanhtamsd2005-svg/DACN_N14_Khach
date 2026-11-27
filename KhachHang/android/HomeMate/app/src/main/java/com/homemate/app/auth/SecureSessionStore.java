package com.homemate.app.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import com.google.gson.Gson;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Tokens are encrypted with an Android Keystore key before they reach preferences.
 */
public final class SecureSessionStore {
    private static final String ALIAS = "homemate_auth_session_v1";
    private static final String PREFS = "homemate_secure_session";
    private static final String ENTRY = "ciphertext";
    private static final String BOOKING_ENTRY = "pending_booking";
    private final SharedPreferences prefs;
    private final Gson gson = new Gson();

    public SecureSessionStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public void save(AuthApi.Tokens tokens) throws Exception {
        if (tokens == null || tokens.accessToken == null || tokens.refreshToken == null
                || tokens.hetHanSauGiay <= 0) throw new IllegalArgumentException("Invalid session");
        Stored stored = new Stored();
        stored.tokens = tokens;
        stored.expiresAt = System.currentTimeMillis() + tokens.hetHanSauGiay * 1000L;
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] payload = cipher.doFinal(gson.toJson(stored).getBytes(StandardCharsets.UTF_8));
        String value = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + "."
                + Base64.encodeToString(payload, Base64.NO_WRAP);
        if (!prefs.edit().putString(ENTRY, value).commit())
            throw new IllegalStateException("Session storage failed");
    }

    public Stored read() {
        String value = prefs.getString(ENTRY, null);
        if (value == null) return null;
        try {
            String[] parts = value.split("\\.", 2);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(),
                    new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            Stored stored = gson.fromJson(new String(cipher.doFinal(
                    Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8), Stored.class);
            if (stored == null || stored.tokens == null || stored.tokens.refreshToken == null)
                throw new IllegalStateException();
            return stored;
        } catch (Exception ex) {
            clear();
            return null;
        }
    }

    public void clear() {
        prefs.edit().remove(ENTRY).commit();
    }

    /**
     * Keeps an uncertain order request encrypted across process death and OTP re-login.
     */
    public void savePendingBooking(String json) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] payload = cipher.doFinal(json.getBytes(StandardCharsets.UTF_8));
        String value = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + "."
                + Base64.encodeToString(payload, Base64.NO_WRAP);
        if (!prefs.edit().putString(BOOKING_ENTRY, value).commit())
            throw new IllegalStateException("Pending booking storage failed");
    }

    public String readPendingBooking() {
        String value = prefs.getString(BOOKING_ENTRY, null);
        if (value == null) return null;
        try {
            String[] parts = value.split("\\.", 2);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(),
                    new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            clearPendingBooking();
            return null;
        }
    }

    public void clearPendingBooking() {
        prefs.edit().remove(BOOKING_ENTRY).commit();
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    public static final class Stored {
        public AuthApi.Tokens tokens;
        public long expiresAt;
    }
}
