package ch.oliumbi.platform.jublawoma.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;

@Service
public class PromotionsService {

    private static final int PAGE_SIZE = 30;

    private final PromotionRepository promotions;

    public PromotionsService(PromotionRepository promotions) {
        this.promotions = promotions;
    }

    @Transactional(readOnly = true)
    public List<PromotionSummary> current() {
        var now = OffsetDateTime.now();
        var page = promotions.findByStartsAtLessThanEqualAndEndsAtGreaterThanEqual(
                now,
                now,
                PageRequest.of(0, PAGE_SIZE, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        return page.getContent().stream()
                .map(PromotionsService::summary)
                .toList();
    }

    private static PromotionSummary summary(PromotionEntity promotion) {
        return new PromotionSummary(
                promotion.getId().toString(),
                promotion.getTitle(),
                promotion.getDescription(),
                promotion.getLink(),
                promotion.getImageId() == null ? null : promotion.getImageId().toString());
    }
}
