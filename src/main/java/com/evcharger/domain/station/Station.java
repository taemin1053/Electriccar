package com.evcharger.domain.station;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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
import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
        name = "station",
        uniqueConstraints = @UniqueConstraint(name = "uk_station_stat_id", columnNames = "stat_id")
)
public class Station {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stat_id", nullable = false, length = 20)
    private String statId;

    @Column(name = "busi_id", length = 10)
    private String busiId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "address", length = 255)
    private String address;

    @Column(name = "lat", precision = 10, scale = 7)
    private BigDecimal lat;

    @Column(name = "lng", precision = 10, scale = 7)
    private BigDecimal lng;

    @Column(name = "zcode", length = 2)
    private String zcode;

    @Column(name = "zscode", length = 5)
    private String zscode;

    @Column(name = "kind", length = 10)
    private String kind;

    @Column(name = "kind_detail", length = 10)
    private String kindDetail;

    @Column(name = "use_time", length = 100)
    private String useTime;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "parking_free", length = 1, columnDefinition = "CHAR(1)")
    private String parkingFree;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false, columnDefinition = "DATETIME(6)")
    private LocalDateTime updatedAt;

    private Station(
            String statId,
            String busiId,
            String name,
            String address,
            BigDecimal lat,
            BigDecimal lng,
            String zcode,
            String zscode,
            String kind,
            String kindDetail,
            String useTime,
            String parkingFree
    ) {
        this.statId = statId;
        this.busiId = busiId;
        this.name = name;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.zcode = zcode;
        this.zscode = zscode;
        this.kind = kind;
        this.kindDetail = kindDetail;
        this.useTime = useTime;
        this.parkingFree = normalizeParkingFree(parkingFree);
    }

    public static Station create(
            String statId,
            String busiId,
            String name,
            String address,
            BigDecimal lat,
            BigDecimal lng,
            String zcode,
            String zscode,
            String kind,
            String kindDetail,
            String useTime,
            String parkingFree
    ) {
        return new Station(
                statId,
                busiId,
                name,
                address,
                lat,
                lng,
                zcode,
                zscode,
                kind,
                kindDetail,
                useTime,
                parkingFree
        );
    }

    public void updateInfo(
            String busiId,
            String name,
            String address,
            BigDecimal lat,
            BigDecimal lng,
            String zcode,
            String zscode,
            String kind,
            String kindDetail,
            String useTime,
            String parkingFree
    ) {
        this.busiId = busiId;
        this.name = name;
        this.address = address;
        this.lat = lat;
        this.lng = lng;
        this.zcode = zcode;
        this.zscode = zscode;
        this.kind = kind;
        this.kindDetail = kindDetail;
        this.useTime = useTime;
        this.parkingFree = normalizeParkingFree(parkingFree);
    }

    private static String normalizeParkingFree(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().substring(0, 1);
    }
}
