package com.evcharger.domain.charger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "charger_status_history",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_history_charger_upd",
                columnNames = {"charger_id", "stat_upd_dt"}
        )
)
public class ChargerStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "charger_id", nullable = false, foreignKey = @ForeignKey(name = "fk_history_charger"))
    private Charger charger;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "prev_stat", columnDefinition = "TINYINT")
    private Integer prevStat;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "stat", nullable = false, columnDefinition = "TINYINT")
    private Integer stat;

    @Column(name = "stat_upd_dt", nullable = false, columnDefinition = "DATETIME")
    private LocalDateTime statUpdDt;

    @Column(name = "now_tsdt", columnDefinition = "DATETIME")
    private LocalDateTime nowTsdt;

    @CreationTimestamp
    @Column(name = "collected_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime collectedAt;

    private ChargerStatusHistory(
            Charger charger,
            Integer prevStat,
            int stat,
            LocalDateTime statUpdDt,
            LocalDateTime nowTsdt
    ) {
        this.charger = charger;
        this.prevStat = prevStat;
        this.stat = stat;
        this.statUpdDt = statUpdDt;
        this.nowTsdt = nowTsdt;
    }

    public static ChargerStatusHistory of(
            Charger charger,
            Integer prevStat,
            int stat,
            LocalDateTime statUpdDt,
            LocalDateTime nowTsdt
    ) {
        return new ChargerStatusHistory(charger, prevStat, stat, statUpdDt, nowTsdt);
    }

    @PrePersist
    protected void onPrePersist() {
        if (this.collectedAt == null) {
            this.collectedAt = LocalDateTime.now();
        }
    }
}
