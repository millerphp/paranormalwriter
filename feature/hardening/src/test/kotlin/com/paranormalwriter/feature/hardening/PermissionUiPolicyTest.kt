package com.paranormalwriter.feature.hardening

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionUiPolicyTest {

    @Test
    fun `empty requirement set proceeds`() {
        assertEquals(PermissionAction.Proceed, PermissionUiPolicy.decide(emptyMap()))
    }

    @Test
    fun `all granted proceeds`() {
        val action = PermissionUiPolicy.decide(
            mapOf(
                AppPermission.RECORD_AUDIO to PermissionStatus.GRANTED,
                AppPermission.POST_NOTIFICATIONS to PermissionStatus.GRANTED,
            ),
        )
        assertEquals(PermissionAction.Proceed, action)
    }

    @Test
    fun `requestable permissions are requested`() {
        val action = PermissionUiPolicy.decide(
            mapOf(
                AppPermission.RECORD_AUDIO to PermissionStatus.REQUESTABLE,
                AppPermission.POST_NOTIFICATIONS to PermissionStatus.GRANTED,
            ),
        )
        assertEquals(PermissionAction.Request(listOf(AppPermission.RECORD_AUDIO)), action)
    }

    @Test
    fun `rationale takes precedence over a plain request`() {
        val action = PermissionUiPolicy.decide(
            mapOf(
                AppPermission.RECORD_AUDIO to PermissionStatus.DENIED_SHOW_RATIONALE,
                AppPermission.POST_NOTIFICATIONS to PermissionStatus.REQUESTABLE,
            ),
        )
        val rationale = action as PermissionAction.ShowRationale
        assertEquals(listOf(AppPermission.RECORD_AUDIO), rationale.permissions)
        assertTrue(rationale.message.contains(PermissionUiPolicy.MIC_RATIONALE))
    }

    @Test
    fun `combined rationale lists both permissions`() {
        val action = PermissionUiPolicy.decide(
            mapOf(
                AppPermission.RECORD_AUDIO to PermissionStatus.DENIED_SHOW_RATIONALE,
                AppPermission.POST_NOTIFICATIONS to PermissionStatus.DENIED_SHOW_RATIONALE,
            ),
        )
        val rationale = action as PermissionAction.ShowRationale
        assertEquals(2, rationale.permissions.size)
        assertTrue(rationale.message.contains(PermissionUiPolicy.MIC_RATIONALE))
        assertTrue(rationale.message.contains(PermissionUiPolicy.NOTIFICATIONS_RATIONALE))
    }

    @Test
    fun `permanent denial guides to settings, even with other states present`() {
        val action = PermissionUiPolicy.decide(
            mapOf(
                AppPermission.RECORD_AUDIO to PermissionStatus.PERMANENTLY_DENIED,
                AppPermission.POST_NOTIFICATIONS to PermissionStatus.DENIED_SHOW_RATIONALE,
            ),
        )
        val open = action as PermissionAction.OpenSettings
        assertEquals(listOf(AppPermission.RECORD_AUDIO), open.blocked)
        assertEquals(PermissionUiPolicy.SETTINGS_GUIDANCE, open.message)
    }

    @Test
    fun `degraded without mic when denied or permanently denied`() {
        assertTrue(
            PermissionUiPolicy.degradedWithoutMic(
                mapOf(AppPermission.RECORD_AUDIO to PermissionStatus.DENIED_SHOW_RATIONALE),
            ),
        )
        assertTrue(
            PermissionUiPolicy.degradedWithoutMic(
                mapOf(AppPermission.RECORD_AUDIO to PermissionStatus.PERMANENTLY_DENIED),
            ),
        )
    }

    @Test
    fun `not degraded when mic granted, requestable, or absent`() {
        assertFalse(
            PermissionUiPolicy.degradedWithoutMic(
                mapOf(AppPermission.RECORD_AUDIO to PermissionStatus.GRANTED),
            ),
        )
        assertFalse(
            PermissionUiPolicy.degradedWithoutMic(
                mapOf(AppPermission.RECORD_AUDIO to PermissionStatus.REQUESTABLE),
            ),
        )
        assertFalse(PermissionUiPolicy.degradedWithoutMic(emptyMap()))
        assertTrue(PermissionUiPolicy.DEGRADED_WITHOUT_MIC.isNotEmpty())
    }

    @Test
    fun `enums and action data members are exercised`() {
        assertEquals(PermissionStatus.GRANTED, PermissionStatus.valueOf("GRANTED"))
        assertEquals(4, PermissionStatus.entries.size)
        assertEquals(AppPermission.RECORD_AUDIO, AppPermission.valueOf("RECORD_AUDIO"))
        assertEquals(2, AppPermission.entries.size)

        val request = PermissionAction.Request(listOf(AppPermission.RECORD_AUDIO))
        assertEquals(listOf(AppPermission.RECORD_AUDIO), request.permissions)
        assertEquals(request, request.copy())
        assertNotEquals(request, PermissionAction.Request(emptyList()))
        assertTrue(request.toString().contains("Request"))
        assertEquals(request.hashCode(), request.copy().hashCode())

        val rationale = PermissionAction.ShowRationale(emptyList(), "m")
        assertEquals("m", rationale.message)
        assertEquals(rationale, rationale.copy())
        assertNotEquals(rationale, rationale.copy(message = "x"))
        assertEquals(emptyList<AppPermission>(), rationale.permissions)
        assertTrue(rationale.hashCode() == rationale.copy().hashCode())
        assertTrue(rationale.toString().contains("ShowRationale"))

        val open = PermissionAction.OpenSettings(emptyList(), "s")
        assertEquals("s", open.message)
        assertEquals(emptyList<AppPermission>(), open.blocked)
        assertEquals(open, open.copy())
        assertNotEquals(open, open.copy(message = "y"))
        assertEquals(open.hashCode(), open.copy().hashCode())
        assertTrue(open.toString().contains("OpenSettings"))

        assertEquals(PermissionAction.Proceed, PermissionAction.Proceed)
    }
}
