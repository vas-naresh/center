package com.divisionvoter.center.config;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

public class RenderDatabasePostProcessor implements EnvironmentPostProcessor {
  @Override
  public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
    String raw = environment.getProperty("DATABASE_URL");
    if (raw == null || raw.isBlank() || environment.getProperty("DVM_DB_URL") != null) return;
    String url = raw.trim();
    if (url.startsWith("postgres://")) url = "postgresql://" + url.substring("postgres://".length());
    if (!url.startsWith("postgresql://")) return;
    String rest = url.substring("postgresql://".length());
    int at = rest.lastIndexOf('@');
    if (at < 1 || at == rest.length() - 1) return;
    String userInfo = rest.substring(0, at);
    String hostPath = rest.substring(at + 1);
    int colon = userInfo.indexOf(':');
    if (colon < 1) return;
    String user = decode(userInfo.substring(0, colon));
    String password = decode(userInfo.substring(colon + 1));
    String jdbc = "jdbc:postgresql://" + hostPath;
    if (!jdbc.contains("sslmode=")) jdbc += (jdbc.contains("?") ? "&" : "?") + "sslmode=require";
    Map<String, Object> values = new HashMap<>();
    values.put("spring.datasource.url", jdbc);
    values.put("spring.datasource.username", user);
    values.put("spring.datasource.password", password);
    environment.getPropertySources().addFirst(new MapPropertySource("render-database", values));
  }

  private static String decode(String value) {
    return URLDecoder.decode(value, StandardCharsets.UTF_8);
  }
}
