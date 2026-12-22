package ch.oliumbi.platform.zelglihof.publicread;

import ch.oliumbi.platform.shared.web.ApiException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicReadServiceTest {

    @Test
    void pageSizeDefaultsAndValidatesBounds() {
        assertThat(PublicReadService.pageSize(null)).isEqualTo(30);
        assertThat(PublicReadService.pageSize(1)).isEqualTo(1);
        assertThat(PublicReadService.pageSize(100)).isEqualTo(100);
        assertValidation(() -> PublicReadService.pageSize(0), "size must be between 1 and 100");
        assertValidation(() -> PublicReadService.pageSize(101), "size must be between 1 and 100");
    }

    @Test
    void validatePageRejectsNegativeValues() {
        PublicReadService.validatePage(0);
        PublicReadService.validatePage(5);
        assertValidation(() -> PublicReadService.validatePage(-1), "page must not be negative");
    }

    @Test
    void sliceComputesNextPageFromLookaheadRow() {
        var first = PublicReadService.slice(List.of("a", "b", "c"), 0, 2);
        assertThat(first.items()).containsExactly("a", "b");
        assertThat(first.nextPage()).isEqualTo(1);

        var last = PublicReadService.slice(List.of("c"), 1, 2);
        assertThat(last.items()).containsExactly("c");
        assertThat(last.nextPage()).isNull();

        var exact = PublicReadService.slice(List.of("a", "b"), 0, 2);
        assertThat(exact.items()).containsExactly("a", "b");
        assertThat(exact.nextPage()).isNull();
        assertThat(PublicReadService.hasNext(2, 2)).isFalse();
        assertThat(PublicReadService.hasNext(3, 2)).isTrue();
    }

    private static void assertValidation(Runnable action, String message) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> {
                    var api = (ApiException) exception;
                    assertThat(api.status()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(api.code()).isEqualTo("validation.failed");
                    assertThat(api.getMessage()).isEqualTo(message);
                });
    }
}
