package com.bbh.itss.beadle.config;

import com.bbh.itss.beadle.adapter.in.web.RefusedRequests;
import com.bbh.itss.beadle.adapter.in.web.ServiceTokenFilter;
import com.bbh.itss.beadle.adapter.in.web.SignInRecorder;
import com.bbh.itss.beadle.adapter.out.http.ServicesProperties;
import com.bbh.itss.beadle.application.user.port.in.SignedInUserUseCase;
import com.bbh.ta.platform.auth2.wrapper.Auth2SecurityFilterChain;
import com.bbh.ta.platform.auth2.wrapper.EnableAuth2Security;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import static org.springframework.http.HttpStatus.UNAUTHORIZED;
import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

/**
 * Who may call what. Two filter chains:
 * <ul>
 * <li>the services: the callbacks of Beadle-Internal and Beadle-ProTech, with the service token
 * ({@link ServiceTokenFilter}), and the health probes; stateless, without CSRF or sign-in;</li>
 * <li>the users: {@code /api/**} and the actuator need a signed-in user, the pages of the Angular app and its static
 * files are public.
 * </ul>
 * The audit trail gets the sessions and what these chains refuse: {@link SignInRecorder} records the first API call of
 * every session as {@code USER_SIGNED_IN}, the sign-out of a signed-in user is {@code USER_SIGNED_OUT} (a
 * {@code POST /logout} after the session ended is not), and {@link RefusedRequests} files a signed-in user's change
 * refused for its CSRF token and a callback with the service token refused for its correlation id as {@code FAILURE}
 * rows; a caller who proved nothing, or whose Ping sign-in failed, is only logged.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@EnableAuth2Security
@EnableMethodSecurity
public class SecurityConfiguration {

  /**
   * Where a failed sign-in ends: Spring's sign-in page, which says that it failed.
   */
  static final String API = "/api/**";

  private static final AuthenticationTrustResolver TRUST = new AuthenticationTrustResolverImpl();

  @Bean
  @Order(1)
  SecurityFilterChain serviceFilterChain(HttpSecurity http, ServicesProperties services, RefusedRequests refusals)
    throws Exception {
    return http.securityMatcher(ServiceTokenFilter.CALLBACKS, "/actuator/health", "/actuator/health/**")
             .sessionManagement(session -> session.sessionCreationPolicy(STATELESS))
             .csrf(AbstractHttpConfigurer::disable)
             .requestCache(AbstractHttpConfigurer::disable)
             .addFilterBefore(new ServiceTokenFilter(services.token(), refusals), AuthorizationFilter.class)
             .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
             .build();
  }

  @Bean
  @Order(2)
  SecurityFilterChain userFilterChain(HttpSecurity http, SignedInUserUseCase users, RefusedRequests refusals,
                                      Auth2SecurityFilterChain auth2Security) throws Exception {
    auth2Security.preconfigureSecurityFilterChain(http);
    http.authorizeHttpRequests(requests -> requests
                                             .requestMatchers(API, "/actuator/**").authenticated()
                                             .anyRequest().permitAll())
      .exceptionHandling(errors -> errors
                                     .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(UNAUTHORIZED), apiCalls())
                                     .accessDeniedHandler(refusals.forbidden()))
      .requestCache(AbstractHttpConfigurer::disable)
      .addFilterAfter(new SignInRecorder(users), AuthorizationFilter.class);
    return http.build();
  }


  static RequestMatcher apiCalls() {
    return PathPatternRequestMatcher.withDefaults().matcher(API);
  }
}
