package com.ssafy.mapmates.dto.member;

import java.time.LocalTime;
import java.util.List;

public record TravelProfileResponse(String gender, Integer birthYear, Integer pace, List<String> interests,
        LocalTime preferredStartTime, Boolean smoking) {
}
