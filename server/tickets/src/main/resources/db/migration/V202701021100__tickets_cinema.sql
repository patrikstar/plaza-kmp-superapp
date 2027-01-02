-- Films and their showings (ADR-056, Amendment 1). Both are made up.
CREATE TABLE tickets_film (
    id             text PRIMARY KEY,
    -- In the list, the first one first.
    position       integer NOT NULL UNIQUE,
    title          text    NOT NULL,
    title_uk       text    NOT NULL,
    description    text    NOT NULL,
    description_uk text    NOT NULL,
    genre          text    NOT NULL,
    minutes        integer NOT NULL CHECK (minutes > 0),
    min_age        integer NOT NULL CHECK (min_age >= 0),
    -- The app draws the poster from these.
    motif          text    NOT NULL,
    top_color      text    NOT NULL CHECK (top_color ~ '^#[0-9A-F]{6}$'),
    bottom_color   text    NOT NULL CHECK (bottom_color ~ '^#[0-9A-F]{6}$')
);

-- Every showing repeats every day.
CREATE TABLE tickets_showing (
    id          text PRIMARY KEY,
    film_id     text   NOT NULL REFERENCES tickets_film (id),
    -- Its plan is in the code.
    hall        text   NOT NULL,
    -- HH:mm by the clock where the cinema is.
    starts_at   text   NOT NULL CHECK (starts_at ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
    -- In UAH, for an ordinary seat; the others are counted from it.
    price_minor bigint NOT NULL CHECK (price_minor > 0),
    UNIQUE (hall, starts_at)
);

CREATE INDEX tickets_showing_film_id ON tickets_showing (film_id);

ALTER TABLE tickets_event ADD COLUMN showing_id text REFERENCES tickets_showing (id);
ALTER TABLE tickets_event ADD UNIQUE (showing_id, starts_at);

INSERT INTO tickets_film (id, position, title, title_uk, description, description_uk, genre, minutes, min_age, motif,
                          top_color, bottom_color) VALUES
    ('quiet-orbit', 1, 'Quiet Orbit', 'Тиха орбіта',
     'The last engineer on an old station hears a voice on a channel that was closed thirty years ago.',
     'Остання інженерка старої станції чує голос на каналі, який закрили тридцять років тому.',
     'science_fiction', 124, 12, 'planet', '#1B1F4B', '#6C4AB6'),
    ('snow-above-clouds', 2, 'Snow Above the Clouds', 'Сніг над хмарами',
     'Two sisters who haven’t spoken for years climb the mountain their father never came back from.',
     'Дві сестри, які роками не розмовляли, підіймаються на гору, з якої не повернувся їхній батько.',
     'adventure', 116, 12, 'mountains', '#2E6F9E', '#BFD9E8'),
    ('ninth-lighthouse', 3, 'The Ninth Lighthouse', 'Дев’ятий маяк',
     'A keeper counts eight lights along the coast every night. One evening there are nine.',
     'Доглядач щоночі рахує вісім вогнів уздовж берега. Одного вечора їх стає дев’ять.',
     'drama', 108, 12, 'lighthouse', '#123C4A', '#E08E45'),
    ('night-tram', 4, 'Night Tram No. 6', 'Нічний трамвай № 6',
     'The driver of the last tram finds that one passenger has not left it for a week.',
     'Водійка останнього трамвая помічає, що один пасажир не виходить із нього вже тиждень.',
     'thriller', 102, 16, 'city', '#16161F', '#8C2F39'),
    ('fox-who-counted', 5, 'The Fox Who Counted Trees', 'Лисиця, що рахувала дерева',
     'A little fox learns to count so that nobody can take the forest away unnoticed.',
     'Маленька лисиця вчиться рахувати, щоб ніхто не зміг непомітно забрати ліс.',
     'family', 84, 0, 'forest', '#F2B950', '#3B7A57'),
    ('balloon-for-grandma', 6, 'A Balloon for Grandma', 'Куля для бабусі',
     'For her eightieth birthday Grandma wants to fly to the sea, and she won’t take a plane.',
     'На вісімдесятиріччя бабуся хоче полетіти до моря, але тільки не літаком.',
     'comedy', 95, 6, 'balloon', '#5BB5D6', '#F7D9A3'),
    ('yesterday-at-noon', 7, 'Yesterday at Noon', 'Учора опівдні',
     'Every clock in a small town stops at the same minute, and nobody remembers what happened then.',
     'Усі годинники містечка зупиняються на тій самій хвилині, і ніхто не пам’ятає, що тоді сталося.',
     'mystery', 119, 16, 'clock', '#4A3B2A', '#C9A227'),
    ('mask-maker', 8, 'The Mask Maker', 'Майстер масок',
     'He makes faces for the theatre. Lately they have begun to look back.',
     'Він робить обличчя для театру. Останнім часом вони почали дивитися у відповідь.',
     'horror', 111, 18, 'mask', '#0E0B16', '#5E1742');

-- A hall is empty for at least a quarter of an hour between two films.
INSERT INTO tickets_showing (id, film_id, hall, starts_at, price_minor) VALUES
    ('1-10:00', 'fox-who-counted', '1', '10:00', 13000),
    ('1-12:00', 'snow-above-clouds', '1', '12:00', 13000),
    ('1-14:30', 'quiet-orbit', '1', '14:30', 16000),
    ('1-17:10', 'snow-above-clouds', '1', '17:10', 18000),
    ('1-19:40', 'quiet-orbit', '1', '19:40', 20000),
    ('2-10:30', 'balloon-for-grandma', '2', '10:30', 13000),
    ('2-12:40', 'fox-who-counted', '2', '12:40', 13000),
    ('2-14:40', 'ninth-lighthouse', '2', '14:40', 16000),
    ('2-17:00', 'night-tram', '2', '17:00', 18000),
    ('2-19:15', 'yesterday-at-noon', '2', '19:15', 20000),
    ('2-21:45', 'night-tram', '2', '21:45', 18000),
    ('3-11:00', 'ninth-lighthouse', '3', '11:00', 15000),
    ('3-13:20', 'balloon-for-grandma', '3', '13:20', 15000),
    ('3-15:30', 'yesterday-at-noon', '3', '15:30', 18000),
    ('3-18:00', 'ninth-lighthouse', '3', '18:00', 22000),
    ('3-20:20', 'mask-maker', '3', '20:20', 22000),
    ('3-22:40', 'mask-maker', '3', '22:40', 20000);
