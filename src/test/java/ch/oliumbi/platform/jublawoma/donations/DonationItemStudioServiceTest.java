package ch.oliumbi.platform.jublawoma.donations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.oliumbi.platform.jublawoma.donations.DonationItemModels.DonationItemInput;
import ch.oliumbi.platform.shared.web.ApiException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DonationItemStudioServiceTest {

    private static final UUID DONATION_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Test
    void validateParsesDecimalsAndKeepsExactScale() {
        var values = DonationItemStudioService.validate(
                new DonationItemInput(DONATION_ID.toString(), "Mehl", "Bio", "10.00", "0.5", "kg"));

        assertThat(values.donationId()).isEqualTo(DONATION_ID);
        assertThat(values.name()).isEqualTo("Mehl");
        assertThat(values.detail()).isEqualTo("Bio");
        assertThat(values.quantity()).isEqualByComparingTo("10.00");
        assertThat(values.quantity().toPlainString()).isEqualTo("10.00");
        assertThat(values.step()).isEqualByComparingTo("0.5");
        assertThat(values.unit()).isEqualTo("kg");
    }

    @Test
    void validateRejectsInvalidDonationIdAndDecimals() {
        assertValidation(
                () -> DonationItemStudioService.validate(
                        new DonationItemInput("not-a-uuid", "Mehl", null, "10", "1", "kg")),
                "Invalid donationId");
        assertValidation(
                () -> DonationItemStudioService.validate(
                        new DonationItemInput(DONATION_ID.toString(), "Mehl", null, "nope", "1", "kg")),
                "Invalid quantity");
        assertValidation(
                () -> DonationItemStudioService.validate(
                        new DonationItemInput(DONATION_ID.toString(), "Mehl", null, "10", "nope", "kg")),
                "Invalid step");
        assertValidation(
                () -> DonationItemStudioService.validate(
                        new DonationItemInput(DONATION_ID.toString(), "Mehl", null, "0", "1", "kg")),
                "quantity must be positive");
        assertValidation(
                () -> DonationItemStudioService.validate(
                        new DonationItemInput(DONATION_ID.toString(), "Mehl", null, "10", "0", "kg")),
                "step must be positive");
    }

    @Test
    void decimalAndToResponsePreserveSnapshotValues() {
        assertThat(DonationItemStudioService.decimal(null)).isNull();
        assertThat(DonationItemStudioService.decimal(new BigDecimal("10.00"))).isEqualTo("10.00");
        var created = OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);
        var updated = created.plusHours(1);
        var entity = new DonationItemEntity(
                UUID.fromString("22222222-2222-4222-8222-222222222222"),
                DONATION_ID,
                "Mehl",
                "Bio",
                new BigDecimal("10.00"),
                new BigDecimal("0.5"),
                "kg",
                created,
                updated);

        var response = DonationItemStudioService.toResponse(entity);

        assertThat(response.id()).isEqualTo("22222222-2222-4222-8222-222222222222");
        assertThat(response.donationId()).isEqualTo(DONATION_ID.toString());
        assertThat(response.name()).isEqualTo("Mehl");
        assertThat(response.detail()).isEqualTo("Bio");
        assertThat(response.quantity()).isEqualTo("10.00");
        assertThat(response.step()).isEqualTo("0.5");
        assertThat(response.unit()).isEqualTo("kg");
        assertThat(response.createdAt()).isEqualTo(created.toString());
        assertThat(response.updatedAt()).isEqualTo(updated.toString());
    }

    private static void assertValidation(Runnable run, String message) {
        assertThatThrownBy(run::run).isInstanceOf(ApiException.class).satisfies(error -> {
            var api = (ApiException) error;
            assertThat(api.code()).isEqualTo("validation.failed");
            assertThat(api.getMessage()).isEqualTo(message);
        });
    }
}
