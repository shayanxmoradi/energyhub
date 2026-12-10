-- Metering tables (ADR-002: the metering module owns schema `metering`).
-- Constraints are named on purpose: the application classifies conflicts by constraint name
-- and the migration tests assert them. Every rule here must also hold when the application is
-- bypassed, because concurrent requests can only be made safe by the database.

CREATE TABLE metering.meter (
    meter_id           uuid        NOT NULL,
    customer_reference text        NOT NULL,
    CONSTRAINT pk_meter PRIMARY KEY (meter_id),
    CONSTRAINT ck_meter_customer_reference_length CHECK (char_length(customer_reference) BETWEEN 1 AND 64)
);

-- Interval consumption, not cumulative register values. v0.1 supports exactly 15-minute intervals
-- aligned to UTC quarter-hours, so overlap is equivalent to sharing interval_start.
CREATE TABLE metering.reading (
    id             bigint      GENERATED ALWAYS AS IDENTITY,
    meter_id       uuid        NOT NULL,
    reading_id     uuid        NOT NULL,
    interval_start timestamptz NOT NULL,
    interval_end   timestamptz NOT NULL,
    energy_wh      bigint      NOT NULL,
    submitted_at   timestamptz NOT NULL,
    CONSTRAINT pk_reading PRIMARY KEY (id),
    CONSTRAINT fk_reading_meter FOREIGN KEY (meter_id) REFERENCES metering.meter (meter_id),
    CONSTRAINT uq_reading_meter_reading_id UNIQUE (meter_id, reading_id),
    CONSTRAINT uq_reading_meter_interval_start UNIQUE (meter_id, interval_start),
    CONSTRAINT ck_reading_energy_wh_range CHECK (energy_wh BETWEEN 0 AND 100000000),
    -- Epoch arithmetic is independent of the session time zone, unlike date_trunc or extract(minute).
    CONSTRAINT ck_reading_interval_quarter_hour CHECK (mod(extract(epoch FROM interval_start), 900) = 0),
    CONSTRAINT ck_reading_interval_length CHECK (interval_end = interval_start + interval '15 minutes'),
    CONSTRAINT ck_reading_interval_start_floor CHECK (interval_start >= timestamptz '2000-01-01 00:00:00+00')
);
-- uq_reading_meter_interval_start also serves the history query: filter by meter, range and order by interval_start.
