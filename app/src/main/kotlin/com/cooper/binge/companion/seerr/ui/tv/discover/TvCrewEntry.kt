package com.cooper.binge.companion.seerr.ui.tv.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.binge.designsystem.tv.template.TvAvatarGridItem
import com.binge.designsystem.tv.template.TvAvatarGridPage
import com.binge.designsystem.tv.template.TvAvatarGridState
import com.cooper.binge.companion.seerr.discover.title.TitleCredits
import com.cooper.binge.companion.seerr.ui.discover.title.credits.TitleCreditsUiState
import com.cooper.binge.companion.seerr.ui.discover.title.credits.TitleCreditsViewModel
import com.cooper.binge.companion.seerr.ui.discover.title.credits.departmentLabel
import com.cooper.binge.companion.seerr.ui.state.messageRes
import com.cooper.binge.companion.seerr.ui.state.titleRes
import com.cooper.binge.companion.seerr.ui.state.toErrorKind
import com.cooper.binge.companion.seerr.feature.discover.R as DiscoverR

/**
 * A title's whole crew, by department as the phone's credits list groups it, over the phone's view model for it: loading, failed in place
 * with a retry, or ready. A person's OK opens their page above this one, and Back comes back to the same face.
 */
@Composable
internal fun TvCrewEntry(
    ref: TvCrewRef,
    onOpenPerson: (TvPersonRef) -> Unit,
) {
    val viewModel =
        hiltViewModel<TitleCreditsViewModel, TitleCreditsViewModel.Factory>(
            key = "tv-crew-${ref.kind.name}-${ref.tmdbId}",
            creationCallback = { it.create(ref.kind, ref.tmdbId) },
        )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val credits = (state as? TitleCreditsUiState.Ready)?.credits
    val labels = credits?.departments.orEmpty().map { it.name.departmentLabel() }
    val grid = remember(credits, labels) { credits?.let { crewGrid(it, labels) } }
    val failure = state as? TitleCreditsUiState.Error
    TvAvatarGridPage(
        heading = stringResource(DiscoverR.string.title_credits_crew),
        state =
            when {
                failure != null ->
                    TvAvatarGridState.Error(
                        kind = failure.error.toErrorKind(),
                        onRetry = viewModel::load,
                        title = stringResource(failure.error.titleRes()),
                        message = stringResource(failure.error.messageRes()),
                    )
                grid == null -> TvAvatarGridState.Loading
                grid.items.isEmpty() -> TvAvatarGridState.Empty(stringResource(DiscoverR.string.title_credits_crew_empty))
                else -> TvAvatarGridState.Ready(grid.items)
            },
        onItemClick = { key -> grid?.personId(key)?.let { onOpenPerson(TvPersonRef(it)) } },
    )
}

/** The crew as the TV grid takes it: a section per department, and a key that tells a person in two departments apart. */
internal class TvCrewGrid(
    val items: List<TvAvatarGridItem<String>>,
    private val personIds: Map<String, Int>,
) {
    fun personId(key: String): Int? = personIds[key]
}

/** [departmentLabels] are the departments' names in the user's language, in the order of [TitleCredits.departments]. */
internal fun crewGrid(
    credits: TitleCredits,
    departmentLabels: List<String>,
): TvCrewGrid {
    val ids = mutableMapOf<String, Int>()
    val items =
        credits.departments.flatMapIndexed { index, department ->
            department.people.map { person ->
                val key = "crew/$index/${person.personId}"
                ids[key] = person.personId
                TvAvatarGridItem(key, person.name, person.role, person.photoUrl, section = departmentLabels[index])
            }
        }
    return TvCrewGrid(items, ids)
}
