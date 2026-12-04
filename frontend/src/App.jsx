import { Navigate, Route, Routes } from "react-router-dom";
import { token } from "./api";
import Login from "./pages/Login";
import Shell from "./pages/Shell";
import Dashboard from "./pages/Dashboard";
import Clients from "./pages/Clients";
import ClientDetail from "./pages/ClientDetail";
import Licenses from "./pages/Licenses";
import Geography from "./pages/Geography";
import Reports from "./pages/Reports";
import Parties from "./pages/Parties";

function Private({ children }) {
  if (!token()) return <Navigate to="/login" replace />;
  return children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route path="/" element={<Private><Shell /></Private>}>
        <Route index element={<Dashboard />} />
        <Route path="geography" element={<Geography />} />
        <Route path="clients" element={<Clients />} />
        <Route path="parties" element={<Parties />} />
        <Route path="clients/:id" element={<ClientDetail />} />
        <Route path="licenses" element={<Licenses />} />
        <Route path="reports" element={<Reports />} />
      </Route>
    </Routes>
  );
}
