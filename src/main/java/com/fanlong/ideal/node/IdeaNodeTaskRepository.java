package com.fanlong.ideal.node;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaNodeTaskRepository extends JpaRepository<IdeaNodeTaskEntity, Long> {

    List<IdeaNodeTaskEntity> findByNodeIdOrderByOrderIndexAscIdAsc(Long nodeId);

    Optional<IdeaNodeTaskEntity> findByIdAndIdeaId(Long id, Long ideaId);
}
