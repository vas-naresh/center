import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { api, saveToken } from "../api";
import Mast from "../Mast";

const names = {
  "/": "Overview",
  "/geography": "Geography",
  "/parties": "Parties",
  "/clients": "Candidates",
  "/licenses": "Licences",
  "/reports": "Reports"
};

export default function Shell() {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const here = pathname.startsWith("/clients/") ? "Client" : (names[pathname] || "Desk");

  async function logout() {
    try { await api("/api/auth/logout", { method: "POST" }); } catch (error) { /* session already gone */ }
    saveToken("");
    navigate("/login");
  }

  return (
    <div className="portal">
      <Mast />
      <nav className="menu">
        <NavLink to="/" end>Home</NavLink>
        <NavLink to="/geography">Geography</NavLink>
        <NavLink to="/parties">Parties</NavLink>
        <NavLink to="/clients">Candidates</NavLink>
        <NavLink to="/reports">Reports</NavLink>
        <NavLink to="/licenses">Licences</NavLink>
        <button type="button" className="menu-out" onClick={logout}>Sign out</button>
      </nav>
      <div className="banner" aria-hidden="true" />
      <section className="stage">
        <p className="crumb">Home <span>›</span> {here}</p>
        <Outlet />
      </section>
    </div>
  );
}
