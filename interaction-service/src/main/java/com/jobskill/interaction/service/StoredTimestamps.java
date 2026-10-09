package com.jobskill.interaction.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * The current time at the resolution the database keeps.
 *
 * <p>{@code favourites.created_at} and {@code browsing_history.last_viewed_at} are {@code TIMESTAMP}
 * columns without fractional seconds, and MySQL <em>rounds</em> a more precise value on write. Dropping
 * the fraction here means the timestamp returned by a write is exactly the one later lists return,
 * and a value can never be rounded up into the following second.
 */
final class StoredTimestamps {

    private StoredTimestamps() {
    }

    static Instant now(Clock clock) {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
