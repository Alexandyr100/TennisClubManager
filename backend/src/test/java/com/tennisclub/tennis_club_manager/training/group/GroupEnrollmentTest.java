
package com.tennisclub.tennis_club_manager.training.group;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GroupEnrollmentTest {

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


    @Test
    void shouldCancelMainEnrollment() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        enrollment.cancel();

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                enrollment.getStatus()
        );

        assertNull(enrollment.getQueuePosition());
    }

    @Test
    void shouldCancelReserveEnrollment() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        enrollment.cancel();

        assertEquals(
                GroupEnrollment.EnrollmentStatus.cancelled,
                enrollment.getStatus()
        );

        assertNull(enrollment.getQueuePosition());
    }

    @Test
    void shouldRejectDoubleCancellation() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        enrollment.cancel();

        assertThrows(IllegalStateException.class, () ->
                enrollment.cancel()
        );
    }

    @Test
    void shouldPromoteReserveToMain() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                1
        );

        enrollment.promoteToMain();

        assertEquals(
                GroupEnrollment.EnrollmentStatus.main,
                enrollment.getStatus()
        );

        assertNull(enrollment.getQueuePosition());
    }

    @Test
    void shouldRejectPromotingMainPlayer() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        assertThrows(IllegalStateException.class, () ->
                enrollment.promoteToMain()
        );
    }

    @Test
    void shouldUpdateReservePosition() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                3
        );

        enrollment.updateReservePosition(2);

        assertEquals(2, enrollment.getQueuePosition());
    }

    @Test
    void shouldRejectInvalidUpdatedPosition() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.reserve,
                2
        );

        assertThrows(IllegalArgumentException.class, () ->
                enrollment.updateReservePosition(0)
        );

        assertThrows(IllegalArgumentException.class, () ->
                enrollment.updateReservePosition(5)
        );

        assertEquals(2, enrollment.getQueuePosition());
    }

    @Test
    void shouldRejectUpdatingMainPlayerPosition() {

        GroupEnrollment enrollment = new GroupEnrollment(
                UUID.randomUUID(),
                UUID.randomUUID(),
                GroupEnrollment.EnrollmentStatus.main,
                null
        );

        assertThrows(IllegalStateException.class, () ->
                enrollment.updateReservePosition(1)
        );
    }

}