import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api";

function when(value) {
  if (!value) return "—";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString();
}

export default function Dashboard() {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api("/api/dashboard").then(setData).catch((err) => setError(err.message));
  }, []);

  if (error) return <p className="form-error">{error}</p>;
  if (!data) return <p className="muted">Loading the desk…</p>;

  const cards = [
    ["Total clients", data.clients, "sky"],
    ["Divisions configured", data.divisions, "violet"],
    ["Total voters", data.voters, "teal"],
    ["Total mobile numbers", data.mobiles, "green"]
  ];

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow">Monitoring</p>
          <h1>Prajaasetu desk</h1>
        </div>
      </header>
      <div className="stat-grid">
        {cards.map(([label, value, tone]) => (
          <article key={label} className={"stat " + tone}>
            <span>{label}</span>
            <strong>{value}</strong>
          </article>
        ))}
      </div>
      <div className="split">
        <article className="panel">
          <h2>Phone middleware</h2>
          <p>Admin and volunteer phones use this address with the client code. They do not sign in to this desk.</p>
          <p className="code-line">{data.phoneUrl || data.syncBase}</p>
        </article>
        <article className="panel">
          <h2>Licences ending in 30 days</h2>
          {data.expiring.length === 0 ? <p className="muted">None ending soon.</p> : (
            <ul className="plain">
              {data.expiring.map((item) => (
                <li key={item.clientId}>
                  <Link to={"/clients/" + item.clientId}>{item.clientName}</Link>
                  <span>{item.code} · {item.validUntil}</span>
                </li>
              ))}
            </ul>
          )}
        </article>
      </div>
      <article className="panel">
        <h2>Latest phone activity</h2>
        {data.recent.length === 0 ? <p className="muted">No phone has synced yet.</p> : (
          <table>
            <thead>
              <tr><th>When</th><th>Client</th><th>Code</th><th>Action</th><th>Detail</th></tr>
            </thead>
            <tbody>
              {data.recent.map((item, index) => (
                <tr key={index}>
                  <td>{when(item.at)}</td>
                  <td><Link to={"/clients/" + item.clientId}>{item.clientName}</Link></td>
                  <td>{item.code}</td>
                  <td><span className={"pill " + item.action.toLowerCase()}>{item.action}</span></td>
                  <td>{item.detail}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </article>
    </div>
  );
}
