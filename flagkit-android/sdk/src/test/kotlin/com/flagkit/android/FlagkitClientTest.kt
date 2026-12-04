package com.flagkit.android

import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FlagkitClientTest {
    @Test
    fun loadsFlagsIdentityAnalyticsAndIgnoresSsePayloads() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""[{"key":"checkout","enabled":true,"value":"default","reason":"ENVIRONMENT","variation":null}]"""))
        server.enqueue(MockResponse().setBody("""{"identityId":"id-1","identifier":"user-1","flags":[{"key":"checkout","enabled":true,"value":"first","reason":"SEGMENT","variation":null}]}"""))
        server.enqueue(MockResponse().setBody("""{"identityId":"id-1","identifier":"user-1","flags":[{"key":"checkout","enabled":true,"value":"beta","reason":"SEGMENT","variation":null}]}"""))
        server.enqueue(MockResponse().setResponseCode(202).setBody("""{"status":"accepted"}"""))
        server.start()
        val client = FlagkitClient(server.url("/").toString().removeSuffix("/"), "env-key")
        try {
            val flags = client.getFeatureFlags()
            assertEquals("default", flags.single().value)
            assertTrue(client.hasFeatureFlag("checkout"))
            assertEquals("default", client.getValueForFeature("checkout"))
            val identity = client.getIdentityFlags("user-1")
            assertEquals("SEGMENT", identity.single().reason)
            val trait = client.setTrait("user-1", "plan", "beta")
            assertEquals("beta", trait.single().value)
            client.postAnalytics(mapOf("checkout" to 2))
            val analytics = server.takeRequest()
            server.takeRequest()
            server.takeRequest()
            val posted = server.takeRequest()
            assertEquals("env-key", analytics.getHeader("X-Environment-Key"))
            assertTrue(posted.body.readUtf8().contains("checkout"))
            assertTrue(client.refetchRequired("environment_updated"))
            assertTrue(!client.refetchRequired("flag_payload"))
        } finally {
            server.shutdown()
        }
    }
}
