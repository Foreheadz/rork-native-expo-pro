import { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft, EyeOff, Loader2, Plus, Search, Sparkles, Trash2 } from "lucide-react";
import { toast } from "sonner";

import { useAdmin } from "@/hooks/useAdmin";
import { useGenerator } from "@/hooks/useGenerator";
import { imageSrc, PACKS, PACK_TARGET, parseNames, type Celeb, type Pack } from "@/lib/backend";
import { cn } from "@/lib/utils";
import { CelebEditor } from "./CelebEditor";
import { ForeheadPreview } from "./ForeheadPreview";

/** Live member count: approved foreheads that are actually in the game. */
function liveCount(members: Celeb[], packId: string): number {
  return members.filter((m) => m.pack === packId && m.status === "approved" && m.inGame).length;
}

function ProgressBar({ value, target }: { value: number; target: number }) {
  const pct = Math.min(100, Math.round((value / target) * 100));
  const full = value >= target;
  return (
    <div>
      <div className="flex items-baseline justify-between">
        <span className={cn("font-display text-2xl font-black tabular-nums", full ? "text-[hsl(var(--neon-mint))]" : "text-white")}>
          {value}
          <span className="text-sm text-white/40"> / {target}</span>
        </span>
        {full && <span className="text-[10px] font-black uppercase tracking-wider text-[hsl(var(--neon-mint))]">Complete</span>}
      </div>
      <div className="mt-1.5 h-2 overflow-hidden rounded-full bg-white/10">
        <div
          className={cn(
            "h-full rounded-full transition-all duration-700",
            full ? "bg-gradient-to-r from-[#06d6a0] to-[#8ffcc4]" : "bg-gradient-to-r from-[#ff006e] via-[#8338ec] to-[#3a86ff]",
          )}
          style={{ width: `${Math.max(3, pct)}%` }}
        />
      </div>
    </div>
  );
}

function PackCard({ pack, members, onOpen, index }: { pack: Pack; members: Celeb[]; onOpen: () => void; index: number }) {
  const roster = members.filter((m) => m.pack === pack.id);
  const count = liveCount(members, pack.id);
  const pending = roster.filter((m) => m.status === "pending").length;
  return (
    <button
      type="button"
      onClick={onOpen}
      className="glass pop-in flex flex-col gap-3 rounded-[26px] p-5 text-left transition-all duration-200 hover:-translate-y-1 hover:border-primary/40 hover:shadow-[0_18px_40px_-12px_rgba(168,85,247,0.45)] active:scale-[0.98]"
      style={{ animationDelay: `${Math.min(index, 8) * 60}ms` }}
    >
      <div className="flex items-start justify-between">
        <div className="text-3xl">{pack.emoji}</div>
        {pending > 0 && (
          <span className="rounded-full bg-[hsl(var(--neon-amber))]/20 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-[hsl(var(--neon-amber))]">
            {pending} pending
          </span>
        )}
      </div>
      <div>
        <p className="font-display text-lg font-bold">{pack.title}</p>
        <p className="text-xs text-muted-foreground">{pack.tagline}</p>
      </div>
      <ProgressBar value={count} target={pack.target ?? PACK_TARGET} />
      <div className="flex -space-x-2">
        {roster.slice(0, 7).map((m) => (
          <img
            key={m.id}
            src={imageSrc(m)}
            alt=""
            className="h-8 w-8 rounded-full border-2 border-[hsl(254_50%_7%)] object-cover"
            style={{ objectPosition: "center 5%" }}
          />
        ))}
        {roster.length > 7 && (
          <div className="flex h-8 w-8 items-center justify-center rounded-full border-2 border-[hsl(254_50%_7%)] bg-white/10 text-[10px] font-bold text-white/70">
            +{roster.length - 7}
          </div>
        )}
        {roster.length === 0 && <p className="text-xs text-white/30">No members yet</p>}
      </div>
    </button>
  );
}

function MemberTile({ celeb, onOpen, onRemove, removing }: { celeb: Celeb; onOpen: () => void; onRemove: () => void; removing: boolean }) {
  const hidden = celeb.status === "approved" && !celeb.inGame;
  return (
    <div className="group pop-in relative">
      <button
        type="button"
        onClick={onOpen}
        aria-label={`Edit ${celeb.name}`}
        className={cn(
          "w-full rounded-[22px] border border-white/5 bg-white/[0.03] p-2 pb-2.5 text-left transition-all duration-200 hover:-translate-y-0.5 hover:border-primary/40 hover:bg-white/[0.06] active:scale-[0.98]",
          hidden && "opacity-50",
        )}
      >
        <ForeheadPreview src={imageSrc(celeb)} maskHeight={celeb.maskHeight} label={null} />
        <p className="mt-2 truncate px-1 text-xs font-semibold">{celeb.name}</p>
      </button>
      {celeb.status === "pending" && (
        <span className="pointer-events-none absolute left-3 top-3 z-10 rounded-md bg-[hsl(var(--neon-amber))] px-1.5 py-0.5 text-[9px] font-black uppercase text-black">
          Pending
        </span>
      )}
      {hidden && <EyeOff className="pointer-events-none absolute left-3 top-3 z-10 h-3.5 w-3.5 rounded-md bg-black/50 p-0.5 text-white/80" />}
      <button
        type="button"
        onClick={onRemove}
        disabled={removing}
        aria-label={`Remove ${celeb.name} from pack`}
        className="absolute right-2 top-2 z-10 flex h-7 w-7 items-center justify-center rounded-lg bg-black/60 text-white/70 opacity-0 transition hover:bg-[hsl(var(--neon-pink))] hover:text-white group-hover:opacity-100 disabled:opacity-100"
      >
        {removing ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Trash2 className="h-3.5 w-3.5" />}
      </button>
    </div>
  );
}

function PackDetail({ pack, members, onBack }: { pack: Pack; members: Celeb[]; onBack: () => void }) {
  const { api } = useAdmin();
  const { enqueue, stats } = useGenerator();
  const queryClient = useQueryClient();
  const [search, setSearch] = useState<string>("");
  const [text, setText] = useState<string>("");
  const [selected, setSelected] = useState<Celeb | null>(null);
  const names = useMemo(() => parseNames(text), [text]);
  const searching = search.trim().length > 0;

  const roster = members.filter((m) => m.pack === pack.id);
  const count = liveCount(members, pack.id);
  const busy = stats.queued + stats.working > 0;

  const candidates = useQuery({
    queryKey: ["celebs", "approved", "search"],
    queryFn: () => api<{ celebs: Celeb[]; total: number }>(`/admin/celebs?status=approved&limit=2000&offset=0`),
    enabled: searching,
    staleTime: 30_000,
  });

  const results = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return [];
    const mine = new Set(roster.map((m) => m.id));
    return (candidates.data?.celebs ?? [])
      .filter((c) => c.name.toLowerCase().includes(q) && !mine.has(c.id))
      .slice(0, 8);
  }, [search, candidates.data, roster]);

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["packs"] });
    void queryClient.invalidateQueries({ queryKey: ["celebs"] });
  };

  const assign = useMutation({
    mutationFn: (id: string) => api<{ celeb: Celeb }>("/admin/packs/assign", { method: "POST", body: { id, pack: pack.id } }),
    onSuccess: (res) => {
      refresh();
      toast.success(`${res.celeb.name} added to ${pack.title}`);
    },
    onError: (err: Error) => toast.error(err.message),
  });

  const unassign = useMutation({
    mutationFn: (id: string) => api<{ celeb: Celeb }>("/admin/packs/assign", { method: "POST", body: { id, pack: null } }),
    onSuccess: (res) => {
      refresh();
      toast(`${res.celeb.name} removed from ${pack.title}`);
    },
    onError: (err: Error) => toast.error(err.message),
  });

  return (
    <div>
      <button type="button" onClick={onBack} className="chip-btn mb-5">
        <ArrowLeft className="h-3.5 w-3.5" /> All packs
      </button>

      <div className="glass rounded-[28px] p-6">
        <div className="flex items-start gap-4">
          <div className="text-5xl">{pack.emoji}</div>
          <div className="min-w-0 flex-1">
            <h2 className="font-display text-2xl font-black">{pack.title}</h2>
            <p className="text-sm text-muted-foreground">{pack.tagline}</p>
          </div>
          <div className="w-40">
            <ProgressBar value={count} target={pack.target ?? PACK_TARGET} />
          </div>
        </div>
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <section className="glass rounded-[28px] p-6">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-br from-[#3a86ff] to-[#8338ec] shadow-[0_0_20px_rgba(58,134,255,0.4)]">
              <Search className="h-5 w-5" />
            </div>
            <div>
              <h3 className="font-display text-lg font-bold">Add an existing forehead</h3>
              <p className="text-sm text-muted-foreground">Search your library, then tap to assign.</p>
            </div>
          </div>
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search the library…"
            className="mt-4 h-11 w-full rounded-xl border border-white/10 bg-black/30 px-3 text-sm outline-none focus:border-primary"
          />
          {searching && (
            <div className="mt-3 space-y-2">
              {candidates.isLoading ? (
                <div className="flex items-center gap-2 px-1 text-sm text-white/40">
                  <Loader2 className="h-4 w-4 animate-spin" /> Searching…
                </div>
              ) : results.length === 0 ? (
                <p className="px-1 text-sm text-white/40">No match in the library.</p>
              ) : (
                results.map((c) => (
                  <div key={c.id} className="flex items-center gap-3 rounded-2xl border border-white/5 bg-white/[0.03] p-2">
                    <img src={imageSrc(c)} alt="" className="h-10 w-10 rounded-xl object-cover" style={{ objectPosition: "center 5%" }} />
                    <p className="min-w-0 flex-1 truncate text-sm font-semibold">{c.name}</p>
                    {c.pack && c.pack !== pack.id && (
                      <span className="text-[10px] font-bold uppercase tracking-wide text-[hsl(var(--neon-amber))]">
                        in {PACKS.find((p) => p.id === c.pack)?.title ?? "another pack"}
                      </span>
                    )}
                    <button
                      type="button"
                      onClick={() => assign.mutate(c.id)}
                      disabled={assign.isPending && assign.variables === c.id}
                      className="chip-btn"
                    >
                      {assign.isPending && assign.variables === c.id ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Plus className="h-3.5 w-3.5" />}
                      Add
                    </button>
                  </div>
                ))
              )}
            </div>
          )}

          <div className="mt-6 border-t border-white/5 pt-5">
            <div className="flex items-center gap-3">
              <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-br from-[#ff006e] to-[#8338ec] shadow-[0_0_20px_rgba(255,0,110,0.45)]">
                <Sparkles className="h-5 w-5" />
              </div>
              <div>
                <h3 className="font-display text-lg font-bold">Generate into {pack.title}</h3>
                <p className="text-sm text-muted-foreground">Same pipeline as Add — they land in Pending with this pack attached.</p>
              </div>
            </div>
            <textarea
              value={text}
              onChange={(e) => setText(e.target.value)}
              rows={4}
              placeholder={"One name per line, or comma-separated"}
              className="mt-4 w-full resize-none rounded-2xl border border-white/10 bg-black/30 p-3 font-mono text-sm leading-relaxed outline-none placeholder:text-white/20 focus:border-primary"
            />
            <div className="mt-3 flex items-center justify-between gap-4">
              <p className="text-sm text-muted-foreground">{names.length === 0 ? "No names yet" : `${names.length} name${names.length === 1 ? "" : "s"} ready`}</p>
              <button
                type="button"
                disabled={names.length === 0}
                onClick={() => {
                  enqueue(names, pack.id);
                  setText("");
                }}
                className="arcade-btn coral"
              >
                <Sparkles className="h-4 w-4" /> Generate
              </button>
            </div>
            {busy && <p className="mt-2 text-xs text-[hsl(var(--neon-amber))]">A generation queue is already running — new names join the end of it.</p>}
          </div>
        </section>

        <section className="glass rounded-[28px] p-6">
          <div className="flex items-center justify-between">
            <h3 className="font-display text-lg font-bold">Roster</h3>
            <p className="text-xs text-muted-foreground">
              {count} live · {roster.length} assigned
            </p>
          </div>
          {roster.length === 0 ? (
            <div className="flex flex-col items-center py-16 text-center text-white/30">
              <div className="wobble text-5xl">🧠</div>
              <p className="mt-3 text-sm">Nobody here yet.</p>
              <p className="text-xs">Search the library or generate new names.</p>
            </div>
          ) : (
            <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3">
              {roster
                .slice()
                .sort((a, b) => a.name.localeCompare(b.name))
                .map((m) => (
                  <MemberTile
                    key={m.id}
                    celeb={m}
                    onOpen={() => setSelected(m)}
                    onRemove={() => unassign.mutate(m.id)}
                    removing={unassign.isPending && unassign.variables === m.id}
                  />
                ))}
            </div>
          )}
        </section>
      </div>

      <CelebEditor
        celeb={selected}
        onClose={() => setSelected(null)}
        onChanged={(c) => {
          setSelected(c);
          refresh();
        }}
      />
    </div>
  );
}

/** Packs overview + per-pack roster management. */
export function PacksTab() {
  const { api } = useAdmin();
  const [selected, setSelected] = useState<Pack | null>(null);

  const members = useQuery({
    queryKey: ["packs"],
    queryFn: () => api<{ members: Celeb[] }>("/admin/packs"),
    refetchInterval: 20_000,
  });

  if (selected) {
    return <PackDetail pack={selected} members={members.data?.members ?? []} onBack={() => setSelected(null)} />;
  }

  return (
    <div>
      <div className="mb-6">
        <h2 className="font-display text-2xl font-black">Celebrity packs</h2>
        <p className="text-sm text-muted-foreground">
          Fill each pack to its target number of foreheads. Players unlock packs in the app — new members appear on their next launch.
        </p>
      </div>

      {members.isLoading ? (
        <div className="flex items-center gap-2 text-sm text-white/40">
          <Loader2 className="h-4 w-4 animate-spin" /> Loading packs…
        </div>
      ) : members.isError ? (
        <div className="glass rounded-[28px] p-10 text-center">
          <p className="font-semibold">Couldn't load packs</p>
          <p className="mt-1 text-sm text-muted-foreground">{(members.error as Error).message}</p>
          <button type="button" onClick={() => void members.refetch()} className="arcade-btn mt-5">
            Try again
          </button>
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {PACKS.map((pack, i) => (
            <PackCard key={pack.id} pack={pack} members={members.data?.members ?? []} onOpen={() => setSelected(pack)} index={i} />
          ))}
        </div>
      )}
    </div>
  );
}
