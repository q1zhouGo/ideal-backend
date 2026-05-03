package com.fanlong.ideal.infrastructure.persistence.entity;

import com.fanlong.ideal.domain.enums.IdeaStatus;
import com.fanlong.ideal.domain.enums.IdeaType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "ideas")
public class IdeaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, length = 100)
    private String userId;

    @Column(name = "raw_input", nullable = false, columnDefinition = "text")
    private String rawInput;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private IdeaType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private IdeaStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "context_json", nullable = false, columnDefinition = "jsonb")
    private String contextJson = "{}";

    @Column(name = "completion_score", nullable = false)
    private Integer completionScore = 0;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "clarifying_questions_json", nullable = false, columnDefinition = "jsonb")
    private String clarifyingQuestionsJson = "[]";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "next_step_json", nullable = false, columnDefinition = "jsonb")
    private String nextStepJson = "{}";

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "archived_at")
    private OffsetDateTime archivedAt;

    @PrePersist
    void prePersist() {
        OffsetDateTime now = OffsetDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (status == null) {
            status = IdeaStatus.Captured;
        }
        if (type == null) {
            type = IdeaType.other;
        }
        if (contextJson == null) {
            contextJson = "{}";
        }
        if (completionScore == null) {
            completionScore = 0;
        }
        if (clarifyingQuestionsJson == null) {
            clarifyingQuestionsJson = "[]";
        }
        if (nextStepJson == null) {
            nextStepJson = "{}";
        }
    }

    @PreUpdate
    void preUpdate() {
        updatedAt = OffsetDateTime.now();
        if (contextJson == null) {
            contextJson = "{}";
        }
        if (completionScore == null) {
            completionScore = 0;
        }
        if (clarifyingQuestionsJson == null) {
            clarifyingQuestionsJson = "[]";
        }
        if (nextStepJson == null) {
            nextStepJson = "{}";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getRawInput() {
        return rawInput;
    }

    public void setRawInput(String rawInput) {
        this.rawInput = rawInput;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public IdeaType getType() {
        return type;
    }

    public void setType(IdeaType type) {
        this.type = type;
    }

    public IdeaStatus getStatus() {
        return status;
    }

    public void setStatus(IdeaStatus status) {
        this.status = status;
    }

    public String getContextJson() {
        return contextJson;
    }

    public void setContextJson(String contextJson) {
        this.contextJson = contextJson;
    }

    public Integer getCompletionScore() {
        return completionScore;
    }

    public void setCompletionScore(Integer completionScore) {
        this.completionScore = completionScore;
    }

    public String getClarifyingQuestionsJson() {
        return clarifyingQuestionsJson;
    }

    public void setClarifyingQuestionsJson(String clarifyingQuestionsJson) {
        this.clarifyingQuestionsJson = clarifyingQuestionsJson;
    }

    public String getNextStepJson() {
        return nextStepJson;
    }

    public void setNextStepJson(String nextStepJson) {
        this.nextStepJson = nextStepJson;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(OffsetDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public OffsetDateTime getArchivedAt() {
        return archivedAt;
    }

    public void setArchivedAt(OffsetDateTime archivedAt) {
        this.archivedAt = archivedAt;
    }
}
