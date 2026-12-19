
package com.tennisclub.tennis_club_manager.training;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

public final class TrainingTimeConflictPolicy {

    private TrainingTimeConflictPolicy() {

    }

    public static boolean overlaps(
            LocalDate firstDate,
            LocalTime firstStart,
            LocalTime firstEnd,
            LocalDate secondDate,
            LocalTime secondStart,
            LocalTime secondEnd
    ) {
        Objects.requireNonNull(firstDate);
        Objects.requireNonNull(firstStart);
        Objects.requireNonNull(firstEnd);
        Objects.requireNonNull(secondDate);
        Objects.requireNonNull(secondStart);
        Objects.requireNonNull(secondEnd);

        if (!firstEnd.isAfter(firstStart)
                || !secondEnd.isAfter(secondStart)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        if (!firstDate.equals(secondDate)) {
            return false;
        }

        return firstStart.isBefore(secondEnd)
                && secondStart.isBefore(firstEnd);
    }
}
