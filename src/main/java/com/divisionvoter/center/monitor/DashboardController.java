package com.divisionvoter.center.monitor;

import com.divisionvoter.center.config.CenterRole;
import com.divisionvoter.center.sync.DivisionRollService;
import com.divisionvoter.center.sync.SyncDocumentRepository;
import com.divisionvoter.center.sync.SyncEvent;
import com.divisionvoter.center.sync.SyncEventRepository;
import com.divisionvoter.center.tenant.ClientKind;
import com.divisionvoter.center.tenant.ClientRepository;
import com.divisionvoter.center.tenant.ClientStatus;
import com.divisionvoter.center.tenant.LicenseRecord;
import com.divisionvoter.center.tenant.LicenseRepository;
import com.divisionvoter.center.tenant.LicenseStatus;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@Conditional(CenterRole.class)
public class DashboardController {
  private final ClientRepository clients;
  private final LicenseRepository licenses;
  private final SyncDocumentRepository documents;
  private final SyncEventRepository events;
  private final DivisionRollService divisionRolls;
  private final String publicUrl;
  private final String middlewareUrl;

  public DashboardController(ClientRepository clients, LicenseRepository licenses,
                             SyncDocumentRepository documents, SyncEventRepository events,
                             DivisionRollService divisionRolls,
                             @Value("${dvm.public-url}") String publicUrl,
                             @Value("${dvm.middleware-url:}") String middlewareUrl) {
    this.clients = clients;
    this.licenses = licenses;
    this.documents = documents;
    this.events = events;
    this.divisionRolls = divisionRolls;
    this.publicUrl = publicUrl;
    this.middlewareUrl = middlewareUrl == null ? "" : middlewareUrl.trim();
  }

  @GetMapping
  @Transactional(readOnly = true)
  public Map<String, Object> dashboard() {
    LocalDate today = LocalDate.now();
    Instant start = today.atStartOfDay(ZoneId.systemDefault()).toInstant();
    List<LicenseRecord> expiring = licenses.findByStatusAndValidUntilBetweenOrderByValidUntilAsc(
        LicenseStatus.ACTIVE, today, today.plusDays(30));
    List<Map<String, Object>> recent = events.findTop20ByOrderByCreatedAtDesc().stream().map(this::event).toList();
    Map<String, Object> body = new LinkedHashMap<>();
    body.putAll(divisionRolls.totals(clients.count(), documents.totalVoters()));
    body.put("activeClients", clients.countByStatus(ClientStatus.ACTIVE));
    body.put("parties", clients.countByKind(ClientKind.PARTY));
    body.put("independents", clients.countByKind(ClientKind.INDEPENDENT));
    body.put("activeLicenses", licenses.countByStatusAndValidUntilGreaterThanEqualAndValidFromLessThanEqual(
        LicenseStatus.ACTIVE, today, today));
    body.put("expiring", expiring.stream().map(this::expiring).toList());
    body.put("syncsToday", events.countByCreatedAtGreaterThanEqualAndActionIn(start, List.of("PULL", "PUSH")));
    body.put("recent", recent);
    body.put("syncBase", middlewareUrl.isEmpty() ? publicUrl : middlewareUrl);
    body.put("phoneUrl", middlewareUrl.isEmpty() ? lanUrl() : middlewareUrl);
    return body;
  }

  private String lanUrl() {
    try {
      Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
      while (ifaces.hasMoreElements()) {
        NetworkInterface iface = ifaces.nextElement();
        if (!iface.isUp() || iface.isLoopback()) continue;
        Enumeration<InetAddress> addresses = iface.getInetAddresses();
        while (addresses.hasMoreElements()) {
          InetAddress address = addresses.nextElement();
          if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
            return "http://" + address.getHostAddress() + ":8080";
          }
        }
      }
    } catch (Exception ignored) {
      return publicUrl;
    }
    return publicUrl;
  }

  private Map<String, Object> expiring(LicenseRecord license) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("clientId", license.getClient().getId());
    row.put("clientName", license.getClient().getName());
    row.put("code", license.getClient().getCode());
    row.put("validUntil", license.getValidUntil().toString());
    return row;
  }

  private Map<String, Object> event(SyncEvent event) {
    Map<String, Object> row = new LinkedHashMap<>();
    row.put("clientId", event.getClient().getId());
    row.put("clientName", event.getClient().getName());
    row.put("code", event.getClient().getCode());
    row.put("action", event.getAction());
    row.put("detail", event.getDetail());
    row.put("at", event.getCreatedAt().toString());
    return row;
  }
}
