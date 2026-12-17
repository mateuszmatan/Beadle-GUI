package com.bbh.itss.beadle.domain.change;

import static com.bbh.itss.beadle.domain.shared.Failures.notFound;
import static java.util.Arrays.stream;
import static java.util.Locale.ROOT;

public enum LookupKind {
    USERS, BUSINESS_SERVICES, ASSIGNMENT_GROUPS, RELEASES, CONFIGURATION_ITEMS, INCIDENTS, PROBLEMS, CLIENTS,
    AI_GENERATED_CODE;

    public static LookupKind of(String path) {
        return stream(values()).filter(kind -> kind.path().equals(path)).findFirst()
                .orElseThrow(() -> notFound("Lookup", path));
    }

    public String path() {
        return name().toLowerCase(ROOT).replace('_', '-');
    }
}
