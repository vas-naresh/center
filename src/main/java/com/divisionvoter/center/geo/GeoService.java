package com.divisionvoter.center.geo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GeoService implements CommandLineRunner {
  private final EntityManager em;
  private final ObjectMapper json;

  public GeoService(EntityManager em, ObjectMapper json) {
    this.em = em;
    this.json = json;
  }

  @Override
  @Transactional
  public void run(String... args) throws Exception {
    ensureParties();
    if (count(Places.District.class) > 0) return;
    JsonNode root = json.readTree(new ClassPathResource("telangana.json").getInputStream());
    for (JsonNode districtNode : root.get("districts")) {
      Places.District district = new Places.District();
      district.setName(districtNode.get("name").asText());
      em.persist(district);
      em.flush();
      for (JsonNode name : districtNode.get("constituencies")) {
        String label = name.asText().trim();
        if (label.isEmpty()) continue;
        Places.Constituency constituency = new Places.Constituency();
        constituency.setDistrictId(district.getId());
        constituency.setName(label);
        em.persist(constituency);
      }
    }
  }

  @Transactional(readOnly = true)
  public Map<String, Object> tree() {
    List<Places.District> districts = list(Places.District.class, "name");
    List<Places.Constituency> constituencies = list(Places.Constituency.class, "name");
    List<Places.Mandal> mandals = list(Places.Mandal.class, "name");
    List<Places.LocalArea> areas = list(Places.LocalArea.class, "name");
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("districts", districts.stream().map(item -> Map.of("id", item.getId(), "name", item.getName())).toList());
    body.put("lokSabhas", list(Places.LokSabha.class, "name").stream().map(item -> Map.of(
        "id", item.getId(), "name", item.getName(), "code", item.getCode())).toList());
    body.put("constituencies", constituencies.stream().map(item -> {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", item.getId());
      row.put("districtId", item.getDistrictId());
      row.put("lokSabhaId", item.getLokSabhaId() == null ? 0 : item.getLokSabhaId());
      row.put("name", item.getName());
      return row;
    }).toList());
    body.put("mandals", mandals.stream().map(item -> Map.of(
        "id", item.getId(), "constituencyId", item.getConstituencyId(), "name", item.getName())).toList());
    body.put("areas", areas.stream().map(item -> Map.of(
        "id", item.getId(), "mandalId", item.getMandalId(), "kind", item.getKind(),
        "name", item.getName(), "code", item.getCode())).toList());
    body.put("parties", parties());
    return body;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> parties() {
    return list(Places.Party.class, "name").stream().map(item -> {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", item.getId());
      row.put("name", item.getName());
      row.put("code", item.getCode());
      row.put("symbol", item.getSymbol() == null ? "" : item.getSymbol());
      return row;
    }).toList();
  }

  private void ensureParties() {
    String[][] seeds = {
        {"Indian National Congress", "INC"},
        {"Bharat Rashtra Samithi", "BRS"},
        {"Bharatiya Janata Party", "BJP"},
        {"All India Majlis-E-Ittehadul Muslimeen", "AIMIM"}
    };
    for (String[] seed : seeds) {
      String code = seed[1].toUpperCase(Locale.ROOT);
      boolean exists = !em.createQuery("select p from Party p where upper(p.code) = :code", Places.Party.class)
          .setParameter("code", code).getResultList().isEmpty();
      if (exists) continue;
      Places.Party party = new Places.Party();
      party.setName(seed[0]);
      party.setCode(code);
      party.setSymbol("");
      em.persist(party);
    }
  }

  @Transactional
  public Map<String, Object> addParty(String name, String code, String symbol) {
    String cleanName = required(name, "Party name is required");
    String cleanCode = codeOf(code, 2, 8, "Party code must be 2 to 8 letters or numbers");
    if (!em.createQuery("select p from Party p where upper(p.code) = :code", Places.Party.class)
        .setParameter("code", cleanCode).getResultList().isEmpty()) {
      throw new IllegalArgumentException("That party code is already used");
    }
    Places.Party party = new Places.Party();
    party.setName(cleanName);
    party.setCode(cleanCode);
    party.setSymbol(clean(symbol));
    em.persist(party);
    em.flush();
    return Map.of("id", party.getId(), "name", party.getName(), "code", party.getCode(), "symbol", party.getSymbol() == null ? "" : party.getSymbol());
  }

  @Transactional
  public Map<String, Object> addLokSabha(String name, String code) {
    String cleanName = required(name, "Lok Sabha name is required");
    String cleanCode = codeOf(code, 2, 8, "Lok Sabha code must be 2 to 8 letters or numbers");
    if (!em.createQuery("select x from LokSabha x where upper(x.code) = :code", Places.LokSabha.class)
        .setParameter("code", cleanCode).getResultList().isEmpty()) {
      throw new IllegalArgumentException("That Lok Sabha code is already used");
    }
    Places.LokSabha row = new Places.LokSabha();
    row.setName(cleanName);
    row.setCode(cleanCode);
    em.persist(row);
    em.flush();
    return Map.of("id", row.getId(), "name", row.getName(), "code", row.getCode());
  }

  @Transactional
  public Map<String, Object> addAssembly(long lokSabhaId, String name) {
    if (em.find(Places.LokSabha.class, lokSabhaId) == null) {
      throw new IllegalArgumentException("Choose a Lok Sabha first");
    }
    Places.Constituency row = new Places.Constituency();
    row.setDistrictId(defaultDistrictId());
    row.setLokSabhaId(lokSabhaId);
    row.setName(required(name, "Assembly name is required"));
    em.persist(row);
    em.flush();
    return Map.of("id", row.getId(), "districtId", row.getDistrictId(), "lokSabhaId", lokSabhaId, "name", row.getName());
  }

  @Transactional
  public Map<String, Object> addConstituency(long districtId, String name) {
    requireDistrict(districtId);
    Places.Constituency row = new Places.Constituency();
    row.setDistrictId(districtId);
    row.setName(required(name, "Constituency name is required"));
    em.persist(row);
    em.flush();
    return Map.of("id", row.getId(), "districtId", districtId, "name", row.getName());
  }

  @Transactional
  public Map<String, Object> addMandal(long constituencyId, String name) {
    if (em.find(Places.Constituency.class, constituencyId) == null) {
      throw new IllegalArgumentException("Choose a constituency first");
    }
    Places.Mandal row = new Places.Mandal();
    row.setConstituencyId(constituencyId);
    row.setName(required(name, "Mandal name is required"));
    em.persist(row);
    em.flush();
    return Map.of("id", row.getId(), "constituencyId", constituencyId, "name", row.getName());
  }

  @Transactional
  public Map<String, Object> addDivision(long assemblyId, String kind, String name, String code) {
    Places.Constituency assembly = em.find(Places.Constituency.class, assemblyId);
    if (assembly == null) throw new IllegalArgumentException("Choose an Assembly first");
    String label = required(name, "Division or ward name is required");
    Places.Mandal mandal = em.createQuery(
            "select m from Mandal m where m.constituencyId = :id and lower(m.name) = :name", Places.Mandal.class)
        .setParameter("id", assemblyId)
        .setParameter("name", assembly.getName().toLowerCase(Locale.ROOT))
        .getResultStream().findFirst().orElse(null);
    if (mandal == null) {
      mandal = new Places.Mandal();
      mandal.setConstituencyId(assemblyId);
      mandal.setName(assembly.getName());
      em.persist(mandal);
      em.flush();
    }
    Map<String, Object> area = addArea(mandal.getId(), kind, label, code);
    String lokSabha = "";
    if (assembly.getLokSabhaId() != null) {
      Places.LokSabha house = em.find(Places.LokSabha.class, assembly.getLokSabhaId());
      if (house != null) lokSabha = house.getName();
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.putAll(area);
    body.put("assembly", assembly.getName());
    body.put("lokSabha", lokSabha);
    body.put("mandal", mandal.getName());
    return body;
  }

  @Transactional
  public Map<String, Object> addArea(long mandalId, String kind, String name, String code) {
    if (em.find(Places.Mandal.class, mandalId) == null) throw new IllegalArgumentException("Choose a mandal first");
    String areaKind = "WARD".equalsIgnoreCase(kind) ? "WARD" : "DIVISION";
    Places.LocalArea row = new Places.LocalArea();
    row.setMandalId(mandalId);
    row.setKind(areaKind);
    row.setName(required(name, "Division or ward name is required"));
    row.setCode(codeOf(code, 1, 8, "Division code must be 1 to 8 letters or numbers"));
    em.persist(row);
    em.flush();
    return Map.of("id", row.getId(), "mandalId", mandalId, "kind", row.getKind(), "name", row.getName(), "code", row.getCode());
  }

  private long defaultDistrictId() {
    List<Places.District> districts = list(Places.District.class, "name");
    if (!districts.isEmpty()) return districts.get(0).getId();
    Places.District district = new Places.District();
    district.setName("Telangana");
    em.persist(district);
    em.flush();
    return district.getId();
  }

  private void requireDistrict(long id) {
    if (em.find(Places.District.class, id) == null) throw new IllegalArgumentException("Choose a district first");
  }

  private <T> List<T> list(Class<T> type, String field) {
    return em.createQuery("select x from " + type.getSimpleName() + " x order by x." + field, type).getResultList();
  }

  private long count(Class<?> type) {
    return em.createQuery("select count(x) from " + type.getSimpleName() + " x", Long.class).getSingleResult();
  }

  private String required(String value, String message) {
    String text = clean(value);
    if (text.isEmpty()) throw new IllegalArgumentException(message);
    return text;
  }

  private String codeOf(String value, int min, int max, String message) {
    String code = clean(value).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    if (code.length() < min || code.length() > max) throw new IllegalArgumentException(message);
    return code;
  }

  private String clean(String value) {
    return value == null ? "" : value.trim();
  }
}
