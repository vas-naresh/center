package com.divisionvoter.center.sync;

import com.divisionvoter.center.tenant.ClientAccount;
import com.divisionvoter.center.tenant.ClientRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RollService {
  private static final Pattern EPIC = Pattern.compile("\\b([A-Z]{3}\\d{7})\\b");
  private final ClientRepository clients;
  private final SyncDocumentRepository documents;
  private final ObjectMapper json;
  private final DivisionRollService divisionRolls;
  private final DataFormatter formatter = new DataFormatter();

  public RollService(ClientRepository clients, SyncDocumentRepository documents, ObjectMapper json,
                     DivisionRollService divisionRolls) {
    this.clients = clients;
    this.documents = documents;
    this.json = json;
    this.divisionRolls = divisionRolls;
  }

  @Transactional
  public void seed(ClientAccount client, List<Map<String, String>> booths) {
    Map<String, Object> state = load(client);
    long stamp = Instant.now().toEpochMilli();
    overlayClientSetup(client, state);
    Map<String, Object> division = map(state.get("division"));
    division.put("updatedAt", stamp);
    state.put("division", division);
    if (client.getAdminMobile() != null && !client.getAdminMobile().isBlank()) {
      List<Map<String, Object>> admins = new ArrayList<>();
      Map<String, Object> admin = new LinkedHashMap<>();
      String pin = blank(client.getAdminPin());
      if (pin.isEmpty()) pin = existingAdminPin(state, client.getAdminMobile());
      if (pin.isEmpty()) pin = "1234";
      admin.put("name", blank(client.getAdminName()));
      admin.put("mobile", client.getAdminMobile());
      admin.put("pin", pin);
      admin.put("active", true);
      admin.put("updatedAt", stamp);
      admins.add(admin);
      state.put("admins", admins);
    }
    if (booths != null) {
      for (Map<String, String> booth : booths) {
        String number = boothNo(booth.get("number"));
        if (number.isEmpty() || "#".equals(number)) continue;
        upsertBooth(state, number, blank(booth.get("name")), stamp);
      }
    }
    save(client, state, stamp);
    divisionRolls.share(client, false);
  }

  @Transactional
  public void rememberAdminPin(ClientAccount client, String pin) {
    Map<String, Object> state = load(client);
    long stamp = Instant.now().toEpochMilli();
    List<Map<String, Object>> admins = list(state.get("admins"));
    Map<String, Object> admin = null;
    for (Map<String, Object> item : admins) {
      if (client.getAdminMobile().equals(String.valueOf(item.get("mobile")))) admin = item;
    }
    if (admin == null) {
      admin = new LinkedHashMap<>();
      admins.add(admin);
    }
    admin.put("name", blank(client.getAdminName()));
    admin.put("mobile", client.getAdminMobile());
    admin.put("pin", pin);
    admin.put("active", true);
    admin.put("updatedAt", stamp);
    state.put("admins", admins);
    save(client, state, stamp);
  }

  private String existingAdminPin(Map<String, Object> state, String mobile) {
    for (Map<String, Object> item : list(state.get("admins"))) {
      if (mobile.equals(String.valueOf(item.get("mobile")))) return blank(String.valueOf(item.get("pin")));
    }
    return "";
  }

  @Transactional(readOnly = true)
  public Map<String, Object> summary(long clientId) {
    ClientAccount client = require(clientId);
    Map<String, Object> state = readOnly(client);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("admins", state.getOrDefault("admins", List.of()));
    body.put("booths", state.getOrDefault("booths", List.of()));
    body.put("volunteers", state.getOrDefault("volunteers", List.of()));
    body.put("voters", list(state.get("voters")).size());
    return body;
  }

  @Transactional
  public Map<String, Object> addVolunteer(long clientId, String name, String mobile, String pin, List<String> booths) {
    ClientAccount client = require(clientId);
    String cleanName = required(name, "Volunteer name is required");
    String cleanMobile = digits(mobile);
    if (cleanMobile.length() != 10) throw new IllegalArgumentException("Volunteer username must be a 10-digit mobile");
    String cleanPin = pin == null || pin.isBlank() ? "1234" : pin.trim();
    if (!cleanPin.matches("\\d{4}")) throw new IllegalArgumentException("Password must be 4 digits");
    Map<String, Object> state = load(client);
    long stamp = Instant.now().toEpochMilli();
    List<Map<String, Object>> volunteers = list(state.get("volunteers"));
    Map<String, Object> existing = null;
    for (Map<String, Object> volunteer : volunteers) {
      if (cleanMobile.equals(digits(String.valueOf(volunteer.get("mobile"))))) existing = volunteer;
    }
    if (existing == null) {
      existing = new LinkedHashMap<>();
      existing.put("id", nextId(state));
      existing.put("uid", "vol-" + stamp);
      volunteers.add(existing);
    }
    existing.put("name", cleanName);
    existing.put("mobile", cleanMobile);
    existing.put("pin", cleanPin);
    existing.put("booths", booths == null ? List.of() : booths.stream().map(this::boothNo).filter(item -> !item.isBlank()).toList());
    existing.put("active", true);
    existing.put("updatedAt", stamp);
    state.put("volunteers", volunteers);
    save(client, state, stamp);
    return existing;
  }

  @Transactional
  public Map<String, Object> importFile(long clientId, String boothNumber, String boothName, String mode, MultipartFile file) throws Exception {
    ClientAccount client = require(clientId);
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose an Excel or PDF file");
    String number = boothNo(boothNumber);
    if (number.isBlank() || "#".equals(number)) throw new IllegalArgumentException("Choose a booth number");
    String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
    List<Map<String, String>> rows;
    if (filename.endsWith(".pdf")) rows = readPdf(file.getBytes());
    else if (filename.endsWith(".csv")) rows = readCsv(new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8));
    else rows = readExcel(file.getBytes());
    if (rows.isEmpty()) {
      throw new IllegalArgumentException(filename.endsWith(".pdf")
          ? "This PDF has no readable voter rows. Upload the Excel sheet, or a text PDF that contains EPIC numbers."
          : "The sheet has no voter rows");
    }
    Map<String, Object> state = load(client);
    long stamp = Instant.now().toEpochMilli();
    upsertBooth(state, number, boothName == null || boothName.isBlank() ? "Polling Booth " + number : boothName.trim(), stamp);
    List<Map<String, Object>> voters = list(state.get("voters"));
    Map<String, Object> tombstones = map(state.get("tombstones"));
    Map<String, Object> voterTombstones = map(tombstones.get("voters"));
    if ("replace".equalsIgnoreCase(mode)) {
      List<Map<String, Object>> kept = new ArrayList<>();
      for (Map<String, Object> voter : voters) {
        if (number.equals(String.valueOf(voter.get("booth")))) voterTombstones.put(voterKey(voter), stamp);
        else kept.add(voter);
      }
      voters = kept;
    }
    int added = 0;
    int updated = 0;
    long rowStamp = stamp + 1;
    int index = 0;
    for (Map<String, String> row : rows) {
      index += 1;
      String epic = text(row, "epic");
      String person = text(row, "name");
      if (epic.isBlank() && person.isBlank()) continue;
      Map<String, Object> voter = findByEpic(voters, epic);
      boolean fresh = voter == null;
      if (fresh) {
        voter = new LinkedHashMap<>();
        voter.put("id", nextId(state));
        voter.put("uid", "vot-" + stamp + "-" + index);
        voter.put("status", "not_yet_met");
        voter.put("notes", "");
        voter.put("voted", false);
        voters.add(voter);
        added += 1;
      } else {
        updated += 1;
      }
      voter.put("booth", number);
      if (!text(row, "serial").isBlank()) voter.put("serial", text(row, "serial"));
      voter.put("epic", epic.isBlank() ? "TEMP-" + index : epic.toUpperCase(Locale.ROOT));
      if (!person.isBlank()) voter.put("name", person);
      else if (fresh) voter.put("name", "Unnamed voter");
      if (!text(row, "relName").isBlank()) voter.put("relName", text(row, "relName"));
      if (!text(row, "relation").isBlank()) voter.put("relation", text(row, "relation"));
      if (!text(row, "house").isBlank()) voter.put("house", text(row, "house"));
      if (!text(row, "age").isBlank()) voter.put("age", text(row, "age"));
      if (!text(row, "gender").isBlank()) voter.put("gender", gender(text(row, "gender")));
      String mobile = digits(text(row, "mobile"));
      if (!mobile.isBlank()) {
        voter.put("mobile", mobile);
        voter.put("fieldUpdatedAt", rowStamp);
      } else if (fresh) {
        voter.put("mobile", "");
        voter.put("fieldUpdatedAt", rowStamp);
      }
      voter.put("rollUpdatedAt", rowStamp);
      voter.put("updatedAt", rowStamp);
    }
    tombstones.put("voters", voterTombstones);
    state.put("tombstones", tombstones);
    state.put("voters", voters);
    save(client, state, stamp);
    divisionRolls.share(client, true);
    return Map.of("booth", number, "added", added, "updated", updated, "read", rows.size());
  }

  private List<Map<String, String>> readExcel(byte[] bytes) throws Exception {
    try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
      Sheet sheet = workbook.getSheetAt(0);
      Row header = sheet.getRow(0);
      if (header == null) return List.of();
      List<String> titles = new ArrayList<>();
      for (Cell cell : header) titles.add(headerKey(formatter.formatCellValue(cell)));
      List<Map<String, String>> rows = new ArrayList<>();
      for (int i = 1; i <= sheet.getLastRowNum(); i++) {
        Row row = sheet.getRow(i);
        if (row == null) continue;
        Map<String, String> mapped = new LinkedHashMap<>();
        for (int c = 0; c < titles.size(); c++) {
          Cell cell = row.getCell(c);
          mapped.put(titles.get(c), cell == null ? "" : formatter.formatCellValue(cell).trim());
        }
        rows.add(normalize(mapped));
      }
      return rows;
    }
  }

  private List<Map<String, String>> readCsv(String text) {
    String[] lines = text.split("\\R");
    if (lines.length < 2) return List.of();
    String[] titles = lines[0].split(",", -1);
    List<Map<String, String>> rows = new ArrayList<>();
    for (int i = 1; i < lines.length; i++) {
      if (lines[i].isBlank()) continue;
      String[] cells = lines[i].split(",", -1);
      Map<String, String> mapped = new LinkedHashMap<>();
      for (int c = 0; c < titles.length && c < cells.length; c++) mapped.put(headerKey(titles[c]), cells[c].trim());
      rows.add(normalize(mapped));
    }
    return rows;
  }

  private List<Map<String, String>> readPdf(byte[] bytes) throws Exception {
    String text;
    try (PDDocument document = PDDocument.load(bytes)) {
      text = new PDFTextStripper().getText(document);
    }
    List<Map<String, String>> rows = new ArrayList<>();
    for (String line : text.split("\\R")) {
      Matcher matcher = EPIC.matcher(line.toUpperCase(Locale.ROOT));
      if (!matcher.find()) continue;
      String epic = matcher.group(1);
      String rest = line.replace(epic, " ").replaceAll("\\s+", " ").trim();
      Map<String, String> row = new LinkedHashMap<>();
      row.put("epic", epic);
      String[] parts = rest.split(" ");
      String serial = parts.length > 0 && parts[0].matches("\\d+") ? parts[0] : "";
      row.put("serial", serial);
      int start = serial.isBlank() ? 0 : 1;
      List<String> words = new ArrayList<>();
      for (int i = start; i < parts.length; i++) if (!parts[i].isBlank()) words.add(parts[i]);
      String age = "";
      String gender = "";
      if (!words.isEmpty() && words.get(words.size() - 1).matches("(?i)male|female|m|f|others")) {
        gender = words.remove(words.size() - 1);
      }
      if (!words.isEmpty() && words.get(words.size() - 1).matches("\\d{1,3}")) {
        age = words.remove(words.size() - 1);
      }
      String name = String.join(" ", words);
      row.put("name", name);
      row.put("age", age);
      row.put("gender", gender);
      row.put("relName", "");
      row.put("relation", "");
      row.put("house", "");
      row.put("mobile", "");
      rows.add(row);
    }
    return rows;
  }

  private Map<String, String> normalize(Map<String, String> row) {
    Map<String, String> out = new LinkedHashMap<>();
    out.put("serial", first(row, "serial number", "serial no", "serial"));
    out.put("epic", first(row, "epic number", "epic no", "epic"));
    out.put("name", first(row, "name", "voter name"));
    out.put("relName", first(row, "father husband mother name", "relative name", "relative"));
    out.put("relation", first(row, "relation"));
    out.put("house", first(row, "house number address", "house no", "house", "address"));
    out.put("age", first(row, "age"));
    out.put("gender", first(row, "gender", "sex"));
    out.put("mobile", first(row, "mobile number", "mobile no", "mobile", "phone"));
    return out;
  }

  private String first(Map<String, String> row, String... names) {
    for (String name : names) {
      String value = row.get(headerKey(name));
      if (value != null && !value.isBlank()) return value.trim();
    }
    return "";
  }

  private void upsertBooth(Map<String, Object> state, String number, String name, long stamp) {
    List<Map<String, Object>> booths = list(state.get("booths"));
    Map<String, Object> found = null;
    for (Map<String, Object> booth : booths) {
      if (number.equalsIgnoreCase(String.valueOf(booth.get("number")))) found = booth;
    }
    if (found == null) {
      found = new LinkedHashMap<>();
      found.put("number", number);
      booths.add(found);
    }
    found.put("name", name == null || name.isBlank() ? "Polling Booth " + number : name);
    found.put("updated", "From desk");
    found.put("updatedAt", stamp);
    state.put("booths", booths);
  }

  private Map<String, Object> load(ClientAccount client) {
    SyncDocument document = documents.lockByClientId(client.getId()).orElse(null);
    if (document == null || document.getStateJson() == null || document.getStateJson().isBlank()) return emptyState();
    try {
      return json.readValue(document.getStateJson(), new TypeReference<>() {});
    } catch (Exception error) {
      return emptyState();
    }
  }

  private Map<String, Object> readOnly(ClientAccount client) {
    SyncDocument document = documents.findByClientId(client.getId()).orElse(null);
    if (document == null || document.getStateJson() == null) return emptyState();
    try {
      return json.readValue(document.getStateJson(), new TypeReference<>() {});
    } catch (Exception error) {
      return emptyState();
    }
  }

  private void save(ClientAccount client, Map<String, Object> state, long stamp) {
    SyncDocument document = documents.lockByClientId(client.getId()).orElse(null);
    if (document == null) {
      document = new SyncDocument();
      document.setClient(client);
      document.setRev(1);
    } else {
      document.setRev(document.getRev() + 1);
    }
    try {
      document.setStateJson(json.writeValueAsString(state));
    } catch (Exception error) {
      throw new IllegalArgumentException("Could not store the roll");
    }
    document.setVoterCount(list(state.get("voters")).size());
    document.setBoothCount(list(state.get("booths")).size());
    document.setVolunteerCount(list(state.get("volunteers")).size());
    document.setDivisionName(String.valueOf(map(state.get("division")).getOrDefault("name", "")));
    document.setUpdatedAt(Instant.ofEpochMilli(stamp));
    documents.save(document);
  }

  private Map<String, Object> emptyState() {
    Map<String, Object> state = new LinkedHashMap<>();
    state.put("division", new LinkedHashMap<>());
    state.put("booths", new ArrayList<>());
    state.put("volunteers", new ArrayList<>());
    state.put("voters", new ArrayList<>());
    state.put("admins", new ArrayList<>());
    Map<String, Object> tombstones = new LinkedHashMap<>();
    tombstones.put("booths", new LinkedHashMap<>());
    tombstones.put("volunteers", new LinkedHashMap<>());
    tombstones.put("voters", new LinkedHashMap<>());
    state.put("tombstones", tombstones);
    return state;
  }

  private ClientAccount require(long id) {
    return clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client not found"));
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> list(Object value) {
    if (!(value instanceof List<?> raw)) return new ArrayList<>();
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object item : raw) {
      if (item instanceof Map<?, ?> map) out.add(new LinkedHashMap<>((Map<String, Object>) map));
    }
    return out;
  }

  @SuppressWarnings("unchecked")
  public void overlayClientSetup(ClientAccount client, Map<String, Object> state) {
    Map<String, Object> division = map(state.get("division"));
    String name = blank(client.getAreaName());
    if (name.isEmpty()) name = blank(client.getName());
    if (!name.isEmpty()) division.put("name", name);
    String area = path(client);
    if (!area.isEmpty()) division.put("area", area);
    division.put("state", blank(client.getStateName()).isEmpty() ? "Telangana" : client.getStateName().trim());
    division.put("lokSabha", blank(client.getLokSabhaName()));
    division.put("constituency", blank(client.getConstituencyName()));
    division.put("mandal", blank(client.getMandalName()));
    division.put("areaKind", "WARD".equals(client.getAreaKind()) ? "WARD" : "DIVISION");
    if (!blank(client.getSymbolSerial()).isEmpty()) division.put("symbolSerial", client.getSymbolSerial().trim());
    if (!blank(client.getVoteLine()).isEmpty()) division.put("voteLine", client.getVoteLine().trim());
    if (!blank(client.getClientPhoto()).isEmpty()) division.put("clientPhoto", client.getClientPhoto());
    if (!blank(client.getSymbolImage()).isEmpty()) division.put("symbolImage", client.getSymbolImage());
    Object voteLine = division.get("voteLine");
    if (voteLine == null || blank(String.valueOf(voteLine)).isEmpty()) division.put("voteLine", "Vote for me");
    state.put("division", division);
  }

  @Transactional
  public void publishDivision(ClientAccount client) {
    Map<String, Object> state = load(client);
    long stamp = Instant.now().toEpochMilli();
    overlayClientSetup(client, state);
    Map<String, Object> division = map(state.get("division"));
    division.put("updatedAt", stamp);
    state.put("division", division);
    save(client, state, stamp);
  }

  private Map<String, Object> map(Object value) {
    if (value instanceof Map<?, ?> raw) return new LinkedHashMap<>((Map<String, Object>) raw);
    return new LinkedHashMap<>();
  }

  private Map<String, Object> findByEpic(List<Map<String, Object>> voters, String epic) {
    if (epic == null || epic.isBlank()) return null;
    for (Map<String, Object> voter : voters) {
      if (epic.equalsIgnoreCase(String.valueOf(voter.get("epic")))) return voter;
    }
    return null;
  }

  private int nextId(Map<String, Object> state) {
    int max = 1000;
    for (Map<String, Object> voter : list(state.get("voters"))) max = Math.max(max, number(voter.get("id")));
    for (Map<String, Object> volunteer : list(state.get("volunteers"))) max = Math.max(max, number(volunteer.get("id")));
    return max + 1;
  }

  private int number(Object value) {
    if (value instanceof Number number) return number.intValue();
    try { return Integer.parseInt(String.valueOf(value)); } catch (Exception error) { return 0; }
  }

  private String voterKey(Map<String, Object> voter) {
    String epic = String.valueOf(voter.getOrDefault("epic", "")).trim().toUpperCase(Locale.ROOT);
    if (!epic.isBlank() && !epic.startsWith("TEMP-")) return "e:" + epic;
    return "u:" + voter.getOrDefault("uid", voter.getOrDefault("id", ""));
  }

  private String path(ClientAccount client) {
    List<String> parts = new ArrayList<>();
    if (client.getDistrictName() != null && !client.getDistrictName().isBlank()) parts.add(client.getDistrictName());
    if (client.getConstituencyName() != null && !client.getConstituencyName().isBlank()) parts.add(client.getConstituencyName());
    if (client.getMandalName() != null && !client.getMandalName().isBlank()) parts.add(client.getMandalName());
    if (client.getAreaName() != null && !client.getAreaName().isBlank()) parts.add(client.getAreaName());
    return String.join(" · ", parts);
  }

  private String boothNo(String raw) {
    String value = raw == null ? "" : raw.trim();
    if (value.isEmpty()) return "";
    return value.startsWith("#") ? value : "#" + value;
  }

  private String headerKey(String key) {
    return String.valueOf(key == null ? "" : key).trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").replaceAll("\\s+", " ").trim();
  }

  private String gender(String raw) {
    if (raw.toUpperCase(Locale.ROOT).startsWith("F")) return "Female";
    if (raw.toUpperCase(Locale.ROOT).startsWith("M")) return "Male";
    return raw;
  }

  private String digits(String value) {
    return value == null ? "" : value.replaceAll("\\D", "");
  }

  private String text(Map<String, String> row, String key) {
    String value = row.get(key);
    return value == null ? "" : value.trim();
  }

  private String blank(String value) {
    return value == null ? "" : value.trim();
  }

  private String required(String value, String message) {
    String text = blank(value);
    if (text.isEmpty()) throw new IllegalArgumentException(message);
    return text;
  }
}
