package ch.oliumbi.platform.jublawoma.api;

public record DonationItemAvailability(
        String id,
        String name,
        String detail,
        String quantity,
        String step,
        String unit,
        String remaining) {
}
