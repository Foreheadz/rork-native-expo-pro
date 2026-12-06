import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Crown, FlaskConical, Inbox, Library, LogOut, Sparkles, Trophy } from "lucide-react";

import { AddTab } from "@/components/admin/AddTab";
import { BoardTab } from "@/components/admin/BoardTab";
import { CelebListTab } from "@/components/admin/CelebListTab";
import { HintPoolBackfill } from "@/components/admin/HintPoolBackfill";
import { LabTab } from "@/components/admin/LabTab";
import { LoginScreen } from "@/components/admin/LoginScreen";
import { PacksTab } from "@/components/admin/PacksTab";
import { useAdmin } from "@/hooks/useAdmin";
import { GeneratorProvider, useGenerator } from "@/hooks/useGenerator";
import { cn } from "@/lib/utils";

type Tab = "add" | "packs" | "pending" | "library" | "lab" | "board";

function Studio() {
  const { api, logout } = useAdmin();
  const { stats } = useGenerator();
  const [tab, setTab] = useState<Tab>("add");

  const counts = useQuery({
    queryKey: ["counts"],
    queryFn: () => api<{ counts: { pending: number; approved: number } }>("/admin/counts"),
    refetchInterval: 20_000,
  });
  const pending = counts.data?.counts.pending ?? 0;
  const approved = counts.data?.counts.approved ?? 0;
  const working = stats.queued + stats.working;

  const tabs: { id: Tab; label: string; icon: typeof Sparkles; badge: number | null; pulse: boolean }[] = [
    { id: "add", label: "Add", icon: Sparkles, badge: working > 0 ? working : null, pulse: working > 0 },
    { id: "packs", label: "Packs", icon: Crown, badge: null, pulse: false },
    { id: "pending", label: "Pending", icon: Inbox, badge: pending > 0 ? pending : null, pulse: false },
    { id: "library", label: "Library", icon: Library, badge: approved > 0 ? approved : null, pulse: false },
    { id: "lab", label: "Test Lab", icon: FlaskConical, badge: null, pulse: false },
    { id: "board", label: "Daily board", icon: Trophy, badge: null, pulse: false },
  ];

  return (
    <div className="stars min-h-screen">
      <header className="sticky top-0 z-30 border-b border-white/5 bg-[hsl(254_50%_7%)]/80 backdrop-blur-xl">
        <div className="mx-auto flex max-w-7xl items-center gap-4 px-5 py-3">
          <div className="flex items-center gap-3">
            <img src="/foreheadz-logo.png" alt="" className="h-10 w-10 rounded-xl shadow-[0_0_20px_rgba(168,85,247,0.5)]" />
            <div className="hidden leading-tight sm:block">
              <p className="font-display text-base font-black">
                <span className="neon-text">FOREHEADZ</span>
              </p>
              <p className="text-[11px] uppercase tracking-[0.2em] text-white/40">Studio</p>
            </div>
          </div>

          <nav className="mx-auto flex rounded-2xl border border-white/10 bg-black/30 p-1">
            {tabs.map((t) => {
              const Icon = t.icon;
              const active = tab === t.id;
              return (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => setTab(t.id)}
                  className={cn(
                    "relative flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold transition-all active:scale-95",
                    active ? "bg-gradient-to-b from-[#a855f7] to-[#4f46e5] text-white shadow-[0_0_20px_rgba(168,85,247,0.45)]" : "text-white/55 hover:text-white",
                  )}
                >
                  <Icon className="h-4 w-4" />
                  <span>{t.label}</span>
                  {t.badge !== null && (
                    <span
                      className={cn(
                        "min-w-[20px] rounded-full px-1.5 py-0.5 text-center text-[10px] font-bold tabular-nums",
                        active ? "bg-white/25" : t.id === "pending" ? "bg-[hsl(var(--neon-pink))] text-white" : "bg-white/10",
                        t.pulse && "animate-pulse",
                      )}
                    >
                      {t.badge}
                    </span>
                  )}
                </button>
              );
            })}
          </nav>

          <button type="button" onClick={logout} className="chip-btn" aria-label="Sign out">
            <LogOut className="h-3.5 w-3.5" /> <span className="hidden md:inline">Sign out</span>
          </button>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-5 py-8">
        {tab === "add" && <AddTab onReview={() => setTab("pending")} />}
        {tab === "packs" && <PacksTab />}
        {tab === "pending" && <CelebListTab status="pending" onGoAdd={() => setTab("add")} />}
        {tab === "library" && (
          <div className="space-y-8">
            <HintPoolBackfill />
            <CelebListTab status="approved" onGoAdd={() => setTab("add")} />
          </div>
        )}
        {tab === "lab" && <LabTab />}
        {tab === "board" && <BoardTab />}
      </main>
    </div>
  );
}

const Index = () => {
  const { isAuthed } = useAdmin();
  if (!isAuthed) return <LoginScreen />;
  return (
    <GeneratorProvider>
      <Studio />
    </GeneratorProvider>
  );
};

export default Index;
