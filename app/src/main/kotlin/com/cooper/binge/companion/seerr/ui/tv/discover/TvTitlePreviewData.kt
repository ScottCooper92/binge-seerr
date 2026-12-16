package com.cooper.binge.companion.seerr.ui.tv.discover

import com.binge.designsystem.component.ExternalScore
import com.binge.designsystem.component.ExternalScoreKind
import com.binge.designsystem.component.WatchProviderUi
import com.binge.designsystem.tv.component.TvDetailProviderFilter
import com.binge.designsystem.tv.component.TvInfoGroup
import com.binge.designsystem.tv.template.TvDetailEpisode
import com.binge.designsystem.tv.template.TvDetailSeason
import com.binge.designsystem.tv.template.TvDetailTitle
import com.binge.designsystem.tv.template.TvKeyword
import com.cooper.binge.companion.seerr.discover.TitleAvailability
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.TitleResult
import com.cooper.binge.companion.seerr.discover.title.CreditsDepartment
import com.cooper.binge.companion.seerr.discover.title.TitleCompany
import com.cooper.binge.companion.seerr.discover.title.TitleCredits
import com.cooper.binge.companion.seerr.discover.title.TitlePerson
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.tv.TvWatchHandOff

internal const val PREVIEW_TITLE_NAME = "Hero Movie"
internal const val PREVIEW_SIMILAR_ID = 7
internal const val PREVIEW_COLLECTION_ID = 900
internal const val PREVIEW_COLLECTION_FIRST_ID = 301
internal const val PREVIEW_COLLECTION_FILMS = 3
private const val PREVIEW_CAST = 4
private const val PREVIEW_SIMILAR = 3
private const val PREVIEW_SEASONS = 2
private const val PREVIEW_EPISODES = 3
private const val PREVIEW_CREW_ID = 500
private val PREVIEW_JOBS = listOf("Director", "Writer, Producer", "Original Music Composer", "Director of Photography", "Editor")
private val PREVIEW_SEASON_STATES = listOf("Available", "Requested")

/** A title with every field the page draws, as a frame or a test has it with no server. */
internal fun previewTitleView(
    request: TvRequestAction? = TvRequestAction("Request", fourK = false),
    seasons: TvSeasonsView? = null,
    withPeople: Boolean = true,
    status: TvStatusAction? = null,
    requestStatus: TvStatusAction? = null,
    facts: List<String> = listOf("Available", "2024", "2h 11m"),
    collection: TvCollectionView? = null,
    similarAvailability: TitleAvailability = TitleAvailability.None,
    withRatings: Boolean = false,
    withCrew: Boolean = false,
    studios: List<TvStudio> = emptyList(),
    watchlist: TvWatchlistAction? = null,
    canBlock: Boolean = false,
    genres: List<TvKeyword> = emptyList(),
    keywords: List<TvKeyword> = emptyList(),
    withProviders: Boolean = false,
    onlyBuy: Boolean = false,
    watch: TvWatchHandOff? = null,
) = TvTitleView(
    detail =
        TvDetailTitle(
            title = PREVIEW_TITLE_NAME,
            logoUrl = null,
            backdropUrl = "${PREVIEW_ARTWORK_HOST}backdrop.jpg",
            overview = "A washed-up bounty hunter takes one last job, and the job takes the rest of what he had left to lose.",
            genres = listOf("Drama", "Thriller"),
            facts = facts,
            rating = 8.1f,
            certification = "12A",
        ),
    info = listOf(TvInfoGroup("Status", "Released"), TvInfoGroup("Studios", "One Studio, Another")),
    crew = if (withCrew) previewCrew() else emptyList(),
    crewSeeAll = withCrew,
    cast = if (withPeople) List(PREVIEW_CAST) { TitlePerson(it, "Actor $it", "Role $it", null) } else emptyList(),
    similar = if (withPeople) List(PREVIEW_SIMILAR) { previewSimilar(PREVIEW_SIMILAR_ID + it, similarAvailability) } else emptyList(),
    request = request,
    seasons = seasons,
    status = status,
    requestStatus = requestStatus,
    collection = collection,
    watchlist = watchlist,
    canBlock = canBlock,
    studios = studios,
    genres = genres,
    keywords = keywords,
    scores = previewScores(withRatings),
    providers = if (withProviders) previewProviders().filter { !onlyBuy || it.key == "Buy" } else emptyList(),
    providersCredit = PREVIEW_PROVIDERS_CREDIT.takeIf { withProviders },
    watch = watch,
)

/** A title the list gave nothing but its name for, with nothing to request: the page keeps its name and tabs. */
internal fun previewBareTitleView() =
    TvTitleView(
        detail = TvDetailTitle(PREVIEW_TITLE_NAME, null, null, "", emptyList(), emptyList(), null, null),
        info = emptyList(),
        cast = emptyList(),
        similar = emptyList(),
        request = null,
    )

/** A film's collection of [PREVIEW_COLLECTION_FILMS] films, the first of them [PREVIEW_COLLECTION_FIRST_ID]. */
internal fun previewCollectionView() =
    TvCollectionView(
        id = PREVIEW_COLLECTION_ID,
        name = PREVIEW_COLLECTION_NAME,
        parts = List(PREVIEW_COLLECTION_FILMS) { previewSimilar(PREVIEW_COLLECTION_FIRST_ID + it) },
    )

internal fun previewSimilar(
    id: Int,
    availability: TitleAvailability = TitleAvailability.None,
) = TitleResult(TitleKind.Movie, id, "Movie $id", "2023", null, null, null, 7.0, availability, null)

/** A show's seasons with the first one's episodes read. */
internal fun previewSeasons(
    failed: SeerrError? = null,
    withStates: Boolean = false,
) = TvSeasonsView(
    seasons =
        List(PREVIEW_SEASONS) {
            val state = if (withStates) " · ${PREVIEW_SEASON_STATES[it % PREVIEW_SEASON_STATES.size]}" else ""
            TvDetailSeason(it + 1, "Season ${it + 1}", "$PREVIEW_EPISODES episodes$state")
        },
    current = "1",
    episodes =
        List(PREVIEW_EPISODES) {
            TvDetailEpisode(
                key = "1-${it + 1}",
                seasonKey = "1",
                episodeNumber = it + 1,
                stillUrl = null,
                badge = "${it + 1}",
                focusedBadge = "S1 E${it + 1}",
                title = "Episode ${it + 1}",
                overview = "A washed-up bounty hunter takes one last job.",
                rating = 7.5f,
                facts = if (withStates) listOf("2024", PREVIEW_SEASON_STATES.first()) else listOf("2024"),
            )
        },
    failed = failed,
)

private fun previewScores(present: Boolean) =
    if (present) {
        listOf(
            ExternalScore(ExternalScoreKind.CriticsFresh, "92%", "Critics 92 percent"),
            ExternalScore(ExternalScoreKind.Audience, "88%", "Audience 88 percent"),
            ExternalScore(ExternalScoreKind.Imdb, "7.9", "IMDb 7.9 out of 10"),
        )
    } else {
        emptyList()
    }

/** A row of chips, each opening nothing unless [onClick] is given: the genres and keywords a frame or a test draws. */
internal fun previewChips(
    vararg labels: String,
    onClick: ((String) -> Unit)? = null,
): List<TvKeyword> = labels.map { label -> TvKeyword(label, onClick = onClick?.let { open -> { open(label) } }) }

private fun previewCrew() = List(PREVIEW_CAST) { TitlePerson(PREVIEW_CREW_ID + it, "Crew $it", PREVIEW_JOBS[it % PREVIEW_JOBS.size], null) }

/** Studio tiles with no logo, which draw their name on the plate: a logo the preview cannot load would leave the plate blank. */
internal fun previewStudios(onClick: ((TitleCompany) -> Unit)? = null): List<TvStudio> =
    listOf("Warner Bros.", "Village Roadshow Pictures", "Silver Pictures", "Groucho II Film Partnership").mapIndexed { index, name ->
        val company = TitleCompany(PREVIEW_STUDIO_ID + index, name)
        TvStudio(company, onClick?.let { open -> { open(company) } })
    }

private const val PREVIEW_STUDIO_ID = 700

internal const val PREVIEW_PROVIDERS_CREDIT = "Data provided by JustWatch"

/** Stream and Buy tiers with no logos, so each tile draws its name: a logo the preview cannot load would leave the plate blank. */
internal fun previewProviders(): List<TvDetailProviderFilter> =
    listOf(
        TvDetailProviderFilter("Stream", "Stream", previewProviders("Netflix", "Disney+", "Prime Video")),
        TvDetailProviderFilter("Buy", "Buy", previewProviders("Google Play", "Apple TV", first = 10)),
    )

private fun previewProviders(
    vararg names: String,
    first: Int = 0,
) = names.mapIndexed { index, name -> WatchProviderUi(first + index, name, "") }

/** A crew in three departments, one person in two of them, as the full crew page groups them. */
internal fun previewCrewCredits() =
    TitleCredits(
        cast = emptyList(),
        departments =
            listOf(
                CreditsDepartment("Directing", listOf(TitlePerson(1, "Ada Director", "Director", null))),
                CreditsDepartment(
                    "Writing",
                    listOf(TitlePerson(2, "Bo Writer", "Screenplay", null), TitlePerson(1, "Ada Director", "Story", null)),
                ),
                CreditsDepartment("Sound", List(PREVIEW_SOUND_CREW) { TitlePerson(10 + it, "Sound Crew $it", "Sound Editor", null) }),
            ),
    )

private const val PREVIEW_SOUND_CREW = 7
