package com.fanlong.ideal.node;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaNodeRepository extends JpaRepository<IdeaNodeEntity, Long> {

    Optional<IdeaNodeEntity> findFirstByIdeaIdAndStatusOrderByOrderIndexDescIdDesc(Long ideaId, IdeaNodeStatus status);

    List<IdeaNodeEntity> findByIdeaIdAndStatus(Long ideaId, IdeaNodeStatus status);

    long countByIdeaId(Long ideaId);
}
