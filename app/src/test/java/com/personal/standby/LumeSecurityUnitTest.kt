package com.personal.standby

import android.content.Intent
import com.personal.standby.alarm.BootReceiver
import com.personal.standby.data.CalendarEventItem
import com.personal.standby.security.MediaUriKind
import com.personal.standby.security.PrivacyRedactor
import com.personal.standby.security.SafeNetworkGuard
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.InetAddress

class LumeSecurityUnitTest {

    @Test
    fun mediaUriClassifierAllowsOnlySafeSchemesAndStandardHttpsPort() {
        assertEquals(
            MediaUriKind.REMOTE_HTTPS,
            SafeNetworkGuard.classifyMediaUri("https://i.scdn.co/image/ab67616d0000b273")
        )
        assertEquals(
            MediaUriKind.REMOTE_HTTPS,
            SafeNetworkGuard.classifyMediaUri("https://is1-ssl.mzstatic.com:443/image/thumb/cover.jpg")
        )
        assertEquals(
            MediaUriKind.LOCAL_CONTENT,
            SafeNetworkGuard.classifyMediaUri("content://com.spotify.music.media/art/1234")
        )
        assertEquals(
            MediaUriKind.LOCAL_CONTENT,
            SafeNetworkGuard.classifyMediaUri("android.resource://com.personal.standby/drawable/ic_lume_mono")
        )

        // Disallowed schemes, userinfo tricks, non-443 ports, and localhost
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("http://i.scdn.co/image/123"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("file:///data/data/com.personal.standby/shared_prefs/a.xml"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("javascript:alert(1)"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("https://user:pass@i.scdn.co/cover.jpg"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("https://i.scdn.co:8443/cover.jpg"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("https://localhost/cover.jpg"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("https://printer.local/cover.jpg"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri("content:///no-authority"))
        assertEquals(MediaUriKind.UNSAFE, SafeNetworkGuard.classifyMediaUri(""))
    }

    @Test
    fun ssrfGuardBlocksLoopbackPrivateMetadataCgnatUlaAndIpv4MappedIpv6() {
        val disallowedLiterals = listOf(
            "0.0.0.0",
            "127.0.0.1",
            "127.255.255.254",
            "10.0.0.1",
            "100.64.0.1",
            "169.254.169.254",
            "172.16.0.1",
            "172.31.255.254",
            "192.168.1.1",
            "198.18.0.1",
            "224.0.0.1",
            "240.0.0.1",
            "::1",
            "::",
            "fc00::1",
            "fd12:3456:789a::1",
            "fe80::1",
            "ff02::1",
            "::ffff:127.0.0.1",
            "::ffff:169.254.169.254",
            "::ffff:192.168.0.10"
        )
        for (ip in disallowedLiterals) {
            val addr = InetAddress.getByName(ip)
            assertTrue("Expected $ip to be disallowed", SafeNetworkGuard.isDisallowedAddress(addr))
        }

        val publicLiterals = listOf(
            "1.1.1.1",
            "8.8.8.8",
            "151.101.1.69",
            "2606:4700:4700::1111"
        )
        for (ip in publicLiterals) {
            val addr = InetAddress.getByName(ip)
            assertFalse("Expected $ip to be allowed", SafeNetworkGuard.isDisallowedAddress(addr))
        }
    }

    @Test
    fun hostRoutabilityRejectsMixedPublicAndPrivateDnsResponses() {
        val mixed = SafeNetworkGuard.isHostPubliclyRoutable("cdn.example.com") {
            arrayOf(InetAddress.getByName("1.1.1.1"), InetAddress.getByName("127.0.0.1"))
        }
        assertFalse(mixed)

        val clean = SafeNetworkGuard.isHostPubliclyRoutable("cdn.example.com") {
            arrayOf(InetAddress.getByName("1.1.1.1"), InetAddress.getByName("8.8.8.8"))
        }
        assertTrue(clean)
    }

    @Test
    fun boundedReaderEnforcesStrictByteCap() {
        val exact = ByteArray(1024) { 0x2A }
        val readOk = SafeNetworkGuard.readBoundedBytes(ByteArrayInputStream(exact), 1024)
        assertArrayEquals(exact, readOk)

        val oversized = ByteArray(1025) { 0x2A }
        val readTooBig = SafeNetworkGuard.readBoundedBytes(ByteArrayInputStream(oversized), 1024)
        assertNull(readTooBig)
    }

    @Test
    fun bootReceiverAllowlistRejectsArbitraryActions() {
        assertTrue(BootReceiver.isAllowedBootAction(Intent.ACTION_BOOT_COMPLETED))
        assertFalse(BootReceiver.isAllowedBootAction(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertTrue(BootReceiver.isAllowedBootAction(Intent.ACTION_TIME_CHANGED))
        assertTrue(BootReceiver.isAllowedBootAction("android.intent.action.TIME_SET"))
        assertTrue(BootReceiver.isAllowedBootAction(Intent.ACTION_TIMEZONE_CHANGED))

        assertFalse(BootReceiver.isAllowedBootAction("com.evil.SPOOFED_ACTION"))
        assertFalse(BootReceiver.isAllowedBootAction(null))
    }

    @Test
    fun privacyRedactorMasksTitlesOnlyWhenEnabledAndLocked() {
        val events = listOf(
            CalendarEventItem("Doctor Appointment", 1000L, 2000L, false, "Today · 3:00 PM"),
            CalendarEventItem("Salary Review", 3000L, 4000L, false, "Tomorrow · 11:00 AM")
        )

        assertTrue(PrivacyRedactor.shouldRedact(privacyEnabled = true, isDeviceLocked = true))
        assertFalse(PrivacyRedactor.shouldRedact(privacyEnabled = true, isDeviceLocked = false))
        assertFalse(PrivacyRedactor.shouldRedact(privacyEnabled = false, isDeviceLocked = true))

        val masked = PrivacyRedactor.redactCalendarEvents(events, redact = true)
        assertEquals(2, masked.size)
        assertEquals(PrivacyRedactor.REDACTED_EVENT_TITLE, masked[0].title)
        assertEquals("Today · 3:00 PM", masked[0].timeLabel)
        assertEquals(PrivacyRedactor.REDACTED_EVENT_TITLE, masked[1].title)

        val unmasked = PrivacyRedactor.redactCalendarEvents(events, redact = false)
        assertEquals("Doctor Appointment", unmasked[0].title)
    }
}
