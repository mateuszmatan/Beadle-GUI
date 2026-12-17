package com.bbh.itss.beadle.domain.change;

import java.time.LocalDate;

public record JiraIssue(String key, String summary, String status, String epicKey, LocalDate updated) {

    /** {@code FATMT-425 Sprint 4 Enhancements}: the line of the issue in a generated description. */
    public String text() {
        return key + " " + summary;
    }
}
