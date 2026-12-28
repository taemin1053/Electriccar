-- 전기차 빈 충전기 알림 서비스 - MySQL 8.4 스키마
-- 기준: 프로젝트 기획서 PDF(2026.12.28) + 소셜 로그인(카카오·구글) + 통신이상 48시간 고장 의심 기준
-- 실제 API 응답 XML(getChargerStatus, getChargerInfo) 필드 검증 완료: 2026-12-28
-- JPA ddl-auto: validate 기준으로 이 파일이 테이블의 단일 진실 원천(SSOT)입니다.

SET NAMES utf8mb4;
SET time_zone = '+09:00';

-- 1. 충전소 (1주차)
CREATE TABLE IF NOT EXISTS station (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    stat_id         VARCHAR(20)     NOT NULL COMMENT '충전소ID (API: statId)',
    busi_id         VARCHAR(10)     NULL     COMMENT '기관아이디/운영사 (API: busiId)',
    name            VARCHAR(150)    NOT NULL COMMENT '충전소명 (API: statNm)',
    address         VARCHAR(255)    NULL     COMMENT '주소 (API: addr)',
    lat             DECIMAL(10, 7)  NULL     COMMENT '위도 (API: lat)',
    lng             DECIMAL(10, 7)  NULL     COMMENT '경도 (API: lng)',
    zcode           VARCHAR(2)      NULL     COMMENT '시도 코드 (경기도: 41)',
    zscode          VARCHAR(5)      NULL     COMMENT '시군구 코드 (안산: 41270, 상록: 41271, 단원: 41273)',
    kind            VARCHAR(10)     NULL     COMMENT '충전소 구분 코드 (API: kind)',
    kind_detail     VARCHAR(10)     NULL     COMMENT '충전소 구분 상세 코드 (API: kindDetail)',
    use_time        VARCHAR(100)    NULL     COMMENT '이용 가능 시간 (API: useTime)',
    parking_free    CHAR(1)         NULL     COMMENT '무료주차 여부 Y/N (API: parkingFree)',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_station_stat_id (stat_id),
    KEY idx_station_location (lat, lng),
    KEY idx_station_zcode_zscode (zcode, zscode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='전기차 충전소';

-- 2. 충전기 및 최신 상태 (1주차)
-- 가까운 빈 충전기 조회 시 대용량 이력 테이블을 스캔하지 않도록 현재 상태를 함께 보관
CREATE TABLE IF NOT EXISTS charger (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    station_id          BIGINT          NOT NULL COMMENT '충전소 FK',
    stat_id             VARCHAR(20)     NOT NULL COMMENT '충전소ID (API: statId)',
    chger_id            VARCHAR(10)     NOT NULL COMMENT '충전기ID (충전소 내 유일, API: chgerId)',
    chger_type          VARCHAR(2)      NULL     COMMENT '충전기 타입 코드 (01~11, 급속 판별은 output_kw 우선)',
    output_kw           DECIMAL(6, 2)   NULL     COMMENT '충전 용량 kW (API: output)',
    method              VARCHAR(20)     NULL     COMMENT '충전 방식 단독/동시 (API: method)',
    current_stat        TINYINT         NOT NULL DEFAULT 0 COMMENT '현재 상태 코드 (0:알수없음, 1:통신이상, 2:충전대기, 3:충전중, 4:운영중지, 5:점검중, 6:예약중, 9:상태미확인)',
    stat_upd_dt         DATETIME        NULL     COMMENT '최근 상태 갱신 일시 (API: statUpdDt, yyyyMMddHHmmss)',
    last_tsdt           DATETIME        NULL     COMMENT '마지막 충전 시작 시각 (API: lastTsdt)',
    last_tedt           DATETIME        NULL     COMMENT '마지막 충전 종료 시각 (API: lastTedt)',
    now_tsdt            DATETIME        NULL     COMMENT '현재 충전 시작 시각 (API: nowTsdt)',
    comm_error_since    DATETIME        NULL     COMMENT '통신이상(stat=1) 최초 진입 시각 (48시간 이상 지속 시 고장 의심)',
    fault_suspected     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '고장 의심 여부 (stat 4·5 즉시, stat 1은 48시간 이상, 사용자 고장 신고 반영)',
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_charger_stat_chger (stat_id, chger_id),
    KEY idx_charger_station_stat (station_id, current_stat),
    KEY idx_charger_stat_output (current_stat, output_kw),
    CONSTRAINT fk_charger_station FOREIGN KEY (station_id) REFERENCES station (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='충전기 및 최신 상태';

-- 3. 충전기 상태 이력 (1주차, 30일 보관 후 삭제)
CREATE TABLE IF NOT EXISTS charger_status_history (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    charger_id      BIGINT      NOT NULL COMMENT '충전기 FK',
    prev_stat       TINYINT     NULL     COMMENT '변경 직전 상태 코드',
    stat            TINYINT     NOT NULL COMMENT '변경 후 상태 코드',
    stat_upd_dt     DATETIME    NOT NULL COMMENT '상태 갱신 일시 (API: statUpdDt)',
    now_tsdt        DATETIME    NULL     COMMENT '현재 충전 시작 시각 (API: nowTsdt)',
    collected_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '수집 시각',
    UNIQUE KEY uk_history_charger_upd (charger_id, stat_upd_dt),
    KEY idx_history_charger_time (charger_id, stat_upd_dt),
    KEY idx_history_transition (stat, prev_stat, stat_upd_dt),
    CONSTRAINT fk_history_charger FOREIGN KEY (charger_id) REFERENCES charger (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='충전기 상태 변경 이력';

-- 4. 수집 로그 (1주차, 수집 실패/누락 시간대 재처리 및 수집 멈춤 경보용)
CREATE TABLE IF NOT EXISTS collect_log (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    api_type        VARCHAR(20)     NOT NULL COMMENT '수집 API (STATUS, INFO)',
    zcode           VARCHAR(2)      NULL     COMMENT '요청 시도 코드 (경기도: 41)',
    period_minutes  INT             NULL     COMMENT '조회 범위(분) - getChargerStatus 전용',
    fetched_count   INT             NOT NULL DEFAULT 0 COMMENT '수신 건수',
    saved_count     INT             NOT NULL DEFAULT 0 COMMENT '신규 저장 건수 (중복 제외)',
    elapsed_ms      BIGINT          NOT NULL DEFAULT 0 COMMENT '소요 시간(ms)',
    success         TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '성공 여부',
    error_message   VARCHAR(500)    NULL     COMMENT '실패 시 오류 메시지',
    started_at      DATETIME(6)     NOT NULL COMMENT '수집 시작 시각',
    finished_at     DATETIME(6)     NULL     COMMENT '수집 종료 시각',
    KEY idx_collect_log_api_started (api_type, started_at),
    KEY idx_collect_log_success_started (success, started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='공공데이터 API 수집 로그';

-- 5. 사용자 (2주차, 일반 이메일/비밀번호 JWT + 소셜 로그인 KAKAO/GOOGLE)
CREATE TABLE IF NOT EXISTS users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    email           VARCHAR(150)    NOT NULL COMMENT '이메일 (알림 수신 주소)',
    password_hash   VARCHAR(255)    NULL     COMMENT '비밀번호 해시 (소셜 로그인 전용 계정은 NULL)',
    nickname        VARCHAR(60)     NOT NULL COMMENT '닉네임',
    provider        VARCHAR(20)     NOT NULL DEFAULT 'LOCAL' COMMENT '인증 제공자 (LOCAL, KAKAO, GOOGLE)',
    provider_id     VARCHAR(100)    NULL     COMMENT '소셜 제공자 고유 사용자 ID',
    role            VARCHAR(20)     NOT NULL DEFAULT 'USER' COMMENT '권한 (USER, ADMIN)',
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '계정 상태 (ACTIVE, WITHDRAWN)',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_users_email (email),
    UNIQUE KEY uk_users_provider_id (provider, provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='사용자';

-- 6. 충전소 찜 및 알림 조건 (2~3주차)
CREATE TABLE IF NOT EXISTS favorite_station (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT      NOT NULL COMMENT '사용자 FK',
    station_id      BIGINT      NOT NULL COMMENT '충전소 FK',
    fast_only       TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '급속 충전기만 알림 여부',
    notify_from     TIME        NULL     COMMENT '알림 허용 시작 시각 (NULL이면 제한 없음)',
    notify_to       TIME        NULL     COMMENT '알림 허용 종료 시각 (NULL이면 제한 없음)',
    cooldown_min    INT         NOT NULL DEFAULT 30 COMMENT '재알림 금지 시간(분)',
    enabled         TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '알림 활성화 여부',
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_favorite_user_station (user_id, station_id),
    KEY idx_favorite_station_enabled (station_id, enabled),
    CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_favorite_station FOREIGN KEY (station_id) REFERENCES station (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='충전소 찜 및 알림 조건';

-- 7. 사용자 고장 신고 (3주차)
CREATE TABLE IF NOT EXISTS fault_report (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT          NOT NULL COMMENT '신고 사용자 FK',
    charger_id      BIGINT          NOT NULL COMMENT '충전기 FK',
    reason          VARCHAR(300)    NOT NULL COMMENT '고장 신고 사유',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_fault_report_charger_created (charger_id, created_at),
    KEY idx_fault_report_user_created (user_id, created_at),
    CONSTRAINT fk_fault_report_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_fault_report_charger FOREIGN KEY (charger_id) REFERENCES charger (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='사용자 충전기 고장 신고';

-- 8. 알림 이력 겸 발송 큐 (4주차, 이메일 단일화 + 재시도 + 중복 발송 방지)
CREATE TABLE IF NOT EXISTS notification (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT          NOT NULL COMMENT '수신 사용자 FK',
    favorite_id     BIGINT          NOT NULL COMMENT '찜 FK',
    history_id      BIGINT          NOT NULL COMMENT '충전기 상태 이력 FK',
    channel         VARCHAR(20)     NOT NULL DEFAULT 'EMAIL' COMMENT '발송 채널 (EMAIL)',
    status          VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '발송 상태 (PENDING, SENT, FAILED, SKIPPED)',
    retry_count     INT             NOT NULL DEFAULT 0 COMMENT '재시도 횟수',
    sent_at         DATETIME(6)     NULL     COMMENT '실제 발송 완료 시각',
    fail_reason     VARCHAR(255)    NULL     COMMENT '실패 사유',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_notification_dedup (favorite_id, history_id, channel),
    KEY idx_notification_status_retry (status, retry_count),
    KEY idx_notification_user_created (user_id, created_at),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notification_favorite FOREIGN KEY (favorite_id) REFERENCES favorite_station (id),
    CONSTRAINT fk_notification_history FOREIGN KEY (history_id) REFERENCES charger_status_history (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='알림 이력 및 이메일 발송 큐';

-- 9. 충전소 시간대·요일별 혼잡도 요약 (5주차, 새벽 집계 배치)
CREATE TABLE IF NOT EXISTS congestion_summary (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    station_id      BIGINT          NOT NULL COMMENT '충전소 FK',
    day_of_week     TINYINT         NOT NULL COMMENT '요일 (1:월 ~ 7:일)',
    hour_of_day     TINYINT         NOT NULL COMMENT '시간대 (0 ~ 23)',
    avg_busy_rate   DECIMAL(5, 2)   NOT NULL COMMENT '평균 사용률 (0.00 ~ 100.00%)',
    sample_count    INT             NOT NULL DEFAULT 0 COMMENT '집계 표본 수',
    calculated_at   DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '최근 집계 시각',
    UNIQUE KEY uk_congestion_station_dow_hour (station_id, day_of_week, hour_of_day),
    CONSTRAINT fk_congestion_station FOREIGN KEY (station_id) REFERENCES station (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='충전소 시간대·요일별 혼잡도 요약';
