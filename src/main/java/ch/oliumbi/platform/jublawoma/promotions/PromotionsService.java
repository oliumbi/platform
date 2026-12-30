package ch.oliumbi.platform.jublawoma.promotions;

import ch.oliumbi.platform.assets.api.AssetsService;
import ch.oliumbi.platform.shared.studio.DatabaseClock;
import java.util.List;
import java.util.Objects;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromotionsService {

    private static final int PAGE_SIZE = 30;

    private final PromotionRepository promotions;
    private final AssetsService assets;
    private final DatabaseClock clock;

    public PromotionsService(PromotionRepository promotions, AssetsService assets, DatabaseClock clock) {
        this.promotions = promotions;
        this.assets = assets;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PromotionSummary> current() {
        var now = clock.now();
        var page = promotions.findByStartsAtLessThanEqualAndEndsAtGreaterThanEqual(
                now, now, PageRequest.of(0, PAGE_SIZE, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        var images = assets.publicImages(page.getContent().stream()
                .map(PromotionEntity::getImageId)
                .filter(Objects::nonNull)
                .toList());
        return page.getContent().stream()
                .map(promotion -> summary(promotion, assets.find(images, promotion.getImageId())))
                .toList();
    }

    private static PromotionSummary summary(
            PromotionEntity promotion, ch.oliumbi.platform.assets.api.ImageSummary image) {
        return new PromotionSummary(
                promotion.getId().toString(),
                promotion.getTitle(),
                promotion.getDescription(),
                promotion.getLink(),
                image);
    }
}
