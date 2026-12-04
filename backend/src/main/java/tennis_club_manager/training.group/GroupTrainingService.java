
package tennis_club_manager.training.group;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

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

        // 1. Find and lock the training
        GroupTraining training = trainingRepository
                .findByIdAndClubIdForUpdate(trainingId, clubId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Training not found"
                        )
                );

        // 2. Check training status
        if (training.getStatus()
                != GroupTraining.TrainingStatus.scheduled) {
            throw new IllegalStateException(
                    "Training is cancelled"
            );
        }

        // 3. Check that training has not started
        LocalDateTime startDateTime = LocalDateTime.of(
                training.getScheduledDate(),
                training.getStartTime()
        );

        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new IllegalStateException(
                    "Training has already started"
            );
        }

        // 4. Prevent duplicate active enrollment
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

        // 5. Count occupied places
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

        // 6. Determine placement
        GroupTrainingCapacityPolicy.Placement placement =
                GroupTrainingCapacityPolicy.choosePlacement(
                        Math.toIntExact(mainCount),
                        Math.toIntExact(reserveCount)
                );

        // 7. Create the enrollment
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

        // 8. Save enrollment
        return enrollmentRepository.save(enrollment);
    }
}
