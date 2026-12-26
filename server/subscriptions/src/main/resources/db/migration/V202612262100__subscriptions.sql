-- The catalogue. A new service is a new migration, and needs no new app (ADR-052).
CREATE TABLE subscriptions_service (
    -- The apps find its icon by it, so it never changes.
    id       text PRIMARY KEY,
    name     text NOT NULL,
    category text NOT NULL,
    color    text NOT NULL CHECK (color ~ '^#[0-9A-F]{6}$')
);

CREATE TABLE subscriptions_subscription (
    -- Made by the app that added it.
    id            uuid PRIMARY KEY,
    user_id       uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    name          text   NOT NULL,
    amount_minor  bigint NOT NULL CHECK (amount_minor > 0),
    currency_code text   NOT NULL,
    period        text   NOT NULL,
    -- ISO 8601. The others are counted from it, not stored.
    first_on      text   NOT NULL,
    -- Of the device that saved it last: a day begins when it begins for the user.
    time_zone     text   NOT NULL,
    category      text   NOT NULL,
    service_id    text REFERENCES subscriptions_service (id) ON DELETE SET NULL
);

CREATE INDEX subscriptions_subscription_user_id ON subscriptions_subscription (user_id);

INSERT INTO subscriptions_service (id, name, category, color) VALUES
    ('1password', '1Password', 'other', '#145FE4'),
    ('adobe-creative-cloud', 'Adobe Creative Cloud', 'other', '#DA1F26'),
    ('apple-music', 'Apple Music', 'entertainment', '#FA243C'),
    ('apple-tv', 'Apple TV', 'entertainment', '#1D1D1F'),
    ('audible', 'Audible', 'entertainment', '#F8991C'),
    ('bitwarden', 'Bitwarden', 'other', '#175DDC'),
    ('canva', 'Canva', 'other', '#00C4CC'),
    ('chatgpt', 'ChatGPT', 'other', '#10A37F'),
    ('coursera', 'Coursera', 'other', '#0056D2'),
    ('crunchyroll', 'Crunchyroll', 'entertainment', '#FF5E00'),
    ('deezer', 'Deezer', 'entertainment', '#A238FF'),
    ('discord-nitro', 'Discord Nitro', 'entertainment', '#5865F2'),
    ('disney-plus', 'Disney+', 'entertainment', '#113CCF'),
    ('dropbox', 'Dropbox', 'other', '#0061FF'),
    ('duolingo', 'Duolingo', 'other', '#58CC02'),
    ('evernote', 'Evernote', 'other', '#00A82D'),
    ('figma', 'Figma', 'other', '#F24E1E'),
    ('github', 'GitHub', 'other', '#181717'),
    ('glovo', 'Glovo', 'dining', '#F2CC38'),
    ('google-gemini', 'Google Gemini', 'other', '#8E75B2'),
    ('google-one', 'Google One', 'other', '#4285F4'),
    ('grammarly', 'Grammarly', 'other', '#027E6F'),
    ('hbo-max', 'HBO Max', 'entertainment', '#000000'),
    ('headspace', 'Headspace', 'health', '#F47D31'),
    ('icloud-plus', 'iCloud+', 'other', '#3693F3'),
    ('jetbrains', 'JetBrains', 'other', '#000000'),
    ('kyivstar', 'Kyivstar', 'other', '#0091D3'),
    ('lifecell', 'lifecell', 'other', '#0047BB'),
    ('linkedin-premium', 'LinkedIn Premium', 'other', '#0A66C2'),
    ('megogo', 'MEGOGO', 'entertainment', '#1D1D1F'),
    ('microsoft-365', 'Microsoft 365', 'other', '#D83B01'),
    ('netflix', 'Netflix', 'entertainment', '#E50914'),
    ('nintendo-switch-online', 'Nintendo Switch Online', 'entertainment', '#E60012'),
    ('nordvpn', 'NordVPN', 'other', '#4687FF'),
    ('notion', 'Notion', 'other', '#000000'),
    ('patreon', 'Patreon', 'entertainment', '#000000'),
    ('perplexity', 'Perplexity', 'other', '#1FB8CD'),
    ('playstation-plus', 'PlayStation Plus', 'entertainment', '#0070D1'),
    ('prime-video', 'Prime Video', 'entertainment', '#1A98FF'),
    ('proton', 'Proton', 'other', '#6D4AFF'),
    ('soundcloud', 'SoundCloud', 'entertainment', '#FF5500'),
    ('spotify', 'Spotify', 'entertainment', '#1ED760'),
    ('strava', 'Strava', 'health', '#FC4C02'),
    ('sweet-tv', 'SWEET.TV', 'entertainment', '#E3007E'),
    ('telegram-premium', 'Telegram Premium', 'other', '#26A5E4'),
    ('tinder', 'Tinder', 'other', '#FF6B6B'),
    ('todoist', 'Todoist', 'other', '#E44332'),
    ('twitch', 'Twitch', 'entertainment', '#9146FF'),
    ('uber-one', 'Uber One', 'transport', '#000000'),
    ('vodafone', 'Vodafone', 'other', '#E60000'),
    ('x-premium', 'X Premium', 'other', '#000000'),
    ('xbox-game-pass', 'Xbox Game Pass', 'entertainment', '#107C10'),
    ('youtube-music', 'YouTube Music', 'entertainment', '#FF0000'),
    ('youtube-premium', 'YouTube Premium', 'entertainment', '#FF0000');
