package com.ssb.scheduler.domain.meetup;

public enum MeetupCategory {
    STRATEGY("전략"),
    PARTY("파티"),
    MAFIA("마피아"),
    MURDER("머더미스터리"),
    COMPETITION("대회"),
    ETC("기타");

    private final String label;

    MeetupCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
