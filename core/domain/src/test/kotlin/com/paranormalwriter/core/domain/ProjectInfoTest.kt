package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ProjectInfoTest {

    @Test
    fun `app name is Paranormal Writer`() {
        assertEquals("Paranormal Writer", ProjectInfo.appName())
        assertEquals("Paranormal Writer", ProjectInfo.APP_NAME)
    }
}
