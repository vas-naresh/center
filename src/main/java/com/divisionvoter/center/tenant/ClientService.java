package com.divisionvoter.center.tenant;

import com.divisionvoter.center.sync.Handset;
import com.divisionvoter.center.sync.HandsetRepository;
import com.divisionvoter.center.sync.RollService;
import com.divisionvoter.center.sync.SyncDocument;
import com.divisionvoter.center.sync.SyncDocumentRepository;
import com.divisionvoter.center.sync.SyncEvent;
import com.divisionvoter.center.sync.SyncEventRepository;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ClientService {
  private static final DateTimeFormatter DAY = DateTimeFormatter.ISO_LOCAL_DATE;
  private final ClientRepository clients;
  private final LicenseRepository licenses;
  private final SyncDocumentRepository documents;
  private final HandsetRepository handsets;
  private final SyncEventRepository events;
  private final RollService rolls;
  private final PasswordEncoder encoder;
  private final SecureRandom random = new SecureRandom();

  public ClientService(ClientRepository clients, LicenseRepository licenses, SyncDocumentRepository documents,
                       HandsetRepository handsets, SyncEventRepository events, RollService rolls,
                       PasswordEncoder encoder) {
    this.clients = clients;
    this.licenses = licenses;
    this.documents = documents;
    this.handsets = handsets;
    this.events = events;
    this.rolls = rolls;
    this.encoder = encoder;
  }

  @Transactional(readOnly = true)
  public List<ClientView> list() {
    return clients.findAllByOrderByCreatedAtDesc().stream().map(this::view).toList();
  }

  @Transactional(readOnly = true)
  public ClientDetail detail(long id) {
    ClientAccount client = require(id);
    List<ActivityView> activity = events.findTop30ByClientIdOrderByCreatedAtDesc(id).stream()
        .map(this::activity).toList();
    List<HandsetView> phones = handsets.findByClientIdOrderByLastSeenAtDesc(id).stream()
        .map(phone -> new HandsetView(phone.getDeviceId(), phone.getLastSeenAt().toString())).toList();
    return new ClientDetail(view(client), activity, phones, profile(client));
  }

  @Transactional
  public ProfileView saveProfile(long id, String symbolSerial, String voteLine, String clientPhoto, String symbolImage) {
    ClientAccount client = require(id);
    client.setSymbolSerial(limit(symbolSerial, 40));
    String line = clean(voteLine);
    client.setVoteLine(limit(line.isEmpty() ? "Vote for me" : line, 80));
    client.setClientPhoto(imageValue(clientPhoto));
    client.setSymbolImage(imageValue(symbolImage));
    clients.save(client);
    rolls.publishDivision(client);
    return profile(client);
  }

  private ProfileView profile(ClientAccount client) {
    String line = blank(client.getVoteLine());
    return new ProfileView(blank(client.getSymbolSerial()), line.isEmpty() ? "Vote for me" : line,
        blank(client.getClientPhoto()), blank(client.getSymbolImage()));
  }

  private String imageValue(String value) {
    String image = value == null ? "" : value.trim();
    if (image.isEmpty()) return "";
    if (!image.startsWith("data:image/") || image.length() > 1_500_000) {
      throw new IllegalArgumentException("Use a photo under 1 MB");
    }
    return image;
  }

  private String limit(String value, int max) {
    String text = clean(value);
    return text.length() > max ? text.substring(0, max) : text;
  }

  @Transactional
  public ClientView create(ClientWrite input) {
    ClientAccount client = new ClientAccount();
    apply(client, input, true);
    clients.save(client);
    if (input.license() != null) issue(client, input.license(), false);
    rolls.seed(client, input.booths());
    clearPlainPin(client);
    return view(client);
  }

  @Transactional
  public ClientView update(long id, ClientWrite input) {
    ClientAccount client = require(id);
    apply(client, input, false);
    clients.save(client);
    rolls.seed(client, input.booths());
    clearPlainPin(client);
    return view(client);
  }

  @Transactional
  public ClientView setStatus(long id, ClientStatus status) {
    ClientAccount client = require(id);
    client.setStatus(status);
    return view(clients.save(client));
  }

  @Transactional
  public ClientView issueLicense(long id, LicenseWrite input) {
    return view(issue(require(id), input, true));
  }

  @Transactional
  public ClientView revoke(long licenseId) {
    LicenseRecord license = licenses.findById(licenseId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Licence not found"));
    license.setStatus(LicenseStatus.REVOKED);
    licenses.save(license);
    return view(license.getClient());
  }

  @Transactional
  public ClientView renew(long licenseId, LicenseWrite input) {
    LicenseRecord license = licenses.findById(licenseId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Licence not found"));
    LocalDate from = input.validFrom() == null ? LocalDate.now() : input.validFrom();
    LocalDate until = input.validUntil();
    if (until == null || !until.isAfter(from)) throw new IllegalArgumentException("Licence end date must be after the start date");
    if (input.plan() != null) license.setPlan(input.plan());
    int phones = input.maxPhones() == null ? license.getPlan().defaultPhones() : input.maxPhones();
    if (phones < 1) throw new IllegalArgumentException("Allow at least one phone");
    license.setMaxPhones(phones);
    license.setValidFrom(from);
    license.setValidUntil(until);
    license.setStatus(LicenseStatus.ACTIVE);
    licenses.save(license);
    return view(license.getClient());
  }

  @Transactional(readOnly = true)
  public List<LicenseView> allLicenses() {
    return licenses.findAllByOrderByCreatedAtDesc().stream().map(this::licenseView).toList();
  }

  public String gate(ClientAccount client) {
    if (client.getStatus() != ClientStatus.ACTIVE) return "This client is suspended";
    LicenseRecord license = licenses.findFirstByClientIdOrderByCreatedAtDesc(client.getId()).orElse(null);
    String effective = effective(license);
    if ("ACTIVE".equals(effective)) return "";
    if ("SCHEDULED".equals(effective)) return "This licence has not started yet";
    if ("REVOKED".equals(effective)) return "This licence was revoked";
    return "This licence is expired";
  }

  public boolean allowHandset(ClientAccount client, String deviceId) {
    if (deviceId == null || deviceId.isBlank()) return true;
    if (handsets.findByClientIdAndDeviceId(client.getId(), deviceId).isPresent()) return true;
    LicenseRecord license = licenses.findFirstByClientIdOrderByCreatedAtDesc(client.getId()).orElse(null);
    int max = license == null ? 0 : license.getMaxPhones();
    return handsets.countByClientId(client.getId()) < max;
  }

  private ClientAccount issue(ClientAccount client, LicenseWrite input, boolean revokePrevious) {
    LicensePlan plan = input.plan() == null ? LicensePlan.CAMPAIGN : input.plan();
    LocalDate from = input.validFrom() == null ? LocalDate.now() : input.validFrom();
    LocalDate until = input.validUntil() == null ? from.plusYears(1) : input.validUntil();
    if (!until.isAfter(from)) throw new IllegalArgumentException("Licence end date must be after the start date");
    int phones = input.maxPhones() == null ? plan.defaultPhones() : input.maxPhones();
    if (phones < 1) throw new IllegalArgumentException("Allow at least one phone");
    if (revokePrevious) {
      licenses.findByClientIdOrderByCreatedAtDesc(client.getId()).stream()
          .filter(item -> item.getStatus() == LicenseStatus.ACTIVE)
          .forEach(item -> item.setStatus(LicenseStatus.REVOKED));
    }
    LicenseRecord license = new LicenseRecord();
    license.setClient(client);
    license.setLicenseKey(newKey());
    license.setPlan(plan);
    license.setMaxPhones(phones);
    license.setValidFrom(from);
    license.setValidUntil(until);
    license.setStatus(LicenseStatus.ACTIVE);
    licenses.save(license);
    return client;
  }

  private void apply(ClientAccount client, ClientWrite input, boolean creating) {
    String name = input.name().trim();
    if (name.isEmpty()) throw new IllegalArgumentException("Campaign name is required");
    client.setName(name);
    client.setKind(input.kind());
    String organization = input.organization() == null ? "" : input.organization().trim();
    if (input.kind() == ClientKind.PARTY && organization.isEmpty()) {
      throw new IllegalArgumentException("Party name is required");
    }
    client.setOrganization(organization.isEmpty() ? "Independent" : organization);
    client.setContactName(clean(input.contactName()));
    client.setContactPhone(clean(input.contactPhone()));
    client.setContactEmail(clean(input.contactEmail()));
    client.setNotes(clean(input.notes()));
    client.setPartyCode(codeOf(input.kind() == ClientKind.INDEPENDENT ? "IND" : input.partyCode(), 0));
    client.setDistrictName(clean(input.districtName()));
    client.setConstituencyName(clean(input.constituencyName()));
    client.setMandalName(clean(input.mandalName()));
    client.setAreaName(clean(input.areaName()));
    client.setAreaKind(input.areaKind() == null || input.areaKind().isBlank() ? "DIVISION" : input.areaKind().trim().toUpperCase(Locale.ROOT));
    client.setAreaCode(codeOf(input.areaCode(), 0));
    client.setStateName(clean(input.stateName()).isEmpty() ? "Telangana" : clean(input.stateName()));
    client.setLokSabhaName(clean(input.lokSabhaName()));
    client.setAdminName(clean(input.adminName()));
    String adminMobile = digits(input.adminMobile());
    String adminPin = clean(input.adminPin());
    if (creating && adminMobile.length() != 10) throw new IllegalArgumentException("Admin username must be a 10-digit mobile");
    if (!adminMobile.isEmpty()) client.setAdminMobile(adminMobile);
    if (!adminPin.isEmpty()) {
      if (!adminPin.matches("\\d{4}")) throw new IllegalArgumentException("Admin password must be 4 digits");
      client.setAdminPin(adminPin);
      client.setAdminPinHash(encoder.encode(adminPin));
      client.setPinMustChange("1234".equals(adminPin));
    } else if (creating) {
      client.setAdminPin("1234");
      client.setAdminPinHash(encoder.encode("1234"));
      client.setPinMustChange(true);
    }
    if (creating && input.kind() == ClientKind.PARTY && client.getPartyCode().isBlank()) {
      throw new IllegalArgumentException("Enter a party code");
    }
    if (creating && client.getAreaCode().isBlank()) throw new IllegalArgumentException("Enter a division or ward code");
    String code = input.code() == null ? "" : input.code().trim().toUpperCase(Locale.ROOT);
    if (code.isEmpty()) {
      if (creating) client.setCode(combinedCode(client));
    } else {
      if (!code.matches("^[A-Z0-9]{4,16}$")) throw new IllegalArgumentException("Client code must be 4 to 16 letters or numbers");
      clients.findByCode(code).filter(existing -> !existing.getId().equals(client.getId())).ifPresent(existing -> {
        throw new IllegalArgumentException("That client code is already used");
      });
      client.setCode(code);
    }
  }

  private void clearPlainPin(ClientAccount client) {
    if (client.getAdminPinHash() == null || client.getAdminPin() == null) return;
    client.setAdminPin(null);
    clients.save(client);
  }

  private ClientAccount require(long id) {
    return clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client not found"));
  }

  private ClientView view(ClientAccount client) {
    LicenseRecord license = licenses.findFirstByClientIdOrderByCreatedAtDesc(client.getId()).orElse(null);
    SyncDocument document = documents.findByClientId(client.getId()).orElse(null);
    SyncView sync = document == null
        ? new SyncView(0, 0, 0, 0, "", "", (int) handsets.countByClientId(client.getId()))
        : new SyncView(document.getRev(), document.getVoterCount(), document.getBoothCount(),
        document.getVolunteerCount(), blank(document.getDivisionName()), document.getUpdatedAt().toString(),
        (int) handsets.countByClientId(client.getId()));
    return new ClientView(client.getId(), client.getCode(), client.getName(), client.getKind().name(),
        client.getOrganization(), blank(client.getContactName()), blank(client.getContactPhone()),
        blank(client.getContactEmail()), client.getStatus().name(), blank(client.getNotes()),
        client.getCreatedAt().toString(), licenseView(license), sync,
        blank(client.getPartyCode()), blank(client.getDistrictName()), blank(client.getConstituencyName()),
        blank(client.getMandalName()), blank(client.getAreaName()), blank(client.getAreaKind()),
        blank(client.getAreaCode()), blank(client.getAdminName()), blank(client.getAdminMobile()),
        "", client.isPinMustChange(), blank(client.getStateName()), blank(client.getLokSabhaName()));
  }

  private LicenseView licenseView(LicenseRecord license) {
    if (license == null) return null;
    return new LicenseView(license.getId(), license.getClient().getId(), license.getClient().getName(),
        license.getClient().getCode(), license.getLicenseKey(), license.getPlan().name(), license.getMaxPhones(),
        license.getValidFrom().format(DAY), license.getValidUntil().format(DAY), effective(license));
  }

  private String effective(LicenseRecord license) {
    if (license == null) return "NONE";
    if (license.getStatus() == LicenseStatus.REVOKED) return "REVOKED";
    LocalDate today = LocalDate.now();
    if (today.isBefore(license.getValidFrom())) return "SCHEDULED";
    if (today.isAfter(license.getValidUntil())) return "EXPIRED";
    return "ACTIVE";
  }

  private ActivityView activity(SyncEvent event) {
    return new ActivityView(event.getAction(), blank(event.getDeviceId()), blank(event.getDetail()),
        event.getCreatedAt().toString());
  }

  private String newCode() {
    String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    for (int attempt = 0; attempt < 20; attempt++) {
      StringBuilder code = new StringBuilder();
      for (int i = 0; i < 6; i++) code.append(alphabet.charAt(random.nextInt(alphabet.length())));
      if (!clients.existsByCode(code.toString())) return code.toString();
    }
    throw new IllegalStateException("Could not generate a client code");
  }

  private String newKey() {
    String raw = Long.toHexString(random.nextLong()).toUpperCase(Locale.ROOT);
    while (raw.length() < 12) raw = "0" + raw;
    raw = raw.substring(0, 12);
    String key = "DVM-" + raw.substring(0, 4) + "-" + raw.substring(4, 8) + "-" + raw.substring(8, 12);
    return licenses.findAll().stream().anyMatch(item -> key.equals(item.getLicenseKey())) ? newKey() : key;
  }

  private String combinedCode(ClientAccount client) {
    String raw = (blank(client.getPartyCode()) + blank(client.getAreaCode())).replaceAll("[^A-Z0-9]", "");
    if (raw.length() < 4) raw = (raw + "TG01").replaceAll("[^A-Z0-9]", "");
    if (raw.length() > 16) raw = raw.substring(0, 16);
    String code = raw;
    int suffix = 2;
    while (clients.existsByCode(code)) {
      String tail = String.valueOf(suffix);
      code = raw.substring(0, Math.min(raw.length(), 16 - tail.length())) + tail;
      suffix += 1;
    }
    return code;
  }

  private String codeOf(String value, int min) {
    String code = clean(value).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    if (min > 0 && (code.length() < min || code.length() > 8)) {
      throw new IllegalArgumentException("Use 2 to 8 letters or numbers");
    }
    return code.length() > 8 ? code.substring(0, 8) : code;
  }

  private String digits(String value) {
    return value == null ? "" : value.replaceAll("\\D", "");
  }

  private String clean(String value) {
    return value == null ? "" : value.trim();
  }

  private String blank(String value) {
    return value == null ? "" : value;
  }

  public record ClientView(long id, String code, String name, String kind, String organization, String contactName,
                           String contactPhone, String contactEmail, String status, String notes, String createdAt,
                           LicenseView license, SyncView sync, String partyCode, String districtName,
                           String constituencyName, String mandalName, String areaName, String areaKind,
                           String areaCode, String adminName, String adminMobile, String adminPin,
                           boolean mustChangePin, String stateName, String lokSabhaName) {
  }

  public record LicenseView(long id, long clientId, String clientName, String clientCode, String licenseKey,
                            String plan, int maxPhones, String validFrom, String validUntil, String effective) {
  }

  public record SyncView(int rev, int voters, int booths, int volunteers, String divisionName, String updatedAt,
                         int phones) {
  }

  public record ClientDetail(ClientView client, List<ActivityView> activity, List<HandsetView> phones, ProfileView profile) {
  }

  public record ProfileView(String symbolSerial, String voteLine, String clientPhoto, String symbolImage) {
  }

  public record ActivityView(String action, String deviceId, String detail, String at) {
  }

  public record HandsetView(String deviceId, String lastSeenAt) {
  }
}
