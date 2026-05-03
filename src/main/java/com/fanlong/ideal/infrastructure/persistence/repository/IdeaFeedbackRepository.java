package com.fanlong.ideal.infrastructure.persistence.repository;

import com.fanlong.ideal.domain.enums.FeedbackProcessingStatus;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaFeedbackEntity;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaFeedbackRepository extends JpaRepository<IdeaFeedbackEntity, Long> {

    Optional<IdeaFeedbackEntity> findFirstByIdeaIdAndProcessingStatusInOrderByCreatedAtDesc(
            Long ideaId,
            Collection<FeedbackProcessingStatus> statuses
    );

    Optional<IdeaFeedbackEntity> findFirstByIdeaIdOrderByCreatedAtDesc(Long ideaId);
}
