package com.talabati.smartauto

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * يتأكد أن التطبيق موقّع بنفس شهادتنا الرسمية (وليس نسخة مُعدَّلة ومُعاد توقيعها من شخص آخر).
 * أي تعديل على الكود يجبر المعدِّل على توقيع النسخة بمفتاحه الخاص، فتتغيّر البصمة هنا وتفشل.
 */
object IntegrityCheck {

    fun isGenuine(context: Context): Boolean {
        return try {
            val hash = currentCertHash(context) ?: return false
            hash.equals(Endpoints.APP_CERT_SHA256, ignoreCase = true)
        } catch (_: Throwable) {
            false
        }
    }

    private fun currentCertHash(context: Context): String? {
        val pm = context.packageManager
        val pkg = context.packageName
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info.signatures
        }
        val sig = signatures?.firstOrNull() ?: return null
        val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
        return digest.joinToString("") { "%02X".format(it) }
    }
}
