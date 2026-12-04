package com.divisionvoter.center.tenant;

import com.divisionvoter.center.config.CenterRole;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Conditional(CenterRole.class)
public class ClientController {
  private final ClientService clients;

  public ClientController(ClientService clients) {
    this.clients = clients;
  }

  @GetMapping("/clients")
  public List<ClientService.ClientView> list() {
    return clients.list();
  }

  @GetMapping("/clients/{id}")
  public ClientService.ClientDetail detail(@PathVariable long id) {
    return clients.detail(id);
  }

  @PostMapping("/clients")
  public ClientService.ClientView create(@Valid @RequestBody ClientWrite input) {
    return clients.create(input);
  }

  @PutMapping("/clients/{id}")
  public ClientService.ClientView update(@PathVariable long id, @Valid @RequestBody ClientWrite input) {
    return clients.update(id, input);
  }

  @PutMapping("/clients/{id}/profile")
  public ClientService.ProfileView profile(@PathVariable long id, @RequestBody Map<String, String> body) {
    return clients.saveProfile(id, body.get("symbolSerial"), body.get("voteLine"), body.get("clientPhoto"), body.get("symbolImage"));
  }

  @PostMapping("/clients/{id}/status")
  public ClientService.ClientView status(@PathVariable long id, @RequestBody Map<String, String> body) {
    return clients.setStatus(id, ClientStatus.valueOf(body.getOrDefault("status", "ACTIVE")));
  }

  @PostMapping("/clients/{id}/licenses")
  public ClientService.ClientView issue(@PathVariable long id, @RequestBody LicenseWrite input) {
    return clients.issueLicense(id, input);
  }

  @GetMapping("/licenses")
  public List<ClientService.LicenseView> licenses() {
    return clients.allLicenses();
  }

  @PostMapping("/licenses/{id}/revoke")
  public ClientService.ClientView revoke(@PathVariable long id) {
    return clients.revoke(id);
  }

  @PostMapping("/licenses/{id}/renew")
  public ClientService.ClientView renew(@PathVariable long id, @RequestBody LicenseWrite input) {
    return clients.renew(id, input);
  }
}
