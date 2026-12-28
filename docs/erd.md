# 전기차 빈 충전기 알림 서비스 ERD

기획서 PDF(2026.12.28)의 9개 테이블 구조에 **카카오·구글 소셜 로그인**과 **통신이상 48시간 고장 의심 기준**을 반영한 ERD입니다.

```mermaid
erDiagram
    station ||--o{ charger : "보유"
    charger ||--o{ charger_status_history : "상태 변경"
    users ||--o{ favorite_station : "찜·알림 조건"
    station ||--o{ favorite_station : "구독 대상"
    users ||--o{ fault_report : "신고"
    charger ||--o{ fault_report : "신고 대상"
    users ||--o{ notification : "수신"
    favorite_station ||--o{ notification : "기반"
    charger_status_history ||--o{ notification : "트리거"
    station ||--o{ congestion_summary : "혼잡도 요약"

    station {
        bigint id PK
        varchar stat_id UK "충전소ID"
        varchar busi_id "기관ID"
        varchar name "충전소명"
        varchar address "주소"
        decimal lat "위도"
        decimal lng "경도"
        varchar zcode "시도 코드 (41)"
        varchar zscode "시군구 코드"
        varchar kind "구분 코드"
        varchar kind_detail "상세 코드"
        varchar use_time "이용시간"
        char parking_free "무료주차"
    }

    charger {
        bigint id PK
        bigint station_id FK
        varchar stat_id UK "충전소ID"
        varchar chger_id UK "충전기ID"
        varchar chger_type "타입 코드 (01~11)"
        decimal output_kw "출력 kW"
        varchar method "충전방식"
        tinyint current_stat "현재 상태 코드"
        datetime stat_upd_dt "상태 갱신 일시"
        datetime last_tsdt "마지막 시작"
        datetime last_tedt "마지막 종료"
        datetime now_tsdt "현재 시작"
        datetime comm_error_since "통신이상 시작 시각"
        tinyint fault_suspected "고장 의심 여부"
    }

    charger_status_history {
        bigint id PK
        bigint charger_id FK
        tinyint prev_stat "이전 상태"
        tinyint stat "변경 상태"
        datetime stat_upd_dt "갱신 일시"
        datetime now_tsdt "현재 시작"
        datetime collected_at "수집 시각"
    }

    collect_log {
        bigint id PK
        varchar api_type "STATUS/INFO"
        varchar zcode "시도 코드"
        int period_minutes "조회 범위(분)"
        int fetched_count "수신 건수"
        int saved_count "신규 저장 건수"
        bigint elapsed_ms "소요 시간(ms)"
        tinyint success "성공 여부"
        varchar error_message "오류 메시지"
        datetime started_at "시작 시각"
        datetime finished_at "종료 시각"
    }

    users {
        bigint id PK
        varchar email UK "이메일"
        varchar password_hash "비밀번호 (소셜은 NULL)"
        varchar nickname "닉네임"
        varchar provider "LOCAL/KAKAO/GOOGLE"
        varchar provider_id "소셜 ID"
        varchar role "USER/ADMIN"
        varchar status "ACTIVE/WITHDRAWN"
    }

    favorite_station {
        bigint id PK
        bigint user_id FK
        bigint station_id FK
        tinyint fast_only "급속만 알림"
        time notify_from "알림 시작 시각"
        time notify_to "알림 종료 시각"
        int cooldown_min "쿨다운(분)"
        tinyint enabled "알림 활성 여부"
    }

    fault_report {
        bigint id PK
        bigint user_id FK
        bigint charger_id FK
        varchar reason "신고 사유"
        datetime created_at "신고 시각"
    }

    notification {
        bigint id PK
        bigint user_id FK
        bigint favorite_id FK
        bigint history_id FK
        varchar channel "EMAIL"
        varchar status "PENDING/SENT/FAILED/SKIPPED"
        int retry_count "재시도 횟수"
        datetime sent_at "발송 완료 시각"
        varchar fail_reason "실패 사유"
    }

    congestion_summary {
        bigint id PK
        bigint station_id FK
        tinyint day_of_week "요일 (1~7)"
        tinyint hour_of_day "시간대 (0~23)"
        decimal avg_busy_rate "평균 사용률(%)"
        int sample_count "표본 수"
        datetime calculated_at "집계 시각"
    }
```

## 핵심 설계 원칙

- **충전기 복합 유일 키**: `chgerId`는 충전소 내에서만 유일하므로 `(stat_id, chger_id)`를 유일 키로 두고, 타 테이블은 숫자 `id`로 연결합니다.
- **현재 상태와 이력 분리**: `charger`에 최신 상태(`current_stat`)를 함께 보관해 가까운 빈 충전기 검색 시 `charger_status_history`를 스캔하지 않습니다.
- **중복 방지**:
  - 수집 중복 방지: `charger_status_history`의 `(charger_id, stat_upd_dt)` 유일 키
  - 알림 중복 방지: `notification`의 `(favorite_id, history_id, channel)` 유일 키
- **알림 채널 단일화**: 기획서에 따라 **이메일(`EMAIL`)** 로 단일화하고 `notification` 테이블이 재시도 큐(`retry_count`) 역할을 겸합니다.
- **고장 의심 기준**: `stat = 4`(운영중지)·`5`(점검중)는 즉시, `stat = 1`(통신이상)은 **48시간(2일) 이상 지속** 시 고장 의심 표시, 사용자 고장 신고(`fault_report`)와 함께 보여 줍니다.
- **인증**: 일반 이메일/비밀번호(JWT) + 소셜 로그인(`KAKAO`, `GOOGLE`) 겸용. Refresh Token은 Redis에 저장합니다.
