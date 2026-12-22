package ch.oliumbi.platform.unclet.inquiries;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "inquiry", schema = "unclet")
public class InquiryEntity implements Persistable<UUID> {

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

    @Transient
    private boolean isNew = true;

    protected InquiryEntity() {
    }

    public InquiryEntity(UUID id,
                         String status,
                         String name,
                         String email,
                         String phone,
                         LocalDate eventOn,
                         String location,
                         Integer guestCount,
                         String note,
                         UUID submissionId,
                         OffsetDateTime createdAt,
                         OffsetDateTime updatedAt) {
        this.id = id;
        this.status = status;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.eventOn = eventOn;
        this.location = location;
        this.guestCount = guestCount;
        this.note = note;
        this.submissionId = submissionId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateStatus(String status, OffsetDateTime updatedAt) {
        this.status = status;
        this.updatedAt = updatedAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    public String getStatus() {
        return status;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDate getEventOn() {
        return eventOn;
    }

    public String getLocation() {
        return location;
    }

    public Integer getGuestCount() {
        return guestCount;
    }

    public String getNote() {
        return note;
    }

    public UUID getSubmissionId() {
        return submissionId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
