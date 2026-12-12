package com.cooper.binge.companion.seerr.ui.tv.discover

import android.content.res.Resources
import com.binge.designsystem.tv.component.TvInfoGroup
import com.binge.designsystem.tv.template.TvDetailTitle
import com.cooper.binge.companion.seerr.discover.TitleKind
import com.cooper.binge.companion.seerr.discover.person.PersonCredit
import com.cooper.binge.companion.seerr.discover.person.PersonCredits
import com.cooper.binge.companion.seerr.seerr.SeerrError
import com.cooper.binge.companion.seerr.ui.discover.person.PersonCreditsState
import com.cooper.binge.companion.seerr.ui.discover.person.PersonPageUiState
import com.cooper.binge.companion.seerr.ui.discover.person.facts
import java.util.Locale

/** What a person's credits are on the page: not in yet, failed on their own with the profile kept, or the titles they are in. */
internal sealed interface TvPersonCredits {
    data object Loading : TvPersonCredits

    data class Failed(
        val error: SeerrError,
        val onRetry: () -> Unit,
    ) : TvPersonCredits

    data class Ready(
        val credits: List<PersonCredit>,
        val genreNames: GenreNames = emptyMap(),
    ) : TvPersonCredits
}

/** A person as the page draws them: the header, the facts under the biography, and the credits. */
internal class TvPersonView(
    val detail: TvDetailTitle,
    val info: List<TvInfoGroup>,
    val credits: TvPersonCredits,
)

/** Every title the person is in, once: a title they acted in and also made is one card. */
internal fun PersonCredits.titles(): List<PersonCredit> = (cast + crew).distinctBy { it.key }

/**
 * The person as the television page draws them. The header is the name, the known-for department and the place of birth, with the photo as a
 * art held back until the credits settle (the copy and tabs are in place on the plain page), then a backdrop from one of their titles
 * ([PersonCredits.heroBackdrop]), or the portrait where none has one or the credits failed. The biography and the facts are the Biography tab's. A failure to read the credits is the credits' own, with the profile kept.
 */
internal fun PersonPageUiState.Ready.toTvView(
    resources: Resources,
    locale: Locale,
    onRetryCredits: () -> Unit,
    genreNames: GenreNames = emptyMap(),
): TvPersonView {
    val backdrop = (credits as? PersonCreditsState.Ready)?.credits?.heroBackdrop(person.knownFor)
    return TvPersonView(
        detail =
            TvDetailTitle(
                title = person.name,
                logoUrl = null,
                backdropUrl = backdrop,
                overview = person.biography.orEmpty(),
                genres = listOfNotNull(person.knownFor?.takeIf { it.isNotBlank() }),
                facts = listOfNotNull(person.placeOfBirth?.takeIf { it.isNotBlank() }),
                rating = null,
                certification = null,
                // The portrait's wash paints over everything left of it once the photo is read, which would hide the backdrop, so a backdrop takes its
                // place. Neither shows while the credits load, so the art does not change under the user once it has appeared.
                portraitUrl = person.photoUrl.takeIf { backdrop == null && credits !is PersonCreditsState.Loading },
                // Over a film's backdrop, the person's own photo floats on the right, so it is clear whose page this is.
                insetUrl = person.photoUrl.takeIf { backdrop != null },
            ),
        info = person.facts(resources, locale).map { TvInfoGroup(it.label.orEmpty(), it.value) },
        credits =
            when (val state = credits) {
                PersonCreditsState.Loading -> TvPersonCredits.Loading
                is PersonCreditsState.Error -> TvPersonCredits.Failed(state.error, onRetryCredits)
                is PersonCreditsState.Ready -> TvPersonCredits.Ready(state.credits.titles(), genreNames)
            },
    )
}

/** Which of a person's credits the Credits tab lists. */
internal enum class TvCreditsFilter(
    val key: String,
) {
    All("all"),
    Movies("movies"),
    Series("series"),
    ;

    fun keeps(credit: PersonCredit): Boolean =
        when (this) {
            All -> true
            Movies -> credit.kind != TitleKind.Series
            Series -> credit.kind == TitleKind.Series
        }
}

/** The chips narrowing the list: only for a person who has both films and shows, since one kind has nothing to narrow. */
internal fun creditsFilters(credits: List<PersonCredit>): List<TvCreditsFilter> {
    val hasSeries = credits.any { it.kind == TitleKind.Series }
    val hasMovies = credits.any { it.kind != TitleKind.Series }
    return if (hasSeries && hasMovies) TvCreditsFilter.entries else emptyList()
}
