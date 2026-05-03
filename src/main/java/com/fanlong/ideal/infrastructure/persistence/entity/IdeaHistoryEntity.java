package com.fanlong.ideal.infrastructure.persistence.entity;

import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import com.fanlong.ideal.domain.enums.IdeaStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "idea_histories")
public class IdeaHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "idea_id", nullable = false)
    private IdeaEntity idea;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 50)
    private IdeaStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 50)
    private IdeaStatus toStatus;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "change_reason", columnDefinition = "text")
    private String changeReason;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "snapshot_json", nullable = false, columnDefinition = "jsonb")
    private String snapshotJson = "{}";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_snapshot_json", nullable = false, columnDefinition = "jsonb")
    private String beforeSnapshotJson = "{}";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_snapshot_json", nullable = false, columnDefinition = "jsonb")
    private String afterSnapshotJson = "{}";

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    void prePersist() {
        createdAt = OffsetDateTime.now();
        if (snapshotJson == null) {
            snapshotJson = "{}";
        }
        if (beforeSnapshotJson == null) {
            beforeSnapshotJson = "{}";
        }
        if (afterSnapshotJson == null) {
            afterSnapshotJson = "{}";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public IdeaEntity getIdea() {
        return idea;
    }

    public void setIdea(IdeaEntity idea) {
        this.idea = idea;
    }

    public IdeaStatus getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(IdeaStatus fromStatus) {
        this.fromStatus = fromStatus;
    }

    public IdeaStatus getToStatus() {
        return toStatus;
    }

    public void setToStatus(IdeaStatus toStatus) {
        this.toStatus = toStatus;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }

    public String getSnapshotJson() {
        return snapshotJson;
    }

    public void setSnapshotJson(String snapshotJson) {
        this.snapshotJson = snapshotJson;
    }

    public String getBeforeSnapshotJson() {
        return beforeSnapshotJson;
    }

    public void setBeforeSnapshotJson(String beforeSnapshotJson) {
        this.beforeSnapshotJson = beforeSnapshotJson;
    }

    public String getAfterSnapshotJson() {
        return afterSnapshotJson;
    }

    public void setAfterSnapshotJson(String afterSnapshotJson) {
        this.afterSnapshotJson = afterSnapshotJson;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
