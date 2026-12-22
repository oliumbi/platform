-- Account notification preferences gain channel switches, and delivered
-- notifications become rows in the account's own Studio inbox. Existing
-- preference rows (the table previously had no writer) default to both
-- channels enabled, matching the absence-of-row default.

ALTER TABLE studio.account_notification
    ADD COLUMN in_app boolean NOT NULL DEFAULT true,
    ADD COLUMN email boolean NOT NULL DEFAULT true;

CREATE TABLE studio.notification
(
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id uuid        NOT NULL REFERENCES identity.account (id) ON DELETE CASCADE,
    site       text        NOT NULL,
    event      text        NOT NULL,
    entity     text        NOT NULL,
    entity_id  uuid,
    title      text        NOT NULL,
    body       text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    read_at    timestamptz,
    CONSTRAINT notification_title_length CHECK (char_length(title) BETWEEN 1 AND 240),
    CONSTRAINT notification_body_length CHECK (char_length(body) <= 4000)
);

CREATE INDEX notification_account_created_idx ON studio.notification (account_id, created_at DESC, id DESC);
CREATE INDEX notification_account_unread_idx ON studio.notification (account_id, created_at DESC)
    WHERE read_at IS NULL;

-- Effective recipients per site: every enabled account with studio.admin or
-- the site's manage permission, exactly once per site. The view runs with its
-- owner's rights so site roles can resolve recipients without reading
-- identity.account (which holds password hashes) directly. Each site role sees
-- only its own site's recipients; studio (and superusers) see every site.
CREATE VIEW studio.notification_recipient AS
SELECT a.id AS account_id,
       a.name,
       a.email,
       s.site
FROM identity.account a
         CROSS JOIN unnest(ARRAY ['jublawoma', 'unclet', 'zelglihof', 'oliumbi']) AS s(site)
WHERE a.enabled
  AND (EXISTS (SELECT 1
               FROM identity.account_permission p
               WHERE p.account_id = a.id
                 AND p.permission = 'studio.admin')
    OR EXISTS (SELECT 1
               FROM identity.account_permission p
               WHERE p.account_id = a.id
                 AND p.permission = s.site || '.manage'))
  AND (pg_has_role(current_user, 'studio', 'MEMBER') OR current_user = s.site);

-- Site services resolve recipients and record notifications in the same
-- transaction as the submission that caused them. Row-level security scopes
-- every grant to the calling site: a site role reads only its own recipients'
-- preferences and inserts inbox rows only for its own site, event prefix and
-- eligible recipients. Studio keeps full access to its own inbox table.
GRANT USAGE ON SCHEMA studio TO jublawoma, unclet, zelglihof;
GRANT SELECT ON studio.notification_recipient TO studio, jublawoma, unclet, zelglihof;
GRANT SELECT ON studio.account_notification TO jublawoma, unclet, zelglihof;
GRANT INSERT ON studio.notification TO jublawoma, unclet, zelglihof;

ALTER TABLE studio.account_notification ENABLE ROW LEVEL SECURITY;
CREATE POLICY account_notification_studio ON studio.account_notification
    FOR ALL TO studio USING (true) WITH CHECK (true);
CREATE POLICY account_notification_site_read ON studio.account_notification
    FOR SELECT TO jublawoma, unclet, zelglihof
    USING (event LIKE current_user || '.%');

ALTER TABLE studio.notification ENABLE ROW LEVEL SECURITY;
CREATE POLICY notification_studio ON studio.notification
    FOR ALL TO studio USING (true) WITH CHECK (true);
CREATE POLICY notification_site_insert ON studio.notification
    FOR INSERT TO jublawoma, unclet, zelglihof
    WITH CHECK (
        site = current_user
        AND event LIKE current_user || '.%'
        AND EXISTS (
            SELECT 1
            FROM studio.notification_recipient r
            WHERE r.account_id = notification.account_id
              AND r.site = notification.site
        )
    );
