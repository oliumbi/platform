package ch.oliumbi.platform.assets;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record DocumentSlotAssignRequest(@NotNull UUID documentId) {
}
