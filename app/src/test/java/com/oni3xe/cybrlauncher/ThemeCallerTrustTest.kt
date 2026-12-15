package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.ThemeCallerTrust.Signers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCallerTrustTest {
    private val calcCert = "ab525910359183ea6f07aa885a68ff576696c3d35285f1dbc30dc4056e409af7"
    private val docsCert = "d218f1a5b3cc4a3b1d760ab07d0727fe197ebf0afb8e7d3611b4374f18e112c2"
    private val other = "00".repeat(32)
    private val rotated = "11".repeat(32)

    private fun single(cert: String, lineage: Set<String> = setOf(cert)) = Signers(false, setOf(cert), lineage)

    @Test fun packageAndCertTogetherAreAccepted() {
        assertTrue(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", single(calcCert)))
        assertTrue(ThemeCallerTrust.isAllowed("com.oni3xe.onidocs", single(docsCert)))
    }

    @Test fun oniPlayerReleaseCertIsAcceptedOnlyOnItsOwnPackage() {
        val playerCert = "0e296ee252883ddf134befd2a0fd25afffbc9232c5cd3d5f6067dbd451ba02cd"
        assertTrue(ThemeCallerTrust.isAllowed("com.oni3xe.oniplayer", single(playerCert)))
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", single(playerCert)))
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.oniplayer", single(calcCert)))
    }

    @Test fun rightCertOnAnotherPackageIsRejected() {
        // OniDocs' cert on the OniCalc id, and the other way round
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", single(docsCert)))
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onidocs", single(calcCert)))
        assertFalse(ThemeCallerTrust.isAllowed("com.example.evil", single(calcCert)))
    }

    @Test fun rightPackageWithWrongCertIsRejected() {
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", single(other)))
    }

    @Test fun unknownSignersAreRejected() {
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", null))
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", Signers(false, emptySet(), emptySet())))
    }

    @Test fun multipleSignersNeedAllInTheAllowedSet() {
        val allowed = mapOf("a.b" to setOf(calcCert, docsCert))
        assertTrue(ThemeCallerTrust.isAllowed("a.b", Signers(true, setOf(calcCert, docsCert), emptySet()), allowed))
        assertFalse(ThemeCallerTrust.isAllowed("a.b", Signers(true, setOf(calcCert, other), emptySet()), allowed))
        // one allowed cert plus an unknown co-signer is not enough
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", Signers(true, setOf(calcCert, other), setOf(calcCert, other))))
    }

    @Test fun multipleSignersIgnoreLineageHistory() {
        val s = Signers(true, setOf(other, rotated), setOf(calcCert))
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", s))
    }

    @Test fun rotatedKeyWhoseLineageIncludesTheAllowlistedCertIsAccepted() {
        val s = Signers(false, setOf(rotated), setOf(calcCert, rotated))
        assertTrue(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", s))
    }

    @Test fun rotatedKeyWithoutTheAllowlistedCertInItsLineageIsRejected() {
        val s = Signers(false, setOf(rotated), setOf(other, rotated))
        assertFalse(ThemeCallerTrust.isAllowed("com.oni3xe.onicalc", s))
    }

    @Test fun allSevenAppsAreListedWithOneCertEach() {
        assertEquals(
            setOf("cybrnotes", "onicalc", "onidocs", "onifit", "onikeyboard", "oniplayer", "onisms", "onitracker").map { "com.oni3xe.$it" }.toSet(),
            ThemeCallerTrust.ALLOWED.keys,
        )
        ThemeCallerTrust.ALLOWED.values.forEach { set ->
            assertEquals(1, set.size)
            assertTrue(set.single().matches(Regex("[0-9a-f]{64}")))
        }
    }

    @Test fun sha256HexIsLowercaseHex() {
        // SHA-256("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", ThemeCallerTrust.sha256Hex("abc".toByteArray()))
    }

    @Test fun providerKeepsTheSameKeyPathAndNoLongerUsesCallingPackage() {
        val f = listOf(java.io.File("src/main/java"), java.io.File("app/src/main/java")).first { it.exists() }
        val src = java.io.File(f, "com/oni3xe/cybrlauncher/ThemeProvider.kt").readText()
        assertTrue(src.contains("ThemeCallerTrust.callerSharesKey"))
        assertTrue(src.contains("ThemeCallerTrust.callerAllowed"))
        assertFalse(src.contains("callingPackage"))
        // bundled wallpapers are served before any caller check
        assertTrue(src.indexOf("openRawResourceFd") > src.indexOf("callerMayReadPhoto"))
        assertTrue(src.contains("if (id.startsWith(\"custom_\"))"))
    }
}
