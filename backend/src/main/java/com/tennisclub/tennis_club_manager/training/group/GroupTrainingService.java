package com.tennisclub.tennis_club_manager.training.group;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;

import com.tennisclub.tennis_club_manager.training.TrainingTimeConflictPolicy;
import java.time.LocalDate;
import java.time.LocalTime;

import com.tennisclub.tennis_club_manager.training.individual.IndividualTraining;
import com.tennisclub.tennis_club_manager.training.individual.IndividualTrainingRepository;

import com.tennisclub.tennis_club_manager.training.TrainingActorLock;
import com.tennisclub.tennis_club_manager.training.TrainingNotifier;

import com.tennisclub.tennis_club_manager.User;
import com.tennisclub.tennis_club_manager.UserRepo;
import com.tennisclub.tennis_club_manager.Role;

import java.util.Optional;

@Service
public class GroupTrainingService {

    private final GroupTrainingRepository trainingRepository;
    private final GroupEnrollmentRepository enrollmentRepository;
    private final IndividualTrainingRepository individualTrainingRepository;
    private final TrainingActorLock trainingActorLock;
    private final TrainingNotifier trainingNotifier;
    private final UserRepo userRepo;

    private static final Set<GroupEnrollment.EnrollmentStatus>
            ACTIVE_STATUSES = Set.of(
            GroupEnrollment.EnrollmentStatus.main,
            GroupEnrollment.EnrollmentStatus.reserve
    );

    public GroupTrainingService(
            GroupTrainingRepository trainingRepository,
            GroupEnrollmentRepository enrollmentRepository,
            IndividualTrainingRepository individualTrainingRepository,
            TrainingActorLock trainingActorLock,
            TrainingNotifier trainingNotifier,
            UserRepo userRepo
    ) {
        this.trainingRepository = trainingRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.individualTrainingRepository = individualTrainingRepository;
        this.trainingActorLock = trainingActorLock;
        this.trainingNotifier = trainingNotifier;
        this.userRepo = userRepo;
    }

    @Transactional
    public GroupEnrollment enrollPlayer(
            UUID clubId,
            UUID trainingId,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);
        Objects.requireNonNull(playerId);

        trainingActorLock.lockClub(clubId);

        trainingActorLock.lockPlayer(playerId);

        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(GroupTrainingNotFoundException::new);


        if (training.getStatus()
                != GroupTraining.TrainingStatus.scheduled) {
            throw new IllegalStateException(
                    "Training is cancelled"
            );
        }

        LocalDateTime startDateTime = LocalDateTime.of(
                training.getScheduledDate(),
                training.getStartTime()
        );

        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training has already started"
            );
        }
        boolean alreadyEnrolled = enrollmentRepository
                .existsByGroupTrainingIdAndPlayerIdAndStatusIn(
                        trainingId,
                        playerId,
                        ACTIVE_STATUSES
                );

        if (alreadyEnrolled) {
            throw new IllegalStateException(
                    "Player is already enrolled"
            );
        }

        long mainCount = enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.main
                );

        long reserveCount = enrollmentRepository
                .countByGroupTrainingIdAndStatus(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                );

        GroupTrainingCapacityPolicy.Placement placement =
                GroupTrainingCapacityPolicy.choosePlacement(
                        Math.toIntExact(mainCount),
                        Math.toIntExact(reserveCount)
                );

        if (reserveCount > 0
                && placement == GroupTrainingCapacityPolicy.Placement.MAIN) {

            placement = GroupTrainingCapacityPolicy.choosePlacement(
                    4,
                    Math.toIntExact(reserveCount)
            );
        }

        if (placement == GroupTrainingCapacityPolicy.Placement.MAIN) {
            ensureNoOverlappingMainTraining(
                    clubId,
                    playerId,
                    training
            );

            if (hasOverlappingIndividualReservation(
                    clubId,
                    playerId,
                    training
            )) {
                throw new IllegalStateException(
                        "Player already has an overlapping individual training"
                );
            }
        }

        GroupEnrollment enrollment;

        switch (placement) {
            case MAIN:
                enrollment = new GroupEnrollment(
                        trainingId,
                        playerId,
                        GroupEnrollment.EnrollmentStatus.main,
                        null
                );
                break;

            case RESERVE:
                enrollment = new GroupEnrollment(
                        trainingId,
                        playerId,
                        GroupEnrollment.EnrollmentStatus.reserve,
                        Math.toIntExact(reserveCount) + 1
                );
                break;

            case FULL:
                throw new IllegalStateException(
                        "Training is full"
                );

            default:
                throw new IllegalStateException(
                        "Unknown placement"
                );
        }

        GroupEnrollment saved = enrollmentRepository.save(enrollment);

        trainingNotifier.groupEnrolled(training, enrollment);

        return saved;

    }


    @Transactional
    public GroupEnrollment cancelEnrollment(
            UUID clubId,
            UUID trainingId,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);
        Objects.requireNonNull(playerId);

        trainingActorLock.lockClub(clubId);

        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(
                        GroupTrainingNotFoundException::new
                );

        LocalDateTime startDateTime = LocalDateTime.of(
                training.getScheduledDate(),
                training.getStartTime()
        );

        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Cannot cancel enrollment for a training that has already started"
            );
        }

        GroupEnrollment enrollment = enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        trainingId,
                        playerId,
                        ACTIVE_STATUSES
                )
                .orElseThrow(GroupEnrollmentNotFoundException::new);

        boolean wasMain = enrollment.getStatus()
                == GroupEnrollment.EnrollmentStatus.main;

        enrollment.cancel();
        enrollmentRepository.saveAndFlush(enrollment);

        UUID promotedPlayerId = null;

        if (wasMain) {

            GroupEnrollment candidate =
                    enrollmentRepository
                            .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                                    trainingId,
                                    GroupEnrollment.EnrollmentStatus.reserve
                            )
                            .orElse(null);

            if (candidate != null) {

                trainingActorLock.lockPlayer(candidate.getPlayerId());

                boolean hasConflict = hasConflictForMainPlacement(
                        clubId,
                        candidate.getPlayerId(),
                        training
                );

                if (hasConflict) {

                    List<GroupEnrollment> reserves =
                            enrollmentRepository
                                    .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                                            trainingId,
                                            GroupEnrollment.EnrollmentStatus.reserve
                                    );

                    candidate = null;

                    for (GroupEnrollment reserve : reserves) {

                        trainingActorLock.lockPlayer(reserve.getPlayerId());

                        if (!hasConflictForMainPlacement(
                                clubId,
                                reserve.getPlayerId(),
                                training
                        )) {
                            candidate = reserve;
                            break;
                        }
                    }
                }
                if (candidate != null) {
                    candidate.promoteToMain();

                    enrollmentRepository.saveAndFlush(
                            candidate
                    );

                    promotedPlayerId = candidate.getPlayerId();
                }
            }
        }

        reorderReserves(trainingId);

        trainingNotifier.groupEnrollmentCancelled(training, playerId);

        if (promotedPlayerId != null) {
            trainingNotifier.reservePromoted(training, promotedPlayerId);
        }

        return enrollment;
    }

    private void reorderReserves(UUID trainingId) {

        List<GroupEnrollment> reserves = enrollmentRepository
                .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                        trainingId,
                        GroupEnrollment.EnrollmentStatus.reserve
                );

        int position = 1;

        for (GroupEnrollment reserve : reserves) {
            reserve.updateReservePosition(position);
            position++;
        }

        enrollmentRepository.saveAll(reserves);
    }

    private void validateCoach(UUID clubId, UUID coachId) {

        User coach = userRepo.findByIdAndClubId(
                coachId,
                clubId
        ).orElseThrow(() ->
                new IllegalArgumentException(
                        "Coach not found in this club"
                )
        );

        if (coach.getRole() != Role.coach) {
            throw new IllegalArgumentException(
                    "Selected user is not a coach"
            );
        }
    }

    @Transactional
    public GroupTraining createGroupTraining(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            String level
    ) {

        Objects.requireNonNull(clubId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);
        Objects.requireNonNull(level);

        trainingActorLock.lockClub(clubId);
        validateCoach(clubId, coachId);
        trainingActorLock.lockCoach(coachId);

        GroupTraining training = new GroupTraining(
                clubId,
                coachId,
                scheduledDate,
                startTime,
                endTime,
                level
        );

        LocalDateTime startDateTime = LocalDateTime.of(
                scheduledDate,
                startTime
        );

        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training must be in the future"
            );
        }

        List<GroupTraining> existingTrainings =
                trainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                                clubId,
                                coachId,
                                scheduledDate,
                                GroupTraining.TrainingStatus.scheduled
                        );

        for (GroupTraining existing : existingTrainings) {

            boolean conflict =
                    TrainingTimeConflictPolicy.overlaps(
                            scheduledDate,
                            startTime,
                            endTime,
                            existing.getScheduledDate(),
                            existing.getStartTime(),
                            existing.getEndTime()
                    );

            if (conflict) {
                throw new IllegalStateException(
                        "Coach already has an overlapping group training"
                );
            }
        }

        ensureNoOverlappingIndividualTraining(
                clubId,
                coachId,
                scheduledDate,
                startTime,
                endTime
        );
        return trainingRepository.save(training);
    }


    @Transactional
    public GroupTraining cancelGroupTraining(
            UUID clubId,
            UUID trainingId
    ) {

        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);

        trainingActorLock.lockClub(clubId);

        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                )
                .orElseThrow(
                        GroupTrainingNotFoundException::new
                );

        LocalDateTime startDateTime = LocalDateTime.of(
                training.getScheduledDate(),
                training.getStartTime()
        );

        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Cannot cancel a training that has already started"
            );
        }

        training.cancel();

        GroupTraining saved = trainingRepository.save(training);

        trainingNotifier.groupTrainingCancelled(training);

        return saved;
    }


    @Transactional
    public GroupTraining updateGroupTraining(
            UUID clubId,
            UUID trainingId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime,
            String level
    ) {

        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(scheduledDate);
        Objects.requireNonNull(startTime);
        Objects.requireNonNull(endTime);
        Objects.requireNonNull(level);

        trainingActorLock.lockClub(clubId);
        trainingActorLock.lockCoach(coachId);

        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException(
                    "End time must be after start time"
            );
        }

        if (level.isBlank()) {
            throw new IllegalArgumentException(
                    "Training level cannot be blank"
            );
        }

        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                )
                .orElseThrow(
                        GroupTrainingNotFoundException::new
                );

        if (training.getStatus()
                != GroupTraining.TrainingStatus.scheduled) {
            throw new IllegalStateException(
                    "Cancelled training cannot be edited"
            );
        }

        LocalDateTime startDateTime = LocalDateTime.of(
                scheduledDate,
                startTime
        );

        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training must be in the future"
            );
        }

        validateCoach(clubId, coachId);

        List<GroupTraining> existingTrainings =
                trainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatus(
                                clubId,
                                coachId,
                                scheduledDate,
                                GroupTraining.TrainingStatus.scheduled
                        );

        for (GroupTraining existing : existingTrainings) {

            if (existing == training
                    || Objects.equals(
                    existing.getId(),
                    trainingId
            )) {
                continue;
            }

            boolean conflict =
                    TrainingTimeConflictPolicy.overlaps(
                            scheduledDate,
                            startTime,
                            endTime,
                            existing.getScheduledDate(),
                            existing.getStartTime(),
                            existing.getEndTime()
                    );

            if (conflict) {
                throw new IllegalStateException(
                        "Coach already has an overlapping group training"
                );
            }
        }

        ensureNoOverlappingIndividualTraining(
                clubId,
                coachId,
                scheduledDate,
                startTime,
                endTime
        );

        boolean scheduleChanged =
                !Objects.equals(
                        training.getScheduledDate(),
                        scheduledDate
                )
                        || !Objects.equals(
                        training.getStartTime(),
                        startTime
                )
                        || !Objects.equals(
                        training.getEndTime(),
                        endTime
                );


        if (scheduleChanged) {
            ensureEnrolledPlayersCanAttend(
                    clubId,
                    trainingId,
                    scheduledDate,
                    startTime,
                    endTime
            );
        }

        UUID previousCoachId = training.getCoachId();

        boolean detailsChanged = scheduleChanged
                || !Objects.equals(previousCoachId, coachId)
                || !Objects.equals(training.getLevel(), level);

        training.updateDetails(
                coachId,
                scheduledDate,
                startTime,
                endTime,
                level
        );


        GroupTraining saved = trainingRepository.save(training);

        if (detailsChanged) {
            trainingNotifier.groupTrainingUpdated(
                    training,
                    previousCoachId
            );
        }

        return saved;
    }


    @Transactional(readOnly = true)
    public List<GroupTraining> getScheduledTrainingsByDate(
            UUID clubId,
            LocalDate date
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(date);

        return trainingRepository
                .findByClubIdAndScheduledDateAndStatusOrderByStartTimeAsc(
                        clubId,
                        date,
                        GroupTraining.TrainingStatus.scheduled
                );
    }

    @Transactional(readOnly = true)
    public List<GroupTrainingResponse> getDetailedScheduledTrainingsByDate(
            UUID clubId,
            LocalDate date
    ) {
        return getDetailedScheduledTrainingsByDate(
                clubId,
                date,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<GroupTrainingResponse>
    getDetailedScheduledTrainingsByDateRange(
            UUID clubId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        return getDetailedScheduledTrainingsByDateRange(
                clubId,
                startDate,
                endDate,
                null
        );
    }

    @Transactional(readOnly = true)
    public List<GroupTrainingResponse>
    getDetailedScheduledTrainingsByDateRange(
            UUID clubId,
            LocalDate startDate,
            LocalDate endDate,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(startDate);
        Objects.requireNonNull(endDate);

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "End date must not be before start date"
            );
        }

        List<GroupTraining> trainings =
                trainingRepository
                        .findByClubIdAndScheduledDateBetweenAndStatusOrderByScheduledDateAscStartTimeAsc(
                                clubId,
                                startDate,
                                endDate,
                                GroupTraining.TrainingStatus.scheduled
                        );

        return trainings.stream()
                .map(training ->
                        getDetailedTrainingResponse(
                                clubId,
                                training,
                                playerId
                        )
                )
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GroupTrainingResponse> getDetailedScheduledTrainingsByDate(
            UUID clubId,
            LocalDate date,
            UUID playerId
    ) {
        List<GroupTraining> trainings =
                getScheduledTrainingsByDate(clubId, date);

        return trainings.stream()
                .map(training ->
                        getDetailedTrainingResponse(
                                clubId,
                                training,
                                playerId
                        )
                )
                .toList();
    }

    @Transactional(readOnly = true)
    public GroupTrainingResponse getDetailedTrainingResponse(
            UUID clubId,
            GroupTraining training
    ) {
        return getDetailedTrainingResponse(
                clubId,
                training,
                null
        );
    }

    @Transactional(readOnly = true)
    public GroupTrainingResponse getDetailedTrainingResponse(
            UUID clubId,
            GroupTraining training,
            UUID playerId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(training);

        if (!clubId.equals(training.getClubId())) {
            throw new GroupTrainingNotFoundException();
        }

        User coach = userRepo.findByIdAndClubId(
                training.getCoachId(),
                clubId
        ).orElseThrow(() ->
                new IllegalStateException(
                        "Training coach not found in this club"
                )
        );

        long mainPlayersCount =
                enrollmentRepository.countByGroupTrainingIdAndStatus(
                        training.getId(),
                        GroupEnrollment.EnrollmentStatus.main
                );

        long reservePlayersCount =
                enrollmentRepository.countByGroupTrainingIdAndStatus(
                        training.getId(),
                        GroupEnrollment.EnrollmentStatus.reserve
                );

        GroupEnrollment.EnrollmentStatus myEnrollmentStatus = null;
        Integer myReservePosition = null;

        if (playerId != null) {
            Optional<GroupEnrollment> enrollment =
                    enrollmentRepository
                            .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                                    training.getId(),
                                    playerId,
                                    Set.of(
                                            GroupEnrollment.EnrollmentStatus.main,
                                            GroupEnrollment.EnrollmentStatus.reserve
                                    )
                            );

            if (enrollment.isPresent()) {
                GroupEnrollment myEnrollment = enrollment.get();

                myEnrollmentStatus = myEnrollment.getStatus();

                if (myEnrollmentStatus ==
                        GroupEnrollment.EnrollmentStatus.reserve) {
                    myReservePosition =
                            myEnrollment.getQueuePosition();
                }
            }
        }

        return GroupTrainingResponse.from(
                training,
                coach.getFirstName(),
                coach.getLastName(),
                mainPlayersCount,
                reservePlayersCount,
                myEnrollmentStatus,
                myReservePosition
        );
    }

    @Transactional(readOnly = true)
    public GroupTrainingParticipantsResponse getParticipants(
            UUID clubId,
            UUID trainingId
    ) {
        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);

        trainingRepository.findByIdAndClubId(
                trainingId,
                clubId
        ).orElseThrow(
                GroupTrainingNotFoundException::new
        );

        List<GroupEnrollment> mainPlayers =
                enrollmentRepository
                        .findByGroupTrainingIdAndStatusIn(
                                trainingId,
                                Set.of(
                                        GroupEnrollment.EnrollmentStatus.main
                                )
                        );

        List<GroupEnrollment> reserves =
                enrollmentRepository
                        .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                                trainingId,
                                GroupEnrollment.EnrollmentStatus.reserve
                        );

        int freeMainSlots = Math.max(
                0,
                4 - mainPlayers.size()
        );

        int freeReserveSlots = Math.max(
                0,
                4 - reserves.size()
        );

        Map<UUID, String> names = personNames(
                clubId,
                Stream.concat(mainPlayers.stream(), reserves.stream())
                        .map(GroupEnrollment::getPlayerId)
                        .toList()
        );

        List<GroupEnrollmentResponse> mainResponses =
                mainPlayers.stream()
                        .map(enrollment -> GroupEnrollmentResponse.from(enrollment, names))
                        .toList();

        List<GroupEnrollmentResponse> reserveResponses =
                reserves.stream()
                        .map(enrollment -> GroupEnrollmentResponse.from(enrollment, names))
                        .toList();

        return new GroupTrainingParticipantsResponse(
                trainingId,
                mainResponses,
                reserveResponses,
                freeMainSlots,
                freeReserveSlots
        );
    }

    private boolean hasOverlappingMainTraining(
            UUID clubId,
            UUID playerId,
            GroupTraining newTraining
    ) {
        List<GroupEnrollment> mainEnrollments =
                enrollmentRepository.findByPlayerIdAndStatus(
                        playerId,
                        GroupEnrollment.EnrollmentStatus.main
                );

        for (GroupEnrollment enrollment : mainEnrollments) {

            if (enrollment.getGroupTrainingId()
                    .equals(newTraining.getId())) {
                continue;
            }

            GroupTraining existingTraining =
                    trainingRepository.findByIdAndClubId(
                            enrollment.getGroupTrainingId(),
                            clubId
                    ).orElse(null);

            if (existingTraining == null) {
                continue;
            }

            if (existingTraining.getStatus()
                    != GroupTraining.TrainingStatus.scheduled) {
                continue;
            }

            boolean overlaps =
                    TrainingTimeConflictPolicy.overlaps(
                            newTraining.getScheduledDate(),
                            newTraining.getStartTime(),
                            newTraining.getEndTime(),
                            existingTraining.getScheduledDate(),
                            existingTraining.getStartTime(),
                            existingTraining.getEndTime()
                    );

            if (overlaps) {
                return true;
            }
        }

        return false;
    }

    private void ensureNoOverlappingMainTraining(
            UUID clubId,
            UUID playerId,
            GroupTraining newTraining
    ) {
        if (hasOverlappingMainTraining(
                clubId,
                playerId,
                newTraining
        )) {
            throw new IllegalStateException(
                    "Player already has an overlapping group training"
            );
        }
    }

    private void ensureNoOverlappingIndividualTraining(
            UUID clubId,
            UUID coachId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {

        List<IndividualTraining> individualSlots =
                individualTrainingRepository
                        .findByClubIdAndCoachIdAndScheduledDateAndStatusIn(
                                clubId,
                                coachId,
                                scheduledDate,
                                List.of(
                                        IndividualTraining.TrainingStatus.available,
                                        IndividualTraining.TrainingStatus.booked
                                )
                        );

        for (IndividualTraining slot : individualSlots) {

            boolean overlaps =
                    startTime.isBefore(slot.getEndTime())
                            && slot.getStartTime().isBefore(endTime);

            if (overlaps) {
                throw new IllegalStateException(
                        "Coach has an overlapping individual training slot"
                );
            }
        }
    }

    private boolean hasOverlappingIndividualReservation(
            UUID clubId,
            UUID playerId,
            GroupTraining newTraining
    ) {

        List<IndividualTraining> bookedSlots =
                individualTrainingRepository
                        .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                                clubId,
                                playerId,
                                newTraining.getScheduledDate(),
                                IndividualTraining.TrainingStatus.booked
                        );

        for (IndividualTraining slot : bookedSlots) {

            boolean overlaps =
                    TrainingTimeConflictPolicy.overlaps(
                            newTraining.getScheduledDate(),
                            newTraining.getStartTime(),
                            newTraining.getEndTime(),
                            slot.getScheduledDate(),
                            slot.getStartTime(),
                            slot.getEndTime()
                    );

            if (overlaps) {
                return true;
            }
        }

        return false;
    }

    private boolean hasConflictForMainPlacement(
            UUID clubId,
            UUID playerId,
            GroupTraining training
    ) {
        return hasOverlappingMainTraining(
                clubId,
                playerId,
                training
        ) || hasOverlappingIndividualReservation(
                clubId,
                playerId,
                training
        );
    }

    private void ensureEnrolledPlayersCanAttend(
            UUID clubId,
            UUID trainingId,
            LocalDate scheduledDate,
            LocalTime startTime,
            LocalTime endTime
    ) {

        List<GroupEnrollment> mainPlayers =
                enrollmentRepository.findByGroupTrainingIdAndStatusIn(
                        trainingId,
                        Set.of(GroupEnrollment.EnrollmentStatus.main)
                );

        for (GroupEnrollment enrollment : mainPlayers) {

            UUID playerId = enrollment.getPlayerId();

            List<GroupEnrollment> otherEnrollments =
                    enrollmentRepository.findByPlayerIdAndStatus(
                            playerId,
                            GroupEnrollment.EnrollmentStatus.main
                    );

            for (GroupEnrollment other : otherEnrollments) {

                // Ignore the training currently being edited
                if (trainingId.equals(other.getGroupTrainingId())) {
                    continue;
                }

                GroupTraining otherTraining =
                        trainingRepository.findByIdAndClubId(
                                other.getGroupTrainingId(),
                                clubId
                        ).orElse(null);

                if (otherTraining == null
                        || otherTraining.getStatus()
                        != GroupTraining.TrainingStatus.scheduled) {
                    continue;
                }

                boolean overlaps =
                        TrainingTimeConflictPolicy.overlaps(
                                scheduledDate,
                                startTime,
                                endTime,
                                otherTraining.getScheduledDate(),
                                otherTraining.getStartTime(),
                                otherTraining.getEndTime()
                        );

                if (overlaps) {
                    throw new IllegalStateException(
                            "Enrolled player has an overlapping group training"
                    );
                }
            }

            List<IndividualTraining> bookedSlots =
                    individualTrainingRepository
                            .findByClubIdAndPlayerIdAndScheduledDateAndStatus(
                                    clubId,
                                    playerId,
                                    scheduledDate,
                                    IndividualTraining.TrainingStatus.booked
                            );

            for (IndividualTraining slot : bookedSlots) {

                boolean overlaps =
                        TrainingTimeConflictPolicy.overlaps(
                                scheduledDate,
                                startTime,
                                endTime,
                                slot.getScheduledDate(),
                                slot.getStartTime(),
                                slot.getEndTime()
                        );

                if (overlaps) {
                    throw new IllegalStateException(
                            "Enrolled player has an overlapping individual training"
                    );
                }
            }
        }
    }

    @Transactional(readOnly = true)
    public Map<UUID, String> personNames(
            UUID clubId,
            Collection<UUID> userIds
    ) {
        Map<UUID, String> names = new HashMap<>();
        Set<UUID> ids = new HashSet<>();
        for (UUID userId : userIds) {
            if (userId != null) {
                ids.add(userId);
            }
        }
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
}
