package com.ssafy.mapmates.dto.mileage;

import lombok.Data;

/** mileage_ledger 한 행. 저장할 때 쓴다. */
@Data
public class MileageEntry {
    private Integer id;
    private int memberId;
    private Integer applicationId;
    private String eventType;
    private int amount;
    private String idempotencyKey;
    private String reason;
}
