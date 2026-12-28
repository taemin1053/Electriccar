package com.evcharger.domain.collect;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "collect_log")
public class CollectLog {

    private static final int MAX_ERROR_MESSAGE_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "api_type", nullable = false, length = 20)
    private CollectApiType apiType;

    @Column(name = "zcode", length = 2)
    private String zcode;

    @Column(name = "period_minutes")
    private Integer periodMinutes;

    @Column(name = "fetched_count", nullable = false)
    private int fetchedCount;

    @Column(name = "saved_count", nullable = false)
    private int savedCount;

    @Column(name = "elapsed_ms", nullable = false)
    private long elapsedMs;

    @Column(name = "success", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean success;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "started_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime startedAt;

    @Column(name = "finished_at", columnDefinition = "DATETIME(6)")
    private LocalDateTime finishedAt;

    private CollectLog(
            CollectApiType apiType,
            String zcode,
            Integer periodMinutes,
            int fetchedCount,
            int savedCount,
            long elapsedMs,
            boolean success,
            String errorMessage,
            LocalDateTime startedAt,
            LocalDateTime finishedAt
    ) {
        this.apiType = apiType;
        this.zcode = zcode;
        this.periodMinutes = periodMinutes;
        this.fetchedCount = fetchedCount;
        this.savedCount = savedCount;
        this.elapsedMs = elapsedMs;
        this.success = success;
        this.errorMessage = truncateErrorMessage(errorMessage);
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    public static CollectLog success(
            CollectApiType apiType,
            String zcode,
            Integer periodMinutes,
            int fetchedCount,
            int savedCount,
            long elapsedMs,
            LocalDateTime startedAt,
            LocalDateTime finishedAt
    ) {
        return new CollectLog(
                apiType,
                zcode,
                periodMinutes,
                fetchedCount,
                savedCount,
                elapsedMs,
                true,
                null,
                startedAt,
                finishedAt
        );
    }

    public static CollectLog failure(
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
        return new CollectLog(
                apiType,
                zcode,
                periodMinutes,
                fetchedCount,
                savedCount,
                elapsedMs,
                false,
                errorMessage,
                startedAt,
                finishedAt
        );
    }

    private static String truncateErrorMessage(String errorMessage) {
        if (errorMessage == null) {
            return null;
        }
        if (errorMessage.length() <= MAX_ERROR_MESSAGE_LENGTH) {
            return errorMessage;
        }
        return errorMessage.substring(0, MAX_ERROR_MESSAGE_LENGTH);
    }
}
