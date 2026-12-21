-- 모집글이 왜 닫혔는지 남긴다.
-- 확정 동행을 취소했을 때(D7) 열린 일정이 없어 자동으로 닫힌 글(FULL)만 다시 열기 위해서다.
-- 모집자가 직접 닫은 글, 탈퇴·정지로 닫힌 글은 값을 비워 두며 다시 열지 않는다.
ALTER TABLE mate_posts
    ADD COLUMN close_reason VARCHAR(10) NULL COMMENT 'FULL = 열린 일정이 없어 자동으로 닫힘. 그 밖에는 NULL' AFTER status;
