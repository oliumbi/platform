package ch.oliumbi.platform.jublawoma.api;

public record DonationSummary(
        String id,
        String title,
        String description,
        String contact,
        String startsAt,
        String endsAt) {
}
