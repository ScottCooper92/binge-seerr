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
 * The choice is made once, on first use, and kept for the life of the process, so a flag that changes while the app runs
 * never moves a signed-in user between stores. The registry is chosen when [registryRequested] says so, or when
 * [migrated] says the registry has already taken the connection: it is sticky, so a flag that later reads off does not
 * land the user on a stale old file and sign them out. The old file is left as it is, so a rollback to a build without the
 * registry still finds the connection as it was at the move.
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

    override suspend fun clear() = store().clear()

    override suspend fun signOut() = store().signOut()
}
