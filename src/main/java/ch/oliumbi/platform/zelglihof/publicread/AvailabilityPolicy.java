package ch.oliumbi.platform.zelglihof.publicread;

import java.util.Arrays;

/**
 * Availability policy shared by the public catalog reads and reservation write.
 * The decision is computed from the database window predicate and non-archived
 * variant stock, matching the site data package contract.
 */
final class AvailabilityPolicy {

    private AvailabilityPolicy() {
    }

    static ProductAvailability productAvailability(boolean reservable,
                                                   boolean windowOpen,
                                                   Integer... stock) {
        if (!reservable) {
            return new ProductAvailability("farm-shop", "zelglihof_availability_farm_shop");
        }
        if (!windowOpen) {
            return new ProductAvailability("off-season", "zelglihof_availability_off_season");
        }
        var hasStock = Arrays.stream(stock).anyMatch(quantity -> quantity == null || quantity > 0);
        if (hasStock) {
            return new ProductAvailability("reservation-open", "zelglihof_availability_reservation_open");
        }
        return new ProductAvailability("sold-out", "zelglihof_availability_sold_out");
    }

    static VariantStock variantStock(Integer quantity) {
        if (quantity == null) {
            return new VariantStock("untracked", null, null);
        }
        if (quantity <= 0) {
            return new VariantStock("sold-out", 0, "zelglihof_availability_sold_out");
        }
        return new VariantStock("in-stock", quantity, "zelglihof_variant_stock_remaining");
    }
}
