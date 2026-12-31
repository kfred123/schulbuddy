package de.schulbuddy;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class SecureStorage {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String API_KEY_ALIAS = "schulbuddy.gemini.api-key.v1";
    private static final String CONTENT_ALIAS = "schulbuddy.local-content.v1";
    private final SharedPreferences preferences;

    SecureStorage(Context context) {
        preferences = context.getSharedPreferences("secure_settings", Context.MODE_PRIVATE);
    }

    String getApiKey() throws Exception {
        String encoded = preferences.getString("gemini_api_key", null);
        if (encoded == null) {
            return null;
        }
        return new String(decrypt(API_KEY_ALIAS, Base64.decode(encoded, Base64.NO_WRAP)),
                StandardCharsets.UTF_8);
    }

    void setApiKey(String apiKey) throws Exception {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            if (!preferences.edit().remove("gemini_api_key").commit()) {
                throw new IllegalStateException("Der API-Schlüssel konnte nicht entfernt werden.");
            }
            return;
        }
        String encoded = Base64.encodeToString(
                encrypt(API_KEY_ALIAS, apiKey.trim().getBytes(StandardCharsets.UTF_8)),
                Base64.NO_WRAP);
        if (!preferences.edit().putString("gemini_api_key", encoded).commit()) {
            throw new IllegalStateException("Der API-Schlüssel konnte nicht gespeichert werden.");
        }
    }

    byte[] encryptContent(byte[] plaintext) throws Exception {
        return encrypt(CONTENT_ALIAS, plaintext);
    }

    byte[] decryptContent(byte[] encrypted) throws Exception {
        return decrypt(CONTENT_ALIAS, encrypted);
    }

    private static byte[] encrypt(String alias, byte[] plaintext) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(alias));
        byte[] iv = cipher.getIV();
        byte[] ciphertext = cipher.doFinal(plaintext);
        ByteArrayOutputStream output = new ByteArrayOutputStream(iv.length + ciphertext.length);
        output.write(iv);
        output.write(ciphertext);
        Arrays.fill(plaintext, (byte) 0);
        return output.toByteArray();
    }

    private static byte[] decrypt(String alias, byte[] encrypted) throws Exception {
        if (encrypted.length <= 12) {
            throw new IllegalStateException("Die verschlüsselten Daten sind unvollständig.");
        }
        byte[] iv = Arrays.copyOfRange(encrypted, 0, 12);
        byte[] ciphertext = Arrays.copyOfRange(encrypted, 12, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(alias), new GCMParameterSpec(128, iv));
        return cipher.doFinal(ciphertext);
    }

    private static synchronized SecretKey getOrCreateKey(String alias) throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(alias)) {
            return ((KeyStore.SecretKeyEntry) keyStore.getEntry(alias, null)).getSecretKey();
        }
        KeyGenerator keyGenerator =
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        keyGenerator.init(new KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return keyGenerator.generateKey();
    }
}
