package com.ssafy.mapmates.dto.member;

public enum AgreementCode {
    TERMS(true), PRIVACY(true), AGE14(true), MARKETING(false);

    private final boolean required;

    AgreementCode(boolean required) {
        this.required = required;
    }

    public boolean required() {
        return required;
    }
}
