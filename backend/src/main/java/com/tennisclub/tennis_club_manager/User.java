package com.tennisclub.tennis_club_manager;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "club_id", nullable = false)
    private TennisClub club;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "role", columnDefinition = "user_role", nullable = false)
    @Builder.Default
    private Role role = Role.player;

    @Column(name = "elo_rating", nullable = false)
    @Builder.Default
    private Integer eloRating = 1000;

    @Column(name = "privacy_consent_at", nullable = false)
    private OffsetDateTime privacyConsentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (this.role == null) {
            this.role = Role.player;
        }
        if (this.eloRating == null) {
            this.eloRating = 1000;
        }
        if (this.privacyConsentAt == null) {
            this.privacyConsentAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
    }
}
