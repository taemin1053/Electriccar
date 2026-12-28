# 전기차 빈 충전기 알림 서비스 ERD

```mermaid
erDiagram
    station ||--o{ charger : "보유"
    charger ||--o{ charger_status_history : "상태 변경"
    user ||--o{ favorite : "찜"
    charger ||--o{ favorite : "구독 대상"
    user ||--o{ push_subscription : "수신 설정"
    user ||--o{ notification : "수신"
    favorite ||--o{ notification : "기반"
    charger_status_history ||--o{ notification : "트리거"

    station {
        bigint id PK
        varchar stat_id UK "충전소ID"
        varchar busi_id "기관ID"
        varchar stat_nm "충전소명 [가이드 확인]"
        varchar addr "주소 [가이드 확인]"
        decimal lat "위도 [가이드 확인]"
        decimal lng "경도 [가이드 확인]"
        varchar zcode "시도 코드 (41)"
        varchar zscode "시군구 코드"
        varchar kind "구분 코드 [가이드 확인]"
        varchar kind_detail "상세 코드 [가이드 확인]"
        varchar use_time "이용시간 [가이드 확인]"
        char parking_free "무료주차 [가이드 확인]"
    }

    charger {
        bigint id PK
        bigint station_id FK
        varchar stat_id UK "충전소ID"
        varchar chger_id UK "충전기ID"
        varchar chger_type "타입 코드 (01~11)"
        decimal output_kw "출력 kW [가이드 확인]"
        varchar method "충전방식 [가이드 확인]"
        tinyint stat "현재 상태 코드"
        datetime stat_upd_dt "상태 갱신 일시"
        datetime last_tsdt "마지막 시작 [가이드 확인]"
        datetime last_tedt "마지막 종료 [가이드 확인]"
        datetime now_tsdt "현재 시작 [가이드 확인]"
        datetime comm_error_since "통신이상 시작 시각"
        tinyint fault_suspected "고장 의심 여부"
    }

    charger_status_history {
        bigint id PK
        bigint charger_id FK
        tinyint prev_stat "이전 상태"
        tinyint stat "변경 상태"
        datetime stat_upd_dt "갱신 일시"
        datetime now_tsdt "현재 시작 [가이드 확인]"
    }

    user {
        bigint id PK
        varchar email UK "이메일"
        varchar password_hash "비밀번호 (소셜은 NULL)"
        varchar nickname "닉네임"
        varchar provider "LOCAL/KAKAO/GOOGLE"
        varchar provider_id "소셜 ID"
        varchar role "USER/ADMIN"
        varchar status "ACTIVE/WITHDRAWN"
    }

    favorite {
        bigint id PK
        bigint user_id FK
        bigint charger_id FK
        tinyint notify_enabled "알림 여부"
    }

    push_subscription {
        bigint id PK
        bigint user_id FK
        varchar channel "SSE/WEB_PUSH"
        varchar endpoint "웹푸시 endpoint"
        varchar p256dh_key "웹푸시 공개키"
        varchar auth_key "웹푸시 인증키"
        tinyint enabled "수신 허용"
        time quiet_start_time "방해금지 시작"
        time quiet_end_time "방해금지 종료"
    }

    notification {
        bigint id PK
        bigint user_id FK
        bigint favorite_id FK
        bigint history_id FK
        varchar channel "SSE/WEB_PUSH"
        varchar send_status "PENDING/SENT/FAILED/SKIPPED"
        datetime sent_at "발송 시각"
        varchar fail_reason "실패 사유"
    }
```

## 핵심 설계 원칙

- **충전기 복합 유일 키**: `chgerId`는 충전소 내에서만 유일하므로 `(stat_id, chger_id)`를 유일 키로 두고, 타 테이블은 숫자 `id`로 참조합니다.
- **현재 상태와 이력 분리**: `charger`에 최신 상태를 함께 보관해 가까운 빈 충전기 검색 시 `charger_status_history`를 스캔하지 않습니다.
- **중복 방지**:
  - 수집 중복 방지: `charger_status_history`의 `(charger_id, stat_upd_dt)` 유일 키
  - 알림 중복 방지: `notification`의 `(favorite_id, history_id, channel)` 유일 키
- **고장 의심 기준**:
  - `stat = 4`(운영중지), `stat = 5`(점검중): 즉시 `fault_suspected = 1`
  - `stat = 1`(통신이상): `comm_error_since` 기준 **48시간(2일) 이상 지속** 시 `fault_suspected = 1`
- **인증**: 일반 로그인(이메일/비밀번호 JWT)과 소셜 로그인(`KAKAO`, `GOOGLE`)을 함께 지원합니다. Refresh Token은 Redis에 저장합니다.
