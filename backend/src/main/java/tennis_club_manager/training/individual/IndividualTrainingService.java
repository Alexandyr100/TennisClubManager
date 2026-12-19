
package tennis_club_manager.training.individual;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import tennis_club_manager.training.group.GroupTraining;
import tennis_club_manager.training.group.GroupTrainingRepository;

import tennis_club_manager.training.TrainingTimeConflictPolicy;
import tennis_club_manager.training.group.GroupEnrollment;
import tennis_club_manager.training.group.GroupEnrollmentRepository;

import tennis_club_manager.training.TrainingActorLock;

@Service
public class IndividualTrainingService {

    private final IndividualTrainingSlotRepository slotRepository;
    private final IndividualTrainingReservationRepository reservationRepository;

    private final GroupTrainingRepository groupTrainingRepository;
    private final GroupEnrollmentRepository groupEnrollmentRepository;

    private final TrainingActorLock trainingActorLock;

    public IndividualTrainingService(
            IndividualTrainingSlotRepository slotRepository,
            IndividualTrainingReservationRepository reservationRepository,
            GroupTrainingRepository groupTrainingRepository,
            GroupEnrollmentRepository groupEnrollmentRepository,
            TrainingActorLock trainingActorLock
    ) {
        this.slotRepository = slotRepository;
        this.reservationRepository = reservationRepository;
        this.groupTrainingRepository = groupTrainingRepository;
        this.groupEnrollmentRepository = groupEnrollmentRepository;
        this.trainingActorLock = trainingActorLock;
    }

    @Transactional
    public IndividualTrainingSlot createSlot(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        LocalDateTime slotStart = LocalDateTime.of(
                scheduledDate,
                startTime
        );

        if (!slotStart.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training slot must be in the future"
            );
        }

        List<IndividualTrainingSlot> existingSlots =
                slotRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                                clubId,
                                coachId,
                                scheduledDate,
                                List.of(
                                        IndividualTrainingSlot.SlotStatus.available,
                                        IndividualTrainingSlot.SlotStatus.booked
                                )
                        );

        for (IndividualTrainingSlot existing : existingSlots) {

            boolean overlaps =
                    startTime.isBefore(existing.getEndTime())
                            && existing.getStartTime().isBefore(endTime);

            if (overlaps) {
                throw new IllegalStateException(
                        "Coach already has an overlapping individual training slot"
                );
            }
        }

        List<GroupTraining> groupTrainings =
                groupTrainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                                clubId,
                                coachId,
                                scheduledDate,
                                GroupTraining.TrainingStatus.scheduled
                        );

        for (GroupTraining groupTraining : groupTrainings) {

            boolean overlaps =
                    startTime.isBefore(groupTraining.getEndTime())
                            && groupTraining.getStartTime().isBefore(endTime);

            if (overlaps) {
                throw new IllegalStateException(
                        "Coach has an overlapping group training"
                );
            }
        }

        IndividualTrainingSlot slot =
                new IndividualTrainingSlot(
                        clubId,
                        coachId,
                        scheduledDate,
                        startTime,
                        endTime
                );

        return slotRepository.save(slot);
    }

    @Transactional
    public IndividualTrainingReservation bookSlot(
            UUID clubId,
            UUID slotId,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(slotId);
        Objects.requireNonNull(playerId);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockPlayer(playerId);

        IndividualTrainingSlot slot = slotRepository
                .findByIdAndClubIdForUpdate(slotId, clubId)

                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (slot.getStatus()
                != IndividualTrainingSlot.SlotStatus.available) {
            throw new IllegalStateException(
                    "Training slot is not available"
            );
        }

        LocalDateTime slotStart = LocalDateTime.of(
                slot.getScheduledDate(),
                slot.getStartTime()
        );

        if (!slotStart.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training slot has already started"
            );
        }

        boolean alreadyBooked = reservationRepository
                .existsBySlotIdAndStatus(
                        slotId,
                        IndividualTrainingReservation
                                .ReservationStatus.booked
                );

        if (alreadyBooked) {
            throw new IllegalStateException(
                    "Training slot already has an active reservation"
            );
        }

        List<IndividualTrainingReservation> playerReservations =
                reservationRepository.findByPlayerIdAndStatus(
                        playerId,
                        IndividualTrainingReservation
                                .ReservationStatus.booked
                );

        for (IndividualTrainingReservation reservation
                : playerReservations) {

            IndividualTrainingSlot existingSlot =
                    slotRepository
                            .findById(reservation.getSlotId())
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Reservation references missing slot"
                                    )
                            );

            if (!slot.getScheduledDate()
                    .equals(existingSlot.getScheduledDate())) {
                continue;
            }

            boolean overlaps =
                    slot.getStartTime()
                            .isBefore(existingSlot.getEndTime())
                            && existingSlot.getStartTime()
                            .isBefore(slot.getEndTime());

            if (overlaps) {
                throw new IllegalStateException(
                        "Player already has an overlapping individual training"
                );
            }
        }
        ensureNoOverlappingGroupTraining(
                clubId,
                playerId,
                slot
        );

        slot.book();

        slotRepository.save(slot);

        IndividualTrainingReservation reservation =
                new IndividualTrainingReservation(
                        slotId,
                        playerId
                );

        return reservationRepository.save(reservation);
    }

    @Transactional
    public IndividualTrainingReservation cancelReservation(
            UUID clubId,
            UUID slotId,
            UUID playerId
    ) {

        Objects.requireNonNull(clubId);
        Objects.requireNonNull(slotId);
        Objects.requireNonNull(playerId);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockPlayer(playerId);

        IndividualTrainingSlot slot = slotRepository
                .findByIdAndClubIdForUpdate(slotId, clubId)
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );


        if (slot.getStatus()
                != IndividualTrainingSlot.SlotStatus.booked) {
            throw new IllegalStateException(
                    "Training slot is not booked"
            );
        }

        IndividualTrainingReservation reservation =
                reservationRepository
                        .findBySlotIdAndPlayerIdAndStatus(
                                slotId,
                                playerId,
                                IndividualTrainingReservation
                                        .ReservationStatus.booked
                        )
                        .orElseThrow(() ->
                                new IndividualTrainingNotFoundException(
                                        "Active reservation not found for this player"
                                )
                        );

        LocalDateTime slotStart = LocalDateTime.of(
                slot.getScheduledDate(),
                slot.getStartTime()
        );

        if (!slotStart.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training slot has already started"
            );
        }

        reservation.cancel();

        slot.release();

        reservationRepository.save(reservation);
        slotRepository.save(slot);

        return reservation;
    }

    @Transactional(readOnly = true)
    public List<IndividualTrainingSlot> getAvailableSlotsByDate(
            UUID clubId,
            LocalDate scheduledDate
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(scheduledDate);

        LocalDateTime now = LocalDateTime.now();

        return slotRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        scheduledDate,
                        IndividualTrainingSlot.SlotStatus.available
                )
                .stream()
                .filter(slot -> LocalDateTime.of(
                        slot.getScheduledDate(),
                        slot.getStartTime()
                ).isAfter(now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IndividualTrainingSlot> getAvailableSlotsForCoach(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(scheduledDate);

        LocalDateTime now = LocalDateTime.now();

        return slotRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        scheduledDate,
                        IndividualTrainingSlot.SlotStatus.available
                )
                .stream()
                .filter(slot -> LocalDateTime.of(
                        slot.getScheduledDate(),
                        slot.getStartTime()
                ).isAfter(now))
                .toList();
    }

    @Transactional
    public IndividualTrainingSlot cancelSlot(
            UUID clubId,
            UUID coachId,
            UUID slotId
    ) {

        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(slotId);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        IndividualTrainingSlot slot = slotRepository
                .findByIdAndClubIdForUpdate(
                        slotId,
                        clubId
                )
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (!slot.getCoachId().equals(coachId)) {
            throw new IndividualTrainingNotFoundException(
                    "Training slot not found"
            );
        }

        if (slot.getStatus()
                != IndividualTrainingSlot.SlotStatus.available) {
            throw new IllegalStateException(
                    "Only available training slots can be cancelled"
            );
        }

        LocalDateTime slotStart = LocalDateTime.of(
                slot.getScheduledDate(),
                slot.getStartTime()
        );

        if (!slotStart.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training slot has already started"
            );
        }

        slot.cancel();

        return slotRepository.save(slot);
    }

    @Transactional
    public IndividualTrainingSlot cancelBookedSlotByCoach(
            UUID clubId,
            UUID coachId,
            UUID slotId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(slotId);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        IndividualTrainingSlot slot = slotRepository
                .findByIdAndClubIdForUpdate(slotId, clubId)
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (!slot.getCoachId().equals(coachId)) {
            throw new IndividualTrainingNotFoundException(
                    "Training slot not found"
            );
        }

        if (slot.getStatus()
                != IndividualTrainingSlot.SlotStatus.booked) {
            throw new IllegalStateException(
                    "Only booked training slots can be cancelled by coach"
            );
        }

        LocalDateTime slotStart = LocalDateTime.of(
                slot.getScheduledDate(),
                slot.getStartTime()
        );

        if (!slotStart.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training slot has already started"
            );
        }

        IndividualTrainingReservation reservation =
                reservationRepository
                        .findBySlotIdAndStatus(
                                slotId,
                                IndividualTrainingReservation
                                        .ReservationStatus.booked
                        )
                        .orElseThrow(() ->
                                new IndividualTrainingNotFoundException(
                                        "Active reservation not found"
                                )
                        );

        reservation.cancel();

        slot.cancelBooked();

        reservationRepository.save(reservation);
        return slotRepository.save(slot);
    }

    @Transactional
    public IndividualTrainingSlot updateSlot(
            UUID clubId,
            UUID coachId,
            UUID slotId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(slotId);
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        IndividualTrainingSlot slot = slotRepository
                .findByIdAndClubIdForUpdate(slotId, clubId)
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (!slot.getCoachId().equals(coachId)) {
            throw new IndividualTrainingNotFoundException(
                    "Training slot not found"
            );
        }

        if (slot.getStatus()
                != IndividualTrainingSlot.SlotStatus.available) {
            throw new IllegalStateException(
                    "Only available training slots can be updated"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        LocalDateTime currentStart = LocalDateTime.of(
                slot.getScheduledDate(),
                slot.getStartTime()
        );

        if (!currentStart.isAfter(now)) {
            throw new IllegalStateException(
                    "Training slot has already started"
            );
        }

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        LocalDateTime newStart = LocalDateTime.of(
                scheduledDate,
                startTime
        );

        if (!newStart.isAfter(now)) {
            throw new IllegalStateException(
                    "Training slot must be in the future"
            );
        }

        List<IndividualTrainingSlot> existingSlots =
                slotRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                                clubId,
                                coachId,
                                scheduledDate,
                                List.of(
                                        IndividualTrainingSlot.SlotStatus.available,
                                        IndividualTrainingSlot.SlotStatus.booked
                                )
                        );

        for (IndividualTrainingSlot existing : existingSlots) {

            if (slotId.equals(existing.getId())) {
                continue;
            }

            boolean overlaps =
                    startTime.isBefore(existing.getEndTime())
                            && existing.getStartTime().isBefore(endTime);

            if (overlaps) {
                throw new IllegalStateException(
                        "Coach already has an overlapping individual training slot"
                );
            }
        }

        List<GroupTraining> groupTrainings =
                groupTrainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                                clubId,
                                coachId,
                                scheduledDate,
                                GroupTraining.TrainingStatus.scheduled
                        );

        for (GroupTraining groupTraining : groupTrainings) {

            boolean overlaps =
                    startTime.isBefore(groupTraining.getEndTime())
                            && groupTraining.getStartTime().isBefore(endTime);

            if (overlaps) {
                throw new IllegalStateException(
                        "Coach has an overlapping group training"
                );
            }
        }

        slot.updateSchedule(
                scheduledDate,
                startTime,
                endTime
        );

        return slotRepository.save(slot);
    }

    private void ensureNoOverlappingGroupTraining(
            UUID clubId,
            UUID playerId,
            IndividualTrainingSlot slot
    ) {

        List<GroupEnrollment> mainEnrollments =
                groupEnrollmentRepository.findByPlayerIdAndStatus(
                        playerId,
                        GroupEnrollment.EnrollmentStatus.main
                );

        for (GroupEnrollment enrollment : mainEnrollments) {

            GroupTraining groupTraining =
                    groupTrainingRepository.findByIdAndClubId(
                            enrollment.getGroupTrainingId(),
                            clubId
                    ).orElse(null);

            if (groupTraining == null
                    || groupTraining.getStatus()
                    != GroupTraining.TrainingStatus.scheduled) {
                continue;
            }

            boolean overlaps = TrainingTimeConflictPolicy.overlaps(
                    slot.getScheduledDate(),
                    slot.getStartTime(),
                    slot.getEndTime(),
                    groupTraining.getScheduledDate(),
                    groupTraining.getStartTime(),
                    groupTraining.getEndTime()
            );

            if (overlaps) {
                throw new IllegalStateException(
                        "Player already has an overlapping group training"
                );
            }
        }
    }
}
