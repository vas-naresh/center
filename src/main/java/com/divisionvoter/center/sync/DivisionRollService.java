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
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class DivisionRollService implements CommandLineRunner {
  private final DivisionRollRepository rolls;
  private final ClientRepository clients;
  private final SyncDocumentRepository documents;
  private final ObjectMapper json;
  private final DataFormatter formatter = new DataFormatter();

  public DivisionRollService(DivisionRollRepository rolls, ClientRepository clients,
                             SyncDocumentRepository documents, ObjectMapper json) {
    this.rolls = rolls;
    this.clients = clients;
    this.documents = documents;
    this.json = json;
  }

  @Override
  @Transactional
  public void run(String... args) {
    for (ClientAccount client : clients.findAll()) captureExisting(client);
  }

  @Transactional
  public void captureExisting(ClientAccount client) {
    if (placeKey(client).endsWith("|")) return;
    DivisionRoll roll = ensure(client);
    if (roll.isConfigured()) return;
    Map<String, Object> state = read(client);
    if (list(state.get("booths")).isEmpty()) return;
    writeMaster(roll, state, "CLIENT");
  }

  @Transactional
  public boolean blend(ClientAccount client, Map<String, Object> state) {
    if (placeKey(client).endsWith("|")) return false;
    int phoneVoters = list(state.get("voters")).size();
    int phoneBooths = list(state.get("booths")).size();
    if (phoneBooths == 0 && phoneVoters == 0) return false;
    DivisionRoll roll = ensure(client);
    int masterVoters = list(readJson(roll.getVotersJson())).size();
    if (phoneVoters > 0 && phoneVoters >= masterVoters) {
      writeMaster(roll, state, "CLIENT");
      return false;
    }
    if (!roll.isConfigured()) {
      if (phoneBooths == 0) return false;
      writeMaster(roll, state, "CLIENT");
      return false;
    }
    return apply(roll, state);
  }

  @Transactional
  public void share(ClientAccount client, boolean replaceMaster) {
    if (placeKey(client).endsWith("|")) return;
    DivisionRoll roll = ensure(client);
    Map<String, Object> state = read(client);
    if (replaceMaster || !roll.isConfigured()) {
      if (!list(state.get("booths")).isEmpty()) writeMaster(roll, state, replaceMaster ? "WEB" : "CLIENT");
    }
    if (!roll.isConfigured()) return;
    fanOut(roll);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> totals(long clientCount, long phoneVoters) {
    long voters = 0;
    for (DivisionRoll roll : rolls.findByConfiguredTrue()) voters += list(readJson(roll.getVotersJson())).size();
    if (voters == 0) voters = phoneVoters;
    long mobiles = 0;
    for (SyncDocument document : documents.findAll()) {
      for (Map<String, Object> voter : list(readState(document).get("voters"))) {
        if (digits(String.valueOf(voter.get("mobile"))).length() >= 10) mobiles += 1;
      }
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("clients", clientCount);
    body.put("divisions", rolls.countByConfiguredTrue());
    body.put("voters", voters);
    body.put("mobiles", mobiles);
    return body;
  }

  @Transactional
  public Map<String, Object> open(Map<String, String> body) {
    String code = blank(body.get("code"), blank(body.get("name"), ""));
    String key = norm(body.get("lokSabha")) + "|" + norm(body.get("assembly")) + "|" + norm(code);
    if (key.endsWith("|")) throw new IllegalArgumentException("Choose Lok Sabha, Assembly, and division");
    DivisionRoll roll = rolls.findByPlaceKey(key).orElseGet(() -> {
      DivisionRoll created = new DivisionRoll();
      created.setPlaceKey(key);
      created.setStateName("Telangana");
      created.setLokSabhaName(blank(body.get("lokSabha"), ""));
      created.setAssemblyName(blank(body.get("assembly"), ""));
      created.setMandalName(blank(body.get("mandal"), ""));
      created.setAreaName(blank(body.get("name"), ""));
      created.setAreaKind("WARD".equalsIgnoreCase(body.get("kind")) ? "WARD" : "DIVISION");
      created.setAreaCode(blank(body.get("code"), ""));
      created.setConfigured(false);
      created.setUpdatedAt(Instant.now());
      return rolls.save(created);
    });
    return brief(roll);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listRolls() {
    return rolls.findAllByOrderByLokSabhaNameAscAssemblyNameAscAreaNameAsc().stream().map(this::brief).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> detail(long id) {
    DivisionRoll roll = require(id);
    List<Map<String, Object>> booths = list(readJson(roll.getBoothsJson()));
    List<Map<String, Object>> voters = list(readJson(roll.getVotersJson()));
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> booth : booths) {
      String number = String.valueOf(booth.get("number"));
      long count = voters.stream().filter(voter -> number.equals(String.valueOf(voter.get("booth")))).count();
      Map<String, Object> row = new LinkedHashMap<>(booth);
      row.put("voters", count);
      rows.add(row);
    }
    Map<String, Object> body = brief(roll);
    body.put("booths", rows);
    body.put("voters", voters);
    return body;
  }

  @Transactional
  public Map<String, Object> importBooth(long id, String boothNumber, String boothName, MultipartFile file) throws Exception {
    DivisionRoll roll = require(id);
    if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose an Excel file");
    String number = boothNo(boothNumber);
    if (number.isBlank()) throw new IllegalArgumentException("Enter the booth number");
    List<Map<String, String>> rows = readExcel(file.getBytes());
    if (rows.isEmpty()) throw new IllegalArgumentException("The sheet has no voter rows");
    List<Map<String, Object>> booths = list(readJson(roll.getBoothsJson()));
    List<Map<String, Object>> voters = list(readJson(roll.getVotersJson()));
    voters.removeIf(voter -> number.equals(String.valueOf(voter.get("booth"))));
    upsertBooth(booths, number, boothName);
    int added = 0;
    for (Map<String, String> row : rows) {
      String name = row.getOrDefault("name", "").trim();
      String epic = row.getOrDefault("epic", "").trim().toUpperCase(Locale.ROOT);
      if (name.isEmpty() && epic.isEmpty()) continue;
      Map<String, Object> voter = new LinkedHashMap<>();
      voter.put("booth", number);
      voter.put("serial", row.getOrDefault("serial", ""));
      voter.put("epic", epic.isEmpty() ? "" : epic);
      voter.put("name", name.isEmpty() ? "Unnamed voter" : name);
      voter.put("relName", row.getOrDefault("relName", ""));
      voter.put("relation", row.getOrDefault("relation", ""));
      voter.put("house", row.getOrDefault("house", ""));
      voter.put("age", row.getOrDefault("age", ""));
      voter.put("gender", row.getOrDefault("gender", ""));
      voters.add(voter);
      added += 1;
    }
    store(roll, booths, voters, "WEB");
    fanOut(roll);
    return Map.of("booth", number, "added", added);
  }

  @Transactional
  public void removeBooth(long id, String number) {
    DivisionRoll roll = require(id);
    String booth = boothNo(number);
    List<Map<String, Object>> booths = list(readJson(roll.getBoothsJson()));
    booths.removeIf(item -> booth.equals(String.valueOf(item.get("number"))));
    List<Map<String, Object>> voters = list(readJson(roll.getVotersJson()));
    voters.removeIf(voter -> booth.equals(String.valueOf(voter.get("booth"))));
    store(roll, booths, voters, roll.getSource() == null ? "WEB" : roll.getSource());
    fanOut(roll);
  }

  @Transactional
  public void editVoter(long id, String epic, Map<String, String> fields) {
    DivisionRoll roll = require(id);
    String key = epic == null ? "" : epic.trim().toUpperCase(Locale.ROOT);
    if (key.isBlank()) throw new IllegalArgumentException("Choose a voter");
    List<Map<String, Object>> voters = list(readJson(roll.getVotersJson()));
    Map<String, Object> found = null;
    for (Map<String, Object> voter : voters) {
      if (key.equals(String.valueOf(voter.get("epic")).toUpperCase(Locale.ROOT))) found = voter;
    }
    if (found == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Voter not found");
    copyBasic(found, fields);
    store(roll, list(readJson(roll.getBoothsJson())), voters, roll.getSource() == null ? "WEB" : roll.getSource());
    fanOut(roll);
  }

  private void fanOut(DivisionRoll roll) {
    for (ClientAccount client : clients.findAll()) {
      if (!roll.getPlaceKey().equals(placeKey(client))) continue;
      Map<String, Object> state = read(client);
      if (apply(roll, state)) save(client, state);
    }
  }

  private boolean apply(DivisionRoll roll, Map<String, Object> state) {
    List<Map<String, Object>> masterBooths = list(readJson(roll.getBoothsJson()));
    List<Map<String, Object>> masterVoters = list(readJson(roll.getVotersJson()));
    if (masterVoters.isEmpty() || masterVoters.size() < list(state.get("voters")).size()) return false;
    Map<String, Map<String, Object>> own = new LinkedHashMap<>();
    for (Map<String, Object> voter : list(state.get("voters"))) {
      String epic = String.valueOf(voter.getOrDefault("epic", "")).trim().toUpperCase(Locale.ROOT);
      if (!epic.isEmpty()) own.put(epic, voter);
    }
    List<Map<String, Object>> voters = new ArrayList<>();
    long next = 1;
    for (Map<String, Object> source : masterVoters) {
      String epic = String.valueOf(source.getOrDefault("epic", "")).trim().toUpperCase(Locale.ROOT);
      Map<String, Object> kept = epic.isEmpty() ? null : own.get(epic);
      Map<String, Object> voter = new LinkedHashMap<>();
      voter.put("booth", source.get("booth"));
      voter.put("serial", source.getOrDefault("serial", ""));
      voter.put("epic", epic);
      voter.put("name", source.getOrDefault("name", ""));
      voter.put("relName", source.getOrDefault("relName", ""));
      voter.put("relation", source.getOrDefault("relation", ""));
      voter.put("house", source.getOrDefault("house", ""));
      voter.put("age", source.getOrDefault("age", ""));
      voter.put("gender", source.getOrDefault("gender", ""));
      if (kept != null) {
        voter.put("id", kept.get("id"));
        voter.put("uid", kept.get("uid"));
        voter.put("mobile", kept.getOrDefault("mobile", ""));
        voter.put("status", kept.getOrDefault("status", "not_yet_met"));
        voter.put("notes", kept.getOrDefault("notes", ""));
        voter.put("voted", kept.getOrDefault("voted", false));
      } else {
        voter.put("id", next++);
        voter.put("uid", "vot-shared-" + epic);
        voter.put("mobile", "");
        voter.put("status", "not_yet_met");
        voter.put("notes", "");
        voter.put("voted", false);
      }
      voters.add(voter);
    }
    state.put("booths", masterBooths);
    state.put("voters", voters);
    return true;
  }

  private void writeMaster(DivisionRoll roll, Map<String, Object> state, String source) {
    List<Map<String, Object>> booths = new ArrayList<>();
    for (Map<String, Object> booth : list(state.get("booths"))) {
      Map<String, Object> copy = new LinkedHashMap<>();
      copy.put("number", String.valueOf(booth.getOrDefault("number", "")));
      copy.put("name", String.valueOf(booth.getOrDefault("name", "")));
      booths.add(copy);
    }
    List<Map<String, Object>> voters = new ArrayList<>();
    for (Map<String, Object> voter : list(state.get("voters"))) {
      Map<String, Object> copy = new LinkedHashMap<>();
      copy.put("booth", voter.getOrDefault("booth", ""));
      copy.put("serial", voter.getOrDefault("serial", ""));
      copy.put("epic", String.valueOf(voter.getOrDefault("epic", "")).toUpperCase(Locale.ROOT));
      copy.put("name", voter.getOrDefault("name", ""));
      copy.put("relName", voter.getOrDefault("relName", ""));
      copy.put("relation", voter.getOrDefault("relation", ""));
      copy.put("house", voter.getOrDefault("house", ""));
      copy.put("age", voter.getOrDefault("age", ""));
      copy.put("gender", voter.getOrDefault("gender", ""));
      voters.add(copy);
    }
    store(roll, booths, voters, source);
  }

  private void store(DivisionRoll roll, List<Map<String, Object>> booths, List<Map<String, Object>> voters, String source) {
    try {
      roll.setBoothsJson(json.writeValueAsString(booths));
      roll.setVotersJson(json.writeValueAsString(voters));
    } catch (Exception error) {
      throw new IllegalArgumentException("Could not store the division roll");
    }
    roll.setConfigured(!booths.isEmpty());
    roll.setSource(source);
    roll.setUpdatedAt(Instant.now());
    rolls.save(roll);
  }

  private DivisionRoll ensure(ClientAccount client) {
    String key = placeKey(client);
    return rolls.findByPlaceKey(key).orElseGet(() -> {
      DivisionRoll roll = new DivisionRoll();
      roll.setPlaceKey(key);
      roll.setStateName(blank(client.getStateName(), "Telangana"));
      roll.setLokSabhaName(blank(client.getLokSabhaName(), ""));
      roll.setAssemblyName(blank(client.getConstituencyName(), ""));
      roll.setMandalName(blank(client.getMandalName(), ""));
      roll.setAreaName(blank(client.getAreaName(), client.getName()));
      roll.setAreaKind("WARD".equals(client.getAreaKind()) ? "WARD" : "DIVISION");
      roll.setAreaCode(blank(client.getAreaCode(), ""));
      roll.setConfigured(false);
      roll.setUpdatedAt(Instant.now());
      return rolls.save(roll);
    });
  }

  private void save(ClientAccount client, Map<String, Object> state) {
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
      throw new IllegalArgumentException("Could not store the client roll");
    }
    document.setVoterCount(list(state.get("voters")).size());
    document.setBoothCount(list(state.get("booths")).size());
    document.setVolunteerCount(list(state.get("volunteers")).size());
    Object division = state.get("division");
    String name = "";
    if (division instanceof Map<?, ?> map && map.get("name") != null) name = String.valueOf(map.get("name"));
    document.setDivisionName(name);
    document.setUpdatedAt(Instant.now());
    documents.save(document);
  }

  private Map<String, Object> read(ClientAccount client) {
    SyncDocument document = documents.findByClientId(client.getId()).orElse(null);
    return readState(document);
  }

  private Map<String, Object> readState(SyncDocument document) {
    if (document == null || document.getStateJson() == null || document.getStateJson().isBlank()) {
      Map<String, Object> state = new LinkedHashMap<>();
      state.put("division", new LinkedHashMap<>());
      state.put("booths", new ArrayList<>());
      state.put("voters", new ArrayList<>());
      state.put("volunteers", new ArrayList<>());
      state.put("admins", new ArrayList<>());
      return state;
    }
    try {
      return json.readValue(document.getStateJson(), new TypeReference<>() {});
    } catch (Exception error) {
      return new LinkedHashMap<>();
    }
  }

  private Object readJson(String raw) {
    if (raw == null || raw.isBlank()) return List.of();
    try {
      return json.readValue(raw, new TypeReference<List<Map<String, Object>>>() {});
    } catch (Exception error) {
      return List.of();
    }
  }

  private Map<String, Object> brief(DivisionRoll roll) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("id", roll.getId());
    row.put("state", blank(roll.getStateName(), "Telangana"));
    row.put("lokSabha", blank(roll.getLokSabhaName(), ""));
    row.put("assembly", blank(roll.getAssemblyName(), ""));
    row.put("mandal", blank(roll.getMandalName(), ""));
    row.put("division", blank(roll.getAreaName(), ""));
    row.put("kind", blank(roll.getAreaKind(), "DIVISION"));
    row.put("code", blank(roll.getAreaCode(), ""));
    row.put("configured", roll.isConfigured());
    row.put("source", blank(roll.getSource(), ""));
    row.put("booths", list(readJson(roll.getBoothsJson())).size());
    row.put("voters", list(readJson(roll.getVotersJson())).size());
    return row;
  }

  private DivisionRoll require(long id) {
    return rolls.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Division roll not found"));
  }

  private String placeKey(ClientAccount client) {
    String code = blank(client.getAreaCode(), blank(client.getAreaName(), ""));
    return norm(client.getLokSabhaName()) + "|" + norm(client.getConstituencyName()) + "|" + norm(code);
  }

  private void copyBasic(Map<String, Object> voter, Map<String, String> fields) {
    for (String key : List.of("serial", "name", "relName", "relation", "house", "age", "gender")) {
      if (fields.get(key) != null) voter.put(key, fields.get(key).trim());
    }
  }

  private void upsertBooth(List<Map<String, Object>> booths, String number, String name) {
    Map<String, Object> found = null;
    for (Map<String, Object> booth : booths) {
      if (number.equals(String.valueOf(booth.get("number")))) found = booth;
    }
    if (found == null) {
      found = new LinkedHashMap<>();
      found.put("number", number);
      booths.add(found);
    }
    found.put("name", name == null || name.isBlank() ? "Polling Booth " + number : name.trim());
  }

  private List<Map<String, String>> readExcel(byte[] bytes) throws Exception {
    List<Map<String, String>> rows = new ArrayList<>();
    try (Workbook book = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
      Sheet sheet = book.getSheetAt(0);
      if (sheet == null || sheet.getPhysicalNumberOfRows() < 2) return rows;
      Row header = sheet.getRow(0);
      Map<Integer, String> titles = new LinkedHashMap<>();
      for (int c = 0; c < header.getLastCellNum(); c++) titles.put(c, headerKey(formatter.formatCellValue(header.getCell(c))));
      for (int r = 1; r <= sheet.getLastRowNum(); r++) {
        Row row = sheet.getRow(r);
        if (row == null) continue;
        Map<String, String> mapped = new LinkedHashMap<>();
        titles.forEach((index, title) -> mapped.put(title, formatter.formatCellValue(row.getCell(index)).trim()));
        Map<String, String> voter = new LinkedHashMap<>();
        voter.put("serial", first(mapped, "serial number", "serial no", "serial"));
        voter.put("epic", first(mapped, "epic number", "epic no", "epic"));
        voter.put("name", first(mapped, "name", "voter name"));
        voter.put("relName", first(mapped, "father husband mother name", "relative name", "relative"));
        voter.put("relation", first(mapped, "relation"));
        voter.put("house", first(mapped, "house number address", "house no", "house", "address"));
        voter.put("age", first(mapped, "age"));
        voter.put("gender", first(mapped, "gender", "sex"));
        rows.add(voter);
      }
    }
    return rows;
  }

  private String first(Map<String, String> row, String... names) {
    for (String name : names) {
      String value = row.get(headerKey(name));
      if (value != null && !value.isBlank()) return value.trim();
    }
    return "";
  }

  private String headerKey(String value) {
    return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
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

  private String boothNo(String value) {
    String text = value == null ? "" : value.trim();
    if (text.startsWith("#")) text = text.substring(1).trim();
    return text;
  }

  private String digits(String value) {
    return value == null ? "" : value.replaceAll("\\D", "");
  }

  private String norm(String value) {
    return blank(value, "").toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
  }

  private String blank(String value, String fallback) {
    if (value == null || value.isBlank() || "null".equals(value)) return fallback;
    return value.trim();
  }
}
