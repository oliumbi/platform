package ch.oliumbi.platform.jublawoma.donations;

import java.util.List;

public record DonationsResponse(DonationSummary donation, List<DonationItemAvailability> items) {
}
