package com.divisionvoter.center.config;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(name = "dvm.app", havingValue = "middleware")
public class MiddlewareHomeController {
  @GetMapping("/")
  public Map<String, Object> home() {
    return Map.of(
        "ok", true,
        "service", "prajaasetu-middleware",
        "phones", "/sync/{clientCode}");
  }
}
