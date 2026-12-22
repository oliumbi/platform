package ch.oliumbi.platform.unclet.inquiries;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "inquiry", schema = "unclet")
public class InquiryEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String status;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String phone;

    @Column(name = "event_on")
    private LocalDate eventOn;

    private String location;

    @Column(name = "guest_count")
    private Integer guestCount;

    private String note;

    @Column(name = "submission_id")
    private UUID submissionId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected InquiryEntity() {
    }
}
