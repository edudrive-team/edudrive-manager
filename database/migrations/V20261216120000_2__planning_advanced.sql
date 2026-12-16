-- Les allocations dérivées protègent ensemble leçons et examens, même en concurrence.
CREATE TABLE planning_allocations(
 owner_kind varchar(10) NOT NULL CHECK(owner_kind IN('LESSON','EXAM')),
 owner_id uuid NOT NULL,resource_kind varchar(15) NOT NULL CHECK(resource_kind IN('STUDENT','INSTRUCTOR','VEHICLE')),
 resource_id uuid NOT NULL,start_time timestamptz NOT NULL,end_time timestamptz NOT NULL,
 PRIMARY KEY(owner_kind,owner_id,resource_kind,resource_id),CHECK(end_time>start_time),
 CONSTRAINT planning_resources_no_overlap EXCLUDE USING gist(
  resource_kind WITH =,resource_id WITH =,tstzrange(start_time,end_time,'[)') WITH &&)
);
CREATE FUNCTION sync_lesson_allocations() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 DELETE FROM planning_allocations WHERE owner_kind='LESSON' AND owner_id=NEW.id;
 IF NEW.status IN('SCHEDULED','CONFIRMED','IN_PROGRESS') THEN
  INSERT INTO planning_allocations VALUES
   ('LESSON',NEW.id,'STUDENT',NEW.student_id,NEW.start_time,NEW.end_time),
   ('LESSON',NEW.id,'INSTRUCTOR',NEW.instructor_id,NEW.start_time,NEW.end_time),
   ('LESSON',NEW.id,'VEHICLE',NEW.vehicle_id,NEW.start_time,NEW.end_time);
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER lessons_allocations AFTER INSERT OR UPDATE ON lessons FOR EACH ROW EXECUTE FUNCTION sync_lesson_allocations();
INSERT INTO planning_allocations
 SELECT 'LESSON',l.id,r.kind,r.id,l.start_time,l.end_time FROM lessons l
 CROSS JOIN LATERAL(VALUES('STUDENT',student_id),('INSTRUCTOR',instructor_id),('VEHICLE',vehicle_id)) r(kind,id)
 WHERE status IN('SCHEDULED','CONFIRMED','IN_PROGRESS');

CREATE TABLE practical_sessions(
 id uuid PRIMARY KEY,license_category varchar(30) NOT NULL CHECK(btrim(license_category)<>''),
 instructor_id uuid NOT NULL,vehicle_id uuid NOT NULL,start_time timestamptz NOT NULL,end_time timestamptz NOT NULL,
 capacity integer NOT NULL CHECK(capacity BETWEEN 1 AND 30),location varchar(200) NOT NULL CHECK(btrim(location)<>''),
 status varchar(15) NOT NULL CHECK(status IN('SCHEDULED','CANCELLED')),version bigint NOT NULL DEFAULT 0,
 CHECK(end_time>start_time AND end_time<=start_time+interval '24 hours')
);
CREATE TABLE practical_registrations(
 id uuid PRIMARY KEY,session_id uuid NOT NULL REFERENCES practical_sessions(id),student_id uuid NOT NULL,
 status varchar(15) NOT NULL CHECK(status IN('ACTIVE','CANCELLED')),created_at timestamptz NOT NULL
);
CREATE UNIQUE INDEX practical_registration_active ON practical_registrations(session_id,student_id) WHERE status='ACTIVE';
CREATE FUNCTION sync_exam_allocations(exam_id uuid) RETURNS void LANGUAGE plpgsql AS $$
DECLARE s practical_sessions%ROWTYPE;
BEGIN
 SELECT * INTO s FROM practical_sessions WHERE id=exam_id FOR UPDATE;
 IF (SELECT count(*) FROM practical_registrations WHERE session_id=exam_id AND status='ACTIVE')>s.capacity THEN
  RAISE EXCEPTION 'Capacité de session dépassée' USING ERRCODE='23514';
 END IF;
 DELETE FROM planning_allocations WHERE owner_kind='EXAM' AND owner_id=exam_id;
 IF s.status='SCHEDULED' THEN
  INSERT INTO planning_allocations VALUES
   ('EXAM',s.id,'INSTRUCTOR',s.instructor_id,s.start_time,s.end_time),
   ('EXAM',s.id,'VEHICLE',s.vehicle_id,s.start_time,s.end_time);
  INSERT INTO planning_allocations
   SELECT 'EXAM',s.id,'STUDENT',student_id,s.start_time,s.end_time FROM practical_registrations
    WHERE session_id=s.id AND status='ACTIVE';
 END IF;
END $$;
CREATE FUNCTION exam_session_allocations() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN PERFORM sync_exam_allocations(NEW.id); RETURN NEW; END $$;
CREATE FUNCTION exam_registration_allocations() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP='UPDATE' AND (NEW.session_id<>OLD.session_id OR NEW.student_id<>OLD.student_id) THEN
  RAISE EXCEPTION 'Une inscription ne change pas de candidat ou de session' USING ERRCODE='23514';
 END IF;
 PERFORM sync_exam_allocations(NEW.session_id); RETURN NEW;
END $$;
CREATE TRIGGER practical_session_allocations AFTER INSERT OR UPDATE ON practical_sessions FOR EACH ROW EXECUTE FUNCTION exam_session_allocations();
CREATE TRIGGER practical_registration_allocations AFTER INSERT OR UPDATE ON practical_registrations FOR EACH ROW EXECUTE FUNCTION exam_registration_allocations();

CREATE TABLE planning_waitlist(
 id uuid PRIMARY KEY,student_id uuid NOT NULL,lesson_type_id uuid NOT NULL REFERENCES lesson_types(id),
 instructor_id uuid,vehicle_id uuid,from_time timestamptz NOT NULL,to_time timestamptz NOT NULL,
 created_at timestamptz NOT NULL,status varchar(15) NOT NULL CHECK(status IN('ACTIVE','CANCELLED','FULFILLED')),
 CHECK(to_time>from_time AND to_time<=from_time+interval '31 days')
);
CREATE UNIQUE INDEX planning_waitlist_unique ON planning_waitlist(student_id,lesson_type_id) WHERE status='ACTIVE';
CREATE INDEX planning_waitlist_matching ON planning_waitlist(lesson_type_id,from_time,to_time) WHERE status='ACTIVE';
CREATE TABLE planning_flash(
 id uuid PRIMARY KEY,lesson_type_id uuid NOT NULL REFERENCES lesson_types(id),instructor_id uuid NOT NULL,vehicle_id uuid NOT NULL,
 start_time timestamptz NOT NULL,end_time timestamptz NOT NULL,expires_at timestamptz NOT NULL,created_at timestamptz NOT NULL,
 status varchar(15) NOT NULL CHECK(status IN('OPEN','CLAIMED','CANCELLED')),
 lesson_id uuid REFERENCES lessons(id),version bigint NOT NULL DEFAULT 0,
 CHECK(end_time>start_time AND expires_at<=start_time AND expires_at>created_at),
 CHECK((status='CLAIMED')=(lesson_id IS NOT NULL))
);
CREATE TABLE planning_flash_invitations(
 flash_id uuid NOT NULL REFERENCES planning_flash(id),wait_id uuid NOT NULL REFERENCES planning_waitlist(id),
 student_id uuid NOT NULL,rank integer NOT NULL CHECK(rank>0),opens_at timestamptz NOT NULL,expires_at timestamptz NOT NULL,
 PRIMARY KEY(flash_id,student_id),UNIQUE(flash_id,rank),CHECK(expires_at>opens_at)
);
CREATE TABLE planning_commands(
 command_id uuid PRIMARY KEY,actor_id uuid NOT NULL,operation varchar(40) NOT NULL,
 fingerprint varchar(64) NOT NULL,result_id uuid NOT NULL
);
-- Journal durable destiné à M4 ; les WebSockets sont un signal de rafraîchissement.
CREATE TABLE planning_events(
 id uuid PRIMARY KEY,entity_id uuid NOT NULL,event_type varchar(50) NOT NULL,entity_version bigint NOT NULL,
 student_id uuid,instructor_id uuid,occurred_at timestamptz NOT NULL,delivered_at timestamptz
);
CREATE INDEX planning_events_pending ON planning_events(occurred_at,id) WHERE delivered_at IS NULL;
