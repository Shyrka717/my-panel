package app.obhod.security

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Base64
import app.obhod.BuildConfig
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Anti-tamper / anti-copy checks for the owner's own build:
 *  - the APK signing certificate must match the one baked in at build time;
 *  - the license key must be a valid signature over this device's id.
 *
 * Both checks are disabled when the corresponding build secret is empty (debug
 * builds), so local development is not blocked.
 */
object Integrity {

    enum class State { OK, BAD_SIGNATURE, NO_LICENSE, BAD_LICENSE }

    /** Stable id shown to the user; license keys are issued against its normalized form. */
    @SuppressLint("HardwareIds")
    fun deviceId(context: Context): String {
        val ssaid = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: ""
        val certDigest = signingCertSha256(context) ?: ""
        val raw = "$ssaid|${context.packageName}|$certDigest"
        val h = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return h.copyOf(10).joinToString("") { "%02X".format(it) }
            .chunked(4).joinToString("-")
    }

    fun check(context: Context, licenseKey: String): State {
        if (!signatureValid(context)) return State.BAD_SIGNATURE
        val pubB64 = BuildConfig.LICENSE_PUBKEY
        if (pubB64.isBlank()) return State.OK
        if (licenseKey.isBlank()) return State.NO_LICENSE
        return if (licenseValid(context, pubB64, licenseKey)) State.OK else State.BAD_LICENSE
    }

    private fun signatureValid(context: Context): Boolean {
        val expected = BuildConfig.CERT_SHA256
        if (expected.isBlank()) return true
        return signingCertSha256(context)?.equals(expected, ignoreCase = true) == true
    }

    private fun licenseValid(context: Context, pubB64: String, licenseKey: String): Boolean = runCatching {
        val pubBytes = Base64.decode(pubB64, Base64.DEFAULT)
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(pubBytes))
        val msg = deviceId(context).replace("-", "").uppercase().toByteArray()
        val sig = Base64.decode(licenseKey.trim(), Base64.DEFAULT)
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(msg)
            verify(sig)
        }
    }.getOrDefault(false)

    private fun signingCertSha256(context: Context): String? = runCatching {
        val pm = context.packageManager
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val s = info.signingInfo ?: return null
            if (s.hasMultipleSigners()) s.apkContentsSigners else s.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        } ?: return null
        val md = MessageDigest.getInstance("SHA-256")
        certs.firstOrNull()?.let { md.digest(it.toByteArray()).joinToString("") { b -> "%02X".format(b) } }
    }.getOrNull()
}
