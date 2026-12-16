package com.bbh.itss.beadle.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.ContextEnvironment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class TomcatJndiConfiguration {

  @Value("${auth2.authService.url}")
  String authServiceUrl;

  @Bean
  public TomcatServletWebServerFactory tomcatFactory() {
    return new TomcatServletWebServerFactory() {

      @Override
      protected TomcatWebServer getTomcatWebServer(Tomcat tomcat) {
        tomcat.enableNaming();
        return super.getTomcatWebServer(tomcat);
      }

      @Override
      protected void postProcessContext(Context context) {
        log.info("AuthService url = {}", authServiceUrl);
        ContextEnvironment environment = new ContextEnvironment();
        environment.setName("authservices/url");
        environment.setType(String.class.getName());
        environment.setValue(authServiceUrl);
        context.getNamingResources().addEnvironment(environment);
      }
    };
  }
}
