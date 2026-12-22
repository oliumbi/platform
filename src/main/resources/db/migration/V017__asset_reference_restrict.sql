-- Content image references must not silently disappear or cascade when an
-- image is deleted from the library. RESTRICT makes the database refuse the
-- delete until the content references are replaced or removed.

ALTER TABLE jublawoma.promotion
    DROP CONSTRAINT promotion_image_id_fkey,
    ADD CONSTRAINT promotion_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE jublawoma.story
    DROP CONSTRAINT story_image_id_fkey,
    ADD CONSTRAINT story_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE jublawoma.story_image
    DROP CONSTRAINT story_image_image_id_fkey,
    ADD CONSTRAINT story_image_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE jublawoma.event
    DROP CONSTRAINT event_image_id_fkey,
    ADD CONSTRAINT event_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE jublawoma.member
    DROP CONSTRAINT member_image_id_fkey,
    ADD CONSTRAINT member_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE unclet.showcase
    DROP CONSTRAINT showcase_image_id_fkey,
    ADD CONSTRAINT showcase_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE unclet.showcase_image
    DROP CONSTRAINT showcase_image_image_id_fkey,
    ADD CONSTRAINT showcase_image_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE zelglihof.promotion
    DROP CONSTRAINT promotion_image_id_fkey,
    ADD CONSTRAINT promotion_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE zelglihof.article
    DROP CONSTRAINT article_image_id_fkey,
    ADD CONSTRAINT article_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE zelglihof.article_image
    DROP CONSTRAINT article_image_image_id_fkey,
    ADD CONSTRAINT article_image_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE zelglihof.product
    DROP CONSTRAINT product_image_id_fkey,
    ADD CONSTRAINT product_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;

ALTER TABLE zelglihof.product_variant
    DROP CONSTRAINT product_variant_image_id_fkey,
    ADD CONSTRAINT product_variant_image_id_fkey FOREIGN KEY (image_id) REFERENCES assets.image (id) ON DELETE RESTRICT;
