package com.divisionvoter.center.sync;

import com.divisionvoter.center.config.CenterRole;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rolls")
@Conditional(CenterRole.class)
public class DivisionRollController {
  private final DivisionRollService rolls;

  public DivisionRollController(DivisionRollService rolls) {
    this.rolls = rolls;
  }

  @GetMapping
  public List<Map<String, Object>> list() {
    return rolls.listRolls();
  }

  @GetMapping("/{id}")
  public Map<String, Object> detail(@PathVariable long id) {
    return rolls.detail(id);
  }
}
