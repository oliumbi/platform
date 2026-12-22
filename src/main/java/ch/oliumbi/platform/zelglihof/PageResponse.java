package ch.oliumbi.platform.zelglihof;

import java.util.List;

public record PageResponse<T>(List<T> items, Integer nextPage) {
}
