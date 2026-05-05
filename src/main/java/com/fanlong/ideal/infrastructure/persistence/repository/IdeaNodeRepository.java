package com.fanlong.ideal.infrastructure.persistence.repository;

import com.fanlong.ideal.domain.enums.IdeaNodeStatus;
import com.fanlong.ideal.infrastructure.persistence.entity.IdeaNodeEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaNodeRepository extends JpaRepository<IdeaNodeEntity, Long> {

    Optional<IdeaNodeEntity> findFirstByIdeaIdAndStatusOrderByOrderIndexDescIdDesc(Long ideaId, IdeaNodeStatus status);

    Optional<IdeaNodeEntity> findByIdAndIdeaId(Long id, Long ideaId);

    List<IdeaNodeEntity> findByIdeaIdAndStatus(Long ideaId, IdeaNodeStatus status);

    long countByIdeaId(Long ideaId);
}
