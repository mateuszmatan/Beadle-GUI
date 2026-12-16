package com.bbh.itss.beadle.application.user;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import static com.bbh.itss.beadle.application.user.BeadleRole.BEADLE_ADMIN;
import static com.bbh.itss.beadle.application.user.BeadleRole.BEADLE_AUDIT;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

@Retention(RUNTIME)
@Target({METHOD, TYPE})
@PreAuthorize("hasAnyAuthority('" + BEADLE_ADMIN + "', '" + BEADLE_AUDIT + "')")
public @interface IsAdminOrAudit {
}
