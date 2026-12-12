package com.cooper.binge.companion.seerr.auth

import com.cooper.binge.companion.seerr.seerr.SeerrCredentials
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The saved connection, held by the registry once the user has moved there and by the file the released versions wrote until then.
 *
 * The choice is made once, on first use, and kept for the life of the process. The registry is chosen when [registryRequested] says
 * so, or when [migrated] says it already holds the connection, which is sticky so a flag that later reads off does not sign the user
 * out. The import empties the old file once the registry holds the connection, and [clear] on the registry empties it too, so Disconnect leaves nothing of it.
 */
class SwitchingCredentialStore(
    private val legacy: CredentialStore,
    private val registry: CredentialStore,
    private val registryRequested: () -> Boolean,
    private val migrated: suspend () -> Boolean,
) : CredentialStore {
    private val lock = Mutex()
    private var chosen: CredentialStore? = null

    private suspend fun store(): CredentialStore =
        lock.withLock {
            chosen ?: (if (registryRequested() || migrated()) registry else legacy).also { chosen = it }
        }

    override val credentials: Flow<SeerrCredentials?> = flow { emitAll(store().credentials) }

    override val signedOutServer: Flow<String?> = flow { emitAll(store().signedOutServer) }

    override val profile: Flow<StoredProfile?> = flow { emitAll(store().profile) }

    override suspend fun saveProfile(
        credentials: SeerrCredentials,
        profile: StoredProfile,
    ) = store().saveProfile(credentials, profile)

    override suspend fun save(credentials: SeerrCredentials): Boolean = store().save(credentials)

    override suspend fun clear() {
        val chosen = store()
        chosen.clear()
        if (chosen === registry) legacy.clear()
    }

    override suspend fun signOut() = store().signOut()
}
