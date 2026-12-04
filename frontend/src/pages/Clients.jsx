import { useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api } from "../api";

function yearOut() {
  const date = new Date();
  date.setFullYear(date.getFullYear() + 1);
  return date.toISOString().slice(0, 10);
}

const STANDARD_PARTIES = [
  { name: "Indian National Congress", code: "INC" },
  { name: "Bharat Rashtra Samithi", code: "BRS" },
  { name: "Bharatiya Janata Party", code: "BJP" },
  { name: "All India Majlis-E-Ittehadul Muslimeen", code: "AIMIM" }
];

export default function Clients() {
  const navigate = useNavigate();
  const [rows, setRows] = useState([]);
  const [geo, setGeo] = useState({ districts: [], constituencies: [], mandals: [], areas: [], parties: [], lokSabhas: [] });
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [form, setForm] = useState({
    kind: "PARTY",
    partyCode: "INC",
    newPartyName: "",
    newPartyCode: "",
    lokSabhaId: "",
    constituencyId: "",
    areaId: "",
    name: "",
    adminName: "",
    adminMobile: "",
    adminPin: "1234"
  });

  function load() {
    api("/api/clients").then(setRows).catch((err) => setError(err.message));
    api("/api/geo").then(setGeo).catch((err) => setError(err.message));
  }

  useEffect(() => { load(); }, []);

  function set(key, value) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  const parties = useMemo(() => {
    const saved = new Map((geo.parties || []).map((party) => [party.code, party]));
    const merged = STANDARD_PARTIES.map((party) => saved.get(party.code) || party);
    (geo.parties || []).forEach((party) => {
      if (!merged.some((item) => item.code === party.code)) merged.push(party);
    });
    return merged;
  }, [geo.parties]);

  const assemblies = useMemo(
    () => (geo.constituencies || []).filter((item) => String(item.lokSabhaId) === form.lokSabhaId),
    [geo, form.lokSabhaId]
  );
  const divisions = useMemo(() => {
    const mandalIds = new Set(
      (geo.mandals || [])
        .filter((item) => String(item.constituencyId) === form.constituencyId)
        .map((item) => String(item.id))
    );
    return (geo.areas || []).filter((item) => mandalIds.has(String(item.mandalId)));
  }, [geo, form.constituencyId]);

  const partyCode = form.kind === "INDEPENDENT"
    ? "IND"
    : (form.partyCode === "new" ? form.newPartyCode.toUpperCase().replace(/[^A-Z0-9]/g, "") : form.partyCode);
  const division = divisions.find((item) => String(item.id) === form.areaId);
  const clientCode = (partyCode + (division ? division.code : "")).toUpperCase().replace(/[^A-Z0-9]/g, "").slice(0, 16);

  async function create(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      let party = parties.find((item) => item.code === partyCode);
      if (form.kind === "PARTY" && form.partyCode === "new") {
        party = await api("/api/parties", {
          method: "POST",
          body: JSON.stringify({ name: form.newPartyName, code: form.newPartyCode, symbol: "" })
        });
      } else if (form.kind === "PARTY" && party && !party.id) {
        party = await api("/api/parties", {
          method: "POST",
          body: JSON.stringify({ name: party.name, code: party.code, symbol: "" })
        });
      }
      const lokSabha = (geo.lokSabhas || []).find((item) => String(item.id) === form.lokSabhaId);
      const assembly = assemblies.find((item) => String(item.id) === form.constituencyId);
      const area = division;
      const mandal = (geo.mandals || []).find((item) => String(item.id) === String(area && area.mandalId));
      const district = (geo.districts || []).find((item) => String(item.id) === String(assembly && assembly.districtId));
      if (form.kind === "PARTY" && !party) throw new Error("Choose a party code");
      if (!lokSabha || !assembly || !area) throw new Error("Choose Lok Sabha, Assembly, and division");
      const created = await api("/api/clients", {
        method: "POST",
        body: JSON.stringify({
          name: form.name,
          kind: form.kind,
          organization: form.kind === "PARTY" ? party.name : "Independent",
          partyCode: form.kind === "PARTY" ? party.code : "IND",
          districtName: district ? district.name : "Telangana",
          constituencyName: assembly.name,
          mandalName: mandal ? mandal.name : assembly.name,
          areaName: area.name,
          areaKind: area.kind,
          areaCode: area.code,
          adminName: form.adminName,
          adminMobile: form.adminMobile,
          adminPin: form.adminPin || "1234",
          stateName: "Telangana",
          lokSabhaName: lokSabha.name,
          contactName: form.adminName,
          contactPhone: form.adminMobile,
          booths: [],
          license: { plan: "CAMPAIGN", maxPhones: 25, validUntil: yearOut() }
        })
      });
      navigate("/clients/" + created.id);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow">Client code</p>
          <h1>Candidates</h1>
          <p className="lede">Choose the party code, or IND for an independent. Map the candidate to a Lok Sabha, Assembly, and division. The client code is the party code plus the division code, and that code keeps this candidate’s data.</p>
        </div>
      </header>
      <article className="panel">
        <table>
          <thead>
            <tr><th>Candidate</th><th>Party</th><th>Place</th><th>Client code</th><th>Admin mobile</th><th>PIN</th></tr>
          </thead>
          <tbody>
            {rows.map((row) => (
              <tr key={row.id} onClick={() => navigate("/clients/" + row.id)} className="click-row">
                <td>{row.name}</td>
                <td className="mono">{row.kind === "PARTY" ? row.partyCode : "IND"}</td>
                <td>{[row.lokSabhaName, row.constituencyName, row.areaName].filter(Boolean).join(" · ") || "—"}</td>
                <td className="mono">{row.code}</td>
                <td>{row.adminMobile || "—"}</td>
                <td>{row.mustChangePin ? "1234 · change required" : "Set"}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {rows.length === 0 ? <p className="muted">No candidates yet.</p> : null}
      </article>
      <form className="panel" onSubmit={create}>
        <h2>Candidate</h2>
        <div className="pair">
          <label>Based on
            <select value={form.kind} onChange={(event) => set("kind", event.target.value)}>
              <option value="PARTY">Party</option>
              <option value="INDEPENDENT">Independent</option>
            </select>
          </label>
          {form.kind === "PARTY" ? (
            <label>Party code
              <select value={form.partyCode} onChange={(event) => set("partyCode", event.target.value)} required>
                {parties.map((party) => <option key={party.code} value={party.code}>{party.code} · {party.name}</option>)}
                <option value="new">Other party code</option>
              </select>
            </label>
          ) : (
            <label>Party code
              <input value="IND" readOnly />
            </label>
          )}
        </div>
        {form.kind === "PARTY" && form.partyCode === "new" ? (
          <div className="pair">
            <label>Party name<input value={form.newPartyName} onChange={(event) => set("newPartyName", event.target.value)} required /></label>
            <label>Party code<input value={form.newPartyCode} onChange={(event) => set("newPartyCode", event.target.value.toUpperCase())} placeholder="CPI" required /></label>
          </div>
        ) : null}
        <label>Candidate name<input value={form.name} onChange={(event) => set("name", event.target.value)} required /></label>
        <h2>Lok Sabha, Assembly, and division</h2>
        <div className="pair">
          <label>Lok Sabha
            <select value={form.lokSabhaId} onChange={(event) => setForm({ ...form, lokSabhaId: event.target.value, constituencyId: "", areaId: "" })} required>
              <option value="">Choose</option>
              {(geo.lokSabhas || []).map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </label>
          <label>Assembly
            <select value={form.constituencyId} onChange={(event) => setForm({ ...form, constituencyId: event.target.value, areaId: "" })} required>
              <option value="">Choose</option>
              {assemblies.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </label>
          <label>Division
            <select value={form.areaId} onChange={(event) => set("areaId", event.target.value)} required>
              <option value="">Choose</option>
              {divisions.map((item) => <option key={item.id} value={item.id}>{item.name} · {item.code}</option>)}
            </select>
          </label>
        </div>
        <h2>Mobile admin</h2>
        <div className="pair">
          <label>Admin name<input value={form.adminName} onChange={(event) => set("adminName", event.target.value)} required /></label>
          <label>Mobile number<input value={form.adminMobile} onChange={(event) => set("adminMobile", event.target.value)} inputMode="numeric" required /></label>
          <label>Default PIN<input value={form.adminPin} onChange={(event) => set("adminPin", event.target.value)} maxLength={4} required /></label>
        </div>
        <p className="code-line">Client code {clientCode || "—"}</p>
        {error ? <p className="form-error">{error}</p> : null}
        <button className="primary" disabled={busy} type="submit">{busy ? "Creating" : "Generate client code"}</button>
      </form>
    </div>
  );
}
