package com.example.rafiq.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@Profile("prod")
public class ProductionFrontendConfig implements WebMvcConfigurer {

  public static final String[] PAGE_PATHS = {
    "/",
    "/login",
    "/login/mfa",
    "/login/mfa/enrollment",
    "/signup",
    "/account/security/**",
    "/dashboard",
    "/resources",
    "/planner",
    "/admin",
    "/chat",
    "/classes",
    "/classes/{courseId}",
    "/projects",
    "/projects/{projectId}"
  };

  @Override
  public void addViewControllers(ViewControllerRegistry registry) {
    for (String path : PAGE_PATHS) {
      registry.addViewController(path).setViewName("forward:/index.html");
    }
  }
}
