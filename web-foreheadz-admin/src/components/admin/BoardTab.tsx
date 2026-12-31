import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight, Eye, EyeOff, Flame, Loader2, RefreshCw, UserX, UserCheck } from "lucide-react";
import { toast } from "sonner";

import { useAdmin } from "@/hooks/useAdmin";
import { cn } from "@/lib/utils";

type BoardScore = {
  device: string;
  name: string;
  country: string | null;
  points: number;
  seconds: number;
  correct: boolean;
  hidden: boolean;
  playerHidden: boolean;
  streak: number;
  createdAt: number;
};

type SoloScore = {
  mode: string;
  device: string;
  name: string;
  country: string | null;
  score: number;
  correct: number;
  hidden: number;
  player_hidden: number;
};

const MODE_LABELS: Record<string, string> = { infinite: "Infinite", beat_the_clock: "Beat the Clock", gauntlet: "Gauntlet" };

type BoardResponse = {
  solo?: SoloScore[];
  daily: number;
  today: number;
  total: number;
  scores: BoardScore[];
  hiddenPlayers: { device: string; name: string; country: string | null }[];
};

/** "US" → 🇺🇸; unknown → 🌐 */
function flag(country: string | null): string {
  if (!country || !/^[A-Za-z]{2}$/.test(country)) return "🌐";
  const base = 0x1f1e6;
  return String.fromCodePoint(...country.toUpperCase().split("").map((c) => base + c.charCodeAt(0) - 65));
}

export function BoardTab() {
  const { api } = useAdmin();
  const queryClient = useQueryClient();
  const [daily, setDaily] = useState<number | null>(null);

  const board = useQuery({
    queryKey: ["board", daily],
    queryFn: () => api<BoardResponse>(`/admin/board${daily ? `?daily=${daily}` : ""}`),
    refetchInterval: 30_000,
  });

  const shown = board.data?.daily ?? daily;
  const today = board.data?.today ?? null;

  const hide = useMutation({
    mutationFn: (args: { device: string; daily?: number; mode?: string; hidden: boolean }) =>
      api<{ ok: boolean }>("/admin/board/hide", { method: "POST", body: args }),
    onSuccess: (_d, args) => {
      toast.success(
        args.daily !== undefined || args.mode !== undefined ? (args.hidden ? "Score hidden" : "Score shown") : args.hidden ? "Player hidden from every board" : "Player unhidden",
      );
      void queryClient.invalidateQueries({ queryKey: ["board"] });
    },
    onError: (err) => toast.error((err as Error).message),
  });

  const busyKey = hide.isPending ? `${hide.variables?.device}:${hide.variables?.daily ?? "p"}` : null;
  const step = (delta: number) => {
    if (!shown) return;
    const next = shown + delta;
    if (next < 1 || (today !== null && next > today)) return;
    setDaily(next);
  };

  const ranks = new Map<string, number>();
  for (const s of board.data?.scores ?? []) {
    if (s.correct && !s.hidden && !s.playerHidden) ranks.set(s.device, ranks.size + 1);
  }

  return (
    <div className="space-y-8">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-[11px] font-bold uppercase tracking-[0.2em] text-white/40">Worldwide</p>
          <h1 className="font-display text-3xl font-black">Daily board</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Hide an offensive name or a suspicious score. Hidden entries disappear from the iPhone and Android boards right away.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button type="button" className="chip-btn" onClick={() => step(-1)} disabled={!shown || shown <= 1} aria-label="Previous Daily">
            <ChevronLeft className="h-4 w-4" />
          </button>
          <div className="glass min-w-[150px] rounded-2xl px-4 py-2 text-center">
            <p className="font-display text-lg font-black tabular-nums">Daily #{shown ?? "…"}</p>
            <p className="text-[11px] text-white/45">
              {shown !== null && shown === today ? "Today · " : ""}
              {board.data ? `${board.data.total.toLocaleString()} players` : "Loading"}
            </p>
          </div>
          <button
            type="button"
            className="chip-btn"
            onClick={() => step(1)}
            disabled={!shown || today === null || shown >= today}
            aria-label="Next Daily"
          >
            <ChevronRight className="h-4 w-4" />
          </button>
          <button type="button" className="chip-btn" onClick={() => void board.refetch()} aria-label="Refresh">
            <RefreshCw className={cn("h-3.5 w-3.5", board.isFetching && "animate-spin")} />
          </button>
        </div>
      </div>

      {board.isLoading && (
        <div className="flex justify-center py-16">
          <Loader2 className="h-6 w-6 animate-spin text-white/50" />
        </div>
      )}

      {board.isError && (
        <div className="glass rounded-3xl p-6 text-center">
          <p className="text-sm text-white/70">{(board.error as Error).message}</p>
          <button type="button" onClick={() => void board.refetch()} className="arcade-btn mt-4">
            Try again
          </button>
        </div>
      )}

      {board.data && board.data.scores.length === 0 && (
        <div className="glass rounded-3xl p-10 text-center text-sm text-white/55">No scores for this Daily yet.</div>
      )}

      {board.data && board.data.scores.length > 0 && (
        <div className="glass overflow-hidden rounded-3xl">
          <div className="hidden grid-cols-[56px_1fr_90px_80px_80px_250px] gap-3 border-b border-white/5 px-5 py-3 text-[11px] font-bold uppercase tracking-wider text-white/40 md:grid">
            <span>Rank</span>
            <span>Player</span>
            <span className="text-right">Time</span>
            <span className="text-right">Points</span>
            <span className="text-right">Streak</span>
            <span className="text-right">Moderation</span>
          </div>
          <ul>
            {board.data.scores.map((s) => {
              const rank = ranks.get(s.device) ?? 0;
              const visible = rank > 0;
              const scoreBusy = busyKey === `${s.device}:${board.data.daily}`;
              const playerBusy = busyKey === `${s.device}:p`;
              return (
                <li
                  key={s.device}
                  className={cn(
                    "grid grid-cols-[44px_1fr_auto] items-center gap-3 border-b border-white/5 px-5 py-3 last:border-0 md:grid-cols-[56px_1fr_90px_80px_80px_250px]",
                    !visible && "opacity-55",
                  )}
                >
                  <span className="font-display text-lg font-black tabular-nums text-white/80">
                    {visible ? (rank <= 3 ? ["🥇", "🥈", "🥉"][rank - 1] : rank) : "–"}
                  </span>
                  <div className="min-w-0">
                    <p className="truncate font-semibold">
                      <span className="mr-2">{flag(s.country)}</span>
                      {s.name}
                    </p>
                    <div className="mt-0.5 flex flex-wrap gap-1.5 text-[10px] font-bold uppercase tracking-wide">
                      {!s.correct && <span className="rounded bg-white/10 px-1.5 py-0.5 text-white/60">Missed</span>}
                      {s.hidden && <span className="rounded bg-[hsl(var(--neon-amber))]/20 px-1.5 py-0.5 text-[hsl(var(--neon-amber))]">Score hidden</span>}
                      {s.playerHidden && <span className="rounded bg-[hsl(var(--neon-pink))]/20 px-1.5 py-0.5 text-[hsl(var(--neon-pink))]">Player hidden</span>}
                      <span className="font-mono normal-case text-white/30">{s.device.slice(0, 8)}</span>
                      <span className="text-white/30 md:hidden">
                        {s.correct ? `${s.seconds.toFixed(1)}s · ${s.points} pts` : ""}
                      </span>
                    </div>
                  </div>
                  <span className="hidden text-right tabular-nums text-white/70 md:block">{s.correct ? `${s.seconds.toFixed(1)}s` : "—"}</span>
                  <span className="hidden text-right font-display font-black tabular-nums md:block">{s.points}</span>
                  <span className="hidden items-center justify-end gap-1 text-right tabular-nums text-white/70 md:flex">
                    <Flame className="h-3.5 w-3.5 text-[hsl(var(--neon-amber))]" />
                    {s.streak}
                  </span>
                  <div className="col-span-3 flex justify-end gap-2 md:col-span-1">
                    <button
                      type="button"
                      className="chip-btn"
                      disabled={hide.isPending}
                      onClick={() => hide.mutate({ device: s.device, daily: board.data.daily, hidden: !s.hidden })}
                    >
                      {scoreBusy ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : s.hidden ? <Eye className="h-3.5 w-3.5" /> : <EyeOff className="h-3.5 w-3.5" />}
                      {s.hidden ? "Show score" : "Hide score"}
                    </button>
                    <button
                      type="button"
                      className="chip-btn"
                      disabled={hide.isPending}
                      onClick={() => {
                        if (!s.playerHidden && !window.confirm(`Hide "${s.name}" from every board?`)) return;
                        hide.mutate({ device: s.device, hidden: !s.playerHidden });
                      }}
                    >
                      {playerBusy ? (
                        <Loader2 className="h-3.5 w-3.5 animate-spin" />
                      ) : s.playerHidden ? (
                        <UserCheck className="h-3.5 w-3.5" />
                      ) : (
                        <UserX className="h-3.5 w-3.5" />
                      )}
                      {s.playerHidden ? "Unhide" : "Hide player"}
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        </div>
      )}

      {board.data?.solo && board.data.solo.length > 0 && (
        <section>
          <h2 className="font-display text-xl font-bold">Single Player</h2>
          <p className="mb-3 text-xs text-muted-foreground">All-time best per player and game type.</p>
          <ul className="glass overflow-hidden rounded-3xl">
            {board.data.solo.map((s) => (
              <li
                key={`${s.mode}-${s.device}`}
                className={cn(
                  "flex flex-wrap items-center justify-between gap-3 border-b border-white/5 px-5 py-3 last:border-0",
                  (s.hidden || s.player_hidden) && "opacity-55",
                )}
              >
                <div className="min-w-0">
                  <p className="truncate font-semibold">
                    <span className="mr-2">{flag(s.country)}</span>
                    {s.name}
                  </p>
                  <p className="text-xs text-white/45">
                    {MODE_LABELS[s.mode] ?? s.mode} · {s.score.toLocaleString()} pts · {s.correct} correct
                    {s.player_hidden ? " · Player hidden" : ""}
                  </p>
                </div>
                <div className="flex gap-2">
                  <button
                    type="button"
                    className="chip-btn"
                    disabled={hide.isPending}
                    onClick={() => hide.mutate({ device: s.device, mode: s.mode, hidden: !s.hidden })}
                  >
                    {s.hidden ? <Eye className="h-3.5 w-3.5" /> : <EyeOff className="h-3.5 w-3.5" />}
                    {s.hidden ? "Show score" : "Hide score"}
                  </button>
                  {!s.player_hidden && (
                    <button
                      type="button"
                      className="chip-btn"
                      disabled={hide.isPending}
                      onClick={() => {
                        if (window.confirm(`Hide "${s.name}" from every board?`)) hide.mutate({ device: s.device, hidden: true });
                      }}
                    >
                      <UserX className="h-3.5 w-3.5" /> Hide player
                    </button>
                  )}
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {board.data && board.data.hiddenPlayers.length > 0 && (
        <section>
          <h2 className="font-display text-xl font-bold">Hidden players</h2>
          <p className="mb-3 text-xs text-muted-foreground">Hidden from every Daily and the Streaks board.</p>
          <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
            {board.data.hiddenPlayers.map((p) => (
              <div key={p.device} className="glass flex items-center justify-between gap-3 rounded-2xl px-4 py-3">
                <div className="min-w-0">
                  <p className="truncate font-semibold">
                    <span className="mr-2">{flag(p.country)}</span>
                    {p.name}
                  </p>
                  <p className="font-mono text-[10px] text-white/30">{p.device.slice(0, 8)}</p>
                </div>
                <button
                  type="button"
                  className="chip-btn"
                  disabled={hide.isPending}
                  onClick={() => hide.mutate({ device: p.device, hidden: false })}
                >
                  <UserCheck className="h-3.5 w-3.5" /> Unhide
                </button>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
