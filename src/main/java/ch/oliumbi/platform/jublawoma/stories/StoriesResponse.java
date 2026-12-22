package ch.oliumbi.platform.jublawoma.stories;

import java.util.List;

public record StoriesResponse(List<StorySummary> items, Integer nextPage) {
}
