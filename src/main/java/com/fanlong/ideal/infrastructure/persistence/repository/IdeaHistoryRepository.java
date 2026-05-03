package com.fanlong.ideal.infrastructure.persistence.repository;

import com.fanlong.ideal.infrastructure.persistence.entity.IdeaHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaHistoryRepository extends JpaRepository<IdeaHistoryEntity, Long> {
}
