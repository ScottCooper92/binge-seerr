package com.cooper.binge.companion.seerr.demo

import com.cooper.binge.companion.seerr.seerr.PERMISSION_REQUEST
import com.cooper.binge.companion.seerr.seerr.SeerrDownloadStatusDto
import com.cooper.binge.companion.seerr.seerr.SeerrIssueCommentDto
import com.cooper.binge.companion.seerr.seerr.SeerrIssueStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrIssueTypeCode
import com.cooper.binge.companion.seerr.seerr.SeerrJobDto
import com.cooper.binge.companion.seerr.seerr.SeerrMediaStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestStatusCode
import com.cooper.binge.companion.seerr.seerr.SeerrRequestUserDto
import com.cooper.binge.companion.seerr.seerr.SeerrUserDto
import java.time.Duration
import java.time.Instant

/** A made-up show has this many seasons: enough for a request for any ordinary show's seasons. A longer-running one is not checked. */
private const val MADE_UP_SEASONS = 10
private const val WATCHLIST_SEED = 3
private const val ADMIN = 2
private const val LOCAL_USER = 2
private const val JELLYFIN_USER = 3

/** One request in the demo. [download] is set while it is being fetched, which is what the hub's strip and the request page show. */
internal class DemoRequest(
    val id: Int,
    val title: DemoTitle,
    var status: SeerrRequestStatusCode,
    val requestedBy: Int,
    val createdAt: Instant,
    var updatedAt: Instant,
    var seasons: List<Int> = emptyList(),
    var download: Boolean = false,
    var modifiedBy: Int? = null,
    val profileId: Int = DEMO_PROFILE_ID,
    val is4k: Boolean = false,
    val serverId: Int = if (is4k) DEMO_4K_SERVER_ID else DEMO_SERVER_ID,
    /** The queue entries this request is fetched through, where the seed sets them; null is one plain download. */
    val queue: List<SeerrDownloadStatusDto>? = null,
)

internal class DemoIssue(
    val id: Int,
    val title: DemoTitle,
    val type: SeerrIssueTypeCode,
    var status: SeerrIssueStatusCode,
    val createdBy: Int,
    val createdAt: Instant,
    var updatedAt: Instant,
    val comments: MutableList<SeerrIssueCommentDto> = mutableListOf(),
)

internal class DemoBlock(
    val id: Int,
    val title: DemoTitle,
    val blockedBy: Int,
    val createdAt: Instant,
)

/**
 * Everything the demo server holds, seeded for a first look: pending requests, two downloading, a failed one and a declined
 * one, an open issue with a short thread, and three users. [clock] is when "now" is, so the seed reads as recent however
 * long ago the app was built.
 */
internal class DemoData(
    private val clock: () -> Instant,
) {
    val users = seedUsers().toMutableList()

    /** True while the demo is viewed as a user who may only request, not as the administrator it seeds. */
    var viewer = false
        private set
    val requests = mutableListOf<DemoRequest>()
    val issues = mutableListOf<DemoIssue>()
    val blocklist = mutableListOf<DemoBlock>()

    /** The signed-in user's watchlist, in the order titles were added, seeded with the first few films. */
    val watchlist = DEMO_TITLES.filter { it.isMovie }.take(WATCHLIST_SEED).toMutableList()

    /** When each title on [watchlist] was added: Seerr's own list dates its items, and an undated one reads as Plex's. */
    val watchlistAdded: MutableMap<DemoTitle, Instant> =
        watchlist.withIndex().associateTo(mutableMapOf()) { (index, title) -> title to clock().minus(Duration.ofDays(index + 1L)) }
    val resources = seedResources()
    val jobs = seedJobs().toMutableList()
    private val madeUp = mutableMapOf<Pair<String, Int>, DemoTitle>()
    private val mediaOverrides = mutableMapOf<Int, SeerrMediaStatusCode>()
    private var nextRequest = 1
    private var nextIssue = 1
    private var nextComment = 1
    private var nextBlock = 1

    init {
        seed()
    }

    fun now(): Instant = clock()

    /**
     * The title for a TMDB id. Binge can ask about any film, so one the demo has no data for is made up on first use: named
     * from a short table of well-known titles, or "Requested title". It then behaves like the rest: it can be requested, and
     * its status follows its requests.
     */
    fun titleFor(
        mediaType: String,
        tmdbId: Int,
    ): DemoTitle =
        (DEMO_TITLES + DEMO_UPCOMING_FILM).firstOrNull { it.tmdbId == tmdbId && it.mediaType == mediaType }
            ?: madeUp.getOrPut(mediaType to tmdbId) { madeUpTitle(resources.nextId(), mediaType, tmdbId) }

    fun titleForMedia(mediaId: Int): DemoTitle? = (DEMO_TITLES + DEMO_UPCOMING_FILM + madeUp.values).firstOrNull { it.mediaId == mediaId }

    fun user(id: Int?): SeerrRequestUserDto? =
        users.firstOrNull { it.id == id }?.let {
            SeerrRequestUserDto(id = it.id, displayName = it.displayName, email = it.email, permissions = it.permissions)
        }

    fun add(
        title: DemoTitle,
        by: Int,
        status: SeerrRequestStatusCode = SeerrRequestStatusCode.Pending,
        seasons: List<Int> = emptyList(),
        agoHours: Long = 0,
        profileId: Int = DEMO_PROFILE_ID,
        is4k: Boolean = false,
        queue: List<SeerrDownloadStatusDto>? = null,
    ): DemoRequest {
        val at = now().minus(Duration.ofHours(agoHours))
        return DemoRequest(nextRequest++, title, status, by, at, at, seasons, profileId = profileId, is4k = is4k, queue = queue)
            .also { requests += it }
    }

    /** Views the demo as a user who may only request, or as the administrator again; the signed-in user's permissions follow. */
    fun viewAs(viewer: Boolean) {
        this.viewer = viewer
        val at = users.indexOfFirst { it.id == DEMO_USER_ID }
        users[at] = users[at].copy(permissions = if (viewer) PERMISSION_REQUEST else ADMIN)
    }

    fun addIssue(
        title: DemoTitle,
        type: SeerrIssueTypeCode,
        by: Int,
        message: String,
        agoHours: Long = 0,
    ): DemoIssue {
        val at = now().minus(Duration.ofHours(agoHours))
        val issue = DemoIssue(nextIssue++, title, type, SeerrIssueStatusCode.Open, by, at, at)
        comment(issue, by, message, agoHours)
        return issue.also { issues += it }
    }

    fun comment(
        issue: DemoIssue,
        by: Int,
        message: String,
        agoHours: Long = 0,
    ): SeerrIssueCommentDto {
        val at = now().minus(Duration.ofHours(agoHours))
        val comment = SeerrIssueCommentDto(nextComment++, message, at.toString(), at.toString(), user(by))
        issue.comments += comment
        issue.updatedAt = at
        return comment
    }

    fun block(
        title: DemoTitle,
        by: Int,
        agoHours: Long = 0,
    ) {
        if (blocklist.none { it.title == title }) blocklist += DemoBlock(nextBlock++, title, by, now().minus(Duration.ofHours(agoHours)))
        requests.removeAll { it.title == title }
        mediaOverrides.remove(title.tmdbId)
    }

    fun unblock(tmdbId: Int) = blocklist.removeAll { it.title.tmdbId == tmdbId }

    fun setMediaStatus(
        title: DemoTitle,
        status: SeerrMediaStatusCode,
    ) {
        mediaOverrides[title.tmdbId] = status
        val done = status == SeerrMediaStatusCode.Available
        requests.filter { it.title == title && it.status == SeerrRequestStatusCode.Approved }.forEach {
            it.download = false
            if (done) it.status = SeerrRequestStatusCode.Completed
        }
    }

    fun forget(title: DemoTitle) {
        requests.removeAll { it.title == title }
        issues.removeAll { it.title == title }
        mediaOverrides.remove(title.tmdbId)
    }

    /** What the server would report for [title]: blocked, set by hand, or read from its requests. */
    fun mediaStatus(title: DemoTitle): SeerrMediaStatusCode {
        val own = requests.filter { it.title == title && !it.is4k }
        return when {
            blocklist.any { it.title == title } -> SeerrMediaStatusCode.Blocklisted
            mediaOverrides.containsKey(title.tmdbId) -> mediaOverrides.getValue(title.tmdbId)
            partlyAvailable(title, own) -> SeerrMediaStatusCode.PartiallyAvailable
            own.any { it.status == SeerrRequestStatusCode.Completed } -> SeerrMediaStatusCode.Available
            own.any { it.status == SeerrRequestStatusCode.Approved } -> SeerrMediaStatusCode.Processing
            own.any { it.status == SeerrRequestStatusCode.Pending } -> SeerrMediaStatusCode.Pending
            else -> SeerrMediaStatusCode.Unknown
        }
    }

    private fun seed() {
        SEED_REQUESTS.forEach { seed ->
            val request =
                add(title(seed.title), seed.by, seed.status, seed.seasons, seed.hoursAgo, seed.profileId, seed.is4k, seed.queue)
            if (seed.status == SeerrRequestStatusCode.Approved) {
                request.modifiedBy = DEMO_USER_ID
                request.download = seed.download
            }
            if (seed.status == SeerrRequestStatusCode.Declined) request.modifiedBy = DEMO_USER_ID
        }
        block(title("Parasite"), by = DEMO_USER_ID, agoHours = 48)
        val subtitles =
            addIssue(
                title("Night of the Living Dead"),
                SeerrIssueTypeCode.Subtitles,
                by = 2,
                "The subtitles drift about ten seconds late.",
                agoHours = 20,
            )
        comment(subtitles, DEMO_USER_ID, "Thanks, I will look at the file.", agoHours = 18)
        addIssue(title("Night of the Living Dead"), SeerrIssueTypeCode.Audio, by = 3, "The sound cuts out near the start.", agoHours = 5)
        val flicker =
            addIssue(title("Spirited Away"), SeerrIssueTypeCode.Video, by = 2, "There is a green flicker in one scene.", agoHours = 72)
        comment(flicker, DEMO_USER_ID, "Replaced the file. Please check.", agoHours = 48)
        flicker.status = SeerrIssueStatusCode.Resolved
    }

    private fun title(name: String): DemoTitle = DEMO_TITLES.first { it.title == name }
}

internal fun seedUsers() =
    listOf(
        SeerrUserDto(id = DEMO_USER_ID, displayName = "Alex", email = "alex@example.com", permissions = ADMIN, userType = LOCAL_USER),
        // Sam's account is linked to the demo's Jellyfin, so the administrator has a link to take off: the signed-in user's own is refused.
        SeerrUserDto(
            id = 2,
            displayName = "Sam",
            jellyfinUsername = "Sam",
            email = "sam@example.com",
            permissions = 0,
            userType = JELLYFIN_USER,
            jellyfinUserId = "demo-sam",
        ),
        SeerrUserDto(id = 3, displayName = "Jordan", email = "jordan@example.com", permissions = 0, userType = LOCAL_USER),
    )

private fun seedJobs() =
    listOf(
        SeerrJobDto("jellyfin-recently-added-scan", "Jellyfin recently added scan", "process", "every 5 minutes"),
        SeerrJobDto("jellyfin-full-scan", "Jellyfin full library scan", "process", "daily"),
        SeerrJobDto("availability-sync", "Media availability sync", "process", "every 6 hours"),
        SeerrJobDto("download-sync", "Download sync", "command", "every minute"),
        SeerrJobDto("image-cache-cleanup", "Image cache cleanup", "process", "daily"),
    )

private fun madeUpTitle(
    mediaId: Int,
    mediaType: String,
    tmdbId: Int,
): DemoTitle {
    val known = KNOWN_TITLES.firstOrNull { it.tmdbId == tmdbId && it.mediaType == mediaType }
    return DemoTitle(
        mediaId = mediaId,
        tmdbId = tmdbId,
        mediaType = mediaType,
        title = known?.title ?: "Requested title",
        year = known?.year ?: 0,
        overview = "",
        poster = known?.poster.orEmpty(),
        seasons = if (mediaType == TV_TYPE) MADE_UP_SEASONS else 0,
    )
}
