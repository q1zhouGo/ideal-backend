package com.fanlong.ideal.infrastructure.persistence.repository;

import com.fanlong.ideal.infrastructure.persistence.entity.AgentRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentRunRepository extends JpaRepository<AgentRunEntity, Long> {
}
