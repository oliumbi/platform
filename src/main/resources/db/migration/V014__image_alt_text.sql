-- Every image carries one canonical alternative text in the asset library.
-- Content fields and image pickers read and edit it directly; public sites
-- fall back to their record title when an image still has no description.
ALTER TABLE assets.image
    ADD COLUMN alt text NOT NULL DEFAULT '',
    ADD CONSTRAINT image_alt_length CHECK (char_length(alt) <= 300);
