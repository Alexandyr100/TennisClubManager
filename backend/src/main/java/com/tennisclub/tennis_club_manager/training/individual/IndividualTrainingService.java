package com.tennisclub.tennis_club_manager.training.individual;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import java.util.Map;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;
import com.tennisclub.tennis_club_manager.training.TrainingTimeConflictPolicy;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollment;
import com.tennisclub.tennis_club_manager.training.group.GroupEnrollmentRepository;
import com.tennisclub.tennis_club_manager.training.group.GroupTraining;
import com.tennisclub.tennis_club_manager.training.group.GroupTrainingRepository;

@Service
public class IndividualTrainingService {

    private static final List<IndividualTraining.TrainingStatus>
            COACH_ACTIVE_STATUSES = List.of(
            IndividualTraining.TrainingStatus.available,
            IndividualTraining.TrainingStatus.booked
    );

    private static final List<GroupEnrollment.EnrollmentStatus>
            PLAYER_ACTIVE_ENROLLMENTS = List.of(
            GroupEnrollment.EnrollmentStatus.main,
            GroupEnrollment.EnrollmentStatus.reserve
    );

    private final IndividualTrainingRepository trainingRepository;

    private final GroupTrainingRepository groupTrainingRepository;
    private final GroupEnrollmentRepository groupEnrollmentRepository;

    private final TrainingActorLock trainingActorLock;
    private final TrainingNotifier trainingNotifier;

    public IndividualTrainingService(
            IndividualTrainingRepository trainingRepository,
            GroupTrainingRepository groupTrainingRepository,
            GroupEnrollmentRepository groupEnrollmentRepository,
            TrainingActorLock trainingActorLock,
            TrainingNotifier trainingNotifier
    ) {
        this.trainingRepository = trainingRepository;
        this.groupTrainingRepository = groupTrainingRepository;
        this.groupEnrollmentRepository = groupEnrollmentRepository;
        this.trainingActorLock = trainingActorLock;
        this.trainingNotifier = trainingNotifier;
    }

    @Transactional
    public IndividualTraining createSlot(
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

        ensureValidInterval(startTime, endTime);

        ensureInFuture(
                scheduledDate,
                startTime,
                "Training slot must be in the future"
        );

        ensureCoachIsFree(
                clubId,
                coachId,
                scheduledDate,
                startTime,
                endTime,
                null
        );

        IndividualTraining training =
                new IndividualTraining(
                        clubId,
                        coachId,
                        scheduledDate,
                        startTime,
                        endTime
                );

        return trainingRepository.save(training);
    }

    @Transactional
    public IndividualTraining updateSlot(
            UUID clubId,
            UUID coachId,
            UUID trainingId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(trainingId);
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        ensureValidInterval(startTime, endTime);

        IndividualTraining training =
                findOwnSlotForUpdate(clubId, coachId, trainingId);

        if (training.getStatus()
                == IndividualTraining.TrainingStatus.booked) {
            throw new IllegalStateException(
                    "Training slot has an active booking"
            );
        }

        if (training.getStatus()
                != IndividualTraining.TrainingStatus.available) {
            throw new IllegalStateException(
                    "Only available training slots can be edited"
            );
        }

        ensureNotStarted(training);

        ensureInFuture(
                scheduledDate,
                startTime,
                "Training slot must be in the future"
        );

        ensureCoachIsFree(
                clubId,
                coachId,
                scheduledDate,
                startTime,
                endTime,
                training
        );

        training.reschedule(scheduledDate, startTime, endTime);

        return trainingRepository.save(training);
    }

    @Transactional
    public IndividualTraining cancelSlot(
            UUID clubId,
            UUID coachId,
            UUID trainingId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(trainingId);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        IndividualTraining training =
                findOwnSlotForUpdate(clubId, coachId, trainingId);

        if (training.getStatus()
                != IndividualTraining.TrainingStatus.available) {
            throw new IllegalStateException(
                    "Only available training slots can be cancelled"
            );
        }

        ensureNotStarted(training);

        training.cancel();

        IndividualTraining saved = trainingRepository.save(training);

        trainingNotifier.individualSlotRemoved(training);

        return saved;
    }

    @Transactional
    public IndividualTraining bookSlot(
            UUID clubId,
            UUID trainingId,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);
        Objects.requireNonNull(playerId);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockPlayer(playerId);

        IndividualTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (training.getStatus()
                != IndividualTraining.TrainingStatus.available) {
            throw new IllegalStateException(
                    "Training slot is not available"
            );
        }

        ensureNotStarted(training);

        ensurePlayerIsFree(clubId, playerId, training);

        training.book(playerId);

        IndividualTraining saved = trainingRepository.save(training);

        trainingNotifier.individualBooked(training, playerId);

        return saved;
    }

    @Transactional
    public IndividualTraining cancelBooking(
            UUID clubId,
            UUID trainingId,
            UUID userId,
            boolean asCoach
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);
        Objects.requireNonNull(userId);

        trainingActorLock.lockClub(clubId);

        if (asCoach) {
            trainingActorLock.lockCoach(userId);
        } else {
            trainingActorLock.lockPlayer(userId);
        }

        IndividualTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (training.getStatus()
                != IndividualTraining.TrainingStatus.booked) {
            throw new IllegalStateException(
                    "Training slot is not booked"
            );
        }

        UUID playerId = training.getPlayerId();

        boolean allowed = asCoach
                ? userId.equals(training.getCoachId())
                : userId.equals(playerId);

        if (!allowed) {
            throw new IndividualTrainingNotFoundException(
                    "Active booking not found for this user"
            );
        }

        ensureNotStarted(training);

        training.release();

        IndividualTraining saved = trainingRepository.save(training);

        trainingNotifier.individualCancelled(training, playerId, asCoach);

        return saved;
    }

    @Transactional(readOnly = true)
    public List<IndividualTraining> getAvailableSlotsByDate(
            UUID clubId,
            LocalDate scheduledDate
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(scheduledDate);

        LocalDateTime now = LocalDateTime.now();

        return trainingRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        scheduledDate,
                        IndividualTraining.TrainingStatus.available
                )
                .stream()
                .filter(training -> startOf(training).isAfter(now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IndividualTraining> getAvailableSlotsForCoach(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(scheduledDate);

        LocalDateTime now = LocalDateTime.now();

        return trainingRepository
                .findByClubIdAndCoachIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        coachId,
                        scheduledDate,
                        IndividualTraining.TrainingStatus.available
                )
                .stream()
                .filter(training -> startOf(training).isAfter(now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IndividualTraining> getCoachSchedule(
            UUID clubId,
            UUID coachId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);

        LocalDateTime now = LocalDateTime.now();

        return trainingRepository
                .findByClubIdAndCoachIdAndStatusInAndScheduledDateGreaterThanEqualOrderByScheduledDateAscStartTimeAsc(
                        clubId,
                        coachId,
                        List.of(
                                IndividualTraining.TrainingStatus.available,
                                IndividualTraining.TrainingStatus.booked
                        ),
                        now.toLocalDate()
                )
                .stream()
                .filter(training -> startOf(training).isAfter(now))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<UUID, String> personNames(
            UUID clubId,
            Collection<IndividualTraining> trainings
    ) {
        Set<UUID> ids = new HashSet<>();
        for (IndividualTraining training : trainings) {
            if (training.getCoachId() != null) {
                ids.add(training.getCoachId());
            }
            if (training.getPlayerId() != null) {
                ids.add(training.getPlayerId());
            }
        }
        Map<UUID, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        List<Object[]> rows = trainingRepository.findPersonNames(clubId, ids);
        if (rows == null) {
            return names;
        }
        for (Object[] row : rows) {
            names.put(UUID.fromString(row[0].toString()), row[1].toString());
        }
        return names;
    }

    private IndividualTraining findOwnSlotForUpdate(
            UUID clubId,
            UUID coachId,
            UUID trainingId
    ) {
        IndividualTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(() ->
                        new IndividualTrainingNotFoundException(
                                "Training slot not found"
                        )
                );

        if (!training.getCoachId().equals(coachId)) {
            throw new IndividualTrainingNotFoundException(
                    "Training slot not found"
            );
        }

        return training;
    }

    private void ensureCoachIsFree(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            IndividualTraining excluded
    ) {
        List<IndividualTraining> individualTrainings =
                trainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                                clubId,
                                coachId,
                                scheduledDate,
                                COACH_ACTIVE_STATUSES
                        );

        for (IndividualTraining existing : individualTrainings) {

            if (isSame(existing, excluded)) {
                continue;
            }

            if (overlaps(
                    startTime,
                    endTime,
                    existing.getStartTime(),
                    existing.getEndTime()
            )) {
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

            if (overlaps(
                    startTime,
                    endTime,
                    groupTraining.getStartTime(),
                    groupTraining.getEndTime()
            )) {
                throw new IllegalStateException(
                        "Coach has an overlapping group training"
                );
            }
        }
    }

    private void ensurePlayerIsFree(
            UUID clubId,
            UUID playerId,
            IndividualTraining training
    ) {
        List<IndividualTraining> bookedTrainings =
                trainingRepository
                        .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                                clubId,
                                playerId,
                                training.getScheduledDate(),
                                IndividualTraining.TrainingStatus.booked
                        );

        for (IndividualTraining booked : bookedTrainings) {

            if (isSame(booked, training)) {
                continue;
            }

            if (overlaps(
                    training.getStartTime(),
                    training.getEndTime(),
                    booked.getStartTime(),
                    booked.getEndTime()
            )) {
                throw new IllegalStateException(
                        "Player already has an overlapping individual training"
                );
            }
        }

        for (GroupEnrollment.EnrollmentStatus status
                : PLAYER_ACTIVE_ENROLLMENTS) {

            List<GroupEnrollment> enrollments =
                    groupEnrollmentRepository.findByPlayerIdAndStatus(
                            playerId,
                            status
                    );

            for (GroupEnrollment enrollment : enrollments) {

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

                boolean conflict = TrainingTimeConflictPolicy.overlaps(
                        training.getScheduledDate(),
                        training.getStartTime(),
                        training.getEndTime(),
                        groupTraining.getScheduledDate(),
                        groupTraining.getStartTime(),
                        groupTraining.getEndTime()
                );

                if (conflict) {
                    throw new IllegalStateException(
                            "Player already has an overlapping group training"
                    );
                }
            }
        }
    }

    private static void ensureValidInterval(
            LocalTime startTime,
            LocalTime endTime
    ) {
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }
    }

    private static void ensureInFuture(
            LocalDate scheduledDate,
            LocalTime startTime,
            String message
    ) {
        if (!LocalDateTime.of(scheduledDate, startTime)
                .isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(message);
        }
    }

    private static void ensureNotStarted(IndividualTraining training) {
        if (!startOf(training).isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training slot has already started"
            );
        }
    }

    private static LocalDateTime startOf(IndividualTraining training) {
        return LocalDateTime.of(
                training.getScheduledDate(),
                training.getStartTime()
        );
    }

    private static boolean overlaps(
            LocalTime startA,
            LocalTime endA,
            LocalTime startB,
            LocalTime endB
    ) {
        return startA.isBefore(endB)
                && startB.isBefore(endA);
    }

    private static boolean isSame(
            IndividualTraining candidate,
            IndividualTraining excluded
    ) {
        if (excluded == null) {
            return false;
        }

        return candidate == excluded
                || (excluded.getId() != null
                && excluded.getId().equals(candidate.getId()));
    }
}
