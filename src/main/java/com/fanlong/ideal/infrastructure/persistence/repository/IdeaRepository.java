package com.fanlong.ideal.infrastructure.persistence.repository;

import com.fanlong.ideal.infrastructure.persistence.entity.IdeaEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaRepository extends JpaRepository<IdeaEntity, Long> {

    List<IdeaEntity> findByUserIdOrderByUpdatedAtDesc(String userId);
}
