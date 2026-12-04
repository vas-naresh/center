package com.divisionvoter.center.config;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
  private final String app;

  public HealthController(@Value("${dvm.app:all}") String app) {
    this.app = app == null || app.isBlank() ? "all" : app.trim().toLowerCase();
  }

  @GetMapping("/health")
  public Map<String, Object> health() {
    String service = "middleware".equals(app) ? "prajaasetu-middleware" : "prajaasetu-center";
    return Map.of("ok", true, "service", service, "app", app);
  }
}
