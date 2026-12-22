-- Named website document slots point at immutable assets.document rows. The
-- document rows stay in the assets library so replacing a slot keeps the old
-- version available; deletion is restricted while a slot references a row.

CREATE TABLE jublawoma.document_slot
(
    key         text PRIMARY KEY,
    document_id uuid        REFERENCES assets.document (id) ON DELETE RESTRICT,
    created_at  timestamptz NOT NULL,
    updated_at  timestamptz NOT NULL,
    CONSTRAINT document_slot_key_format CHECK (key ~ '^[a-z0-9]+(?:-[a-z0-9]+)*$')
);

CREATE INDEX document_slot_document_id_idx ON jublawoma.document_slot (document_id);
