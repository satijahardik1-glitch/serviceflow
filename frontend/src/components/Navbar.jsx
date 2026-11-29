import { useState } from "react";
import { Link, NavLink, useNavigate } from "react-router-dom";
import { dashboardPath, useAuth } from "../context/AuthContext.jsx";

export default function Navbar() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [dark, setDark] = useState(() => document.documentElement.classList.contains("dark"));
  const toggleTheme = () => {
    const next = !dark;
    document.documentElement.classList.toggle("dark", next);
    try { localStorage.setItem("sf_theme", next ? "dark" : "light"); } catch { /* storage unavailable */ }
    setDark(next);
  };
  const link = ({ isActive }) => `text-sm font-medium ${isActive ? "text-indigo-600 dark:text-indigo-400" : "text-slate-600 dark:text-slate-300 hover:text-slate-900 dark:hover:text-white"}`;

  return (
    <header className="sticky top-0 z-20 border-b border-slate-200 dark:border-slate-700 bg-white/90 dark:bg-slate-900/90 backdrop-blur">
      <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-3">
        <Link to="/" className="text-xl font-extrabold text-indigo-600 dark:text-indigo-400">Service<span className="text-slate-900 dark:text-slate-100">Flow</span></Link>
        <nav className="flex items-center gap-4 sm:gap-5">
          <NavLink to="/technicians" className={link}>Find technicians</NavLink>
          <button onClick={toggleTheme} aria-label={dark ? "Switch to light mode" : "Switch to dark mode"} title={dark ? "Light mode" : "Dark mode"}
            className="rounded-lg border border-slate-300 dark:border-slate-600 px-2.5 py-1.5 text-sm hover:bg-slate-50 dark:hover:bg-slate-800">
            {dark ? "☀️" : "🌙"}
          </button>
          {(!user || user.role === "customer") && <NavLink to="/book" className={link}>Book a service</NavLink>}
          {user ? (
            <>
              <NavLink to={dashboardPath(user.role)} className={link}>Dashboard</NavLink>
              <span className="hidden text-sm text-slate-500 dark:text-slate-400 sm:inline">Hi, {user.name.split(" ")[0]}</span>
              <button onClick={() => { logout(); navigate("/"); }} className="rounded-lg border border-slate-300 dark:border-slate-600 px-3 py-1.5 text-sm font-medium hover:bg-slate-50 dark:hover:bg-slate-800">
                Log out
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login" className={link}>Log in</NavLink>
              <Link to="/register" className="rounded-lg bg-indigo-600 px-3 py-1.5 text-sm font-semibold text-white hover:bg-indigo-700">Sign up</Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
