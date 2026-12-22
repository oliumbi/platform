package ch.oliumbi.platform.zelglihof.inquiries;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InquiryEmailsTest {

    @Test
    void subjectLabelMapsEveryAllowedSubject() {
        assertThat(InquiryEmails.subjectLabel("hofladen")).isEqualTo("Hofladen");
        assertThat(InquiryEmails.subjectLabel("reservation")).isEqualTo("Reservation");
        assertThat(InquiryEmails.subjectLabel("hof")).isEqualTo("Hof");
        assertThat(InquiryEmails.subjectLabel("other")).isEqualTo("Allgemein");
        assertThat(InquiryEmails.subjectLabel("unknown")).isEqualTo("Allgemein");
    }
}
