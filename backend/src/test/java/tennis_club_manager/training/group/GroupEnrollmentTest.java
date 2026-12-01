
package tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GroupEnrollmentTest {

    // 1. Успешно записване като основен участник
    @Test
    void shouldCreateMainEnrollment() {

        UUID trainingId = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();

        GroupEnrollment enrollment = new GroupEnrollment(
                trainingId,
                playerId,
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        assertEquals(trainingId, enrollment.getGroupTrainingId());
        assertEquals(playerId, enrollment.getPlayerId());

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                enrollment.getStatus()
        );

        assertNull(enrollment.getQueuePosition());
    }

    // 2. Успешно записване като първа резерва
    @Test
    void shouldCreateReserveEnrollment() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.reserve,
                enrollment.getStatus()
        );

        assertEquals(1, enrollment.getQueuePosition());
    }

    // 3. Позволена е четвърта резервна позиция
    @Test
    void shouldAllowFourthReservePosition() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                4
        );

        assertEquals(4, enrollment.getQueuePosition());
    }

    // 4. Резерва трябва да има позиция
    @Test
    void shouldRejectReserveWithoutPosition() {

        assertThrows(IllegalArgumentException.class, () ->
                new GroupEnrollment(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve,
                        null
                )
        );
    }

    // 5. Не се позволява пета резервна позиция
    @Test
    void shouldRejectInvalidReservePosition() {

        assertThrows(IllegalArgumentException.class, () ->
                new GroupEnrollment(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.reserve,
                        5
                )
        );
    }

    // 6. Основен участник не трябва да има позиция
    @Test
    void shouldRejectMainEnrollmentWithPosition() {

        assertThrows(IllegalArgumentException.class, () ->
                new GroupEnrollment(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        GroupEnrollment.EnrollmentStatus.main,
                        1
                )
        );
    }

    // 7. Проверка на датата на записване
    @Test
    void shouldSetEnrollmentDate() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        assertNull(enrollment.getEnrolledAt());

        enrollment.onCreate();

        assertNotNull(enrollment.getEnrolledAt());
    }

    // 8. Записване със статус cancelled
    @Test
    void shouldCreateCancelledEnrollment() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.cancelled,
                null
        );

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                enrollment.getStatus()
        );

        assertNull(enrollment.getQueuePosition());
    }
}