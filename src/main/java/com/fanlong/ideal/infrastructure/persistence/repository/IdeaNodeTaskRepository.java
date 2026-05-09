package com.fanlong.ideal.infrastructure.persistence.repository;

import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeTaskEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaNodeTaskRepository extends JpaRepository<IdeaNodeTaskEntity, Long> {

    List<IdeaNodeTaskEntity> findByNodeIdOrderByOrderIndexAscIdAsc(Long nodeId);

    List<IdeaNodeTaskEntity> findByIdeaIdOrderByCreatedAtDescIdDesc(Long ideaId);

    Optional<IdeaNodeTaskEntity> findByIdAndIdeaId(Long id, Long ideaId);
}
