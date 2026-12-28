package com.dirtyredz.householdremote.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class SamsungProtocolTest {
    @Test fun exactProtocolAndTokenEncoding() {
        assertEquals(
            """{"method":"ms.remote.control","params":{"Cmd":"Click","DataOfCmd":"KEY_HOME","Option":"false","TypeOfRemote":"SendRemoteKey"}}""",
            SamsungProtocol.key("KEY_HOME")
        )
        val url = SamsungProtocol.url("192.168.1.5", "a&b")
        assertEquals(8002, url.port)
        assertEquals("/api/v2/channels/samsung.remote.control", url.encodedPath)
        assertEquals("name=VFYgVHVuZXVw&token=a%26b", url.encodedQuery)
        assertEquals("VFYgVHVuZXVw", url.queryParameter("name"))
        assertEquals("a&b", url.queryParameter("token"))
        assertEquals(90_000L, SamsungProtocol.APPROVAL_MS)
    }
}
