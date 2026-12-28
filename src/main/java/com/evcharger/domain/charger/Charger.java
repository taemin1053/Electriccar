package com.evcharger.domain.charger;

import com.evcharger.domain.station.Station;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "charger",
        uniqueConstraints = @UniqueConstraint(name = "uk_charger_stat_chger", columnNames = {"stat_id", "chger_id"})
)
public class Charger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false, foreignKey = @ForeignKey(name = "fk_charger_station"))
    private Station station;

    @Column(name = "stat_id", nullable = false, length = 20)
    private String statId;

    @Column(name = "chger_id", nullable = false, length = 10)
    private String chgerId;

    @Column(name = "chger_type", length = 2)
    private String chgerType;

    @Column(name = "output_kw", precision = 6, scale = 2)
    private BigDecimal outputKw;

    @Column(name = "method", length = 20)
    private String method;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "current_stat", nullable = false, columnDefinition = "TINYINT")
    private Integer currentStat = ChargerStatus.UNKNOWN.getCode();

    @Column(name = "stat_upd_dt", columnDefinition = "DATETIME")
    private LocalDateTime statUpdDt;

    @Column(name = "last_tsdt", columnDefinition = "DATETIME")
    private LocalDateTime lastTsdt;

    @Column(name = "last_tedt", columnDefinition = "DATETIME")
    private LocalDateTime lastTedt;

    @Column(name = "now_tsdt", columnDefinition = "DATETIME")
    private LocalDateTime nowTsdt;

    @Column(name = "comm_error_since", columnDefinition = "DATETIME")
    private LocalDateTime commErrorSince;

    @Column(name = "fault_suspected", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean faultSuspected = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime updatedAt;

    private Charger(
            Station station,
            String statId,
            String chgerId,
            String chgerType,
            BigDecimal outputKw,
            String method
    ) {
        this.station = station;
        this.statId = statId;
        this.chgerId = chgerId;
        this.chgerType = chgerType;
        this.outputKw = outputKw;
        this.method = method;
        this.currentStat = ChargerStatus.UNKNOWN.getCode();
        this.faultSuspected = false;
    }

    public static Charger create(
            Station station,
            String statId,
            String chgerId,
            String chgerType,
            BigDecimal outputKw,
            String method
    ) {
        return new Charger(station, statId, chgerId, chgerType, outputKw, method);
    }

    public void updateSpec(String chgerType, BigDecimal outputKw, String method) {
        this.chgerType = chgerType;
        this.outputKw = outputKw;
        this.method = method;
    }

    public void applyStatus(
            int stat,
            LocalDateTime statUpdDt,
            LocalDateTime lastTsdt,
            LocalDateTime lastTedt,
            LocalDateTime nowTsdt,
            long commErrorThresholdHours
    ) {
        applyStatus(stat, statUpdDt, lastTsdt, lastTedt, nowTsdt, commErrorThresholdHours, LocalDateTime.now());
    }

    public void applyStatus(
            int stat,
            LocalDateTime statUpdDt,
            LocalDateTime lastTsdt,
            LocalDateTime lastTedt,
            LocalDateTime nowTsdt,
            long commErrorThresholdHours,
            LocalDateTime evaluatedAt
    ) {
        this.currentStat = stat;
        this.statUpdDt = statUpdDt;
        this.lastTsdt = lastTsdt;
        this.lastTedt = lastTedt;
        this.nowTsdt = nowTsdt;

        ChargerStatus status = ChargerStatus.fromCode(stat);
        LocalDateTime now = (evaluatedAt != null) ? evaluatedAt : LocalDateTime.now();

        if (status.isImmediateFault()) {
            this.faultSuspected = true;
            this.commErrorSince = null;
            return;
        }

        if (status.isCommError()) {
            if (this.commErrorSince == null) {

                this.commErrorSince = (statUpdDt != null && !statUpdDt.isAfter(now)) ? statUpdDt : now;
            }
            Duration elapsed = Duration.between(this.commErrorSince, now);
            this.faultSuspected = elapsed.compareTo(Duration.ofHours(commErrorThresholdHours)) >= 0;
            return;
        }

        this.commErrorSince = null;
        this.faultSuspected = false;
    }
}
