package com.bbh.itss.beadle.adapter.in.startup;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static com.bbh.itss.beadle.application.user.BeadleRole.BEADLE_ADMIN;
import static org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated;

public class SecurityRunner {

  private SecurityRunner() {}

  public static void runAsAdmin(Runnable action) {
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication((authenticated("emo-data-runner", null,
      List.of(new SimpleGrantedAuthority(BEADLE_ADMIN)))));
    SecurityContextHolder.setContext(context);
    try {
      action.run();
    } finally {
      SecurityContextHolder.clearContext();
    }
  }
}
