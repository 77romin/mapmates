package com.ssafy.mapmates.dto.application;

import lombok.Data;

/** mate_applications 에 넣을 값. id 는 넣은 뒤 채워진다. 내부용. */
@Data
public class MateApplication {
    private Integer id;
    private int postId;
    private int memberId;
    private Integer matchResultId;
    private String message;
}
