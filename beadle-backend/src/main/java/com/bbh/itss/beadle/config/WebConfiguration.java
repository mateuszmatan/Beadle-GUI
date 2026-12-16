package com.bbh.itss.beadle.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND;

@Configuration
public class WebConfiguration implements WebMvcConfigurer {

  @Value("${auth2.endpoints.mock-user.enabled:false}")
  private boolean activeMockUser;

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    if (!activeMockUser) {
      disableMockUserEndpoint(registry);
    }
  }

  private void disableMockUserEndpoint(InterceptorRegistry registry) {
    registry.addInterceptor(new HandlerInterceptor() {
      @Override
      public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI();
        if (uri.startsWith(request.getContextPath() + "/mock-user")) {
          response.setStatus(SC_NOT_FOUND);
          return false;
        }
        return true;
      }
    }).order(0);
  }
}
