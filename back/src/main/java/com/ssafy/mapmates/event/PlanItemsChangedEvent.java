package com.ssafy.mapmates.event;

/**
 * 일정 수정(B4)으로 항목이 지워지거나 비공개로 바뀌었다는 알림.
 * 모집글 쪽(MatePostService)이 받아 열린 일정이 남았는지 다시 본다.
 * 일정 서비스가 모집글 DAO 를 직접 부르지 않으려고 이벤트로 넘긴다 (모집글 서비스가 이미 일정 서비스를 쓰고 있어 서로 부르면 순환이 생긴다).
 */
public record PlanItemsChangedEvent(int planId) {
}
