package com.suvo.aiko.netcap

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object AikoNetcapCert {
    private const val ALIAS = "aiko_netcap_ca"
    private const val PREFS = "aiko_netcap_prefs"

    enum class Trust {
        NO_CERT,
        SYSTEM,
        ROOT_THIS_BOOT,
        USER,
        NONE
    }

    private fun dir(c: Context) = File(c.filesDir, "netcap_ca").apply { mkdirs() }

    fun certPem(c: Context): String? = File(dir(c), "ca.crt").takeIf { it.exists() }?.readText()

    fun load(c: Context): Pair<String, String>? = runCatching {
        val crt = File(dir(c), "ca.crt")
        val enc = File(dir(c), "ca.key.enc")
        if (!crt.exists() || !enc.exists()) return null
        val bytes = enc.readBytes()
        if (bytes.size <= 12) return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        crt.readText() to String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
    }.getOrNull()

    fun save(c: Context, certPem: String, keyPem: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val out = cipher.iv + cipher.doFinal(keyPem.toByteArray(Charsets.UTF_8))
        File(dir(c), "ca.key.enc").writeBytes(out)
        File(dir(c), "ca.crt").writeText(certPem)
    }

    fun androidName(pem: String): String {
        val md5 = MessageDigest.getInstance("MD5").digest(x509(pem).subjectX500Principal.encoded)
        val v = (md5[0].toLong() and 0xff) or
            ((md5[1].toLong() and 0xff) shl 8) or
            ((md5[2].toLong() and 0xff) shl 16) or
            ((md5[3].toLong() and 0xff) shl 24)
        return String.format("%08x.0", v)
    }

    fun isTrusted(c: Context): Boolean {
        val pem = certPem(c) ?: return false
        val name = androidName(pem)
        return File("/apex/com.android.conscrypt/cacerts/$name").exists() ||
            File("/system/etc/security/cacerts/$name").exists()
    }

    fun trust(c: Context): Trust {
        val pem = certPem(c) ?: return Trust.NO_CERT
        return when {
            isTrusted(c) -> Trust.SYSTEM
            installedThisBoot(c) && android.os.Process.getStartElapsedRealtime() < installedAtElapsed(c) -> Trust.ROOT_THIS_BOOT
            userInstalled(pem) -> Trust.USER
            else -> Trust.NONE
        }
    }

    fun statusText(c: Context): String = when (trust(c)) {
        Trust.NO_CERT -> "No CA certificate generated yet"
        Trust.SYSTEM -> "Trusted in system store (Conscrypt/APEX)"
        Trust.ROOT_THIS_BOOT -> "Installed via root this boot"
        Trust.USER -> "Installed in user certificate store"
        Trust.NONE -> "CA certificate exists but is not trusted yet"
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun x509(pem: String): X509Certificate =
        CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(pem.toByteArray())) as X509Certificate

    private fun userInstalled(pem: String): Boolean = runCatching {
        val want = x509(pem)
        val ks = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
        ks.aliases().toList().any { it.startsWith("user:") && ks.getCertificate(it) == want }
    }.getOrDefault(false)

    private fun bootTime() = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    private fun installedAtElapsed(c: Context): Long =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("cert_at_elapsed", Long.MAX_VALUE)

    private fun installedThisBoot(c: Context): Boolean {
        val at = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("cert_boot", 0L)
        return at != 0L && kotlin.math.abs(at - bootTime()) < 60_000
    }
}
