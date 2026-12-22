package ch.oliumbi.platform.unclet.api;

import java.util.List;

public record ShowcasesResponse(List<ShowcaseSummary> items, Integer nextPage) {
}
