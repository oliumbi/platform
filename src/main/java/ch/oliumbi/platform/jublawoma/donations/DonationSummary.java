package ch.oliumbi.platform.jublawoma.donations;

public record DonationSummary(
        String id,
        String title,
        String description,
        String contact,
        String startsAt,
        String endsAt) {
}
