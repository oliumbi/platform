package ch.oliumbi.platform.zelglihof.reservations;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReservationResponse(String outcome, String reference) {

    public static ReservationResponse reserved(String reference) {
        return new ReservationResponse("reserved", reference);
    }

    public static ReservationResponse unavailable() {
        return new ReservationResponse("unavailable", null);
    }
}
