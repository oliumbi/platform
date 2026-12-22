package ch.oliumbi.platform.zelglihof.publicread;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class AvailabilityPolicyTest {

    @Test
    void productAvailabilityFollowsReservableWindowAndStockPriority() {
        assertThat(AvailabilityPolicy.productAvailability(false, true, 5))
                .isEqualTo(new ProductAvailability("farm-shop", "zelglihof_availability_farm_shop"));
        assertThat(AvailabilityPolicy.productAvailability(true, false, 5))
                .isEqualTo(new ProductAvailability("off-season", "zelglihof_availability_off_season"));
        assertThat(AvailabilityPolicy.productAvailability(true, true, 0, null))
                .isEqualTo(new ProductAvailability("reservation-open", "zelglihof_availability_reservation_open"));
        assertThat(AvailabilityPolicy.productAvailability(true, true, 0, 3))
                .isEqualTo(new ProductAvailability("reservation-open", "zelglihof_availability_reservation_open"));
        assertThat(AvailabilityPolicy.productAvailability(true, true, 0, 0))
                .isEqualTo(new ProductAvailability("sold-out", "zelglihof_availability_sold_out"));
        assertThat(AvailabilityPolicy.productAvailability(true, true))
                .isEqualTo(new ProductAvailability("sold-out", "zelglihof_availability_sold_out"));
    }

    @Test
    void variantStockDistinguishesUntrackedSoldOutAndRemaining() {
        assertThat(AvailabilityPolicy.variantStock(null))
                .isEqualTo(new VariantStock("untracked", null, null));
        assertThat(AvailabilityPolicy.variantStock(0))
                .isEqualTo(new VariantStock("sold-out", 0, "zelglihof_availability_sold_out"));
        assertThat(AvailabilityPolicy.variantStock(-2))
                .isEqualTo(new VariantStock("sold-out", 0, "zelglihof_availability_sold_out"));
        assertThat(AvailabilityPolicy.variantStock(4))
                .isEqualTo(new VariantStock("in-stock", 4, "zelglihof_variant_stock_remaining"));
    }
}
