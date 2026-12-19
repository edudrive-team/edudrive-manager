-- Reprise durable après annulation tardive, sans rendre l'annulation dépendante de M1/M3/M4.
CREATE TABLE planning_flash_releases(
 id uuid PRIMARY KEY,lesson_id uuid NOT NULL REFERENCES lessons(id),lesson_version bigint NOT NULL,actor_id uuid NOT NULL,
 status varchar(15) NOT NULL CHECK(status IN('PENDING','PUBLISHED','SKIPPED')),
 flash_id uuid REFERENCES planning_flash(id),last_error varchar(60),retry_at timestamptz NOT NULL,
 UNIQUE(lesson_id,lesson_version)
);
CREATE INDEX planning_flash_release_pending ON planning_flash_releases(retry_at) WHERE status='PENDING';
