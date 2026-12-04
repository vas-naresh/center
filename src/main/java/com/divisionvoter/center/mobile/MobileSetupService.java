package com.divisionvoter.center.mobile;

import com.divisionvoter.center.audit.AuditLog;
import com.divisionvoter.center.audit.AuditLogRepository;
import com.divisionvoter.center.sync.RollService;
import com.divisionvoter.center.tenant.ClientAccount;
import com.divisionvoter.center.tenant.ClientRepository;
import com.divisionvoter.center.tenant.ClientService;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MobileSetupService {
  private final ClientRepository clients;
  private final ClientService clientService;
  private final RollService rolls;
  private final AuditLogRepository audits;
  private final PasswordEncoder encoder;

  public MobileSetupService(ClientRepository clients, ClientService clientService, RollService rolls,
                            AuditLogRepository audits, PasswordEncoder encoder) {
    this.clients = clients;
    this.clientService = clientService;
    this.rolls = rolls;
    this.audits = audits;
    this.encoder = encoder;
  }

  @Transactional
  public Map<String, Object> configure(String code, String mobile, String pin, String deviceId) {
    ClientAccount client = require(code);
    String blocked = clientService.gate(client);
    if (blocked != null && !blocked.isBlank()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, blocked);
    String digits = digits(mobile);
    if (!digits.equals(client.getAdminMobile())) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No admin with that mobile for this client");
    }
    if (!pinMatches(client, pin)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong PIN");
    if (client.getAdminPinHash() == null || client.getAdminPinHash().isBlank()) {
      client.setAdminPinHash(encoder.encode(pin));
      client.setPinMustChange("1234".equals(pin));
      client.setAdminPin(null);
      clients.save(client);
    }
    audit(client, "LOGIN", digits, "Admin configured the phone");
    Map<String, Object> body = place(client);
    body.put("ok", true);
    body.put("mustChangePin", client.isPinMustChange() || "1234".equals(pin));
    body.put("device", deviceId == null ? "" : deviceId);
    return body;
  }

  @Transactional
  public Map<String, Object> changePin(String code, String mobile, String pin, String nextPin) {
    ClientAccount client = require(code);
    String digits = digits(mobile);
    if (!digits.equals(client.getAdminMobile())) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No admin with that mobile for this client");
    }
    if (!pinMatches(client, pin)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong PIN");
    String next = nextPin == null ? "" : nextPin.trim();
    if (!next.matches("\\d{4}")) throw new IllegalArgumentException("The new PIN must be 4 digits");
    if ("1234".equals(next) || next.equals(pin)) throw new IllegalArgumentException("Choose a PIN other than the current one");
    client.setAdminPinHash(encoder.encode(next));
    client.setPinMustChange(false);
    client.setAdminPin(next);
    clients.save(client);
    rolls.rememberAdminPin(client, next);
    client.setAdminPin(null);
    clients.save(client);
    audit(client, "PIN_CHANGE", digits, "Admin changed the phone PIN");
    Map<String, Object> body = place(client);
    body.put("ok", true);
    body.put("mustChangePin", false);
    return body;
  }

  private ClientAccount require(String code) {
    String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    if (!normalized.matches("^[A-Z0-9]{4,16}$")) throw new IllegalArgumentException("Enter the client code from the center");
    return clients.findByCode(normalized)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown client code"));
  }

  private boolean pinMatches(ClientAccount client, String pin) {
    String value = pin == null ? "" : pin.trim();
    if (!value.matches("\\d{4}")) return false;
    if (client.getAdminPinHash() != null && !client.getAdminPinHash().isBlank()) {
      return encoder.matches(value, client.getAdminPinHash());
    }
    String plain = client.getAdminPin() == null || client.getAdminPin().isBlank() ? "1234" : client.getAdminPin();
    return plain.equals(value);
  }

  private Map<String, Object> place(ClientAccount client) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("code", client.getCode());
    body.put("clientName", client.getName());
    body.put("state", text(client.getStateName(), "Telangana"));
    body.put("lokSabha", text(client.getLokSabhaName(), ""));
    body.put("assembly", text(client.getConstituencyName(), ""));
    body.put("mandal", text(client.getMandalName(), ""));
    body.put("division", text(client.getAreaName(), client.getName()));
    body.put("divisionKind", "WARD".equals(client.getAreaKind()) ? "Ward" : "Division");
    return body;
  }

  private void audit(ClientAccount client, String action, String actor, String detail) {
    AuditLog log = new AuditLog();
    log.setClientId(client.getId());
    log.setAction(action);
    log.setActor(actor);
    log.setDetail(detail);
    audits.save(log);
  }

  private String digits(String value) {
    return value == null ? "" : value.replaceAll("\\D", "");
  }

  private String text(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim();
  }
}
