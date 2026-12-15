package com.oni3xe.cybrlauncher

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import java.security.MessageDigest

/**
 * Who may read the user's own wallpaper photo through [ThemeProvider].
 *
 * A caller is trusted when, for at least one package in its uid, either
 *  1. it is signed with the launcher's own key (the original rule, checked by the system), or
 *  2. its (package name, signing cert) pair is on [ALLOWED]. The package and the cert must match
 *     together; a cert alone never counts. Each Oni app now has its own release key, so this is how
 *     they are recognised.
 *
 * Shared uids: every package in the uid is judged on its own cert; one match is enough.
 *
 * Signer rule ([isAllowed]):
 *  - several current signers (`hasMultipleSigners`): ALL of them must be in that package's allowed set.
 *  - one signer: the current cert or any cert in its rotation lineage (`signingCertificateHistory`)
 *    may be in the allowed set, so an app that later rotates its key still matches while the
 *    lineage includes the allowlisted cert. A lineage can only be extended by the holder of the older key.
 *  - below API 28 there is no lineage: the plain `signatures` are used with the same "all" rule.
 *
 * Digests are SHA-256 of the DER cert, lowercase hex. Public values only.
 */
internal object ThemeCallerTrust {

    /** Release applicationId to its allowed cert SHA-256 digest(s). */
    val ALLOWED: Map<String, Set<String>> = mapOf(
        "com.oni3xe.cybrnotes" to setOf("1cdc9316ed5d7927794e35cb7bcb75c41a697798dd3c7cb601a41c0bff62d134"),
        "com.oni3xe.onicalc" to setOf("ab525910359183ea6f07aa885a68ff576696c3d35285f1dbc30dc4056e409af7"),
        "com.oni3xe.onidocs" to setOf("d218f1a5b3cc4a3b1d760ab07d0727fe197ebf0afb8e7d3611b4374f18e112c2"),
        "com.oni3xe.onifit" to setOf("f2c29eefdb602ced0cabce9f21b7aabd54cc0bfb9098f4303669b74957abdd3b"),
        "com.oni3xe.onikeyboard" to setOf("be91f149f2d6bbe82e0ec642389f6c45829bcf977fc6163002f727db4f96b459"),
        "com.oni3xe.oniplayer" to setOf("0e296ee252883ddf134befd2a0fd25afffbc9232c5cd3d5f6067dbd451ba02cd"),
        "com.oni3xe.onisms" to setOf("b945b238f408d7a7094239434522bfbcb1eab91ebef3e04e489f088f898d8d19"),
        "com.oni3xe.onitracker" to setOf("b42cddd764b0a27005a5bfecd7b5019a73813337b80a8962635e8af3eb9497de"),
    )

    /** A package's signing certs as lowercase-hex SHA-256 digests. */
    class Signers(val multiple: Boolean, val current: Set<String>, val lineage: Set<String>)

    /** Pure matching: [pkg] with [signers] against [allowed]. */
    fun isAllowed(pkg: String, signers: Signers?, allowed: Map<String, Set<String>> = ALLOWED): Boolean {
        val ok = allowed[pkg] ?: return false
        if (signers == null || signers.current.isEmpty()) return false
        return if (signers.multiple) {
            signers.current.all { it in ok }
        } else {
            signers.current.any { it in ok } || signers.lineage.any { it in ok }
        }
    }

    /** True when any package of the calling uid is on the allowlist with its own cert. */
    fun callerAllowed(c: Context, uid: Int): Boolean {
        val pm = c.packageManager
        val pkgs = runCatching { pm.getPackagesForUid(uid) }.getOrNull() ?: return false
        return pkgs.any { isAllowed(it, signersOf(pm, it)) }
    }

    /** True when any package of the calling uid shares the launcher's signing key. */
    fun callerSharesKey(c: Context, uid: Int): Boolean {
        val pm = c.packageManager
        val pkgs = runCatching { pm.getPackagesForUid(uid) }.getOrNull() ?: return false
        return pkgs.any { p ->
            p == c.packageName ||
                runCatching { pm.checkSignatures(c.packageName, p) == PackageManager.SIGNATURE_MATCH }.getOrDefault(false)
        }
    }

    @Suppress("DEPRECATION")
    private fun signersOf(pm: PackageManager, pkg: String): Signers? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES
            val info: PackageInfo = if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(pkg, flags)
            }
            val si = info.signingInfo ?: return@runCatching null
            val current = digests(si.apkContentsSigners)
            val lineage = if (si.hasMultipleSigners()) current else digests(si.signingCertificateHistory).ifEmpty { current }
            Signers(si.hasMultipleSigners(), current, lineage)
        } else {
            val sigs = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
            val d = digests(sigs)
            Signers(d.size > 1, d, d)
        }
    }.getOrNull()

    private fun digests(sigs: Array<Signature>?): Set<String> =
        sigs.orEmpty().map { sha256Hex(it.toByteArray()) }.toSet()

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
