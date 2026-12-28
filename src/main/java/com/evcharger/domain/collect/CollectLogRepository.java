package com.evcharger.domain.collect;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CollectLogRepository extends JpaRepository<CollectLog, Long> {

    Optional<CollectLog> findTopByApiTypeOrderByStartedAtDesc(CollectApiType apiType);
}
