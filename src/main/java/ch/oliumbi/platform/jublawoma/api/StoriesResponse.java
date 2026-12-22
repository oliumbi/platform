package ch.oliumbi.platform.jublawoma.api;

import java.util.List;

public record StoriesResponse(List<StorySummary> items, Integer nextPage) {
}
