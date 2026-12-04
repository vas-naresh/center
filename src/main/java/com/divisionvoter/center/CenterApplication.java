package com.divisionvoter.center;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class CenterApplication {
  public static void main(String[] args) {
    SpringApplication.run(CenterApplication.class, args);
  }
}
