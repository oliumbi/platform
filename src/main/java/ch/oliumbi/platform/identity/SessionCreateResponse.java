package ch.oliumbi.platform.identity;

import java.time.Instant;

public record SessionCreateResponse(String token, Instant expiresAt, ActorResponse actor) {
}
