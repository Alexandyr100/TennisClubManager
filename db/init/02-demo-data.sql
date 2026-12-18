DO $$
DECLARE
    demo_password CONSTANT varchar := '$2a$10$RkCL5YmOwMMJto94EyZaOeoRf1engbtth.Kl7n1bXX/DvxcCz8L/O';
    haskovo CONSTANT uuid := '11111111-1111-1111-1111-111111111111';
    yambol CONSTANT uuid := '22222222-2222-2222-2222-222222222222';
    male_first_bg text[] := ARRAY['Мартин', 'Кристиан', 'Владимир', 'Христо', 'Емил', 'Любомир', 'Пламен', 'Здравко', 'Йордан', 'Васил'];
    male_first_en text[] := ARRAY['martin', 'kristian', 'vladimir', 'hristo', 'emil', 'lyubomir', 'plamen', 'zdravko', 'yordan', 'vasil'];
    female_first_bg text[] := ARRAY['Ивана', 'Теодора', 'Цветелина', 'Никол', 'Радина', 'Симона', 'Яна', 'Анелия', 'Борислава', 'Мила'];
    female_first_en text[] := ARRAY['ivana', 'teodora', 'tsvetelina', 'nikol', 'radina', 'simona', 'yana', 'aneliya', 'borislava', 'mila'];
    male_last_bg text[] := ARRAY['Попов', 'Русев', 'Найденов', 'Славов', 'Митев', 'Генчев', 'Луканов', 'Дончев', 'Бонев', 'Желев'];
    female_last_bg text[] := ARRAY['Попова', 'Русева', 'Найденова', 'Славова', 'Митева', 'Генчева', 'Луканова', 'Дончева', 'Бонева', 'Желева'];
    male_last_en text[] := ARRAY['popov', 'rusev', 'naydenov', 'slavov', 'mitev', 'genchev', 'lukanov', 'donchev', 'bonev', 'zhelev'];
    female_last_en text[] := ARRAY['popova', 'ruseva', 'naydenova', 'slavova', 'miteva', 'gencheva', 'lukanova', 'doncheva', 'boneva', 'zheleva'];
    levels text[] := ARRAY['Начинаещи', 'Средно', 'Напреднали'];
    scores text[] := ARRAY['6-4, 6-2', '6-3, 7-5', '7-6, 6-4', '6-2, 3-6, 6-4', '6-1, 6-3', '4-6, 6-3, 7-5', '7-5, 7-5', '6-4, 4-6, 6-3'];
    club_ids uuid[] := ARRAY[haskovo, yambol];
    extra_players int[] := ARRAY[27, 33];
    name_shift int[] := ARRAY[0, 5];
    club_id_value uuid;
    admin_id uuid;
    coaches uuid[];
    players uuid[];
    generated uuid[];
    training_id uuid;
    a_index int;
    b_index int;
    first_index int;
    last_index int;
    enrol_count int;
    np int;
    ng int;
    nc int;
    ci int;
    i int;
    j int;
    k int;
    h int;
    day_value date;
    slot_start time;
    slot_status individual_training_status;
    slot_player uuid;
    m record;
    ra int;
    rb int;
    ea double precision;
    sa int;
BEGIN
    INSERT INTO clubs (id, name, address, latitude, longitude) VALUES
    (haskovo, 'ТК Хасково', 'парк Кенана, 6300 Хасково', 41.9467, 25.5453),
    (yambol, 'ТК Ямбол', 'Градски парк, 8600 Ямбол', 42.4842, 26.5035);

    INSERT INTO users (id, club_id, first_name, last_name, email, password_hash, role) VALUES
    ('10000000-0000-0000-0000-000000000001', haskovo, 'Димитър', 'Стоянов', 'dimitar.stoyanov@example.com', demo_password, 'admin'),
    ('10000000-0000-0000-0000-000000000002', haskovo, 'Георги', 'Николов', 'georgi.nikolov@example.com', demo_password, 'coach'),
    ('10000000-0000-0000-0000-000000000013', haskovo, 'Радослав', 'Ангелов', 'radoslav.angelov@example.com', demo_password, 'coach'),
    ('10000000-0000-0000-0000-000000000003', haskovo, 'Петър', 'Иванов', 'petar.ivanov@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000004', haskovo, 'Мария', 'Тодорова', 'maria.todorova@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000005', haskovo, 'Стефан', 'Колев', 'stefan.kolev@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000006', haskovo, 'Елена', 'Димитрова', 'elena.dimitrova@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000007', haskovo, 'Николай', 'Петров', 'nikolay.petrov@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000008', haskovo, 'Виктория', 'Георгиева', 'viktoria.georgieva@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000009', haskovo, 'Иван', 'Христов', 'ivan.hristov@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000010', haskovo, 'Десислава', 'Маринова', 'desislava.marinova@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000011', haskovo, 'Александър', 'Танев', 'aleksandar.tanev@example.com', demo_password, 'player'),
    ('10000000-0000-0000-0000-000000000012', haskovo, 'Габриела', 'Кирилова', 'gabriela.kirilova@example.com', demo_password, 'player'),
    ('20000000-0000-0000-0000-000000000001', yambol, 'Красимир', 'Василев', 'krasimir.vasilev@example.com', demo_password, 'admin'),
    ('20000000-0000-0000-0000-000000000002', yambol, 'Иванка', 'Маринова', 'ivanka.marinova@example.com', demo_password, 'coach'),
    ('20000000-0000-0000-0000-000000000007', yambol, 'Валентин', 'Кръстев', 'valentin.krastev@example.com', demo_password, 'coach'),
    ('20000000-0000-0000-0000-000000000003', yambol, 'Тодор', 'Атанасов', 'todor.atanasov@example.com', demo_password, 'player'),
    ('20000000-0000-0000-0000-000000000004', yambol, 'Даниела', 'Христова', 'daniela.hristova@example.com', demo_password, 'player'),
    ('20000000-0000-0000-0000-000000000005', yambol, 'Борис', 'Илиев', 'boris.iliev@example.com', demo_password, 'player'),
    ('20000000-0000-0000-0000-000000000006', yambol, 'Калина', 'Стефанова', 'kalina.stefanova@example.com', demo_password, 'player');

    UPDATE clubs SET owner_id = '10000000-0000-0000-0000-000000000001' WHERE id = haskovo;
    UPDATE clubs SET owner_id = '20000000-0000-0000-0000-000000000001' WHERE id = yambol;

    FOR ci IN 1..2 LOOP
        FOR i IN 0..extra_players[ci] - 1 LOOP
            j := i / 2;
            first_index := 1 + j % 10;
            last_index := 1 + (j % 10 + j / 10 + name_shift[ci]) % 10;
            IF i % 2 = 0 THEN
                INSERT INTO users (club_id, first_name, last_name, email, password_hash, role, created_at)
                VALUES (club_ids[ci], male_first_bg[first_index], male_last_bg[last_index],
                        male_first_en[first_index] || '.' || male_last_en[last_index] || '@example.com',
                        demo_password, 'player', now() - (i || ' days')::interval);
            ELSE
                INSERT INTO users (club_id, first_name, last_name, email, password_hash, role, created_at)
                VALUES (club_ids[ci], female_first_bg[first_index], female_last_bg[last_index],
                        female_first_en[first_index] || '.' || female_last_en[last_index] || '@example.com',
                        demo_password, 'player', now() - (i || ' days')::interval);
            END IF;
        END LOOP;
    END LOOP;

    INSERT INTO group_trainings (id, club_id, coach_id, scheduled_date, start_time, end_time, level, status) VALUES
    ('30000000-0000-0000-0000-000000000001', haskovo, '10000000-0000-0000-0000-000000000002', CURRENT_DATE + 2, '18:00', '19:30', 'Средно', 'scheduled'),
    ('30000000-0000-0000-0000-000000000002', haskovo, '10000000-0000-0000-0000-000000000002', CURRENT_DATE + 4, '18:00', '19:30', 'Напреднали', 'scheduled'),
    ('30000000-0000-0000-0000-000000000003', haskovo, '10000000-0000-0000-0000-000000000013', CURRENT_DATE + 6, '17:00', '18:30', 'Начинаещи', 'scheduled'),
    ('30000000-0000-0000-0000-000000000004', yambol, '20000000-0000-0000-0000-000000000002', CURRENT_DATE + 3, '17:30', '19:00', 'Начинаещи', 'scheduled');

    INSERT INTO group_enrollments (group_training_id, player_id, status, queue_position, enrolled_at) VALUES
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000003', 'main', NULL, now() - interval '3 days'),
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000004', 'main', NULL, now() - interval '3 days' + interval '1 hour'),
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000005', 'main', NULL, now() - interval '3 days' + interval '2 hours'),
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000006', 'main', NULL, now() - interval '3 days' + interval '3 hours'),
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000007', 'reserve', 1, now() - interval '2 days'),
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000008', 'reserve', 2, now() - interval '2 days' + interval '1 hour'),
    ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000009', 'reserve', 3, now() - interval '2 days' + interval '2 hours'),
    ('30000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000003', 'main', NULL, now() - interval '1 day'),
    ('30000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000004', 'main', NULL, now() - interval '1 day' + interval '1 hour'),
    ('30000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000011', 'main', NULL, now() - interval '1 day'),
    ('30000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000012', 'main', NULL, now() - interval '1 day' + interval '1 hour'),
    ('30000000-0000-0000-0000-000000000004', '20000000-0000-0000-0000-000000000003', 'main', NULL, now() - interval '2 days'),
    ('30000000-0000-0000-0000-000000000004', '20000000-0000-0000-0000-000000000004', 'main', NULL, now() - interval '2 days' + interval '1 hour');

    INSERT INTO individual_trainings (id, club_id, coach_id, player_id, scheduled_date, start_time, end_time, status) VALUES
    ('40000000-0000-0000-0000-000000000001', haskovo, '10000000-0000-0000-0000-000000000002', NULL, CURRENT_DATE + 1, '10:00', '11:00', 'available'),
    ('40000000-0000-0000-0000-000000000002', haskovo, '10000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000003', CURRENT_DATE + 1, '11:00', '12:00', 'booked'),
    ('40000000-0000-0000-0000-000000000003', haskovo, '10000000-0000-0000-0000-000000000002', NULL, CURRENT_DATE + 3, '16:00', '17:00', 'available'),
    ('40000000-0000-0000-0000-000000000004', haskovo, '10000000-0000-0000-0000-000000000013', NULL, CURRENT_DATE + 2, '09:00', '10:00', 'available'),
    ('40000000-0000-0000-0000-000000000005', yambol, '20000000-0000-0000-0000-000000000002', NULL, CURRENT_DATE + 2, '09:00', '10:00', 'available'),
    ('40000000-0000-0000-0000-000000000006', yambol, '20000000-0000-0000-0000-000000000002', '20000000-0000-0000-0000-000000000003', CURRENT_DATE + 2, '10:30', '11:30', 'booked');

    INSERT INTO matches (id, club_id, creator_id, opponent_id, scheduled_date, scheduled_time, level, status, score, winner_id, confirmed_by_admin_id) VALUES
    ('50000000-0000-0000-0000-000000000001', haskovo, '10000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000007', CURRENT_DATE - 12, '17:00', 'Напреднали', 'completed', '6-4, 6-2', '10000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001'),
    ('50000000-0000-0000-0000-000000000002', haskovo, '10000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000006', CURRENT_DATE - 10, '15:00', 'Средно', 'completed', '6-3, 7-5', '10000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001'),
    ('50000000-0000-0000-0000-000000000003', haskovo, '10000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000005', CURRENT_DATE - 7, '18:00', 'Средно', 'completed', '7-6, 6-4', '10000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001'),
    ('50000000-0000-0000-0000-000000000004', haskovo, '10000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000008', CURRENT_DATE - 5, '16:00', 'Средно', 'completed', '6-2, 3-6, 6-4', '10000000-0000-0000-0000-000000000006', '10000000-0000-0000-0000-000000000001'),
    ('50000000-0000-0000-0000-000000000005', haskovo, '10000000-0000-0000-0000-000000000005', '10000000-0000-0000-0000-000000000009', CURRENT_DATE - 2, '18:00', 'Средно', 'pending_confirmation', '6-4, 4-6, 6-3', '10000000-0000-0000-0000-000000000005', NULL),
    ('50000000-0000-0000-0000-000000000006', haskovo, '10000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000010', CURRENT_DATE + 2, '10:00', 'Средно', 'accepted', NULL, NULL, NULL),
    ('50000000-0000-0000-0000-000000000007', haskovo, '10000000-0000-0000-0000-000000000003', NULL, CURRENT_DATE + 3, '18:30', 'Напреднали', 'open', NULL, NULL, NULL),
    ('50000000-0000-0000-0000-000000000008', haskovo, '10000000-0000-0000-0000-000000000011', NULL, CURRENT_DATE + 5, '11:00', 'Начинаещи', 'open', NULL, NULL, NULL),
    ('50000000-0000-0000-0000-000000000009', haskovo, '10000000-0000-0000-0000-000000000007', '10000000-0000-0000-0000-000000000012', CURRENT_DATE + 1, '17:00', 'Начинаещи', 'cancelled', NULL, NULL, NULL),
    ('50000000-0000-0000-0000-000000000010', yambol, '20000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000004', CURRENT_DATE - 9, '16:00', 'Средно', 'completed', '6-2, 6-4', '20000000-0000-0000-0000-000000000003', '20000000-0000-0000-0000-000000000001'),
    ('50000000-0000-0000-0000-000000000011', yambol, '20000000-0000-0000-0000-000000000005', NULL, CURRENT_DATE + 4, '11:00', 'Начинаещи', 'open', NULL, NULL, NULL);

    FOR ci IN 1..2 LOOP
        club_id_value := club_ids[ci];
        SELECT id INTO admin_id FROM users WHERE club_id = club_id_value AND role = 'admin';
        SELECT array_agg(id ORDER BY id) INTO coaches FROM users WHERE club_id = club_id_value AND role = 'coach';
        SELECT array_agg(id ORDER BY email) INTO players FROM users WHERE club_id = club_id_value AND role = 'player';
        SELECT array_agg(id ORDER BY email) INTO generated FROM users
            WHERE club_id = club_id_value AND role = 'player' AND id::text NOT LIKE '_0000000-0000-0000-0000-%';
        np := array_length(players, 1);
        ng := array_length(generated, 1);
        nc := array_length(coaches, 1);

        FOR k IN 1..60 LOOP
            a_index := (k * 7) % np;
            b_index := (a_index + 1 + (k * 5) % (np - 1)) % np;
            INSERT INTO matches (club_id, creator_id, opponent_id, scheduled_date, scheduled_time, level, status, score, winner_id, confirmed_by_admin_id, created_at)
            VALUES (club_id_value, players[1 + a_index], players[1 + b_index], CURRENT_DATE - 14 - k * 2,
                    CASE WHEN k % 2 = 0 THEN time '17:00' ELSE time '18:30' END,
                    levels[1 + k % 3], 'completed', scores[1 + k % 8],
                    CASE WHEN (k % 10 < 7) = (a_index < b_index) THEN players[1 + a_index] ELSE players[1 + b_index] END,
                    admin_id, (CURRENT_DATE - 20 - k * 2)::timestamp);
        END LOOP;

        FOR k IN 1..12 LOOP
            a_index := (k * 11) % np;
            b_index := (a_index + 3 + k) % np;
            INSERT INTO matches (club_id, creator_id, opponent_id, scheduled_date, scheduled_time, level, status, score, winner_id)
            VALUES (club_id_value, players[1 + a_index],
                    CASE WHEN k <= 6 THEN NULL ELSE players[1 + b_index] END,
                    CASE WHEN k <= 10 THEN CURRENT_DATE + 6 + k ELSE CURRENT_DATE - k END,
                    time '10:00', levels[1 + k % 3],
                    CASE WHEN k <= 6 THEN 'open'::match_status
                         WHEN k <= 9 THEN 'accepted'::match_status
                         WHEN k = 10 THEN 'cancelled'::match_status
                         ELSE 'pending_confirmation'::match_status END,
                    CASE WHEN k > 10 THEN scores[1 + k % 8] END,
                    CASE WHEN k > 10 THEN players[1 + a_index] END);
        END LOOP;

        FOR k IN 1..28 LOOP
            training_id := gen_random_uuid();
            IF k <= 16 THEN
                day_value := CURRENT_DATE - k * 3;
                enrol_count := 4 + k % 5;
            ELSE
                day_value := CURRENT_DATE + k - 9;
                enrol_count := 1 + (k * 3) % 8;
            END IF;
            INSERT INTO group_trainings (id, club_id, coach_id, scheduled_date, start_time, end_time, level, status, created_at)
            VALUES (training_id, club_id_value, coaches[1 + k % nc], day_value, '18:00', '19:30', levels[1 + k % 3],
                    CASE WHEN k = 21 THEN 'cancelled'::group_training_status ELSE 'scheduled'::group_training_status END,
                    (day_value - 10)::timestamp);
            IF k <> 21 THEN
                FOR j IN 0..enrol_count - 1 LOOP
                    INSERT INTO group_enrollments (group_training_id, player_id, status, queue_position, enrolled_at)
                    VALUES (training_id, generated[1 + (k * 5 + j) % ng],
                            CASE WHEN j < 4 THEN 'main'::enrollment_status ELSE 'reserve'::enrollment_status END,
                            CASE WHEN j < 4 THEN NULL ELSE j - 3 END,
                            (day_value - 7)::timestamp + j * interval '1 hour');
                END LOOP;
            END IF;
        END LOOP;

        FOR i IN 0..14 LOOP
            day_value := CURRENT_DATE - 14 + i * 2;
            FOR j IN 1..nc LOOP
                FOR h IN 0..1 LOOP
                    slot_start := time '12:00' + h * interval '1 hour';
                    IF day_value < CURRENT_DATE OR (i + j + h) % 3 = 0 THEN
                        slot_status := 'booked';
                        slot_player := generated[1 + (i * 7 + j * 3 + h) % ng];
                    ELSIF h = 1 AND (i + j) % 5 = 0 THEN
                        slot_status := 'cancelled';
                        slot_player := NULL;
                    ELSE
                        slot_status := 'available';
                        slot_player := NULL;
                    END IF;
                    INSERT INTO individual_trainings (club_id, coach_id, player_id, scheduled_date, start_time, end_time, status, created_at)
                    VALUES (club_id_value, coaches[j], slot_player, day_value, slot_start, slot_start + interval '1 hour',
                            slot_status, (day_value - 14)::timestamp);
                END LOOP;
            END LOOP;
        END LOOP;
    END LOOP;

    FOR m IN
        SELECT creator_id, opponent_id, winner_id FROM matches
        WHERE status = 'completed'
        ORDER BY scheduled_date, scheduled_time, id
    LOOP
        SELECT elo_rating INTO ra FROM users WHERE id = m.creator_id;
        SELECT elo_rating INTO rb FROM users WHERE id = m.opponent_id;
        ea := 1.0 / (1.0 + power(10.0, (rb - ra) / 400.0));
        sa := CASE WHEN m.winner_id = m.creator_id THEN 1 ELSE 0 END;
        UPDATE users SET elo_rating = floor(ra + 32 * (sa - ea) + 0.5) WHERE id = m.creator_id;
        UPDATE users SET elo_rating = floor(rb + 32 * ((1 - sa) - (1 - ea)) + 0.5) WHERE id = m.opponent_id;
    END LOOP;
END
$$;
