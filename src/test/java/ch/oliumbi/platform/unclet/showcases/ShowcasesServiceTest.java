package ch.oliumbi.platform.unclet.showcases;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ShowcasesServiceTest {

    @Test
    void excerptStripsMarkdownAndKeepsPlainText() {
        assertThat(ShowcasesService.excerpt(null)).isEmpty();
        assertThat(ShowcasesService.excerpt("**Bold** body text")).isEqualTo("Bold body text");
        assertThat(ShowcasesService.excerpt(
                        "Intro\n\n```java\ncode\n```\n![alt](img.png) [link](https://example.test) # Heading"))
                .isEqualTo("Intro link Heading");
    }

    @Test
    void excerptTruncatesLongTextAtAWordBoundaryOrHardLimit() {
        var exact = "a".repeat(240);
        assertThat(ShowcasesService.excerpt(exact)).isEqualTo(exact);

        var words = ShowcasesService.excerpt("word ".repeat(100).trim());
        assertThat(words).hasSizeLessThanOrEqualTo(241);
        assertThat(words).endsWith("\u2026");

        var noBoundary = ShowcasesService.excerpt("x".repeat(300));
        assertThat(noBoundary).hasSize(241);
        assertThat(noBoundary).endsWith("\u2026");
    }
}
