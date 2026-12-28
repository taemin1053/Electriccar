package com.evcharger.domain.collect;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CollectLogService {

    private final CollectLogRepository collectLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CollectLog saveSuccess(
            CollectApiType apiType,
            String zcode,
            Integer periodMinutes,
            int fetchedCount,
            int savedCount,
            long elapsedMs,
            LocalDateTime startedAt,
            LocalDateTime finishedAt
    ) {
        CollectLog logEntry = CollectLog.success(
                apiType,
                zcode,
                periodMinutes,
                fetchedCount,
                savedCount,
                elapsedMs,
                startedAt,
                finishedAt
        );
        return collectLogRepository.save(logEntry);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public CollectLog saveFailure(
            CollectApiType apiType,
            String zcode,
            Integer periodMinutes,
            int fetchedCount,
            int savedCount,
            long elapsedMs,
            String errorMessage,
            LocalDateTime startedAt,
            LocalDateTime finishedAt
    ) {
        CollectLog logEntry = CollectLog.failure(
                apiType,
                zcode,
                periodMinutes,
                fetchedCount,
                savedCount,
                elapsedMs,
                errorMessage,
                startedAt,
                finishedAt
        );
        return collectLogRepository.save(logEntry);
    }
}
