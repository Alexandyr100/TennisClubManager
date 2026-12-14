
package tennis_club_manager.training.group;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.List;

import tennis_club_manager.training.TrainingTimeConflictPolicy;
import java.time.LocalDate;
import java.time.LocalTime;

@Service
public class GroupTrainingService {

    private final GroupTrainingRepository trainingRepository;
    private final GroupEnrollmentRepository enrollmentRepository;

    private static final Set<GroupEnrollment.EnrollmentStatus>
            ACTIVE_STATUSES = Set.of(
            GroupEnrollment.EnrollmentStatus.main,
            GroupEnrollment.EnrollmentStatus.reserve
    );

    public GroupTrainingService(
            GroupTrainingRepository trainingRepository,
            GroupEnrollmentRepository enrollmentRepository
    ) {
        this.trainingRepository = trainingRepository;
        this.enrollmentRepository = enrollmentRepository;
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

        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Training not found"
                        )
                );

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


        if (placement == GroupTrainingCapacityPolicy.Placement.MAIN) {
            ensureNoOverlappingMainTraining(
                    clubId,
                    playerId,
                    training
            );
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

        return enrollmentRepository.save(enrollment);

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


        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(
                        GroupTrainingNotFoundException::new
                );

        GroupEnrollment enrollment = enrollmentRepository
                .findByGroupTrainingIdAndPlayerIdAndStatusIn(
                        trainingId,
                        playerId,
                        ACTIVE_STATUSES
                )
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Active enrollment not found"
                        )
                );

        boolean wasMain = enrollment.getStatus()
                == GroupEnrollment.EnrollmentStatus.main;

        enrollment.cancel();
        enrollmentRepository.saveAndFlush(enrollment);


        if (wasMain) {

            GroupEnrollment candidate =
                    enrollmentRepository
                            .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                                    trainingId,
                                    GroupEnrollment.EnrollmentStatus.reserve
                            )
                            .orElse(null);

            if (candidate != null) {

                // Check whether the first reserve can be promoted
                boolean hasConflict = hasOverlappingMainTraining(
                        clubId,
                        candidate.getPlayerId(),
                        training
                );

                if (hasConflict) {

                    // Find the next eligible reserve
                    List<GroupEnrollment> reserves =
                            enrollmentRepository
                                    .findByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                                            trainingId,
                                            GroupEnrollment.EnrollmentStatus.reserve
                                    );

                    candidate = null;

                    for (GroupEnrollment reserve : reserves) {

                        if (!hasOverlappingMainTraining(
                                clubId,
                                reserve.getPlayerId(),
                                training
                        )) {
                            candidate = reserve;
                            break;
                        }
                    }
                }

                // Promote the first eligible reserve
                if (candidate != null) {
                    candidate.promoteToMain();

                    enrollmentRepository.saveAndFlush(
                            candidate
                    );
                }
            }
        }

        reorderReserves(trainingId);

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

        return trainingRepository.save(training);
    }


    @Transactional
    public GroupTraining cancelGroupTraining(
            UUID clubId,
            UUID trainingId
    ) {

        Objects.requireNonNull(clubId);
        Objects.requireNonNull(trainingId);


        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(
                        trainingId,
                        clubId
                )
                .orElseThrow(
                        GroupTrainingNotFoundException::new
                );


        training.cancel();

        return trainingRepository.save(training);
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

        training.updateDetails(
                coachId,
                scheduledDate,
                startTime,
                endTime,
                level
        );

        return trainingRepository.save(training);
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

        List<GroupEnrollmentResponse> mainResponses =
                mainPlayers.stream()
                        .map(GroupEnrollmentResponse::from)
                        .toList();

        List<GroupEnrollmentResponse> reserveResponses =
                reserves.stream()
                        .map(GroupEnrollmentResponse::from)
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
}