-- A delivery service between parcel lockers that only pretends to carry anything (ADR-051).
CREATE TABLE delivery_locker (
    -- Printed on the locker.
    id          text PRIMARY KEY,
    city        text NOT NULL,
    address     text NOT NULL,
    -- In lower case, with the names of the city in other languages and without diacritics.
    search_text text NOT NULL
);

CREATE TABLE delivery_parcel (
    -- Whoever sends it knows it by this.
    id            uuid PRIMARY KEY,
    number        text    NOT NULL UNIQUE,
    locker_id     text    NOT NULL REFERENCES delivery_locker (id),
    status        text    NOT NULL,
    accepted_at   bigint,
    sent_at       bigint,
    ready_at      bigint,
    collected_at  bigint,
    -- When it goes on by itself; null while somebody has to do something, and at the end.
    moves_at      bigint,
    -- False until its sender has heard where it is.
    is_told_about boolean NOT NULL
);

CREATE INDEX delivery_parcel_locker_id ON delivery_parcel (locker_id);
CREATE INDEX delivery_parcel_due ON delivery_parcel (moves_at) WHERE moves_at IS NOT NULL;
CREATE INDEX delivery_parcel_news ON delivery_parcel (id) WHERE NOT is_told_about;

-- The streets are real, the lockers are not.
INSERT INTO delivery_locker (id, city, address, search_text) VALUES
    ('BER01', 'Berlin', 'Alexanderplatz 3', 'ber01 berlin alexanderplatz 3 берлін'),
    ('BER02', 'Berlin', 'Kantstraße 41', 'ber02 berlin kantstraße 41 ber02 berlin kantstrasse 41 берлін'),
    ('BER03', 'Berlin', 'Karl-Marx-Straße 92', 'ber03 berlin karl-marx-straße 92 ber03 berlin karl-marx-strasse 92 берлін'),
    ('DNI01', 'Dnipro', 'Yavornytskoho Avenue 50', 'dni01 dnipro yavornytskoho avenue 50 дніпро'),
    ('DNI02', 'Dnipro', 'Naberezhna Peremohy Street 30', 'dni02 dnipro naberezhna peremohy street 30 дніпро'),
    ('DNI03', 'Dnipro', 'Titova Street 9', 'dni03 dnipro titova street 9 дніпро'),
    ('IVF01', 'Ivano-Frankivsk', 'Nezalezhnosti Street 40', 'ivf01 ivano-frankivsk nezalezhnosti street 40 івано-франківськ франківськ'),
    ('IVF02', 'Ivano-Frankivsk', 'Halytska Street 67', 'ivf02 ivano-frankivsk halytska street 67 івано-франківськ франківськ'),
    ('IVF03', 'Ivano-Frankivsk', 'Vovchynetska Street 225', 'ivf03 ivano-frankivsk vovchynetska street 225 івано-франківськ франківськ'),
    ('KHA01', 'Kharkiv', 'Sumska Street 25', 'kha01 kharkiv sumska street 25 харків'),
    ('KHA02', 'Kharkiv', 'Nauky Avenue 7', 'kha02 kharkiv nauky avenue 7 харків'),
    ('KHA03', 'Kharkiv', 'Heroiv Kharkova Avenue 144', 'kha03 kharkiv heroiv kharkova avenue 144 харків'),
    ('KRK01', 'Kraków', 'Długa 72', 'krk01 kraków długa 72 krk01 krakow dluga 72 краків krakow'),
    ('KRK02', 'Kraków', 'Pawia 5', 'krk02 kraków pawia 5 krk02 krakow pawia 5 краків krakow'),
    ('KRK03', 'Kraków', 'Kalwaryjska 38', 'krk03 kraków kalwaryjska 38 krk03 krakow kalwaryjska 38 краків krakow'),
    ('KYI01', 'Kyiv', 'Khreshchatyk Street 22', 'kyi01 kyiv khreshchatyk street 22 київ kiev'),
    ('KYI02', 'Kyiv', 'Velyka Vasylkivska Street 72', 'kyi02 kyiv velyka vasylkivska street 72 київ kiev'),
    ('KYI03', 'Kyiv', 'Antonovycha Street 176', 'kyi03 kyiv antonovycha street 176 київ kiev'),
    ('KYI04', 'Kyiv', 'Obolonskyi Avenue 21', 'kyi04 kyiv obolonskyi avenue 21 київ kiev'),
    ('KYI05', 'Kyiv', 'Hryhorenka Avenue 18', 'kyi05 kyiv hryhorenka avenue 18 київ kiev'),
    ('LVI01', 'Lviv', 'Svobody Avenue 28', 'lvi01 lviv svobody avenue 28 львів'),
    ('LVI02', 'Lviv', 'Horodotska Street 179', 'lvi02 lviv horodotska street 179 львів'),
    ('LVI03', 'Lviv', 'Naukova Street 35', 'lvi03 lviv naukova street 35 львів'),
    ('LVI04', 'Lviv', 'Stryiska Street 30', 'lvi04 lviv stryiska street 30 львів'),
    ('LVI05', 'Lviv', 'Chervonoi Kalyny Avenue 62', 'lvi05 lviv chervonoi kalyny avenue 62 львів'),
    ('ODE01', 'Odesa', 'Derybasivska Street 11', 'ode01 odesa derybasivska street 11 одеса odessa'),
    ('ODE02', 'Odesa', 'Seredniofontanska Street 19', 'ode02 odesa seredniofontanska street 19 одеса odessa'),
    ('ODE03', 'Odesa', 'Akademika Korolova Street 72', 'ode03 odesa akademika korolova street 72 одеса odessa'),
    ('PRG01', 'Prague', 'Na Příkopě 14', 'prg01 prague na příkopě 14 prg01 prague na prikope 14 прага praha'),
    ('PRG02', 'Prague', 'Vinohradská 151', 'prg02 prague vinohradská 151 prg02 prague vinohradska 151 прага praha'),
    ('PRG03', 'Prague', 'Milady Horákové 38', 'prg03 prague milady horákové 38 prg03 prague milady horakove 38 прага praha'),
    ('WAW01', 'Warsaw', 'Marszałkowska 104', 'waw01 warsaw marszałkowska 104 waw01 warsaw marszalkowska 104 варшава warszawa'),
    ('WAW02', 'Warsaw', 'Puławska 41', 'waw02 warsaw puławska 41 waw02 warsaw pulawska 41 варшава warszawa'),
    ('WAW03', 'Warsaw', 'Górczewska 124', 'waw03 warsaw górczewska 124 waw03 warsaw gorczewska 124 варшава warszawa'),
    ('WAW04', 'Warsaw', 'Targowa 72', 'waw04 warsaw targowa 72 варшава warszawa'),
    ('WRO01', 'Wrocław', 'Świdnicka 40', 'wro01 wrocław świdnicka 40 wro01 wroclaw swidnicka 40 вроцлав wroclaw'),
    ('WRO02', 'Wrocław', 'Legnicka 58', 'wro02 wrocław legnicka 58 wro02 wroclaw legnicka 58 вроцлав wroclaw'),
    ('WRO03', 'Wrocław', 'Powstańców Śląskich 95', 'wro03 wrocław powstańców śląskich 95 wro03 wroclaw powstancow slaskich 95 вроцлав wroclaw');
