-- 전기차 빈 충전기 알림 서비스 - MySQL 8.4 스키마 초안
-- JPA ddl-auto: validate 기준으로 이 파일이 테이블의 단일 진실 원천(SSOT)입니다.
-- 실제 API 응답 XML(getChargerStatus, getChargerInfo) 검증 완료: 2026-12-28
-- 상태 코드·타입 코드 뜻은 OpenAPI활용가이드_v1.25.docx 원문과 최종 대조하세요.

SET NAMES utf8mb4;
SET time_zone = '+09:00';

-- 1. 충전소
CREATE TABLE IF NOT EXISTS station (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    stat_id         VARCHAR(20)     NOT NULL COMMENT '충전소ID (API: statId)',
    busi_id         VARCHAR(10)     NULL     COMMENT '기관아이디/운영사 (API: busiId)',
    stat_nm         VARCHAR(150)    NOT NULL COMMENT '충전소명 (getChargerInfo: statNm)',
    addr            VARCHAR(255)    NULL     COMMENT '주소 (getChargerInfo: addr)',
    lat             DECIMAL(10, 7)  NULL     COMMENT '위도 (getChargerInfo: lat)',
    lng             DECIMAL(10, 7)  NULL     COMMENT '경도 (getChargerInfo: lng)',
    zcode           VARCHAR(2)      NULL     COMMENT '시도 코드 (경기도: 41)',
    zscode          VARCHAR(5)      NULL     COMMENT '시군구 코드 (안산: 41270, 상록: 41271, 단원: 41273)',
    kind            VARCHAR(10)     NULL     COMMENT '충전소 구분 코드 (getChargerInfo: kind)',
    kind_detail     VARCHAR(10)     NULL     COMMENT '충전소 구분 상세 코드 (getChargerInfo: kindDetail)',
    use_time        VARCHAR(100)    NULL     COMMENT '이용 가능 시간 (getChargerInfo: useTime)',
    parking_free    CHAR(1)         NULL     COMMENT '무료주차 여부 Y/N (getChargerInfo: parkingFree)',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_station_stat_id (stat_id),
    KEY idx_station_location (lat, lng),
    KEY idx_station_zcode_zscode (zcode, zscode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='전기차 충전소';

-- 2. 충전기 (현재 상태 보관 -> 가까운 빈 충전기 조회 시 이력 테이블 미스캔)
CREATE TABLE IF NOT EXISTS charger (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    station_id          BIGINT          NOT NULL COMMENT '충전소 FK',
    stat_id             VARCHAR(20)     NOT NULL COMMENT '충전소ID (API: statId)',
    chger_id            VARCHAR(10)     NOT NULL COMMENT '충전기ID (충전소 내 유일, API: chgerId)',
    chger_type          VARCHAR(2)      NULL     COMMENT '충전기 타입 코드 (01~11, 급속 판별은 output kW 우선)',
    output_kw           DECIMAL(6, 2)   NULL     COMMENT '충전 용량 kW (getChargerInfo: output)',
    method              VARCHAR(20)     NULL     COMMENT '충전 방식 단독/동시 (getChargerInfo: method)',
    stat                TINYINT         NOT NULL DEFAULT 0 COMMENT '상태 코드 (0:알수없음, 1:통신이상, 2:충전대기, 3:충전중, 4:운영중지, 5:점검중, 6:예약중, 9:상태미확인)',
    stat_upd_dt         DATETIME        NULL     COMMENT '최근 상태 갱신 일시 (API: statUpdDt, yyyyMMddHHmmss)',
    last_tsdt           DATETIME        NULL     COMMENT '마지막 충전 시작 시각 (API: lastTsdt)',
    last_tedt           DATETIME        NULL     COMMENT '마지막 충전 종료 시각 (API: lastTedt)',
    now_tsdt            DATETIME        NULL     COMMENT '현재 충전 시작 시각 (API: nowTsdt)',
    comm_error_since    DATETIME        NULL     COMMENT '통신이상(stat=1) 최초 진입 시각 (48시간 지속 시 고장 의심 판정)',
    fault_suspected     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '고장 의심 여부 (stat 4·5 즉시, stat 1은 48시간 이상)',
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_charger_stat_chger (stat_id, chger_id),
    KEY idx_charger_station_stat (station_id, stat),
    KEY idx_charger_stat_output (stat, output_kw),
    CONSTRAINT fk_charger_station FOREIGN KEY (station_id) REFERENCES station (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='충전기 및 최신 상태';

-- 3. 충전기 상태 이력 (중복 수집 방지 + 3 -> 2 전환 즉시 조회)
CREATE TABLE IF NOT EXISTS charger_status_history (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    charger_id      BIGINT      NOT NULL COMMENT '충전기 FK',
    prev_stat       TINYINT     NULL     COMMENT '변경 직전 상태 코드',
    stat            TINYINT     NOT NULL COMMENT '변경 후 상태 코드',
    stat_upd_dt     DATETIME    NOT NULL COMMENT '상태 갱신 일시 (API: statUpdDt)',
    now_tsdt        DATETIME    NULL     COMMENT '현재 충전 시작 시각 (API: nowTsdt)',
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_history_charger_upd (charger_id, stat_upd_dt),
    KEY idx_history_transition (stat, prev_stat, stat_upd_dt),
    CONSTRAINT fk_history_charger FOREIGN KEY (charger_id) REFERENCES charger (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='충전기 상태 변경 이력';

-- 4. 사용자 (이메일/비밀번호 JWT + 소셜 로그인 KAKAO/GOOGLE 겸용)
CREATE TABLE IF NOT EXISTS `user` (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    email           VARCHAR(150)    NOT NULL COMMENT '이메일',
    password_hash   VARCHAR(255)    NULL     COMMENT '비밀번호 해시 (소셜 로그인 전용 계정은 NULL)',
    nickname        VARCHAR(60)     NOT NULL COMMENT '닉네임',
    provider        VARCHAR(20)     NOT NULL DEFAULT 'LOCAL' COMMENT '인증 제공자 (LOCAL, KAKAO, GOOGLE)',
    provider_id     VARCHAR(100)    NULL     COMMENT '소셜 제공자 고유 사용자 ID',
    role            VARCHAR(20)     NOT NULL DEFAULT 'USER' COMMENT '권한 (USER, ADMIN)',
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE' COMMENT '계정 상태 (ACTIVE, WITHDRAWN)',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_user_email (email),
    UNIQUE KEY uk_user_provider_id (provider, provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='사용자';

-- 5. 찜 (알림 구독 대상 충전기)
CREATE TABLE IF NOT EXISTS favorite (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT      NOT NULL COMMENT '사용자 FK',
    charger_id      BIGINT      NOT NULL COMMENT '충전기 FK',
    notify_enabled  TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '알림 활성화 여부',
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_favorite_user_charger (user_id, charger_id),
    KEY idx_favorite_charger_notify (charger_id, notify_enabled),
    CONSTRAINT fk_favorite_user FOREIGN KEY (user_id) REFERENCES `user` (id),
    CONSTRAINT fk_favorite_charger FOREIGN KEY (charger_id) REFERENCES charger (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='사용자 찜 충전기';

-- 6. 알림 구독/수신 설정 (웹 푸시 토큰, SSE/웹푸시 수신 여부, 방해금지 시간)
CREATE TABLE IF NOT EXISTS push_subscription (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT          NOT NULL COMMENT '사용자 FK',
    channel             VARCHAR(20)     NOT NULL COMMENT '채널 (SSE, WEB_PUSH)',
    endpoint            VARCHAR(500)    NULL     COMMENT '웹 푸시 endpoint URL (SSE는 NULL)',
    p256dh_key          VARCHAR(255)    NULL     COMMENT '웹 푸시 공개키',
    auth_key            VARCHAR(255)    NULL     COMMENT '웹 푸시 인증키',
    enabled             TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '수신 허용 여부',
    quiet_start_time    TIME            NULL     COMMENT '방해금지 시작 시각',
    quiet_end_time      TIME            NULL     COMMENT '방해금지 종료 시각',
    created_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    KEY idx_push_sub_user_channel (user_id, channel, enabled),
    CONSTRAINT fk_push_sub_user FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='알림 채널 및 수신 설정';

-- 7. 알림 이력 (중복 발송 방지)
CREATE TABLE IF NOT EXISTS notification (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT          NOT NULL COMMENT '수신 사용자 FK',
    favorite_id     BIGINT          NOT NULL COMMENT '찜 FK',
    history_id      BIGINT          NOT NULL COMMENT '충전기 상태 이력 FK',
    channel         VARCHAR(20)     NOT NULL COMMENT '발송 채널 (SSE, WEB_PUSH)',
    send_status     VARCHAR(20)     NOT NULL DEFAULT 'PENDING' COMMENT '발송 상태 (PENDING, SENT, FAILED, SKIPPED)',
    sent_at         DATETIME(6)     NULL     COMMENT '실제 발송 완료 시각',
    fail_reason     VARCHAR(255)    NULL     COMMENT '실패 사유',
    created_at      DATETIME(6)     NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_notification_dedup (favorite_id, history_id, channel),
    KEY idx_notification_user_created (user_id, created_at),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES `user` (id),
    CONSTRAINT fk_notification_favorite FOREIGN KEY (favorite_id) REFERENCES favorite (id),
    CONSTRAINT fk_notification_history FOREIGN KEY (history_id) REFERENCES charger_status_history (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='알림 발송 이력';
