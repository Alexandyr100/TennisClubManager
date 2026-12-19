
package com.tennisclub.tennis_club_manager.training;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class TrainingTimeConflictPolicyTest {

    private final LocalDate date =
            LocalDate.of(2026, 12, 10);

    @Test
    void shouldDetectPartialOverlap() {

        boolean result = TrainingTimeConflictPolicy.overlaps(
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 30),
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        assertTrue(result);
    }

    @Test
    void shouldDetectContainedTraining() {

        boolean result = TrainingTimeConflictPolicy.overlaps(
                date,
                LocalTime.of(10, 0),
                LocalTime.of(12, 0),
                date,
                LocalTime.of(10, 30),
                LocalTime.of(11, 0)
        );

        assertTrue(result);
    }

    @Test
    void shouldDetectIdenticalTimes() {

        boolean result = TrainingTimeConflictPolicy.overlaps(
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        assertTrue(result);
    }

    @Test
    void shouldAllowAdjacentTrainings() {

        boolean result = TrainingTimeConflictPolicy.overlaps(
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                date,
                LocalTime.of(11, 0),
                LocalTime.of(12, 0)
        );

        assertFalse(result);
    }

    @Test
    void shouldAllowSeparateTrainings() {

        boolean result = TrainingTimeConflictPolicy.overlaps(
                date,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                date,
                LocalTime.of(12, 0),
                LocalTime.of(13, 0)
        );

        assertFalse(result);
    }

    @Test
    void shouldAllowTrainingsOnDifferentDates() {

        boolean result = TrainingTimeConflictPolicy.overlaps(
                date,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                date.plusDays(1),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0)
        );

        assertFalse(result);
    }

    @Test
    void shouldRejectInvalidFirstInterval() {

        assertThrows(IllegalArgumentException.class, () ->
                TrainingTimeConflictPolicy.overlaps(
                        date,
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0),
                        date,
                        LocalTime.of(13, 0),
                        LocalTime.of(14, 0)
                )
        );
    }

    @Test
    void shouldRejectInvalidSecondInterval() {

        assertThrows(IllegalArgumentException.class, () ->
                TrainingTimeConflictPolicy.overlaps(
                        date,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        date,
                        LocalTime.of(12, 0),
                        LocalTime.of(12, 0)
                )
        );
    }

    @Test
    void shouldRejectNullDate() {

        assertThrows(NullPointerException.class, () ->
                TrainingTimeConflictPolicy.overlaps(
                        null,
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        date,
                        LocalTime.of(12, 0),
                        LocalTime.of(13, 0)
                )
        );
    }
}
