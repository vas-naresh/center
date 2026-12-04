import { useEffect, useState } from "react";
import { api } from "../api";

export default function Reports() {
  const [rolls, setRolls] = useState([]);
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState("");

  function load() {
    api("/api/rolls").then(setRolls).catch((err) => setError(err.message));
  }

  useEffect(() => { load(); }, []);

  async function openDetail(id) {
    setDetail(await api("/api/rolls/" + id));
  }

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow">From the mobile admin</p>
          <h1>Booth reports</h1>
          <p className="lede">This desk only shows booth lists and voters uploaded on the admin phone, plus the volunteers that phone created. It does not change that data. The volunteer phone does not sign in here. Both phones stay together by the client code, including on different networks.</p>
        </div>
      </header>
      {error ? <p className="form-error">{error}</p> : null}
      <article className="panel">
        <h2>Received divisions</h2>
        <table>
          <thead>
            <tr><th>Place</th><th>Code</th><th>Booths</th><th>Voters</th><th>Source</th></tr>
          </thead>
          <tbody>
            {rolls.map((row) => (
              <tr key={row.id} className="click-row" onClick={() => openDetail(row.id)}>
                <td>{[row.lokSabha, row.assembly, row.division].filter(Boolean).join(" · ")}</td>
                <td className="mono">{row.code}</td>
                <td>{row.booths}</td>
                <td>{row.voters}</td>
                <td>{row.source === "CLIENT" ? "Mobile admin" : row.source || "—"}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {rolls.length === 0 ? <p className="muted">Nothing received yet. Upload the booth Excel on the admin phone and tap Sync.</p> : null}
      </article>
      {detail ? (
        <article className="panel">
          <h2>{detail.division} · {detail.code}</h2>
          <table>
            <thead><tr><th>Booth</th><th>Address</th><th>Voters</th></tr></thead>
            <tbody>
              {detail.booths.map((booth) => (
                <tr key={booth.number}>
                  <td className="mono">{booth.number}</td>
                  <td>{booth.name}</td>
                  <td>{booth.voters}</td>
                </tr>
              ))}
            </tbody>
          </table>
          <table>
            <thead>
              <tr><th>Booth</th><th>Serial</th><th>EPIC</th><th>Name</th><th>Relation</th><th>House</th></tr>
            </thead>
            <tbody>
              {detail.voters.map((voter, index) => (
                <tr key={(voter.epic || "row") + index}>
                  <td>{voter.booth}</td>
                  <td>{voter.serial}</td>
                  <td className="mono">{voter.epic}</td>
                  <td>{voter.name}</td>
                  <td>{[voter.relation, voter.relName].filter(Boolean).join(" ")}</td>
                  <td>{voter.house}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </article>
      ) : null}
    </div>
  );
}
