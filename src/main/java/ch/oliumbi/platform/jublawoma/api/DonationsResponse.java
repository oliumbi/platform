package ch.oliumbi.platform.jublawoma.api;

import java.util.List;

public record DonationsResponse(DonationSummary donation, List<DonationItemAvailability> items) {
}
