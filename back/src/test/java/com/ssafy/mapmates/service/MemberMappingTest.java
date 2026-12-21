package com.ssafy.mapmates.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.dto.member.Interest;

class MemberMappingTest {
    @Test
    void 관심사를_JSON_배열로_만들고_다시_읽는다() {
        String json = MemberMapping.toInterestsJson(EnumSet.of(Interest.FOOD, Interest.CAFE));
        assertThat(json).isEqualTo("[\"CAFE\",\"FOOD\"]");
        assertThat(MemberMapping.parseInterests(json)).containsExactly("CAFE", "FOOD");
    }

    @Test
    void 관심사가_없으면_빈_배열이다() {
        assertThat(MemberMapping.toInterestsJson(EnumSet.noneOf(Interest.class))).isEqualTo("[]");
        assertThat(MemberMapping.parseInterests("[]")).isEmpty();
        assertThat(MemberMapping.parseInterests(null)).isEmpty();
    }

    @Test
    void MySQL이_돌려주는_띄어쓰기_있는_JSON도_읽는다() {
        assertThat(MemberMapping.parseInterests("[\"CAFE\", \"FOOD\"]")).containsExactly("CAFE", "FOOD");
    }

    @Test
    void 사진이_없으면_기본_이미지_주소를_준다() {
        assertThat(MemberMapping.profileImageUrl(null)).isEqualTo("/images/profile/default.png");
        assertThat(MemberMapping.profileImageUrl("3_1.png")).isEqualTo("/images/profile/3_1.png");
    }
}
