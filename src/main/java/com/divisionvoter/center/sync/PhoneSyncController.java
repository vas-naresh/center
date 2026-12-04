package com.divisionvoter.center.sync;

import com.divisionvoter.center.config.MiddlewareRole;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Conditional(MiddlewareRole.class)
public class PhoneSyncController {
  private final PhoneSyncService sync;

  public PhoneSyncController(PhoneSyncService sync) {
    this.sync = sync;
  }

  @GetMapping("/sync/{code}")
  public ResponseEntity<Map<String, Object>> pull(@PathVariable String code,
                                                  @RequestParam(name = "device", required = false) String device) {
    return sync.pull(code, device);
  }

  @PostMapping("/sync/{code}")
  public ResponseEntity<Map<String, Object>> push(@PathVariable String code, @RequestBody Map<String, Object> body) {
    return sync.push(code, body);
  }
}
