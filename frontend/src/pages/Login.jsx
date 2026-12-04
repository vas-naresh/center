import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, saveToken } from "../api";
import Mast from "../Mast";

export default function Login() {
  const navigate = useNavigate();
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const result = await api("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({ username, password })
      });
      saveToken(result.token);
      navigate("/");
    } catch (err) {
      setError(err.message || "Sign in failed");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="portal">
      <Mast />
      <nav className="menu">
        <span className="menu-current">Sign in</span>
      </nav>
      <div className="banner" aria-hidden="true" />
      <section className="stage">
        <p className="crumb">Home <span>›</span> Sign in</p>
        <form className="login-card" onSubmit={submit}>
          <h1>Staff sign in</h1>
          <p className="lede">Sign in to manage candidates and places. Booth lists and volunteers arrive from the admin phone. Volunteer phones do not sign in here.</p>
          <label>
            Staff user
            <input value={username} onChange={(event) => setUsername(event.target.value)} autoComplete="username" />
          </label>
          <label>
            Password
            <input type="password" value={password} onChange={(event) => setPassword(event.target.value)} autoComplete="current-password" />
          </label>
          {error ? <p className="form-error">{error}</p> : null}
          <button className="primary" type="submit" disabled={busy}>{busy ? "Signing in" : "Open the desk"}</button>
        </form>
      </section>
    </main>
  );
}
