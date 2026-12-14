package com.cooper.binge.companion.seerr.util

import com.cooper.binge.companion.seerr.seerr.PERMISSION_MANAGE_REQUESTS
import com.cooper.binge.companion.seerr.seerr.SeerrPermissions

/**
 * The permissions of a user who may manage requests, as the server would return them. They come from the bits a server grants, not from the
 * constructor, so a fixture cannot describe a manager the server could not produce: `fromBits` gives every manager the right to view
 * requests, which the constructor leaves false unless it is set too.
 */
fun managerPermissions(): SeerrPermissions = SeerrPermissions.fromBits(PERMISSION_MANAGE_REQUESTS)
