package com.divisionvoter.center.geo;

import com.divisionvoter.center.config.CenterRole;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Conditional(CenterRole.class)
public class GeoController {
  private final GeoService geo;

  public GeoController(GeoService geo) {
    this.geo = geo;
  }

  @GetMapping("/geo")
  public Map<String, Object> tree() {
    return geo.tree();
  }

  @GetMapping("/parties")
  public List<Map<String, Object>> parties() {
    return geo.parties();
  }

  @PostMapping("/parties")
  public Map<String, Object> addParty(@RequestBody Map<String, String> body) {
    return geo.addParty(body.get("name"), body.get("code"), body.get("symbol"));
  }

  @PostMapping("/geo/lok-sabhas")
  public Map<String, Object> addLokSabha(@RequestBody Map<String, String> body) {
    return geo.addLokSabha(body.get("name"), body.get("code"));
  }

  @PostMapping("/geo/assemblies")
  public Map<String, Object> addAssembly(@RequestBody Map<String, String> body) {
    return geo.addAssembly(Long.parseLong(body.get("lokSabhaId")), body.get("name"));
  }

  @PostMapping("/geo/constituencies")
  public Map<String, Object> addConstituency(@RequestBody Map<String, String> body) {
    return geo.addConstituency(Long.parseLong(body.get("districtId")), body.get("name"));
  }

  @PostMapping("/geo/mandals")
  public Map<String, Object> addMandal(@RequestBody Map<String, String> body) {
    return geo.addMandal(Long.parseLong(body.get("constituencyId")), body.get("name"));
  }

  @PostMapping("/geo/divisions")
  public Map<String, Object> addDivision(@RequestBody Map<String, String> body) {
    return geo.addDivision(Long.parseLong(body.get("assemblyId")), body.get("kind"), body.get("name"), body.get("code"));
  }

  @PostMapping("/geo/areas")
  public Map<String, Object> addArea(@RequestBody Map<String, String> body) {
    return geo.addArea(Long.parseLong(body.get("mandalId")), body.get("kind"), body.get("name"), body.get("code"));
  }
}
