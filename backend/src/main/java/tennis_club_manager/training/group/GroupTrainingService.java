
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

        trainingRepository.findByIdAndClubIdForUpdate(
                trainingId, clubId
        ).orElseThrow(() ->
                new IllegalArgumentException(
                        "Training not found"
                )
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
            enrollmentRepository
                    .findFirstByGroupTrainingIdAndStatusOrderByQueuePositionAsc(
                            trainingId,
                            GroupEnrollment.EnrollmentStatus.reserve
                    )
                    .ifPresent(reserve -> {
                        reserve.promoteToMain();
                        enrollmentRepository.saveAndFlush(reserve);
                    });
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


}
