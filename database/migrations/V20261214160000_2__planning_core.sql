-- M2 : aucune table de comptes, forfaits ou véhicules n'est créée.
CREATE EXTENSION IF NOT EXISTS btree_gist;
CREATE TABLE lesson_types (
 id uuid PRIMARY KEY,name varchar(120) NOT NULL CHECK(btrim(name)<>''),
 license_category varchar(30) NOT NULL CHECK(btrim(license_category)<>''),
 duration_minutes integer NOT NULL CHECK(duration_minutes IN(30,60,90))
);
CREATE TABLE lessons (
 id uuid PRIMARY KEY,lesson_type_id uuid NOT NULL REFERENCES lesson_types(id),
 type_name varchar(120) NOT NULL,license_category varchar(30) NOT NULL,
 duration_minutes integer NOT NULL CHECK(duration_minutes IN(30,60,90)),
 start_time timestamptz NOT NULL,end_time timestamptz NOT NULL,
 status varchar(20) NOT NULL CHECK(status IN('REQUESTED','SCHEDULED','CONFIRMED','IN_PROGRESS','COMPLETED','CANCELLED','ABSENT')),
 student_id uuid NOT NULL,instructor_id uuid,vehicle_id uuid,actual_start_time timestamptz,actual_end_time timestamptz,
 version bigint NOT NULL DEFAULT 0,
 CHECK(end_time>start_time),CHECK(end_time=start_time+duration_minutes*interval '1 minute'),
 CHECK(status IN('REQUESTED','CANCELLED') OR(instructor_id IS NOT NULL AND vehicle_id IS NOT NULL)),
 CHECK(status NOT IN('IN_PROGRESS','COMPLETED') OR actual_start_time IS NOT NULL),
 CHECK(status<>'COMPLETED' OR actual_end_time IS NOT NULL),
 CHECK(actual_end_time IS NULL OR(actual_start_time IS NOT NULL AND actual_end_time>actual_start_time)),
 -- Bornes semi-ouvertes : la fin d'une leçon peut être le début de la suivante.
 CONSTRAINT lessons_student_no_overlap EXCLUDE USING gist(student_id WITH =,tstzrange(start_time,end_time,'[)') WITH &&) WHERE(status IN('SCHEDULED','CONFIRMED','IN_PROGRESS')),
 CONSTRAINT lessons_instructor_no_overlap EXCLUDE USING gist(instructor_id WITH =,tstzrange(start_time,end_time,'[)') WITH &&) WHERE(status IN('SCHEDULED','CONFIRMED','IN_PROGRESS')),
 CONSTRAINT lessons_vehicle_no_overlap EXCLUDE USING gist(vehicle_id WITH =,tstzrange(start_time,end_time,'[)') WITH &&) WHERE(status IN('SCHEDULED','CONFIRMED','IN_PROGRESS'))
);
CREATE TABLE instructor_periods(
 id uuid PRIMARY KEY,instructor_id uuid NOT NULL,start_time timestamptz NOT NULL,end_time timestamptz NOT NULL,
 kind varchar(20) NOT NULL CHECK(kind IN('AVAILABLE','UNAVAILABLE','LEAVE')),
 status varchar(20) NOT NULL CHECK(status IN('PENDING','APPROVED','REJECTED','CANCELLED')),
 reason varchar(500),CHECK(end_time>start_time),CHECK(kind='LEAVE' OR status<>'PENDING'),
 CHECK(kind='AVAILABLE' OR(reason IS NOT NULL AND btrim(reason)<>''))
);
CREATE INDEX instructor_periods_lookup ON instructor_periods(instructor_id,start_time,end_time);
CREATE TABLE lesson_change_requests(
 id uuid PRIMARY KEY,lesson_id uuid NOT NULL REFERENCES lessons(id),requested_by uuid NOT NULL,
 action varchar(20) NOT NULL CHECK(action IN('CANCEL','RESCHEDULE','REASSIGN')),
 proposed_start timestamptz,instructor_id uuid,vehicle_id uuid,
 reason varchar(30) NOT NULL CHECK(reason IN('PERSONAL','WEATHER','SCHOOL_BREAKDOWN','JUSTIFIED_ABSENCE')),
 explanation varchar(500),lesson_version bigint NOT NULL,
 status varchar(20) NOT NULL CHECK(status IN('PENDING','APPROVED','REJECTED')),
 decision_command_id uuid UNIQUE,accepted boolean,decision_reason varchar(500),
 CHECK(action='CANCEL' OR proposed_start IS NOT NULL)
);
CREATE TABLE booking_commands(command_id uuid PRIMARY KEY,actor_id uuid NOT NULL,fingerprint varchar(64) NOT NULL,lesson_id uuid NOT NULL REFERENCES lessons(id));
-- Boîte d'envoi durable, à consommer par M4 après commit.
CREATE TABLE booking_events(
 id uuid PRIMARY KEY,lesson_id uuid NOT NULL REFERENCES lessons(id),event_type varchar(50) NOT NULL,
 status varchar(20) NOT NULL,lesson_version bigint NOT NULL,occurred_at timestamptz NOT NULL,delivered_at timestamptz
);
CREATE INDEX booking_events_pending ON booking_events(occurred_at) WHERE delivered_at IS NULL;
-- Les FK élèves/moniteurs/véhicules attendent les contrats et migrations M1/M4.
