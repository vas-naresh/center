package com.divisionvoter.center.sync;

import com.divisionvoter.center.tenant.ClientAccount;
import com.divisionvoter.center.tenant.ClientRepository;
import com.divisionvoter.center.tenant.ClientService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PhoneSyncService {
  private final ClientRepository clients;
  private final ClientService catalog;
  private final SyncDocumentRepository documents;
  private final HandsetRepository handsets;
  private final SyncEventRepository events;
  private final ObjectMapper json;
  private final RollService rolls;
  private final DivisionRollService divisionRolls;

  public PhoneSyncService(ClientRepository clients, ClientService catalog, SyncDocumentRepository documents,
                          HandsetRepository handsets, SyncEventRepository events, ObjectMapper json,
                          RollService rolls, DivisionRollService divisionRolls) {
    this.clients = clients;
    this.catalog = catalog;
    this.documents = documents;
    this.handsets = handsets;
    this.events = events;
    this.json = json;
    this.rolls = rolls;
    this.divisionRolls = divisionRolls;
  }

  @Transactional
  public ResponseEntity<Map<String, Object>> pull(String rawCode, String device) {
    String code = normalize(rawCode);
    if (code == null) return ResponseEntity.badRequest().body(Map.of("error", "bad code"));
    ClientAccount client = clients.findByCode(code).orElse(null);
    if (client == null) return ResponseEntity.status(404).body(Map.of("error", "missing"));
    String blocked = catalog.gate(client);
    if (!blocked.isEmpty()) {
      record(client, "BLOCKED", device, blocked);
      return ResponseEntity.status(403).body(Map.of("error", "license", "message", blocked));
    }
    String deviceId = cleanDevice(device);
    if (!catalog.allowHandset(client, deviceId)) {
      record(client, "BLOCKED", deviceId, "Phone limit reached");
      return ResponseEntity.status(403).body(Map.of("error", "phones", "message", "Phone limit reached for this licence"));
    }
    SyncDocument document = documents.findByClientId(client.getId()).orElse(null);
    if (document == null) return ResponseEntity.status(404).body(Map.of("error", "missing"));
    touch(client, deviceId);
    record(client, "PULL", deviceId, "rev " + document.getRev());
    return ResponseEntity.ok(packet(document));
  }

  @Transactional
  public ResponseEntity<Map<String, Object>> push(String rawCode, Map<String, Object> body) {
    String code = normalize(rawCode);
    if (code == null) return ResponseEntity.badRequest().body(Map.of("error", "bad code"));
    if (body == null || !(body.get("state") instanceof Map<?, ?> rawState)) {
      return ResponseEntity.badRequest().body(Map.of("error", "bad state"));
    }
    ClientAccount client = clients.findByCode(code).orElse(null);
    if (client == null) {
      return ResponseEntity.status(403).body(Map.of(
          "error", "unlicensed",
          "message", "This client code is not registered"));
    }
    String blocked = catalog.gate(client);
    String deviceId = cleanDevice(body.get("deviceId"));
    if (!blocked.isEmpty()) {
      record(client, "BLOCKED", deviceId, blocked);
      return ResponseEntity.status(403).body(Map.of("error", "license", "message", blocked));
    }
    if (!catalog.allowHandset(client, deviceId)) {
      record(client, "BLOCKED", deviceId, "Phone limit reached");
      return ResponseEntity.status(403).body(Map.of("error", "phones", "message", "Phone limit reached for this licence"));
    }
    int base = number(body.get("baseRev"));
    SyncDocument document = documents.lockByClientId(client.getId()).orElse(null);
    if (document != null && base != document.getRev()) {
      record(client, "CONFLICT", deviceId, "base " + base + " server " + document.getRev());
      return ResponseEntity.status(409).body(packet(document));
    }
    boolean volunteer = "volunteer".equalsIgnoreCase(String.valueOf(body.get("role")));
    Map<String, Object> incoming = json.convertValue(rawState, new TypeReference<>() {});
    Map<String, Object> state;
    if (volunteer) {
      state = readState(document);
      rolls.overlayClientSetup(client, state);
      keepVolunteerFields(state, incoming);
    } else {
      state = unite(readState(document), incoming);
      rolls.overlayClientSetup(client, state);
      divisionRolls.blend(client, state);
    }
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
      return ResponseEntity.badRequest().body(Map.of("error", "bad state"));
    }
    document.setVoterCount(count(state.get("voters")));
    document.setBoothCount(count(state.get("booths")));
    document.setVolunteerCount(count(state.get("volunteers")));
    document.setDivisionName(divisionName(state.get("division")));
    document.setUpdatedAt(Instant.now());
    documents.save(document);
    touch(client, deviceId);
    record(client, "PUSH", deviceId, "rev " + document.getRev());
    return ResponseEntity.ok(packet(document));
  }

  private Map<String, Object> unite(Map<String, Object> current, Map<String, Object> incoming) {
    if (current == null || current.isEmpty()) return incoming;
    if (incoming == null || incoming.isEmpty()) return current;
    Map<String, Object> state = new LinkedHashMap<>();
    state.put("division", newer(mapOf(current.get("division")), mapOf(incoming.get("division"))));
    state.put("booths", uniteRows(maps(current.get("booths")), maps(incoming.get("booths")), "booth"));
    state.put("voters", uniteVoters(maps(current.get("voters")), maps(incoming.get("voters"))));
    state.put("volunteers", uniteRows(maps(current.get("volunteers")), maps(incoming.get("volunteers")), "volunteer"));
    state.put("admins", uniteRows(maps(current.get("admins")), maps(incoming.get("admins")), "admin"));
    state.put("tombstones", uniteTombstones(current.get("tombstones"), incoming.get("tombstones")));
    removeTombstoned(state);
    return state;
  }

  private List<Map<String, Object>> uniteRows(List<Map<String, Object>> current, List<Map<String, Object>> incoming, String kind) {
    java.util.LinkedHashMap<String, Map<String, Object>> rows = new java.util.LinkedHashMap<>();
    for (Map<String, Object> row : current) rows.put(rowKey(kind, row), row);
    for (Map<String, Object> row : incoming) {
      String key = rowKey(kind, row);
      rows.put(key, newer(rows.get(key), row));
    }
    return new java.util.ArrayList<>(rows.values());
  }

  private List<Map<String, Object>> uniteVoters(List<Map<String, Object>> current, List<Map<String, Object>> incoming) {
    java.util.LinkedHashMap<String, Map<String, Object>> rows = new java.util.LinkedHashMap<>();
    for (Map<String, Object> row : current) rows.put(rowKey("voter", row), row);
    for (Map<String, Object> row : incoming) {
      String key = rowKey("voter", row);
      Map<String, Object> have = rows.get(key);
      rows.put(key, have == null ? row : mergeVoter(have, row));
    }
    return new java.util.ArrayList<>(rows.values());
  }

  private Map<String, Object> mergeVoter(Map<String, Object> left, Map<String, Object> right) {
    Map<String, Object> roll = stamp(left, "rollUpdatedAt") >= stamp(right, "rollUpdatedAt") ? left : right;
    Map<String, Object> field = stamp(left, "fieldUpdatedAt") >= stamp(right, "fieldUpdatedAt") ? left : right;
    Map<String, Object> voter = new LinkedHashMap<>();
    voter.put("id", left.get("id") != null ? left.get("id") : right.get("id"));
    voter.put("uid", text(left.get("uid")).isEmpty() ? right.get("uid") : left.get("uid"));
    voter.put("booth", roll.get("booth"));
    voter.put("serial", roll.get("serial"));
    voter.put("epic", roll.get("epic"));
    voter.put("name", roll.get("name"));
    voter.put("relName", roll.get("relName"));
    voter.put("relation", roll.get("relation"));
    voter.put("house", roll.get("house"));
    voter.put("age", roll.get("age"));
    voter.put("gender", roll.get("gender"));
    voter.put("mobile", field.get("mobile"));
    voter.put("status", field.get("status") == null ? "not_yet_met" : field.get("status"));
    voter.put("notes", field.get("notes") == null ? "" : field.get("notes"));
    voter.put("voted", Boolean.TRUE.equals(field.get("voted")) || "true".equalsIgnoreCase(String.valueOf(field.get("voted"))));
    voter.put("rollUpdatedAt", stamp(roll, "rollUpdatedAt"));
    voter.put("fieldUpdatedAt", stamp(field, "fieldUpdatedAt"));
    voter.put("updatedAt", Math.max(stamp(left, "updatedAt"), stamp(right, "updatedAt")));
    return voter;
  }

  private Map<String, Object> uniteTombstones(Object left, Object right) {
    Map<String, Object> out = new LinkedHashMap<>();
    for (String kind : java.util.List.of("booths", "volunteers", "voters")) {
      Map<String, Object> merged = new LinkedHashMap<>();
      copyTimes(merged, mapOf(mapOf(left).get(kind)));
      copyTimes(merged, mapOf(mapOf(right).get(kind)));
      out.put(kind, merged);
    }
    return out;
  }

  private void copyTimes(Map<String, Object> into, Map<String, Object> source) {
    for (Map.Entry<String, Object> entry : source.entrySet()) {
      long at = stampValue(entry.getValue());
      long have = stampValue(into.get(entry.getKey()));
      if (at > have) into.put(entry.getKey(), at);
    }
  }

  private void removeTombstoned(Map<String, Object> state) {
    Map<String, Object> tomb = mapOf(state.get("tombstones"));
    state.put("booths", withoutRemoved(maps(state.get("booths")), mapOf(tomb.get("booths")), "booth"));
    state.put("volunteers", withoutRemoved(maps(state.get("volunteers")), mapOf(tomb.get("volunteers")), "volunteer"));
    state.put("voters", withoutRemoved(maps(state.get("voters")), mapOf(tomb.get("voters")), "voter"));
  }

  private List<Map<String, Object>> withoutRemoved(List<Map<String, Object>> rows, Map<String, Object> tomb, String kind) {
    List<Map<String, Object>> kept = new java.util.ArrayList<>();
    for (Map<String, Object> row : rows) {
      long removed = stampValue(tomb.get(rowKey(kind, row)));
      long updated = Math.max(stamp(row, "updatedAt"), Math.max(stamp(row, "rollUpdatedAt"), stamp(row, "fieldUpdatedAt")));
      if (removed == 0 || removed < updated) kept.add(row);
    }
    return kept;
  }

  private Map<String, Object> newer(Map<String, Object> left, Map<String, Object> right) {
    if (left == null || left.isEmpty()) return right == null ? new LinkedHashMap<>() : right;
    if (right == null || right.isEmpty()) return left;
    return stamp(right, "updatedAt") >= stamp(left, "updatedAt") ? right : left;
  }

  private String rowKey(String kind, Map<String, Object> row) {
    if ("booth".equals(kind)) return text(row.get("number")).toUpperCase(Locale.ROOT);
    if ("admin".equals(kind)) {
      String mobile = digits(text(row.get("mobile")));
      return mobile.isEmpty() ? "u:" + text(row.get("uid")) : mobile;
    }
    if ("volunteer".equals(kind)) {
      String mobile = digits(text(row.get("mobile")));
      return mobile.isEmpty() ? "u:" + text(row.get("uid")) : "m:" + mobile;
    }
    String epic = text(row.get("epic")).toUpperCase(Locale.ROOT);
    if (!epic.isEmpty() && !epic.startsWith("TEMP-")) return "e:" + epic;
    return "u:" + text(row.get("uid"));
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> mapOf(Object value) {
    if (value instanceof Map<?, ?> raw) return new LinkedHashMap<>((Map<String, Object>) raw);
    return new LinkedHashMap<>();
  }

  private long stamp(Map<String, Object> row, String key) {
    if (row == null) return 0;
    return stampValue(row.get(key));
  }

  private long stampValue(Object value) {
    if (value instanceof Number number) return number.longValue();
    if (value == null) return 0;
    try {
      return Long.parseLong(String.valueOf(value));
    } catch (NumberFormatException error) {
      return 0;
    }
  }

  private String text(Object value) {
    return value == null ? "" : String.valueOf(value).trim();
  }

  private String digits(String value) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (c >= '0' && c <= '9') out.append(c);
    }
    return out.toString();
  }

  private void keepVolunteerFields(Map<String, Object> server, Map<String, Object> incoming) {
    List<Map<String, Object>> current = maps(server.get("voters"));
    for (Map<String, Object> sent : maps(incoming.get("voters"))) {
      String epic = String.valueOf(sent.getOrDefault("epic", "")).trim().toUpperCase(java.util.Locale.ROOT);
      if (epic.isEmpty()) continue;
      for (Map<String, Object> voter : current) {
        String have = String.valueOf(voter.getOrDefault("epic", "")).trim().toUpperCase(java.util.Locale.ROOT);
        if (!epic.equals(have)) continue;
        if (sent.get("mobile") != null) voter.put("mobile", sent.get("mobile"));
        if (sent.get("status") != null) voter.put("status", sent.get("status"));
        if (sent.get("notes") != null) voter.put("notes", sent.get("notes"));
        if (sent.get("voted") != null) voter.put("voted", sent.get("voted"));
      }
    }
    server.put("voters", current);
  }

  private Map<String, Object> readState(SyncDocument document) {
    Map<String, Object> state = new java.util.LinkedHashMap<>();
    state.put("division", new java.util.LinkedHashMap<>());
    state.put("booths", new java.util.ArrayList<>());
    state.put("voters", new java.util.ArrayList<>());
    state.put("volunteers", new java.util.ArrayList<>());
    state.put("admins", new java.util.ArrayList<>());
    if (document == null || document.getStateJson() == null || document.getStateJson().isBlank()) return state;
    try {
      return json.readValue(document.getStateJson(), new TypeReference<>() {});
    } catch (Exception error) {
      return state;
    }
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> maps(Object value) {
    if (!(value instanceof java.util.List<?> raw)) return new java.util.ArrayList<>();
    List<Map<String, Object>> out = new java.util.ArrayList<>();
    for (Object item : raw) {
      if (item instanceof Map<?, ?> map) out.add(new java.util.LinkedHashMap<>((Map<String, Object>) map));
    }
    return out;
  }

  private Map<String, Object> packet(SyncDocument document) {
    try {
      Map<String, Object> state = json.readValue(document.getStateJson(), new TypeReference<>() {});
      if (document.getClient() != null) {
        rolls.overlayClientSetup(document.getClient(), state);
        if (divisionRolls.blend(document.getClient(), state)) {
          document.setStateJson(json.writeValueAsString(state));
          document.setVoterCount(count(state.get("voters")));
          document.setBoothCount(count(state.get("booths")));
          document.setRev(document.getRev() + 1);
          document.setUpdatedAt(Instant.now());
          documents.save(document);
        }
      }
      Map<String, Object> packet = new LinkedHashMap<>();
      packet.put("rev", document.getRev());
      packet.put("state", state);
      return packet;
    } catch (Exception error) {
      return Map.of("rev", document.getRev(), "state", Map.of());
    }
  }

  private void touch(ClientAccount client, String deviceId) {
    if (deviceId.isEmpty()) return;
    Handset handset = handsets.findByClientIdAndDeviceId(client.getId(), deviceId).orElseGet(Handset::new);
    handset.setClient(client);
    handset.setDeviceId(deviceId);
    handset.setLastSeenAt(Instant.now());
    handsets.save(handset);
  }

  private void record(ClientAccount client, String action, String deviceId, String detail) {
    SyncEvent event = new SyncEvent();
    event.setClient(client);
    event.setAction(action);
    event.setDeviceId(deviceId == null ? "" : deviceId);
    event.setDetail(detail.length() > 160 ? detail.substring(0, 160) : detail);
    event.setCreatedAt(Instant.now());
    events.save(event);
  }

  private String normalize(String raw) {
    if (raw == null) return null;
    String code = raw.trim().toUpperCase(Locale.ROOT);
    return code.matches("^[A-Z0-9]{4,16}$") ? code : null;
  }

  private String cleanDevice(Object raw) {
    if (raw == null) return "";
    String value = String.valueOf(raw).trim();
    if (value.length() > 64) value = value.substring(0, 64);
    return value;
  }

  private int number(Object raw) {
    if (raw instanceof Number number) return number.intValue();
    if (raw == null) return 0;
    try {
      return Integer.parseInt(String.valueOf(raw));
    } catch (NumberFormatException error) {
      return 0;
    }
  }

  private int count(Object value) {
    return value instanceof Collection<?> items ? items.size() : 0;
  }

  private String divisionName(Object value) {
    if (!(value instanceof Map<?, ?> division)) return "";
    Object name = division.get("name");
    if (name == null) return "";
    String text = String.valueOf(name).trim();
    return text.length() > 120 ? text.substring(0, 120) : text;
  }
}
