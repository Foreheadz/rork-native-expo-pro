import { Link } from "@tanstack/react-router";
import type { ReactNode } from "react";

export const SUPPORT_EMAIL = "scottabross@gmail.com";
export const OPERATOR = "Scott Bross";
export const EFFECTIVE_DATE = "December 9, 2026";

const NAV = [
  { to: "/support", label: "Support" },
  { to: "/privacy", label: "Privacy" },
  { to: "/terms", label: "Terms" },
] as const;

export function SiteShell({ children }: { children: ReactNode }) {
  return (
    <div className="relative min-h-screen overflow-hidden">
      <div
        aria-hidden
        className="pointer-events-none absolute -top-40 left-1/2 h-[520px] w-[900px] -translate-x-1/2 rounded-full opacity-50 blur-3xl"
        style={{ background: "radial-gradient(closest-side, #FF006E55, #8338EC33, transparent)" }}
      />
      <header className="relative z-10 mx-auto flex max-w-5xl items-center justify-between gap-3 px-5 py-6 sm:px-6">
        <Link to="/" className="flex shrink-0 items-center gap-2.5">
          <img src="/icon.png" alt="" className="h-9 w-9 shrink-0 rounded-[10px] shadow-lg shadow-black/40" />
          <span className="hidden text-xl font-extrabold tracking-tight min-[400px]:inline">Foreheadz</span>
        </Link>
        <nav className="flex gap-1 text-sm font-medium sm:gap-2">
          {NAV.map((item) => (
            <Link
              key={item.to}
              to={item.to}
              className="rounded-full px-3 py-2 text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
              activeProps={{ className: "bg-secondary text-foreground" }}
            >
              {item.label}
            </Link>
          ))}
        </nav>
      </header>
      <main className="relative z-10">{children}</main>
      <footer className="relative z-10 mx-auto mt-24 flex max-w-5xl flex-col gap-3 border-t px-6 py-10 text-sm text-muted-foreground sm:flex-row sm:justify-between">
        <span>© 2026 {OPERATOR}. Foreheadz.</span>
        <span className="flex gap-5">
          {NAV.map((item) => (
            <Link key={item.to} to={item.to} className="hover:text-foreground">
              {item.label}
            </Link>
          ))}
          <a href={`mailto:${SUPPORT_EMAIL}`} className="hover:text-foreground">
            Contact
          </a>
        </span>
      </footer>
    </div>
  );
}

export function LegalPage({ title, intro, children }: { title: string; intro?: ReactNode; children: ReactNode }) {
  return (
    <SiteShell>
      <article className="legal mx-auto max-w-3xl px-6 pt-10">
        <p className="mb-3 text-sm font-semibold uppercase tracking-[0.2em] text-primary">Foreheadz</p>
        <h1 className="text-4xl font-extrabold tracking-tight sm:text-5xl">{title}</h1>
        {intro !== undefined && <div className="mt-5 text-lg text-muted-foreground">{intro}</div>}
        <div className="mt-6">{children}</div>
      </article>
    </SiteShell>
  );
}
