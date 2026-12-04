import { useEffect, useState } from "react";
import { api } from "../api";

export default function Parties() {
  const [rows, setRows] = useState([]);
  const [name, setName] = useState("");
  const [code, setCode] = useState("");
  const [symbol, setSymbol] = useState("");
  const [error, setError] = useState("");

  function load() {
    api("/api/parties").then(setRows).catch((err) => setError(err.message));
  }

  useEffect(load, []);

  async function create(event) {
    event.preventDefault();
    setError("");
    try {
      await api("/api/parties", { method: "POST", body: JSON.stringify({ name, code, symbol }) });
      setName("");
      setCode("");
      setSymbol("");
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow">Profiles</p>
          <h1>Parties and independents</h1>
          <p className="lede">A party keeps a short code. An independent uses IND plus the division code when the client is created.</p>
        </div>
      </header>
      <div className="split">
        <article className="panel">
          {rows.length === 0 ? <p className="muted">No parties yet.</p> : (
            <table>
              <thead><tr><th>Party</th><th>Code</th><th>Symbol</th></tr></thead>
              <tbody>
                {rows.map((row) => (
                  <tr key={row.id}><td>{row.name}</td><td className="mono">{row.code}</td><td>{row.symbol || "—"}</td></tr>
                ))}
              </tbody>
            </table>
          )}
        </article>
        <form className="panel" onSubmit={create}>
          <h2>New party</h2>
          <label>Name<input value={name} onChange={(event) => setName(event.target.value)} required /></label>
          <label>Code<input value={code} onChange={(event) => setCode(event.target.value.toUpperCase())} placeholder="BRS" required /></label>
          <label>Symbol<input value={symbol} onChange={(event) => setSymbol(event.target.value)} /></label>
          {error ? <p className="form-error">{error}</p> : null}
          <button className="primary" type="submit">Save party</button>
        </form>
      </div>
    </div>
  );
}
