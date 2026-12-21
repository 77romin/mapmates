package com.ssafy.mapmates.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.ssafy.mapmates.dto.member.Interest;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.TravelProfileResponse;

/** 내부 Member 를 응답용 값으로 바꾸는 규칙을 한 곳에 둔다. */
final class MemberMapping {
    static final String DEFAULT_PROFILE_IMAGE = "/images/profile/default.png";
    private static final String PROFILE_IMAGE_BASE = "/images/profile/";
    private static final Pattern CODE = Pattern.compile("\"([A-Z_]+)\"");

    private MemberMapping() {}

    /** DB 에는 파일 경로만 있다. 응답에는 보여 줄 주소를 주고, 없으면 기본 이미지를 준다. */
    static String profileImageUrl(String key) {
        return key == null ? DEFAULT_PROFILE_IMAGE : PROFILE_IMAGE_BASE + key;
    }

    /** 관심사는 정해진 코드(영문 대문자)뿐이라 따옴표 처리 없이 JSON 배열로 만든다. */
    static String toInterestsJson(Collection<Interest> interests) {
        return interests.stream().map(Interest::name).sorted()
                .collect(Collectors.joining("\",\"", "[\"", "\"]")).replace("[\"\"]", "[]");
    }

    static List<String> parseInterests(String json) {
        List<String> codes = new ArrayList<>();
        if (json == null) return codes;
        Matcher m = CODE.matcher(json);
        while (m.find()) codes.add(m.group(1));
        return codes;
    }

    static TravelProfileResponse travelProfile(Member m) {
        if (m.getPace() == null) return null;
        return new TravelProfileResponse(m.getGender(), m.getBirthYear(), m.getPace(), parseInterests(m.getInterests()),
                m.getPreferredStartTime(), m.getSmoking());
    }
}
