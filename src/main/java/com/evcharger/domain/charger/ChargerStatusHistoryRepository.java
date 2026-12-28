package com.evcharger.domain.charger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface ChargerStatusHistoryRepository extends JpaRepository<ChargerStatusHistory, Long> {

    boolean existsByChargerIdAndStatUpdDt(Long chargerId, LocalDateTime statUpdDt);
}
