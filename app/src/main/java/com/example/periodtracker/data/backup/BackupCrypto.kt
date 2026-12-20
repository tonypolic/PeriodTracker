package com.example.periodtracker.data.backup

import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {

    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
    const val CIPHER_LABEL = "AES-256-GCM"
    const val DEFAULT_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun encrypt(plainJson: String, password: String): EncryptedBackupEnvelope {
        require(password.isNotEmpty()) { "Password must not be empty" }

        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val key = deriveKey(password, salt, DEFAULT_ITERATIONS)
        val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))

        val ciphertext = cipher.doFinal(plainJson.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getEncoder()

        return EncryptedBackupEnvelope(
            version = PeriodTrackerBackup.CURRENT_VERSION,
            kdf = KDF_ALGORITHM,
            iterations = DEFAULT_ITERATIONS,
            cipher = CIPHER_LABEL,
            saltBase64 = encoder.encodeToString(salt),
            ivBase64 = encoder.encodeToString(iv),
            ciphertextBase64 = encoder.encodeToString(ciphertext)
        )
    }

    fun decrypt(envelope: EncryptedBackupEnvelope, password: String): String {
        if (password.isEmpty()) {
            throw BackupDecryptionException("Εισαγάγετε τον κωδικό αποκρυπτογράφησης.")
        }
        if (envelope.kdf != KDF_ALGORITHM || envelope.cipher != CIPHER_LABEL) {
            throw BackupDecryptionException("Μη υποστηριζόμενος αλγόριθμος κρυπτογράφησης.")
        }
        if (envelope.iterations !in 10_000..1_000_000) {
            throw BackupDecryptionException("Μη έγκυρες παράμετροι κρυπτογράφησης.")
        }

        val decoder = Base64.getDecoder()
        val salt: ByteArray
        val iv: ByteArray
        val ciphertext: ByteArray
        try {
            salt = decoder.decode(envelope.saltBase64)
            iv = decoder.decode(envelope.ivBase64)
            ciphertext = decoder.decode(envelope.ciphertextBase64)
        } catch (e: IllegalArgumentException) {
            throw BackupDecryptionException("Το κρυπτογραφημένο αρχείο είναι κατεστραμμένο.", e)
        }

        return try {
            val key = deriveKey(password, salt, envelope.iterations)
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val plainBytes = cipher.doFinal(ciphertext)
            String(plainBytes, StandardCharsets.UTF_8)
        } catch (e: AEADBadTagException) {
            throw BackupDecryptionException("Λάθος κωδικός πρόσβασης ή αλλοιωμένο αρχείο.", e)
        } catch (e: GeneralSecurityException) {
            throw BackupDecryptionException("Αποτυχία αποκρυπτογράφησης αρχείου.", e)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            val keyBytes = factory.generateSecret(spec).encoded
            SecretKeySpec(keyBytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
