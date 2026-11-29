package com.cooper.binge.companion.seerr.notifications

/** Both outcomes count the run done; [Retry] is a transient failure that waits for the next interval, with no backoff. */
enum class PollOutcome { Succeed, Retry }
