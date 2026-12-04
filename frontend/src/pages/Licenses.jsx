import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";

export default function Licenses() {
  const [rows, setRows] = useState([]);
  const [error, setError] = useState("");

  useEffect(() => {
    api("/api/licenses").then(setRows).catch((err) => setError(err.message));
  }, []);

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow">Control</p>
          <h1>Licences</h1>
        </div>
      </header>
      <article className="panel">
        {error ? <p className="form-error">{error}</p> : null}
        {rows.length === 0 ? <p className="muted">Licences appear here when a client is registered.</p> : (
          <table>
            <thead>
              <tr><th>Key</th><th>Client</th><th>Plan</th><th>Phones</th><th>From</th><th>Until</th><th>State</th></tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.id}>
                  <td className="mono">{row.licenseKey}</td>
                  <td><Link to={"/clients/" + row.clientId}>{row.clientName}</Link><small>{row.clientCode}</small></td>
                  <td>{row.plan}</td>
                  <td>{row.maxPhones}</td>
                  <td>{row.validFrom}</td>
                  <td>{row.validUntil}</td>
                  <td><span className={"pill " + row.effective.toLowerCase()}>{row.effective}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </article>
    </div>
  );
}
