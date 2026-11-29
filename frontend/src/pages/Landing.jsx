import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import api from "../api.js";
import { btnPrimary, btnSecondary } from "../components/ui.jsx";

const STEPS = [
  ["1", "Describe the problem", "Pick a service and symptoms - our diagnosis engine shows the likely cause, time and a transparent price range."],
  ["2", "Choose a verified pro", "We rank ID-verified technicians by skill, availability, distance and customer ratings."],
  ["3", "Book & track", "Send a request, follow its status in real time and rate the job when it's done."],
];

export default function Landing() {
  const [categories, setCategories] = useState([]);
  useEffect(() => { api.get("/services/categories").then((r) => setCategories(r.data)).catch(() => {}); }, []);

  return (
    <div className="space-y-16">
      <section className="rounded-3xl bg-gradient-to-br from-indigo-600 to-violet-700 px-8 py-16 text-center text-white shadow-lg">
        <h1 className="mx-auto max-w-3xl text-4xl font-extrabold leading-tight sm:text-5xl">Trusted technicians for every home repair</h1>
        <p className="mx-auto mt-4 max-w-2xl text-lg text-indigo-100">
          Electricians, plumbers, AC and carpentry experts - background-verified, rated by real customers and priced upfront.
        </p>
        <div className="mt-8 flex flex-wrap justify-center gap-3">
          <Link to="/book" className={`${btnPrimary} !bg-white !text-indigo-700 hover:!bg-indigo-50`}>Get a free estimate</Link>
          <Link to="/register" className={`${btnSecondary} !border-white/40 !bg-transparent !text-white hover:!bg-white/10`}>Join as a technician</Link>
        </div>
      </section>

      <section>
        <h2 className="mb-6 text-2xl font-bold">Popular services</h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {categories.map((c) => (
            <Link key={c.id} to={`/book?category=${c.id}`} className="rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 p-5 shadow-sm transition hover:-translate-y-0.5 hover:shadow-md">
              <div className="text-3xl">{c.icon}</div>
              <h3 className="mt-3 font-bold">{c.name}</h3>
              <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">{c.description}</p>
            </Link>
          ))}
        </div>
      </section>

      <section>
        <h2 className="mb-6 text-2xl font-bold">How it works</h2>
        <div className="grid gap-4 md:grid-cols-3">
          {STEPS.map(([n, title, text]) => (
            <div key={n} className="rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 p-6">
              <span className="flex h-9 w-9 items-center justify-center rounded-full bg-indigo-100 dark:bg-indigo-900/50 font-bold text-indigo-700 dark:text-indigo-300">{n}</span>
              <h3 className="mt-3 font-bold">{title}</h3>
              <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">{text}</p>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
