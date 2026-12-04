import { useEffect, useState } from "react";
import { api } from "../api";

export default function Geography() {
  const [geo, setGeo] = useState({ lokSabhas: [], constituencies: [], mandals: [], areas: [] });
  const [error, setError] = useState("");
  const [lok, setLok] = useState({ name: "", code: "" });
  const [assembly, setAssembly] = useState({ lokSabhaId: "", name: "" });
  const [division, setDivision] = useState({ assemblyId: "", kind: "DIVISION", name: "", code: "" });

  function load() {
    api("/api/geo").then(setGeo).catch((err) => setError(err.message));
  }

  useEffect(() => { load(); }, []);

  async function addLok(event) {
    event.preventDefault();
    setError("");
    try {
      await api("/api/geo/lok-sabhas", { method: "POST", body: JSON.stringify(lok) });
      setLok({ name: "", code: "" });
      load();
    } catch (err) { setError(err.message); }
  }

  async function addAssembly(event) {
    event.preventDefault();
    setError("");
    try {
      await api("/api/geo/assemblies", { method: "POST", body: JSON.stringify(assembly) });
      setAssembly({ ...assembly, name: "" });
      load();
    } catch (err) { setError(err.message); }
  }

  async function addDivision(event) {
    event.preventDefault();
    setError("");
    try {
      await api("/api/geo/divisions", { method: "POST", body: JSON.stringify({
        assemblyId: division.assemblyId,
        kind: division.kind,
        name: division.name,
        code: division.code
      }) });
      setDivision({ ...division, name: "", code: "" });
      load();
    } catch (err) { setError(err.message); }
  }

  const assemblies = geo.constituencies.filter((item) => String(item.lokSabhaId) === assembly.lokSabhaId);
  const divisionMandals = geo.mandals.filter((item) => String(item.constituencyId) === division.assemblyId).map((item) => String(item.id));
  const divisions = geo.areas.filter((item) => divisionMandals.includes(String(item.mandalId)));

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow">Masters</p>
          <h1>Telangana · Lok Sabha · Assembly · Division</h1>
          <p className="lede">Create a Lok Sabha, then an Assembly inside it, then the division or ward. The mobile admin uploads booths and volunteers. This desk does not change that data.</p>
        </div>
      </header>
      {error ? <p className="form-error">{error}</p> : null}
      <div className="split">
        <form className="panel" onSubmit={addLok}>
          <h2>Lok Sabha</h2>
          <div className="pair">
            <label>Name<input value={lok.name} onChange={(event) => setLok({ ...lok, name: event.target.value })} required /></label>
            <label>Code<input value={lok.code} onChange={(event) => setLok({ ...lok, code: event.target.value.toUpperCase() })} placeholder="SEC" required /></label>
          </div>
          <button className="primary" type="submit">Add Lok Sabha</button>
          <ul className="plain">{geo.lokSabhas.map((item) => <li key={item.id}><span>{item.name}</span><span className="mono">{item.code}</span></li>)}</ul>
        </form>
        <form className="panel" onSubmit={addAssembly}>
          <h2>Assembly</h2>
          <label>Lok Sabha
            <select value={assembly.lokSabhaId} onChange={(event) => setAssembly({ ...assembly, lokSabhaId: event.target.value })} required>
              <option value="">Choose</option>
              {geo.lokSabhas.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </label>
          <label>Assembly name<input value={assembly.name} onChange={(event) => setAssembly({ ...assembly, name: event.target.value })} required /></label>
          <button className="primary" type="submit">Add Assembly</button>
          <ul className="plain">{assemblies.map((item) => <li key={item.id}><span>{item.name}</span></li>)}</ul>
        </form>
      </div>
      <form className="panel" onSubmit={addDivision}>
        <h2>Division under the Assembly</h2>
        <div className="pair">
          <label>Assembly
            <select value={division.assemblyId} onChange={(event) => setDivision({ ...division, assemblyId: event.target.value })} required>
              <option value="">Choose</option>
              {geo.constituencies.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </label>
          <label>Kind
            <select value={division.kind} onChange={(event) => setDivision({ ...division, kind: event.target.value })}>
              <option value="DIVISION">Division</option>
              <option value="WARD">Ward</option>
            </select>
          </label>
          <label>Name<input value={division.name} onChange={(event) => setDivision({ ...division, name: event.target.value })} required /></label>
          <label>Code<input value={division.code} onChange={(event) => setDivision({ ...division, code: event.target.value.toUpperCase() })} placeholder="D12" required /></label>
        </div>
        <button className="primary" type="submit">Add division</button>
        <ul className="plain">{divisions.map((item) => <li key={item.id}><span>{item.kind} {item.name}</span><span className="mono">{item.code}</span></li>)}</ul>
      </form>
    </div>
  );
}
