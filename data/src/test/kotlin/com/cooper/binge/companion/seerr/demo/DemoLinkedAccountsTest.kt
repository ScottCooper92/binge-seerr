package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.SeerrApi
import com.cooper.binge.companion.seerr.seerr.SeerrApiFactory
import com.cooper.binge.companion.seerr.seerr.SeerrLinkJellyfinBody
import com.cooper.binge.companion.seerr.seerr.SeerrLinkPlexBody
import com.cooper.binge.companion.seerr.seerr.SeerrLinkQuickConnectBody
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException

/** The linked accounts calls against the demo, through the real client: each answers as the server does, and a link or unlink shows on the next read. */
class DemoLinkedAccountsTest {
    private val apis = SeerrApiFactory(logRequests = false)

    private fun demo(block: suspend (SeerrApi) -> Unit) = runTest { apis.anonymous(DEMO_ORIGIN, block) }

    private suspend fun code(block: suspend () -> Unit): Int =
        try {
            block()
            fail("expected the call to fail")
            0
        } catch (e: HttpException) {
            e.code()
        }

    @Test
    fun `linking the signed-in user's account shows on their record`() =
        demo { api ->
            assertNull(api.user(DEMO_USER_ID).jellyfinUserId)

            api.linkJellyfinAccount(DEMO_USER_ID, SeerrLinkJellyfinBody("Alex", "secret"))

            val linked = api.user(DEMO_USER_ID)
            assertEquals("Alex", linked.jellyfinUsername)
            assertEquals("demo-alex", linked.jellyfinUserId)
            assertEquals(3, linked.userType)
        }

    @Test
    fun `unlinking another user's account, as the administrator, shows on their record and sets them back to a local user`() =
        demo { api ->
            assertEquals("demo-sam", api.user(2).jellyfinUserId)

            api.unlinkJellyfinAccount(2)

            val unlinked = api.user(2)
            assertNull(unlinked.jellyfinUserId)
            assertNull(unlinked.jellyfinUsername)
            assertEquals(2, unlinked.userType)
        }

    @Test
    fun `Quick Connect links the signed-in user's account too`() =
        demo { api ->
            api.linkJellyfinQuickConnect(DEMO_USER_ID, SeerrLinkQuickConnectBody("secret"))

            assertNotNull(api.user(DEMO_USER_ID).jellyfinUserId)
            assertEquals(400, code { api.linkJellyfinQuickConnect(DEMO_USER_ID, SeerrLinkQuickConnectBody(" ")) })
        }

    @Test
    fun `the server's refusals are its status codes`() =
        demo { api ->
            api.linkJellyfinAccount(DEMO_USER_ID, SeerrLinkJellyfinBody("Alex", "secret"))

            assertEquals("already linked", 422, code { api.linkJellyfinAccount(DEMO_USER_ID, SeerrLinkJellyfinBody("Alex", "secret")) })
            assertEquals("blank sign-in", 401, code { api.linkJellyfinAccount(DEMO_USER_ID, SeerrLinkJellyfinBody("", "")) })
            assertEquals("another user's profile", 403, code { api.linkJellyfinAccount(3, SeerrLinkJellyfinBody("Jordan", "secret")) })
            assertEquals("the primary administrator", 400, code { api.unlinkJellyfinAccount(DEMO_USER_ID) })
            assertEquals("no such user", 404, code { api.unlinkJellyfinAccount(99) })
        }

    @Test
    fun `Plex is refused as the server does on a Jellyfin server, and not as an unserved route`() =
        demo { api ->
            assertEquals(500, code { api.linkPlexAccount(DEMO_USER_ID, SeerrLinkPlexBody("token")) })
            assertEquals(500, code { api.unlinkPlexAccount(2) })
        }

    @Test
    fun `a link and an unlink go back to the seed when the demo is reset`() =
        runTest {
            apis.anonymous(DEMO_ORIGIN) { api ->
                api.linkJellyfinAccount(DEMO_USER_ID, SeerrLinkJellyfinBody("Alex", "secret"))
                api.unlinkJellyfinAccount(2)
            }

            apis.resetDemo()

            apis.anonymous(DEMO_ORIGIN) { api ->
                assertNull(api.user(DEMO_USER_ID).jellyfinUserId)
                assertEquals("demo-sam", api.user(2).jellyfinUserId)
            }
        }
}
