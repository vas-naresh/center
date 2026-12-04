import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { api } from "../api";

function when(value) {
  if (!value) return "Never";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}

export default function ClientDetail() {
  const { id } = useParams();
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState("");
  const [form, setForm] = useState(null);
  const [renewUntil, setRenewUntil] = useState("");
  const [phones, setPhones] = useState(25);
  const [roll, setRoll] = useState({ booths: [], volunteers: [], admins: [], voters: 0 });
  const [volunteer, setVolunteer] = useState({ name: "", mobile: "", pin: "1234", booths: [] });
  const [uploadBooth, setUploadBooth] = useState("");
  const [uploadMode, setUploadMode] = useState("add");
  const [notice, setNotice] = useState("");
  const [profile, setProfile] = useState({ symbolSerial: "", voteLine: "Vote for me", clientPhoto: "", symbolImage: "" });

  function load() {
    api("/api/clients/" + id).then((data) => {
      setDetail(data);
      setForm({
        name: data.client.name,
        kind: data.client.kind,
        organization: data.client.organization === "Independent" ? "" : data.client.organization,
        contactName: data.client.contactName,
        contactPhone: data.client.contactPhone,
        contactEmail: data.client.contactEmail,
        code: data.client.code,
        notes: data.client.notes
      });
      if (data.client.license) {
        setRenewUntil(data.client.license.validUntil);
        setPhones(data.client.license.maxPhones);
      }
      if (data.profile) setProfile(data.profile);
    }).catch((err) => setError(err.message));
    api("/api/clients/" + id + "/roll").then(setRoll).catch(() => {});
  }

  useEffect(() => {
    load();
    const timer = setInterval(load, 2 * 60 * 60 * 1000);
    return () => clearInterval(timer);
  }, [id]);

  async function save(event) {
    event.preventDefault();
    setError("");
    try {
      await api("/api/clients/" + id, {
        method: "PUT",
        body: JSON.stringify({
          ...form,
          organization: form.kind === "INDEPENDENT" ? "" : form.organization,
          partyCode: detail.client.partyCode,
          districtName: detail.client.districtName,
          constituencyName: detail.client.constituencyName,
          mandalName: detail.client.mandalName,
          areaName: detail.client.areaName,
          areaKind: detail.client.areaKind,
          areaCode: detail.client.areaCode,
          adminName: detail.client.adminName,
          adminMobile: detail.client.adminMobile,
          adminPin: detail.client.adminPin
        })
      });
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  async function saveProfile(event) {
    event.preventDefault();
    setError("");
    try {
      const saved = await api("/api/clients/" + id + "/profile", { method: "PUT", body: JSON.stringify(profile) });
      setProfile(saved);
      setNotice("Division profile saved.");
    } catch (err) {
      setError(err.message);
    }
  }

  function readPhoto(event, key) {
    const file = event.target.files && event.target.files[0];
    if (!file) return;
    if (file.size > 900000) {
      setError("Use a photo under 1 MB");
      return;
    }
    const reader = new FileReader();
    reader.onload = () => setProfile((current) => ({ ...current, [key]: String(reader.result || "") }));
    reader.readAsDataURL(file);
  }

  async function status(next) {
    setError("");
    try {
      await api("/api/clients/" + id + "/status", { method: "POST", body: JSON.stringify({ status: next }) });
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  async function renew(event) {
    event.preventDefault();
    const license = detail.client.license;
    if (!license) return;
    setError("");
    try {
      await api("/api/licenses/" + license.id + "/renew", {
        method: "POST",
        body: JSON.stringify({ validUntil: renewUntil, maxPhones: Number(phones) || 1, plan: license.plan })
      });
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  async function revoke() {
    const license = detail.client.license;
    if (!license) return;
    setError("");
    try {
      await api("/api/licenses/" + license.id + "/revoke", { method: "POST" });
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  async function addVolunteer(event) {
    event.preventDefault();
    setError("");
    try {
      await api("/api/clients/" + id + "/volunteers", {
        method: "POST",
        body: JSON.stringify(volunteer)
      });
      setVolunteer({ name: "", mobile: "", pin: "1234", booths: [] });
      setNotice("Volunteer saved. The phone receives it on Sync, or within 2 hours.");
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  async function uploadRoll(event) {
    event.preventDefault();
    const file = event.target.file.files[0];
    if (!file) return;
    setError("");
    const body = new FormData();
    body.append("file", file);
    body.append("booth", uploadBooth);
    body.append("mode", uploadMode);
    const booth = roll.booths.find((item) => item.number === uploadBooth);
    if (booth) body.append("boothName", booth.name || "");
    try {
      const result = await api("/api/clients/" + id + "/roll?booth=" + encodeURIComponent(uploadBooth) + "&mode=" + uploadMode + (booth ? "&boothName=" + encodeURIComponent(booth.name || "") : ""), {
        method: "POST",
        body
      });
      setNotice("Read " + result.read + " rows. Added " + result.added + ", updated " + result.updated + ".");
      event.target.reset();
      load();
    } catch (err) {
      setError(err.message);
    }
  }

  if (!detail) return <p className="muted">{error || "Loading client…"}</p>;
  const client = detail.client;

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <p className="eyebrow"><Link to="/clients">Clients</Link></p>
          <h1>{client.name}</h1>
          <p className="lede">{[client.districtName, client.constituencyName, client.mandalName, client.areaName].filter(Boolean).join(" · ") || client.organization}</p>
          <p className="lede">Client code <span className="mono">{client.code}</span> · phone login {client.adminMobile || "—"} · PIN {client.mustChangePin ? "change required" : "stored as a hash"}</p>
        </div>
        <div className="row-actions">
          <button type="button" className="secondary" onClick={() => { setNotice("Synced from the server."); load(); }}>Sync</button>
          <button type="button" className={client.status === "ACTIVE" ? "danger" : "primary"} onClick={() => status(client.status === "ACTIVE" ? "SUSPENDED" : "ACTIVE")}>
            {client.status === "ACTIVE" ? "Suspend phones" : "Activate client"}
          </button>
        </div>
      </header>
      {error ? <p className="form-error">{error}</p> : null}
      <div className="stat-grid">
        <article className="stat"><span>Licence</span><strong>{client.license ? client.license.effective : "NONE"}</strong></article>
        <article className="stat"><span>Voters</span><strong>{client.sync.voters}</strong></article>
        <article className="stat"><span>Booths</span><strong>{client.sync.booths}</strong></article>
        <article className="stat"><span>Volunteers</span><strong>{client.sync.volunteers}</strong></article>
        <article className="stat"><span>Phones seen</span><strong>{client.sync.phones}</strong></article>
        <article className="stat"><span>Last sync</span><strong className="small">{when(client.sync.updatedAt)}</strong></article>
      </div>
      <form className="panel" onSubmit={saveProfile}>
        <h2>Division profile</h2>
        <p className="muted">Phones pick this up on Sync. It is the client photo, party symbol, symbol serial, and slip line.</p>
        <div className="pair">
          <label>Symbol serial no
            <input value={profile.symbolSerial} onChange={(event) => setProfile({ ...profile, symbolSerial: event.target.value })} />
          </label>
          <label>Slip line
            <input value={profile.voteLine} onChange={(event) => setProfile({ ...profile, voteLine: event.target.value })} />
          </label>
        </div>
        <div className="pair">
          <label>Client photo
            {profile.clientPhoto ? <img src={profile.clientPhoto} alt="" style={{ width: "100%", height: 120, objectFit: "cover", background: "#f8fafc" }} /> : null}
            <input type="file" accept="image/*" onChange={(event) => readPhoto(event, "clientPhoto")} />
          </label>
          <label>Party symbol
            {profile.symbolImage ? <img src={profile.symbolImage} alt="" style={{ width: "100%", height: 120, objectFit: "contain", background: "#f8fafc" }} /> : null}
            <input type="file" accept="image/*" onChange={(event) => readPhoto(event, "symbolImage")} />
          </label>
        </div>
        <button className="primary" type="submit">Save division profile</button>
      </form>
      <div className="split">
        <form className="panel" onSubmit={save}>
          <h2>Configure</h2>
          <label>Campaign name<input value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} /></label>
          <label>Type
            <select value={form.kind} onChange={(event) => setForm({ ...form, kind: event.target.value })}>
              <option value="PARTY">Party</option>
              <option value="INDEPENDENT">Independent</option>
            </select>
          </label>
          {form.kind === "PARTY" ? (
            <label>Party name<input value={form.organization} onChange={(event) => setForm({ ...form, organization: event.target.value })} /></label>
          ) : null}
          <label>Client code<input value={form.code} onChange={(event) => setForm({ ...form, code: event.target.value.toUpperCase() })} /></label>
          <label>Contact<input value={form.contactName} onChange={(event) => setForm({ ...form, contactName: event.target.value })} /></label>
          <label>Mobile<input value={form.contactPhone} onChange={(event) => setForm({ ...form, contactPhone: event.target.value })} /></label>
          <label>Email<input value={form.contactEmail} onChange={(event) => setForm({ ...form, contactEmail: event.target.value })} /></label>
          <label>Notes<textarea rows={3} value={form.notes} onChange={(event) => setForm({ ...form, notes: event.target.value })} /></label>
          <button className="primary" type="submit">Save changes</button>
        </form>
        <div className="stack">
          <form className="panel" onSubmit={renew}>
            <h2>Licence</h2>
            {client.license ? (
              <>
                <p className="code-line">{client.license.licenseKey}</p>
                <p>{client.license.plan} · {client.license.validFrom} to {client.license.validUntil}</p>
                <div className="pair">
                  <label>Renew until<input type="date" value={renewUntil} onChange={(event) => setRenewUntil(event.target.value)} /></label>
                  <label>Phones<input type="number" min="1" value={phones} onChange={(event) => setPhones(event.target.value)} /></label>
                </div>
                <div className="row-actions">
                  <button className="primary" type="submit">Renew</button>
                  <button className="danger" type="button" onClick={revoke}>Revoke</button>
                </div>
              </>
            ) : <p className="muted">No licence on this client.</p>}
          </form>
          <article className="panel">
            <h2>Phones</h2>
            {detail.phones.length === 0 ? <p className="muted">No handset has reported yet. The next app build sends a phone id.</p> : (
              <ul className="plain">
                {detail.phones.map((phone) => (
                  <li key={phone.deviceId}><span className="mono">{phone.deviceId}</span><span>{when(phone.lastSeenAt)}</span></li>
                ))}
              </ul>
            )}
          </article>
        </div>
      </div>
      {notice ? <p className="lede">{notice} Phones pull every 2 hours, or when Sync is tapped on the phone.</p> : <p className="muted">Phones pull this client every 2 hours, or when Sync is tapped.</p>}
      <div className="split">
        <article className="panel">
          <h2>Booths from the mobile admin</h2>
          {roll.booths.length === 0 ? <p className="muted">No booth upload has arrived from the admin phone yet.</p> : (
            <ul className="plain">
              {roll.booths.map((booth) => (
                <li key={booth.number}><span>{booth.number}</span><span>{booth.name}</span></li>
              ))}
            </ul>
          )}
        </article>
        <article className="panel">
          <h2>Volunteers from the mobile admin</h2>
          {roll.volunteers.length === 0 ? <p className="muted">No volunteer has arrived from the admin phone yet.</p> : (
            <ul className="plain">
              {roll.volunteers.map((item) => (
                <li key={item.mobile}><span>{item.name} · {item.mobile}</span><span>{(item.booths || []).join(", ") || "No booth"}</span></li>
              ))}
            </ul>
          )}
        </article>
      </div>
      <article className="panel">
        <h2>Activity</h2>
        {detail.activity.length === 0 ? <p className="muted">No sync yet. Division on the phone: {client.sync.divisionName || "not set"}.</p> : (
          <table>
            <thead><tr><th>When</th><th>Action</th><th>Phone</th><th>Detail</th></tr></thead>
            <tbody>
              {detail.activity.map((item, index) => (
                <tr key={index}>
                  <td>{when(item.at)}</td>
                  <td><span className={"pill " + item.action.toLowerCase()}>{item.action}</span></td>
                  <td className="mono">{item.deviceId || "—"}</td>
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
