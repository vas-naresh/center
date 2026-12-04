package com.divisionvoter.center.mobile;

import com.divisionvoter.center.config.MiddlewareRole;
import java.util.Map;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mobile")
@Conditional(MiddlewareRole.class)
public class MobileSetupController {
  private final MobileSetupService setup;

  public MobileSetupController(MobileSetupService setup) {
    this.setup = setup;
  }

  @PostMapping("/configure")
  public Map<String, Object> configure(@RequestBody Map<String, String> body) {
    return setup.configure(body.get("code"), body.get("mobile"), body.get("pin"), body.get("deviceId"));
  }

  @PostMapping("/pin")
  public Map<String, Object> changePin(@RequestBody Map<String, String> body) {
    return setup.changePin(body.get("code"), body.get("mobile"), body.get("pin"), body.get("nextPin"));
  }
}
