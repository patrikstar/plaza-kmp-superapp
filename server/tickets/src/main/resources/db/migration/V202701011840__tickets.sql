-- Tickets with a seat (ADR-056). Every moment is in epoch milliseconds.
CREATE TABLE tickets_city (
    id        text PRIMARY KEY,
    name      text NOT NULL,
    name_uk   text NOT NULL,
    time_zone text NOT NULL
);

-- The timetable: every train runs every day, without stops on the way.
CREATE TABLE tickets_train (
    -- Its number.
    id          text PRIMARY KEY,
    from_city   text    NOT NULL REFERENCES tickets_city (id),
    to_city     text    NOT NULL REFERENCES tickets_city (id),
    -- HH:mm by the clock in from_city.
    departs_at  text    NOT NULL CHECK (departs_at ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
    minutes     integer NOT NULL CHECK (minutes > 0),
    -- The plans themselves are in the code.
    plan_id     text    NOT NULL,
    -- In UAH, for the ordinary class; the others are counted from it.
    price_minor bigint  NOT NULL CHECK (price_minor > 0),
    CHECK (from_city <> to_city)
);

CREATE INDEX tickets_train_way ON tickets_train (from_city, to_city);

-- What a ticket is for. One that nobody has searched for isn't here yet.
CREATE TABLE tickets_event (
    id            uuid PRIMARY KEY,
    kind          text   NOT NULL,
    title         text   NOT NULL,
    starts_at     bigint NOT NULL,
    time_zone     text   NOT NULL,
    plan_id       text   NOT NULL,
    currency_code text   NOT NULL,
    train_id      text REFERENCES tickets_train (id),
    UNIQUE (train_id, starts_at)
);

CREATE INDEX tickets_event_starts_at ON tickets_event (starts_at);

CREATE TABLE tickets_price (
    event_id     uuid   NOT NULL REFERENCES tickets_event (id) ON DELETE CASCADE,
    seat_class   text   NOT NULL,
    amount_minor bigint NOT NULL CHECK (amount_minor > 0),
    PRIMARY KEY (event_id, seat_class)
);

CREATE TABLE tickets_order (
    -- Made by the app.
    id         uuid PRIMARY KEY,
    user_id    uuid NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    event_id   uuid NOT NULL REFERENCES tickets_event (id),
    status     text NOT NULL,
    -- Until when it can be paid; null once it is.
    held_until bigint,
    CHECK ((status = 'held') = (held_until IS NOT NULL))
);

CREATE INDEX tickets_order_user_id ON tickets_order (user_id);
CREATE INDEX tickets_order_event_id ON tickets_order (event_id);
CREATE INDEX tickets_order_held_until ON tickets_order (held_until) WHERE held_until IS NOT NULL;
-- Nobody holds seats twice at once.
CREATE UNIQUE INDEX tickets_order_one_hold ON tickets_order (user_id) WHERE status = 'held';

CREATE TABLE tickets_ticket (
    order_id     uuid   NOT NULL REFERENCES tickets_order (id) ON DELETE CASCADE,
    seat_id      text   NOT NULL,
    -- As it was when the seat was held.
    amount_minor bigint NOT NULL CHECK (amount_minor > 0),
    -- In the QR code; null until it is paid.
    code         text UNIQUE,
    PRIMARY KEY (order_id, seat_id)
);

-- The key makes it impossible to sell a seat twice.
CREATE TABLE tickets_taken_seat (
    event_id uuid NOT NULL REFERENCES tickets_event (id) ON DELETE CASCADE,
    seat_id  text NOT NULL,
    -- Null for a simulated passenger.
    order_id uuid REFERENCES tickets_order (id) ON DELETE CASCADE,
    PRIMARY KEY (event_id, seat_id)
);

CREATE INDEX tickets_taken_seat_order_id ON tickets_taken_seat (order_id) WHERE order_id IS NOT NULL;

INSERT INTO tickets_city (id, name, name_uk, time_zone) VALUES
    ('CHE', 'Chernivtsi', 'Чернівці', 'Europe/Kyiv'),
    ('DNI', 'Dnipro', 'Дніпро', 'Europe/Kyiv'),
    ('IVF', 'Ivano-Frankivsk', 'Івано-Франківськ', 'Europe/Kyiv'),
    ('KHA', 'Kharkiv', 'Харків', 'Europe/Kyiv'),
    ('KYI', 'Kyiv', 'Київ', 'Europe/Kyiv'),
    ('LVI', 'Lviv', 'Львів', 'Europe/Kyiv'),
    ('ODE', 'Odesa', 'Одеса', 'Europe/Kyiv'),
    ('POL', 'Poltava', 'Полтава', 'Europe/Kyiv'),
    ('PRZ', 'Przemyśl', 'Перемишль', 'Europe/Warsaw'),
    ('TER', 'Ternopil', 'Тернопіль', 'Europe/Kyiv'),
    ('UZH', 'Uzhhorod', 'Ужгород', 'Europe/Kyiv'),
    ('VIN', 'Vinnytsia', 'Вінниця', 'Europe/Kyiv'),
    ('WAW', 'Warsaw', 'Варшава', 'Europe/Warsaw'),
    ('ZAP', 'Zaporizhzhia', 'Запоріжжя', 'Europe/Kyiv');

-- The cities are real, the trains are not.
INSERT INTO tickets_train (id, from_city, to_city, departs_at, minutes, plan_id, price_minor) VALUES
    ('101', 'KYI', 'LVI', '06:45', 355, 'day-5', 64900),
    ('102', 'LVI', 'KYI', '06:10', 355, 'day-5', 64900),
    ('103', 'KYI', 'LVI', '12:20', 355, 'day-5', 64900),
    ('104', 'LVI', 'KYI', '11:50', 355, 'day-5', 64900),
    ('105', 'KYI', 'LVI', '17:35', 355, 'day-5', 64900),
    ('106', 'LVI', 'KYI', '17:05', 355, 'day-5', 64900),
    ('107', 'KYI', 'KHA', '07:10', 280, 'day-5', 54900),
    ('108', 'KHA', 'KYI', '07:25', 280, 'day-5', 54900),
    ('109', 'KYI', 'KHA', '13:30', 280, 'day-5', 54900),
    ('110', 'KHA', 'KYI', '13:15', 280, 'day-5', 54900),
    ('111', 'KYI', 'KHA', '18:20', 280, 'day-5', 54900),
    ('112', 'KHA', 'KYI', '18:05', 280, 'day-5', 54900),
    ('113', 'KYI', 'ODE', '06:30', 425, 'day-5', 69900),
    ('114', 'ODE', 'KYI', '06:05', 425, 'day-5', 69900),
    ('115', 'KYI', 'ODE', '15:40', 425, 'day-5', 69900),
    ('116', 'ODE', 'KYI', '15:10', 425, 'day-5', 69900),
    ('117', 'KYI', 'DNI', '07:35', 345, 'day-5', 59900),
    ('118', 'DNI', 'KYI', '06:40', 345, 'day-5', 59900),
    ('119', 'KYI', 'DNI', '16:50', 345, 'day-5', 59900),
    ('120', 'DNI', 'KYI', '16:15', 345, 'day-5', 59900),
    ('121', 'KYI', 'POL', '08:05', 185, 'day-5', 39900),
    ('122', 'POL', 'KYI', '07:50', 185, 'day-5', 39900),
    ('123', 'KYI', 'POL', '19:10', 185, 'day-5', 39900),
    ('124', 'POL', 'KYI', '18:45', 185, 'day-5', 39900),
    ('125', 'KYI', 'VIN', '09:15', 150, 'day-5', 29900),
    ('126', 'VIN', 'KYI', '06:55', 150, 'day-5', 29900),
    ('127', 'KYI', 'VIN', '18:55', 150, 'day-5', 29900),
    ('128', 'VIN', 'KYI', '17:25', 150, 'day-5', 29900),
    ('129', 'KYI', 'PRZ', '06:20', 520, 'day-5', 119900),
    ('130', 'PRZ', 'KYI', '13:25', 520, 'day-5', 119900),
    ('131', 'KYI', 'WAW', '05:50', 930, 'day-5', 189900),
    ('132', 'WAW', 'KYI', '06:15', 930, 'day-5', 189900),
    ('133', 'LVI', 'PRZ', '08:30', 170, 'day-5', 59900),
    ('134', 'PRZ', 'LVI', '11:40', 170, 'day-5', 59900),
    ('135', 'LVI', 'PRZ', '15:20', 170, 'day-5', 59900),
    ('136', 'PRZ', 'LVI', '18:35', 170, 'day-5', 59900),
    ('137', 'LVI', 'TER', '09:40', 105, 'day-5', 21900),
    ('138', 'TER', 'LVI', '07:15', 105, 'day-5', 21900),
    ('139', 'LVI', 'TER', '16:25', 105, 'day-5', 21900),
    ('140', 'TER', 'LVI', '14:05', 105, 'day-5', 21900),
    ('141', 'LVI', 'IVF', '10:10', 135, 'day-5', 23900),
    ('142', 'IVF', 'LVI', '06:35', 135, 'day-5', 23900),
    ('143', 'LVI', 'IVF', '18:15', 135, 'day-5', 23900),
    ('144', 'IVF', 'LVI', '15:30', 135, 'day-5', 23900),
    ('145', 'DNI', 'ZAP', '08:55', 100, 'day-5', 18900),
    ('146', 'ZAP', 'DNI', '06:25', 100, 'day-5', 18900),
    ('147', 'DNI', 'ZAP', '17:45', 100, 'day-5', 18900),
    ('148', 'ZAP', 'DNI', '15:55', 100, 'day-5', 18900),
    ('201', 'KYI', 'LVI', '22:25', 500, 'night-6', 74900),
    ('202', 'LVI', 'KYI', '22:50', 500, 'night-6', 74900),
    ('203', 'KYI', 'IVF', '19:45', 650, 'night-6', 82900),
    ('204', 'IVF', 'KYI', '20:10', 650, 'night-6', 82900),
    ('205', 'KYI', 'UZH', '18:10', 860, 'night-6', 94900),
    ('206', 'UZH', 'KYI', '17:20', 860, 'night-6', 94900),
    ('207', 'KYI', 'ODE', '21:55', 560, 'night-6', 77900),
    ('208', 'ODE', 'KYI', '22:15', 560, 'night-6', 77900),
    ('209', 'KYI', 'CHE', '20:30', 720, 'night-6', 84900),
    ('210', 'CHE', 'KYI', '19:05', 720, 'night-6', 84900),
    ('211', 'KYI', 'ZAP', '21:20', 590, 'night-6', 76900),
    ('212', 'ZAP', 'KYI', '20:45', 590, 'night-6', 76900),
    ('213', 'LVI', 'ODE', '20:55', 690, 'night-6', 86900),
    ('214', 'ODE', 'LVI', '19:35', 690, 'night-6', 86900),
    ('215', 'LVI', 'KHA', '17:50', 905, 'night-6', 99900),
    ('216', 'KHA', 'LVI', '18:25', 905, 'night-6', 99900),
    ('217', 'LVI', 'DNI', '16:40', 980, 'night-6', 102900),
    ('218', 'DNI', 'LVI', '17:10', 980, 'night-6', 102900),
    ('219', 'KHA', 'ODE', '18:40', 840, 'night-6', 92900),
    ('220', 'ODE', 'KHA', '19:15', 840, 'night-6', 92900);
