package ch.oliumbi.platform.identity.api;

import java.time.Instant;

public record SessionCreateResponse(String token, Instant expiresAt, ActorResponse actor) {
}
