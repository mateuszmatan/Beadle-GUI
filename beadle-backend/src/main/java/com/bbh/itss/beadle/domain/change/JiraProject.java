package com.bbh.itss.beadle.domain.change;

/** A Jira project: its key, such as FATMT, and its name, such as FATM, which generated short descriptions show. */
public record JiraProject(String key, String name) {

    /** The name, or the key while Jira gives none. */
    public String label() {
        return name == null || name.isBlank() ? key : name;
    }
}
