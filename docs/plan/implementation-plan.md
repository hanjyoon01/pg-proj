# 구현 계획 — 결제 처리 시스템

작성: 2026-12-03
근거: `docs/intent/payment-portfolio.md`, `docs/spec/01~03`
동작 규칙(상태, 에러 코드, 분개, 트랜잭션, 멱등성, 웹훅)은 spec이 기준이며 이 문서는 만드는 순서와 구성을 정한다. 충돌하면 spec을 따른다.

## 1. 확정된 구성 (사용자 확인)

| 항목 | 결정 |
|---|---|
| 언어·빌드 | Java 21, Gradle 9.9.3(wrapper), Spring Boot 4.1.3 (0단계에서 고정) |
| DB 접근 | **MyBatis**(`mybatis-spring-boot-starter` 4.1.0), SQL은 XML 매퍼에 둔다. PostgreSQL 17 |
| 모의 PG | 같은 저장소의 Gradle 멀티 모듈, **별도 프로세스** |
| 마감 | 고정 마감 없음. 단계 순서대로 진행한다 |

아래 2~3절의 세부 구성(모듈 배치, 스키마, 초기값)은 이 계획의 제안이며 구현 중 바꿀 수 있다.

## 2. 구성

```
pg-proj/
├─ settings.gradle
├─ compose.yaml          PostgreSQL 1개, DB 2개 (payment, mockpg)
├─ payment-server/       :8080
├─ mock-pg/              :8081
├─ load-test/            k6 스크립트
└─ docs/
```

- 두 모듈은 코드를 공유하지 않는다. 계약은 HTTP와 `02` 문서뿐이다. 실제 PG로 교체할 수 있다는 설명이 유지된다.
- 스키마 관리: Flyway.
- `payment-server` 패키지: `payment`(도메인, 상태 전이), `ledger`, `idempotency`, `gateway`(`PaymentGateway` 인터페이스 + 모의 PG 어댑터), `webhook`, `recovery`(복구·검증 잡).
- 통합 테스트: `payment-server`는 테스트 JVM에서 띄우고(장애 주입 훅 사용), `mock-pg`는 빌드한 jar를 별도 프로세스로 실행한다. PostgreSQL은 Testcontainers.

### 결제 서버 스키마 초안

| 테이블 | 핵심 컬럼·제약 | 단계 |
|---|---|---|
| `payment` | `order_id` UNIQUE, `payment_key` UNIQUE(null 허용), `status`, `total_amount`, `cancelled_amount`, `reserved_cancel_amount` (0 이상, 합계 ≤ total CHECK) | 2 |
| `payment_request` | `type`(CONFIRM/CANCEL), `status`(PENDING/SUCCEEDED/FAILED/UNKNOWN), `pg_idempotency_key`, `amount`. 부분 유니크: `(payment_id) WHERE type='CONFIRM' AND status IN ('PENDING','UNKNOWN','SUCCEEDED')` | 2 |
| `idempotency_key` | UNIQUE(`api_key`, `method`, `path`, `idem_key`), `request_hash`, `status`, 저장된 응답, `payment_request_id`, `locked_at`, `expires_at` | 2 |
| `journal_entry` | UNIQUE(`payment_id`, `transaction_key`) | 2 |
| `journal_line` | `account`, `side`, `amount` > 0 | 2 |
| `audit_log` | 금액 불일치 시도 등 | 2 |
| `webhook_inbox` | UNIQUE(`payment_key`, `status`, `last_transaction_key`), `process_status`, `retry_count` | 5 |

- 분개의 차변 합 = 대변 합은 커밋 시점에 검사하는 지연 제약 트리거로 막는다. 분개 테이블의 UPDATE·DELETE도 트리거로 막는다.
- `webhook_inbox`의 `last_transaction_key`가 null이면 일반 유니크 제약은 중복을 허용한다. `NULLS NOT DISTINCT`(PostgreSQL 15 이상)를 쓴다.

### MyBatis에서 지킬 것

- 조건부 UPDATE 매퍼는 `int`(영향 행 수)를 반환하고, 호출부는 0인 경우를 반드시 처리한다.
- tx1과 tx2는 서로 다른 트랜잭션 메서드로 두고, PG 호출은 트랜잭션 밖에서 한다. 같은 클래스 내부 호출로 `@Transactional`이 빠지지 않게 클래스를 나누거나 `TransactionTemplate`을 쓴다.
- 파라미터는 `#{}`만 사용한다.

## 3. 단계

각 단계는 새 세션에서 시작하고, "완료 조건"을 통과하면 커밋한다.

### 0단계 — 골격

- Gradle wrapper, 멀티 모듈, `compose.yaml`, Flyway, MyBatis 설정
- Spring Boot와 `mybatis-spring-boot-starter`의 호환 버전을 확인해 고정
- Testcontainers 연결, GitHub Actions에서 테스트 실행
- **완료 조건:** 두 애플리케이션이 로컬에서 뜨고, 실제 PostgreSQL에 연결하는 테스트가 통과

### 1단계 — 모의 PG 최소판

- Basic 인증, 테스트 전용 인증 엔드포인트(`paymentKey` 발급, `IN_PROGRESS`)
- 승인, 조회(`paymentKey`, `orderId`)
- `Idempotency-Key` 처리 (`02`의 5절, 7-0절)
- 금액 대조, 승인 만료(10분, 설정값), 카드 거절 재현 수단
- **완료 조건:** 응답 필드, 에러 코드, 멱등성 동작에 대한 계약 테스트 통과

### 2단계 — 결제 생성·승인·원장

- 상태 전이 도메인, `PaymentGateway` 인터페이스와 어댑터
- 결제 생성, 승인(tx1 → PG 호출 → tx2), 조회 API
- 자체 멱등키 (`03`의 4-6절)
- 승인 분개, 금액 불일치 감사 로그
- 공통 불변식 검사기 (이후 모든 시나리오 테스트 끝에 실행)
- 이 단계에서 타임아웃·응답 유실은 요청을 `UNKNOWN`으로 남기는 것까지 한다. 재시도와 복구는 4단계
- **완료 조건:** S3, S4, S5, S6, S7

### 3단계 — 취소·부분 취소

- 모의 PG: 취소 API, `cancels` 누적, 취소 에러 코드
- 결제 서버: 취소 금액 예약(`03`의 4-5절), 역분개, 예약 확정·해제
- **완료 조건:** S1, S2

### 4단계 — 장애 주입과 복구

- 모의 PG: 장애 주입 제어 API (지연, 처리 후 응답 유실, 처리 전 오류)
- 결제 서버: 타임아웃 5초, 같은 PG 멱등키 재시도 2회, `UNKNOWN` 응답
- 복구 잡: 오래된 `PENDING` 재시도, `UNKNOWN`은 PG 조회로 확정
- 장애 주입 훅 (tx1 뒤, tx2 앞)
- 30초 지난 `IN_PROGRESS` 멱등키 처리
- 복구 잡과 클라이언트 재호출이 동시에 같은 요청을 확정해도 한 번만 반영되는지 테스트
- **완료 조건:** S8, S9, S10, S11

### 5단계 — 웹훅·만료·검증 잡

- 모의 PG: 웹훅 발송, HMAC 서명, 재전송(간격은 설정으로 단축), 중복·순서 뒤바뀜 주입
- 결제 서버: 서명 검증, inbox, 비동기 워커(PG 조회 후 반영)
- `READY`·`IN_PROGRESS` 만료 처리. `PENDING`/`UNKNOWN` 승인 요청이 있는 결제는 PG 조회 없이 만료시키지 않는다
- 주기 검증 잡(PG 조회와 대조), 만료 멱등키 정리 배치
- **완료 조건:** S12, 서명 실패 400, 불일치를 만들어 넣었을 때 검증 잡이 검출

### 6단계 — 부하 테스트와 공개 준비

- k6 설치, L1·L2·L3 스크립트, 종료 후 불변식 검사
- 동시 요청 수와 목표 수치는 측정 후 결정
- 결과 문서(시나리오별 통과 여부, k6 요약, 장애 주입 훅의 한계)
- README(구조, 설계 결정과 이유, 실행 방법), 면접 시연 스크립트
- **완료 조건:** 깨끗한 클론에서 README대로 실행해 시연 가능

## 4. 구현 때 쓸 초기값 (제안, 모두 설정값)

| 항목 | 초기값 | 단계 |
|---|---|---|
| PG 타임아웃 / 재시도 | 5초 / 2회 (spec) | 4 |
| 재시도 백오프 | 0.5초, 1초 | 4 |
| 복구 잡 주기 / 대상 | 10초 / 30초 이상 지난 `PENDING`·`UNKNOWN` | 4 |
| `READY` 만료 시간 | 30분 | 5 |
| inbox 재시도 | 최대 5회, 지수 백오프 | 5 |
| 검증 잡 주기 | 1분 | 5 |

## 5. 우선순위

범위를 줄여야 하면 아래 순서로 뺀다.

1. 웹훅 순서 뒤바뀜 주입 (`01`에서 선택 항목)
2. 만료 멱등키 정리 배치
3. 주기 검증 잡 (테스트의 불변식 검사는 유지)

0~4단계와 L1·L2는 완료 기준에 직접 연결되므로 빼지 않는다. 이체와 대사·정산은 계획에 넣지 않는다.

## 6. 시작 전 준비 (2026-12-03 확인)

| 도구 | 상태 | 필요한 조치 |
|---|---|---|
| JDK 21 | 설치됨 (21.0.12.1) | 없음 |
| Docker | 설치됨(29.9.1), 데몬 꺼짐 | Docker Desktop 실행 |
| Gradle | PATH에 없음 | 0단계에서 wrapper 생성 (Spring Initializr 또는 IDE) |
| k6 | 없음 | 6단계 전에 설치 |
