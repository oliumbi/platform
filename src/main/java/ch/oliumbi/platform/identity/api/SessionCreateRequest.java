package ch.oliumbi.platform.identity.api;

import jakarta.validation.constraints.NotBlank;

public record SessionCreateRequest(
        @NotBlank String name, @NotBlank String password) {}
