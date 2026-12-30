package ch.oliumbi.platform.unclet.showcases;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository("uncletShowcaseRepository")
public interface ShowcaseRepository
        extends JpaRepository<ShowcaseEntity, UUID>, JpaSpecificationExecutor<ShowcaseEntity> {

    Page<ShowcaseEntity> findByPublishedTrueAndPublishedOnLessThanEqual(LocalDate publishedOn, Pageable pageable);

    // List payloads only need the bounded excerpt source, not the full body.
    @Query("""
            select s.id as id, s.slug as slug, s.title as title, s.location as location,
                   s.guestCount as guestCount, s.imageId as imageId,
                   substring(coalesce(s.body, ''), 1, 800) as bodyExcerpt
            from ShowcaseEntity s
            where s.published = true and s.publishedOn <= :publishedOn
            """)
    Page<ShowcaseExcerptProjection> findPublishedExcerpts(
            @Param("publishedOn") LocalDate publishedOn, Pageable pageable);

    Optional<ShowcaseEntity> findBySlugAndPublishedTrueAndPublishedOnLessThanEqual(String slug, LocalDate publishedOn);

    // Lock the row before comparing updatedAt so concurrent Studio writes cannot
    // both pass the optimistic check.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ShowcaseEntity s where s.id = :id")
    Optional<ShowcaseEntity> findForUpdate(@Param("id") UUID id);

    interface ShowcaseExcerptProjection {
        UUID getId();

        String getSlug();

        String getTitle();

        String getLocation();

        int getGuestCount();

        UUID getImageId();

        String getBodyExcerpt();
    }
}
