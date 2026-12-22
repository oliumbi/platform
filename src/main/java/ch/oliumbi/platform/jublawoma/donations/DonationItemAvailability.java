package ch.oliumbi.platform.jublawoma.donations;

public record DonationItemAvailability(
        String id,
        String name,
        String detail,
        String quantity,
        String step,
        String unit,
        String remaining) {
}
