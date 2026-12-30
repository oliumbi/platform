package ch.oliumbi.platform.unclet.reviews;

import ch.oliumbi.platform.shared.web.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewsService {

    private static final int PAGE_SIZE = 30;

    private final ReviewRepository reviews;

    public ReviewsService(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    @Transactional(readOnly = true)
    public ReviewsResponse page(int page) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation.failed", "page must not be negative");
        }
        var result = reviews.findByVisibleTrue(
                PageRequest.of(page, PAGE_SIZE, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        return new ReviewsResponse(
                result.getContent().stream()
                        .map(review -> new ReviewSummary(
                                review.getId().toString(),
                                review.getName(),
                                review.getDescription(),
                                review.getStars()))
                        .toList(),
                result.hasNext() ? result.getNumber() + 1 : null);
    }
}
