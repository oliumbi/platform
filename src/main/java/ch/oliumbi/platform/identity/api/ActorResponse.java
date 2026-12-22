package ch.oliumbi.platform.identity.api;

import java.util.List;
import java.util.UUID;

public record ActorResponse(UUID id, String name, List<String> permissions) {
}
