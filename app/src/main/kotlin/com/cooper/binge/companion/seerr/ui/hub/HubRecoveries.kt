package com.cooper.binge.companion.seerr.ui.hub

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** What the shell's hub says of the server right now: [Unknown] while it is still checking, which is neither an answer nor a recovery. */
internal enum class HubReach { Down, Up, Unknown }

internal fun HubUiState.reach(): HubReach =
    when (this) {
        HubUiState.Loading -> HubReach.Unknown
        is HubUiState.Error -> HubReach.Down
        is HubUiState.Ready ->
            when {
                health.isProblem() -> HubReach.Down
                health == ConnectionHealth.Healthy -> HubReach.Up
                else -> HubReach.Unknown
            }
    }

/**
 * How many times the shell's hub has been seen to answer again after failing, on the television and on the phone. A discovery tab that failed
 * in the meantime reads this to load again by itself, so it follows the recovery the shell already sees and runs no timer or poll of its own.
 */
@Composable
internal fun rememberHubRecoveries(hub: HubUiState): Int {
    var recoveries by rememberSaveable { mutableIntStateOf(0) }
    var down by rememberSaveable { mutableStateOf(false) }
    val reach = hub.reach()
    LaunchedEffect(reach) {
        when {
            reach == HubReach.Down -> down = true
            reach == HubReach.Up && down -> {
                down = false
                recoveries++
            }
        }
    }
    return recoveries
}

/**
 * How many times the account read has been seen to load after failing, on the phone. The account bar probes the server on its own bounded
 * backoff while the shell shows, so this follows its failed to loaded change and the dashboard is not read for it. A tab that failed after
 * the account had loaded marks the bar failing instead of changing what it draws, and the bar counts the answer in [AccountBarState.Ready.recoveries].
 */
@Composable
internal fun rememberAccountRecoveries(account: AccountBarState): Int {
    var recoveries by rememberSaveable { mutableIntStateOf(0) }
    var down by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(account) {
        when {
            account == AccountBarState.Absent -> down = true
            account is AccountBarState.Ready && down -> {
                down = false
                recoveries++
            }
        }
    }
    return recoveries + ((account as? AccountBarState.Ready)?.recoveries ?: 0)
}
