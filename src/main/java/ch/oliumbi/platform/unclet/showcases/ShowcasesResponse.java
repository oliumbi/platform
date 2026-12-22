package ch.oliumbi.platform.unclet.showcases;

import java.util.List;

public record ShowcasesResponse(List<ShowcaseSummary> items, Integer nextPage) {
}
