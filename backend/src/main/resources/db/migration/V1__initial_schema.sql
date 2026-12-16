CREATE TYPE user_role AS ENUM ('player', 'coach', 'admin');

CREATE TYPE match_status AS ENUM ('open', 'accepted', 'pending_confirmation', 'completed', 'cancelled');

CREATE TYPE notification_status AS ENUM ('pending', 'sent', 'failed');

CREATE TABLE clubs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name varchar(150) NOT NULL,
    address varchar(255) NOT NULL,
    latitude double precision,
    longitude double precision,
    owner_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_clubs_latitude CHECK (latitude IS NULL OR (latitude >= -90 AND latitude <= 90)),
    CONSTRAINT chk_clubs_longitude CHECK (longitude IS NULL OR (longitude >= -180 AND longitude <= 180))
);

CREATE TABLE users (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    club_id uuid NOT NULL REFERENCES clubs(id),
    first_name varchar(100) NOT NULL,
    last_name varchar(100) NOT NULL,
    email varchar(255) NOT NULL UNIQUE,
    phone varchar(30),
    password_hash varchar(255) NOT NULL,
    role user_role NOT NULL DEFAULT 'player',
    elo_rating integer NOT NULL DEFAULT 1000,
    privacy_consent_at timestamptz NOT NULL DEFAULT now(),
    created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE clubs
    ADD CONSTRAINT fk_clubs_owner
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE SET NULL;

CREATE TABLE matches (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    club_id uuid NOT NULL REFERENCES clubs(id),
    creator_id uuid NOT NULL REFERENCES users(id),
    opponent_id uuid REFERENCES users(id),
    scheduled_date date NOT NULL,
    scheduled_time time NOT NULL,
    level varchar(50) NOT NULL,
    status match_status NOT NULL DEFAULT 'open',
    score varchar(50),
    winner_id uuid REFERENCES users(id),
    confirmed_by_admin_id uuid REFERENCES users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chk_matches_distinct_players CHECK (opponent_id IS NULL OR opponent_id <> creator_id),
    CONSTRAINT chk_matches_valid_winner CHECK (winner_id IS NULL OR winner_id IN (creator_id, opponent_id))
);

CREATE TABLE email_notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    club_id uuid NOT NULL REFERENCES clubs(id),
    user_id uuid NOT NULL REFERENCES users(id),
    event_type varchar(64) NOT NULL,
    payload jsonb NOT NULL,
    status notification_status NOT NULL DEFAULT 'pending',
    retry_count integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    sent_at timestamptz,
    CONSTRAINT chk_email_notifications_retry CHECK (retry_count >= 0)
);

CREATE INDEX idx_users_club_elo ON users (club_id, elo_rating DESC);

CREATE INDEX idx_matches_club_date ON matches (club_id, scheduled_date);
CREATE INDEX idx_matches_club_status ON matches (club_id, status);

CREATE INDEX idx_email_notifications_pending
    ON email_notifications (created_at)
    WHERE status = 'pending' AND retry_count < 3;
