package ch.oliumbi.platform.unclet.reviews;

import java.util.List;

public record ReviewsResponse(List<ReviewSummary> items, Integer nextPage) {
}
