CREATE TYPE group_training_status AS ENUM ('scheduled', 'cancelled');

CREATE TYPE enrollment_status AS ENUM ('main', 'reserve', 'cancelled');

CREATE TABLE group_trainings (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    club_id uuid NOT NULL REFERENCES clubs(id),
    coach_id uuid NOT NULL REFERENCES users(id),
    scheduled_date date NOT NULL,
    start_time time NOT NULL,
    end_time time NOT NULL,
    level varchar(50) NOT NULL,
    status group_training_status NOT NULL DEFAULT 'scheduled',
    created_at timestamp NOT NULL DEFAULT now(),
    CONSTRAINT chk_group_trainings_time CHECK (end_time > start_time)
);

CREATE TABLE group_enrollments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_training_id uuid NOT NULL REFERENCES group_trainings(id) ON DELETE CASCADE,
    player_id uuid NOT NULL REFERENCES users(id),
    status enrollment_status NOT NULL,
    queue_position integer,
    enrolled_at timestamp NOT NULL DEFAULT now(),
    CONSTRAINT chk_group_enrollments_queue CHECK (
        (status = 'reserve' AND queue_position BETWEEN 1 AND 4)
        OR (status <> 'reserve' AND queue_position IS NULL)
    )
);

CREATE TABLE individual_training_slots (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    club_id uuid NOT NULL REFERENCES clubs(id),
    coach_id uuid NOT NULL REFERENCES users(id),
    scheduled_date date NOT NULL,
    start_time time NOT NULL,
    end_time time NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'available',
    created_at timestamp NOT NULL DEFAULT now(),
    CONSTRAINT chk_individual_training_slots_time CHECK (end_time > start_time),
    CONSTRAINT chk_individual_training_slots_status CHECK (status IN ('available', 'booked', 'cancelled'))
);

CREATE TABLE individual_training_reservations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    slot_id uuid NOT NULL REFERENCES individual_training_slots(id) ON DELETE CASCADE,
    player_id uuid NOT NULL REFERENCES users(id),
    status varchar(20) NOT NULL DEFAULT 'booked',
    booked_at timestamp NOT NULL DEFAULT now(),
    cancelled_at timestamp,
    CONSTRAINT chk_individual_training_reservations_status CHECK (status IN ('booked', 'cancelled')),
    CONSTRAINT chk_individual_training_reservations_cancelled_at CHECK (
        (status = 'cancelled' AND cancelled_at IS NOT NULL)
        OR (status = 'booked' AND cancelled_at IS NULL)
    )
);

-- Indexes aligned with GroupTrainingRepository queries
CREATE INDEX idx_group_trainings_club_date_status_start
    ON group_trainings (club_id, scheduled_date, status, start_time);
CREATE INDEX idx_group_trainings_club_coach_date_status
    ON group_trainings (club_id, coach_id, scheduled_date, status);

-- Partial unique index & query indexes aligned with GroupEnrollmentRepository
CREATE UNIQUE INDEX uq_group_enrollments_active
    ON group_enrollments (group_training_id, player_id)
    WHERE status IN ('main', 'reserve');
CREATE INDEX idx_group_enrollments_training_status_queue
    ON group_enrollments (group_training_id, status, queue_position);
CREATE INDEX idx_group_enrollments_reserve_queue
    ON group_enrollments (group_training_id, queue_position)
    WHERE status = 'reserve';
CREATE INDEX idx_group_enrollments_player_status
    ON group_enrollments (player_id, status);

-- Indexes aligned with IndividualTrainingSlotRepository queries
CREATE INDEX idx_individual_slots_club_date_status_start
    ON individual_training_slots (club_id, scheduled_date, status, start_time);
CREATE INDEX idx_individual_slots_club_coach_date_status_start
    ON individual_training_slots (club_id, coach_id, scheduled_date, status, start_time);

-- Partial unique index & query indexes aligned with IndividualTrainingReservationRepository
CREATE UNIQUE INDEX uq_individual_training_reservations_active_slot
    ON individual_training_reservations (slot_id)
    WHERE status = 'booked';
CREATE INDEX idx_individual_reservations_slot_status_player
    ON individual_training_reservations (slot_id, status, player_id);
CREATE INDEX idx_individual_reservations_player_status
    ON individual_training_reservations (player_id, status);
