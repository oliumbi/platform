package ch.oliumbi.platform.zelglihof.publicread;

import java.util.List;

public record PageResponse<T>(List<T> items, Integer nextPage) {
}
