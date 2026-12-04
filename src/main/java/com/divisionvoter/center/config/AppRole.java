package com.divisionvoter.center.config;

import org.springframework.core.env.Environment;

public final class AppRole {
  private AppRole() {}

  public static String current(Environment environment) {
    String app = environment.getProperty("dvm.app", "all");
    if (app == null || app.isBlank()) return "all";
    return app.trim().toLowerCase();
  }

  public static boolean servesCenter(Environment environment) {
    String app = current(environment);
    return "all".equals(app) || "center".equals(app);
  }

  public static boolean servesMiddleware(Environment environment) {
    String app = current(environment);
    return "all".equals(app) || "middleware".equals(app);
  }
}
