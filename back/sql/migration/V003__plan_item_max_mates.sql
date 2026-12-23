-- 일정 항목마다 함께할 수 있는 최대 인원 (D45). 기본 1명이라 기존 글은 전과 같다.
-- is_open 은 "함께할 사람을 더 받는다" 는 뜻 그대로다. 정원이 차면 0 이 된다.
ALTER TABLE plan_items
    ADD COLUMN max_mates INT NOT NULL DEFAULT 1 COMMENT '함께할 수 있는 최대 인원' AFTER is_open;
