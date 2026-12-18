package com.tennisclub.tennis_club_manager.training;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;
import java.util.UUID;

@Component
public class TrainingActorLock {

    private static final int COACH_NAMESPACE = 0x434F4143;
    private static final int PLAYER_NAMESPACE = 0x504C4159;
    private static final int CLUB_NAMESPACE = 0x434C5542;

    @PersistenceContext
    private EntityManager entityManager;

    public void lockCoach(UUID coachId) {lock(COACH_NAMESPACE, coachId);}

    public void lockPlayer(UUID playerId) {lock(PLAYER_NAMESPACE, playerId);}

    public void lockClub(UUID clubId) {lock(CLUB_NAMESPACE, clubId);}

    private void lock(int namespace, UUID actorId) {

        Objects.requireNonNull(actorId, "actorId");

        if (!TransactionSynchronizationManager
                .isActualTransactionActive()) {

            throw new IllegalStateException(
                    "Training lock requires an active transaction"
            );
        }

        entityManager.createNativeQuery(
                        """
                        SELECT 1
                        FROM pg_advisory_xact_lock(
                            :namespace,
                            :actorHash
                        )
                        """,
                        Integer.class
                )
                .setParameter("namespace", namespace)
                .setParameter("actorHash", actorId.hashCode())
                .getSingleResult();
    }
}
