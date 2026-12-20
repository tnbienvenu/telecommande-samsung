package com.optimum.telesamsung

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stockage chiffré (AES-GCM, clé dans l'Android Keystore) des jetons et identifiants.
 * Les anciennes valeurs en clair sont migrées automatiquement à la première lecture.
 */
class SecureStore(private val prefs: SharedPreferences) {

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String? = try {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val data = c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(data, Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }

    private fun decrypt(stored: String): String? = try {
        val raw = Base64.decode(stored, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12))
        String(c.doFinal(raw, 12, raw.size - 12), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }

    /** Enregistre une valeur chiffrée. Retourne false si le chiffrement est impossible. */
    fun put(name: String, value: String): Boolean {
        val enc = encrypt(value) ?: return false
        prefs.edit().putString("sec_$name", enc).remove(name)
            .putLong("sec_${name}_time", System.currentTimeMillis()).apply()
        return true
    }

    fun get(name: String): String? {
        val enc = prefs.getString("sec_$name", null)
        if (enc != null) return decrypt(enc)
        // Ancienne valeur en clair : migration vers le stockage chiffré
        val legacy = prefs.getString(name, null) ?: return null
        put(name, legacy)
        return legacy
    }

    fun remove(name: String) {
        prefs.edit().remove("sec_$name").remove(name).remove("sec_${name}_time").apply()
    }

    /** Date d'enregistrement (ms), ou 0 si inconnue. */
    fun savedAt(name: String): Long = prefs.getLong("sec_${name}_time", 0L)

    private companion object {
        const val ALIAS = "telesamsung_secrets"
    }
}
