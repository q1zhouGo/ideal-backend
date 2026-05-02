package com.fanlong.ideal.feedback;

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
