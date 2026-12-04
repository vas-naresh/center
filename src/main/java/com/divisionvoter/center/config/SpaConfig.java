package com.divisionvoter.center.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@ConditionalOnProperty(name = "dvm.app", havingValue = "center")
public class SpaConfig implements WebMvcConfigurer {
  @Override
  public void addViewControllers(ViewControllerRegistry registry) {
    registry.addViewController("/").setViewName("forward:/index.html");
    registry.addViewController("/login").setViewName("forward:/index.html");
    registry.addViewController("/geography").setViewName("forward:/index.html");
    registry.addViewController("/parties").setViewName("forward:/index.html");
    registry.addViewController("/clients").setViewName("forward:/index.html");
    registry.addViewController("/clients/{id}").setViewName("forward:/index.html");
    registry.addViewController("/licenses").setViewName("forward:/index.html");
    registry.addViewController("/reports").setViewName("forward:/index.html");
  }
}
