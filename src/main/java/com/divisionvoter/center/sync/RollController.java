package com.divisionvoter.center.sync;

import com.divisionvoter.center.config.CenterRole;
import java.util.Map;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clients/{id}")
@Conditional(CenterRole.class)
public class RollController {
  private final RollService rolls;

  public RollController(RollService rolls) {
    this.rolls = rolls;
  }

  @GetMapping("/roll")
  public Map<String, Object> roll(@PathVariable long id) {
    return rolls.summary(id);
  }
}
