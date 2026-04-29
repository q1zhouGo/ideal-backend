package com.fanlong.ideal.idea;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdeaRepository extends JpaRepository<IdeaEntity, Long> {

    List<IdeaEntity> findByUserIdOrderByUpdatedAtDesc(String userId);
}
