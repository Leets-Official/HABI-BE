-- HABI ERD v4 (2026-12-27) PostgreSQL 16 회의용 초안
-- nickname 최대 8자(FN-IN-03). purchase_order.status는 STEP 11 05절 기준(PENDING 등 이름은 제안값). 방문자·동의·비용 기록 추가
-- DB로 막을 수 없는 규칙은 노션 'ERD > 기능 명세 기준 · 설계 판단은 확인 필요'의 '개발에서 챙길 것' 참고

CREATE TABLE member (
  id                         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  kakao_id                   varchar(32) UNIQUE,          -- 탈퇴 시 NULL
  terms_agreed_at            timestamptz NOT NULL,
  age_confirmed_at           timestamptz NOT NULL,       -- 만 14세 이상 자기 확인(STEP 11)
  test_account               boolean NOT NULL DEFAULT false,
  profile_prompt_declined_at timestamptz,                 -- 다시 묻지 않음
  guest_link_declined_at     timestamptz,                 -- 다시 묻지 않음
  withdrawn_at               timestamptz,
  created_at                 timestamptz NOT NULL DEFAULT now(),
  CHECK (kakao_id IS NOT NULL OR withdrawn_at IS NOT NULL)
);

CREATE TABLE login_session (
  id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id  bigint NOT NULL REFERENCES member,
  token_hash varchar(64) NOT NULL UNIQUE,
  expires_at timestamptz NOT NULL
);

CREATE TABLE member_profile (
  member_id     bigint PRIMARY KEY REFERENCES member,
  nickname      varchar(8),  -- 비우면 NULL, 화면에는 '사용자'
  birth_date    date NOT NULL CHECK (birth_date >= DATE '1950-01-01'),
  calendar_type varchar(5) NOT NULL CHECK (calendar_type IN ('SOLAR','LUNAR')),
  leap_month    boolean NOT NULL DEFAULT false,
  birth_time    time,
  mbti          char(4) CHECK (mbti ~ '^[EI][NS][TF][JP]$'),
  updated_at    timestamptz NOT NULL DEFAULT now(),
  CHECK (calendar_type = 'LUNAR' OR leap_month = false)
);

CREATE TABLE challenge (
  id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id      bigint NOT NULL REFERENCES member,
  token          varchar(64) NOT NULL UNIQUE,
  nickname       varchar(8),  -- 비우면 NULL, 화면에는 '사용자'
  link_type      varchar(10) NOT NULL CHECK (link_type IN ('NORMAL','EVENT')),
  condition_hash varchar(64) NOT NULL,         -- 유효한 도전장 재사용 판단
  analysis       jsonb NOT NULL,
  expires_at     timestamptz NOT NULL,
  deleted_at     timestamptz,
  created_at     timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE challenge_match (
  id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  challenge_id        bigint NOT NULL REFERENCES challenge,
  member_id           bigint REFERENCES member,   -- 비회원은 NULL
  participant_hash    varchar(64),                -- 비회원 참여 증명
  nickname            varchar(8),  -- 비우면 NULL, 화면에는 '사용자'
  participant_outcome varchar(4) NOT NULL CHECK (participant_outcome IN ('WIN','LOSE','DRAW')),
  battle_log          jsonb NOT NULL,
  created_at          timestamptz NOT NULL DEFAULT now(),
  engine_version      varchar(20) NOT NULL,
  public_id           uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),  -- 대결 결과 주소용
  CHECK (member_id IS NOT NULL OR participant_hash IS NOT NULL),
  UNIQUE (challenge_id, participant_hash),
  UNIQUE (challenge_id, member_id)
);

CREATE TABLE team (
  id              bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id       bigint NOT NULL REFERENCES member,
  token           varchar(64) NOT NULL UNIQUE,
  link_type       varchar(10) NOT NULL CHECK (link_type IN ('NORMAL','EVENT')),
  status          varchar(20) NOT NULL DEFAULT 'RECRUITING'
                  CHECK (status IN ('RECRUITING','CLOSED','DELETED')),
  revision        int NOT NULL DEFAULT 0,      -- 명단이 바뀔 때마다 +1
  result          jsonb,
  result_revision int,                         -- 결과를 계산한 명단 버전
  request_key     varchar(64) NOT NULL,        -- 생성 요청 키(FN-COM-05 중복 생성 방지)
  expires_at      timestamptz NOT NULL,
  created_at      timestamptz NOT NULL DEFAULT now(),
  CHECK ((result IS NULL) = (result_revision IS NULL)),
  CHECK (result_revision <= revision),
  UNIQUE (member_id, request_key)
);

CREATE TABLE team_member (
  id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  team_id          bigint NOT NULL REFERENCES team,
  member_id        bigint REFERENCES member,
  public_id     uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),  -- 주소에 쓰는 값
  participant_hash varchar(64),
  nickname         varchar(8),  -- 비우면 NULL, 화면에는 '사용자'
  analysis         jsonb,                      -- 철회·삭제 시 NULL
  joined_revision  int NOT NULL,
  withdrawn_at     timestamptz,
  joined_at        timestamptz NOT NULL DEFAULT now(),
  CHECK (member_id IS NOT NULL OR participant_hash IS NOT NULL),
  CHECK (withdrawn_at IS NOT NULL OR analysis IS NOT NULL),
  UNIQUE (team_id, participant_hash),
  UNIQUE (team_id, member_id)
);

CREATE TABLE saved_result (
  id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  public_id     uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),
  member_id     bigint NOT NULL REFERENCES member,
  content_type  varchar(3) NOT NULL CHECK (content_type IN ('F01','F02','F03','F04','F06','F08')),
  result_key    varchar(64) NOT NULL,          -- 같은 결과 중복 보관 방지
  team_id       bigint REFERENCES team,        -- 팀 결과만
  team_revision int,
  blocked_at    timestamptz,                   -- 포함된 팀원이 철회
  snapshot      jsonb NOT NULL,
  rule_version  varchar(20) NOT NULL,
  created_at    timestamptz NOT NULL DEFAULT now(),
  CHECK ((team_id IS NULL) = (team_revision IS NULL)),
  UNIQUE (member_id, result_key)
);

CREATE TABLE purchase_order (
  id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  public_id        uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),
  order_no         varchar(40) NOT NULL UNIQUE,  -- PG에 넘기는 주문 번호
  member_id        bigint NOT NULL REFERENCES member,
  product_code     varchar(3) NOT NULL CHECK (product_code IN ('M01','M02','M03','M04')),
  amount           int NOT NULL CHECK (amount >= 0),  -- 이용권은 0
  status           varchar(20) NOT NULL DEFAULT 'PENDING'
                   CHECK (status IN ('PENDING','EXPIRED','PAID','HOLD','FAILED','CANCELED')),
  request_key      varchar(64) NOT NULL,
  refund_agreed_at timestamptz,
  age_agreed_at    timestamptz,                -- 이용권 주문은 NULL
  first_viewed_at  timestamptz,                -- 환불 기준
  user_retried_at  timestamptz,                -- 사용자 재시도 1회
  inquiry_used_at  timestamptz,                -- 오입력 문의 1회
  reinput_until    timestamptz,
  created_at       timestamptz NOT NULL DEFAULT now(),
  updated_at       timestamptz NOT NULL DEFAULT now(),
  UNIQUE (member_id, request_key),
  UNIQUE (id, member_id, product_code)         -- entitlement 복합 FK용
);
CREATE UNIQUE INDEX uq_order_pending ON purchase_order (member_id, product_code) WHERE status = 'PENDING';

CREATE TABLE order_input (                     -- 완료·환불·실패 때 행 삭제
  order_id           bigint PRIMARY KEY REFERENCES purchase_order,
  encrypted_input    text NOT NULL,
  analysis           jsonb NOT NULL,
  rule_version       varchar(20) NOT NULL,
  target_fingerprint varchar(64) NOT NULL,
  created_at         timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE payment (
  id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  order_id            bigint NOT NULL REFERENCES purchase_order,
  pg_tx_id            varchar(100) UNIQUE,
  amount              int NOT NULL CHECK (amount >= 0),
  status              varchar(20) NOT NULL
                      CHECK (status IN ('APPROVED','FAILED','CANCEL_REQUESTED','CANCELED','AMOUNT_MISMATCH')),
  approved_at         timestamptz,
  noticed_at          timestamptz,                -- PG 통지 시각
  cancel_requested_at timestamptz,
  cancelled_at        timestamptz,
  created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_payment_approved ON payment (order_id) WHERE status = 'APPROVED';

CREATE TABLE entitlement (
  id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  order_id     bigint NOT NULL UNIQUE,
  member_id    bigint NOT NULL,
  product_code varchar(3) NOT NULL,
  source       varchar(10) NOT NULL CHECK (source IN ('PAID','VOUCHER')),
  revoked_at   timestamptz,
  created_at   timestamptz NOT NULL DEFAULT now(),
  FOREIGN KEY (order_id, member_id, product_code) REFERENCES purchase_order (id, member_id, product_code)
);
-- M01·M02는 회원당 권리 1개 (M03·M04는 대상이 다르면 여러 개)
CREATE UNIQUE INDEX uq_entitlement_single ON entitlement (member_id, product_code)
  WHERE revoked_at IS NULL AND product_code IN ('M01','M02');

CREATE TABLE generation_job (
  id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  order_id       bigint NOT NULL REFERENCES purchase_order,  -- 재시도·재입력 시 작업 추가
  status         varchar(20) NOT NULL DEFAULT 'QUEUED'
                 CHECK (status IN ('QUEUED','RUNNING','VERIFYING','REWRITING','SUCCEEDED','FAILED')),
  cost_krw       numeric(8,2) NOT NULL DEFAULT 0 CHECK (cost_krw >= 0),
  cost_cap_hit   boolean NOT NULL DEFAULT false,  -- 참이면 사용자 재시도 불가(D-623)
  rule_version   varchar(20) NOT NULL,
  prompt_version varchar(20) NOT NULL,
  model          varchar(50) NOT NULL,
  created_at     timestamptz NOT NULL DEFAULT now(),
  finished_at    timestamptz,
  CHECK ((status IN ('SUCCEEDED','FAILED')) = (finished_at IS NOT NULL))
);
CREATE UNIQUE INDEX uq_job_active ON generation_job (order_id) WHERE finished_at IS NULL;

CREATE TABLE generation_chunk (
  job_id        bigint NOT NULL REFERENCES generation_job ON DELETE CASCADE,
  seq           smallint NOT NULL CHECK (seq BETWEEN 1 AND 3),
  status        varchar(20) NOT NULL DEFAULT 'PENDING'
                CHECK (status IN ('PENDING','RUNNING','SUCCEEDED','FAILED')),
  retry_count   smallint NOT NULL DEFAULT 0 CHECK (retry_count BETWEEN 0 AND 2),
  input_tokens  int NOT NULL DEFAULT 0,
  output_tokens int NOT NULL DEFAULT 0,
  content       jsonb,
  PRIMARY KEY (job_id, seq)
);

CREATE TABLE report (
  id                 bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  public_id          uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),
  order_id           bigint NOT NULL UNIQUE REFERENCES purchase_order,
  content            jsonb NOT NULL,
  target_fingerprint varchar(64) NOT NULL,
  last_chapter_id    varchar(30),
  created_at         timestamptz NOT NULL DEFAULT now(),
  updated_at         timestamptz NOT NULL DEFAULT now()  -- 재입력으로 교체
);

CREATE TABLE voucher (
  id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id     bigint NOT NULL REFERENCES member,
  used_order_id bigint UNIQUE REFERENCES purchase_order,
  public_id     uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),  -- 주소에 쓰는 값
  status        varchar(10) NOT NULL DEFAULT 'AVAILABLE'
                CHECK (status IN ('AVAILABLE','USED','REVOKED')),
  expires_at    timestamptz,
  created_at    timestamptz NOT NULL DEFAULT now(),
  CHECK (status <> 'USED' OR used_order_id IS NOT NULL),
  CHECK (status <> 'AVAILABLE' OR used_order_id IS NULL)
);

CREATE TABLE event_invite (                    -- 결산 초대 링크
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id bigint NOT NULL UNIQUE REFERENCES member,
  token     varchar(64) NOT NULL UNIQUE
);

CREATE TABLE event_participation (
  id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  inviter_member_id bigint NOT NULL REFERENCES member,
  public_id     uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),  -- 주소에 쓰는 값
  proof_hash        varchar(64) NOT NULL UNIQUE,
  source            varchar(10) NOT NULL CHECK (source IN ('CHALLENGE','INVITE','TEAM')),
  link_id           bigint NOT NULL,  -- source에 해당하는 테이블의 id
  completed_at      timestamptz,
  created_at        timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE event_reward (
  id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  inviter_member_id bigint NOT NULL UNIQUE REFERENCES member,
  invitee_member_id bigint NOT NULL UNIQUE REFERENCES member,
  participation_id  bigint NOT NULL UNIQUE REFERENCES event_participation,
  voucher_id        bigint NOT NULL UNIQUE REFERENCES voucher,
  granted_at        timestamptz NOT NULL DEFAULT now(),
  CHECK (inviter_member_id <> invitee_member_id)
);

CREATE TABLE event_quota (                     -- 선착순 100
  id            smallint PRIMARY KEY CHECK (id = 1),
  limit_count   int NOT NULL,
  granted_count int NOT NULL DEFAULT 0,
  CHECK (granted_count BETWEEN 0 AND limit_count)
);

CREATE TABLE event_identity (                  -- 탈퇴 후 재가입 판별
  identity_hash varchar(64) PRIMARY KEY,
  expires_at    timestamptz NOT NULL,     -- 2027.03.11 만료
  created_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE auth_draft (                      -- 로그인 복귀 15분, 가입 대기 30분, 브라우저 교환 5분. 사용하거나 만료되면 행 삭제
  id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  token_hash varchar(64) NOT NULL UNIQUE,
  kind       varchar(10) NOT NULL CHECK (kind IN ('LOGIN','SIGNUP','HANDOFF')),
  payload_encrypted text NOT NULL,           -- 제3자 생일은 넣지 않음
  expires_at timestamptz NOT NULL,
  used_at    timestamptz
);

CREATE TABLE app_setting (
  setting_key varchar(50) PRIMARY KEY,
  value       jsonb NOT NULL,
  updated_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE app_setting_history (
  id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  setting_key varchar(50) NOT NULL REFERENCES app_setting,
  value       jsonb NOT NULL,
  changed_by  varchar(30) NOT NULL,
  changed_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE ops_action_log (                  -- 수동 재생성·환불·회수 기록
  id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  order_id   bigint NOT NULL REFERENCES purchase_order,
  type       varchar(30) NOT NULL,
  action     varchar(30) NOT NULL,
  operator   varchar(30) NOT NULL,
  memo       text,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE visitor_link (                    -- 방문자 임시 ID ↔ 계정(D-627). 2/17 집계 후 삭제
  visitor_id varchar(64) PRIMARY KEY,
  member_id  bigint NOT NULL REFERENCES member,
  linked_at  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE consent (                         -- 약관·확인 체크 기록. 주문 기록과 함께 보관
  id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  member_id bigint NOT NULL REFERENCES member,
  doc       varchar(20) NOT NULL,
  version   varchar(20) NOT NULL,
  agreed_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (member_id, doc, version)
);

CREATE TABLE cost_log (                        -- AI 호출마다 1행(실패·재시도 포함). 1년 보관
  id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  job_id         bigint NOT NULL REFERENCES generation_job,
  product_code   varchar(3) NOT NULL CHECK (product_code IN ('M01','M02','M03','M04')),
  kind           varchar(20) NOT NULL,
  model          varchar(50) NOT NULL,
  prompt_version varchar(20) NOT NULL,
  input_tokens   int NOT NULL DEFAULT 0,
  output_tokens  int NOT NULL DEFAULT 0,
  calls          smallint NOT NULL DEFAULT 1,
  retries        smallint NOT NULL DEFAULT 0,
  duration_ms    int NOT NULL DEFAULT 0,
  cost_krw       numeric(8,2) NOT NULL DEFAULT 0 CHECK (cost_krw >= 0),
  validation_result varchar(20) CHECK (validation_result IN ('PASS','FAIL')),  -- FN-OPS-04 검증 결과. 검증 전 실패는 NULL
  created_at     timestamptz NOT NULL DEFAULT now()
);

-- FK 조회용 인덱스 (PostgreSQL은 FK에 인덱스를 자동으로 만들지 않음)
CREATE INDEX ix_session_member ON login_session (member_id);
CREATE INDEX ix_challenge_member ON challenge (member_id);
CREATE INDEX ix_match_member ON challenge_match (member_id);
CREATE INDEX ix_team_owner ON team (member_id);
CREATE INDEX ix_team_member_member ON team_member (member_id);
CREATE INDEX ix_saved_team ON saved_result (team_id);
CREATE INDEX ix_payment_order ON payment (order_id);
CREATE INDEX ix_job_order ON generation_job (order_id);
CREATE INDEX ix_voucher_member ON voucher (member_id);
CREATE INDEX ix_participation_inviter ON event_participation (inviter_member_id);
CREATE INDEX ix_setting_history ON app_setting_history (setting_key);
CREATE INDEX ix_ops_order ON ops_action_log (order_id);
-- 조회·정리 작업용
CREATE INDEX ix_challenge_reuse ON challenge (member_id, condition_hash, link_type);
CREATE INDEX ix_match_guest ON challenge_match (participant_hash);
CREATE INDEX ix_team_member_guest ON team_member (participant_hash);
CREATE INDEX ix_saved_list ON saved_result (member_id, created_at DESC);
CREATE INDEX ix_order_list ON purchase_order (member_id, created_at DESC);
CREATE INDEX ix_draft_expire ON auth_draft (expires_at);
CREATE INDEX ix_session_expire ON login_session (expires_at);
CREATE INDEX ix_visitor_member ON visitor_link (member_id);
CREATE INDEX ix_cost_job ON cost_log (job_id);
