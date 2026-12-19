
package com.tennisclub.tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GroupTrainingTest {

    // 1. Проверка за успешно създаване на тренировка
    @Test
    void shouldCreateGroupTraining() {

        UUID clubId = UUID.randomUUID();
        UUID coachId = UUID.randomUUID();

        LocalDate date = LocalDate.of(2026, 12, 5);
        LocalTime start = LocalTime.of(10, 0);
        LocalTime end = LocalTime.of(11, 30);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                date,
                start,
                end,
                "BEGINNER"
        );

        assertEquals(clubId, training.getClubId());
        assertEquals(coachId, training.getCoachId());
        assertEquals(date, training.getScheduledDate());
        assertEquals(start, training.getStartTime());
        assertEquals(end, training.getEndTime());
        assertEquals("BEGINNER", training.getLevel());

        assertEquals(
                GroupTraining.TrainingStatus.scheduled,
                training.getStatus()
        );
    }

    // 2. Началният и крайният час не могат да съвпадат
    @Test
    void shouldRejectEqualStartAndEndTime() {

        assertThrows(IllegalArgumentException.class, () ->
                new GroupTraining(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        LocalDate.of(2026, 12, 5),
                        LocalTime.of(10, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                )
        );
    }

    // 3. Крайният час не може да е преди началния
    @Test
    void shouldRejectEndTimeBeforeStartTime() {

        assertThrows(IllegalArgumentException.class, () ->
                new GroupTraining(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        LocalDate.of(2026, 12, 5),
                        LocalTime.of(12, 0),
                        LocalTime.of(10, 0),
                        "BEGINNER"
                )
        );
    }

    // 4. Тренировка не може да е без треньор
    @Test
    void shouldRejectMissingCoach() {

        assertThrows(NullPointerException.class, () ->
                new GroupTraining(
                        UUID.randomUUID(),
                        null,
                        LocalDate.of(2026, 12, 5),
                        LocalTime.of(10, 0),
                        LocalTime.of(11, 0),
                        "BEGINNER"
                )
        );
    }

    // 5. Проверка на датата на създаване
    @Test
    void shouldSetCreationDate() {

        GroupTraining training = new GroupTraining(
                UUID.randomUUID(),
                UUID.randomUUID(),
                LocalDate.of(2026, 12, 5),
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                "BEGINNER"
        );

        assertNull(training.getCreatedAt());

        training.onCreate();

        assertNotNull(training.getCreatedAt());
    }
}
