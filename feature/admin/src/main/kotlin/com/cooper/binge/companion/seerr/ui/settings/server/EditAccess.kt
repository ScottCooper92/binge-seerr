package com.cooper.binge.companion.seerr.ui.settings.server

/**
 * What a page's shared editing code needs from the editor it sits on: the draft being edited, and the means to change it and its
 * extras. A create form and an edit page are different library editors, so each hands this over for the one it is.
 */
class EditAccess<T, X>(
    val draft: () -> T?,
    val edit: ((T) -> T) -> Unit,
    val extras: () -> X,
    val editExtras: ((X) -> X) -> Unit,
)
