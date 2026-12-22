package ch.oliumbi.platform.zelglihof.products;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ProductEntityTest {

    @Test
    void constructorUpdateArchiveAndPersistedStateAreVisible() {
        var id = UUID.randomUUID();
        var imageId = UUID.randomUUID();
        var now = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        var entity = new ProductEntity(
                id, "Hofkiste", "Beschreibung", "Inhalt", imageId, true, true, now, now.plusHours(1), now, now);

        assertThat(entity.getId()).isEqualTo(id);
        assertThat(entity.getName()).isEqualTo("Hofkiste");
        assertThat(entity.getDescription()).isEqualTo("Beschreibung");
        assertThat(entity.getBody()).isEqualTo("Inhalt");
        assertThat(entity.getImageId()).isEqualTo(imageId);
        assertThat(entity.isVisible()).isTrue();
        assertThat(entity.isReservable()).isTrue();
        assertThat(entity.getStartsAt()).isEqualTo(now);
        assertThat(entity.getEndsAt()).isEqualTo(now.plusHours(1));
        assertThat(entity.getArchivedAt()).isNull();
        assertThat(entity.getArchivedBy()).isNull();
        assertThat(entity.getCreatedAt()).isEqualTo(now);
        assertThat(entity.getUpdatedAt()).isEqualTo(now);
        assertThat(entity.isNew()).isTrue();

        entity.update("Neu", "D2", "B2", null, false, false, null, null, now.plusSeconds(1));
        assertThat(entity.getName()).isEqualTo("Neu");
        assertThat(entity.getDescription()).isEqualTo("D2");
        assertThat(entity.getBody()).isEqualTo("B2");
        assertThat(entity.getImageId()).isNull();
        assertThat(entity.isVisible()).isFalse();
        assertThat(entity.isReservable()).isFalse();
        assertThat(entity.getStartsAt()).isNull();
        assertThat(entity.getEndsAt()).isNull();
        assertThat(entity.getUpdatedAt()).isEqualTo(now.plusSeconds(1));

        entity.archive("manager", now.plusSeconds(2));
        assertThat(entity.getArchivedAt()).isEqualTo(now.plusSeconds(2));
        assertThat(entity.getArchivedBy()).isEqualTo("manager");
        assertThat(entity.getUpdatedAt()).isEqualTo(now.plusSeconds(2));

        ReflectionTestUtils.invokeMethod(entity, "markPersisted");
        assertThat(entity.isNew()).isFalse();
    }
}
