package com.projecterp.pontoweb;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.security.KeyStore;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Chave da cifra local do app (revisão N6, 04/11/2026): o que o app guarda no aparelho (rostos, batidas pendentes, caches)
 * vai cifrado com AES-GCM por uma chave de dados de 256 bits. Essa chave fica gravada EMBRULHADA pela chave mestra do
 * Android Keystore (não sai do hardware/TEE e não vai em backup). O app pede a chave de dados ao abrir e a usa só na memória.
 */
@CapacitorPlugin(name = "Cofre")
public class CofrePlugin extends Plugin {
    private static final String ALIAS = "projecterp_cofre_mestra";
    private static final String PREFS = "projecterp_cofre";
    private static final String CAMPO = "dados";

    @PluginMethod
    public void chave(PluginCall call) {
        try {
            SecretKey mestra = mestra();
            SharedPreferences sp = getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String guardada = sp.getString(CAMPO, null);
            byte[] dados;
            if (guardada == null) {
                dados = new byte[32];
                new SecureRandom().nextBytes(dados);
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.ENCRYPT_MODE, mestra);
                String emb = b64(c.getIV()) + ":" + b64(c.doFinal(dados));
                if (!sp.edit().putString(CAMPO, emb).commit()) throw new IllegalStateException("não gravou a chave");
            } else {
                String[] p = guardada.split(":");
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, mestra, new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
                dados = c.doFinal(Base64.decode(p[1], Base64.NO_WRAP));
            }
            JSObject r = new JSObject();
            r.put("chave", b64(dados));
            java.util.Arrays.fill(dados, (byte) 0);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("Cofre do aparelho indisponível: " + e.getMessage());
        }
    }

    /** chave mestra AES-256 no Android Keystore (criada na primeira vez; nunca sai do Keystore) */
    private static SecretKey mestra() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
            kg.generateKey();
        }
        return (SecretKey) ks.getKey(ALIAS, null);
    }

    private static String b64(byte[] b) { return Base64.encodeToString(b, Base64.NO_WRAP); }
}
