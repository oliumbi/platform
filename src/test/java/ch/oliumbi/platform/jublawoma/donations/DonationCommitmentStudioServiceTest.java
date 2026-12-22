package ch.oliumbi.platform.jublawoma.donations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.shared.web.ApiException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DonationCommitmentStudioServiceTest {

    private static final UUID DONATION_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID ITEM_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID SUBMISSION_ID = UUID.fromString("33333333-3333-4333-8333-333333333333");

    @Test
    void parseOptionalDonationIdHandlesBlankValidAndInvalidValues() {
        assertThat(DonationCommitmentStudioService.parseOptionalDonationId(null))
                .isNull();
        assertThat(DonationCommitmentStudioService.parseOptionalDonationId("  "))
                .isNull();
        assertThat(DonationCommitmentStudioService.parseOptionalDonationId(DONATION_ID.toString()))
                .isEqualTo(DONATION_ID);
        assertThatThrownBy(() -> DonationCommitmentStudioService.parseOptionalDonationId("not-a-uuid"))
                .isInstanceOf(ApiException.class)
                .satisfies(
                        error -> assertThat(((ApiException) error).getMessage()).isEqualTo("Invalid donationId"));
    }

    @Test
    void toResponseMapsSnapshotsAndNullableReferences() {
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var updated = created.plusHours(1);
        var entity = new DonationCommitmentEntity(
                UUID.fromString("44444444-4444-4444-8444-444444444444"),
                DONATION_ID,
                ITEM_ID,
                "Aktion",
                "Mehl",
                "Bio",
                new BigDecimal("10.00"),
                new BigDecimal("0.5"),
                "kg",
                "Anna",
                "+41 79 000 00 00",
                new BigDecimal("2.5"),
                null,
                SUBMISSION_ID,
                created,
                updated);

        var response = DonationCommitmentStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("44444444-4444-4444-8444-444444444444");
        assertThat(response.donationId()).isEqualTo(DONATION_ID.toString());
        assertThat(response.donationItemId()).isEqualTo(ITEM_ID.toString());
        assertThat(response.donationTitle()).isEqualTo("Aktion");
        assertThat(response.itemName()).isEqualTo("Mehl");
        assertThat(response.itemDetail()).isEqualTo("Bio");
        assertThat(response.itemQuantity()).isEqualTo("10.00");
        assertThat(response.step()).isEqualTo("0.5");
        assertThat(response.unit()).isEqualTo("kg");
        assertThat(response.name()).isEqualTo("Anna");
        assertThat(response.phone()).isEqualTo("+41 79 000 00 00");
        assertThat(response.quantity()).isEqualTo("2.5");
        assertThat(response.note()).isNull();
        assertThat(response.submissionId()).isEqualTo(SUBMISSION_ID.toString());
        assertThat(response.createdAt()).isEqualTo(created.toString());
        assertThat(response.updatedAt()).isEqualTo(updated.toString());

        var orphan = new DonationCommitmentEntity(
                UUID.fromString("55555555-5555-4555-8555-555555555555"),
                null,
                null,
                "Aktion",
                "Mehl",
                null,
                new BigDecimal("1"),
                new BigDecimal("1"),
                "kg",
                "Anna",
                "+41 79 000 00 00",
                new BigDecimal("1"),
                "Note",
                null,
                created,
                updated);
        var orphanResponse = DonationCommitmentStudioService.toResponse(orphan);
        assertThat(orphanResponse.donationId()).isNull();
        assertThat(orphanResponse.donationItemId()).isNull();
        assertThat(orphanResponse.submissionId()).isNull();
        assertThat(orphanResponse.note()).isEqualTo("Note");
    }
}
