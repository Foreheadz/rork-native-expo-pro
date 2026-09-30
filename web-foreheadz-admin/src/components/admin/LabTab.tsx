import { memo, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { AlertTriangle, Calculator, Eye, FlaskConical, ImageOff, Loader2, RotateCcw, Shuffle, Sparkles, Trash2 } from "lucide-react";
import { toast } from "sonner";

import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Slider } from "@/components/ui/slider";
import { Switch } from "@/components/ui/switch";
import { useAdmin } from "@/hooks/useAdmin";
import { adminImageUrl, type Lab, type LabSlot } from "@/lib/backend";
import { cn } from "@/lib/utils";
import { ForeheadPreview } from "./ForeheadPreview";

const LAB_KEY = ["lab"] as const;
const IMAGE_COUNT = 5;
const ROSTER_GOAL = 2500;
const EXISTING = 492;

type Phase = "idle" | "starting" | "hints" | "images";

/** Fetches a password-protected lab image and returns an object URL. */
function useLabImage(slot: LabSlot): string | null {
  const { password } = useAdmin();
  const q = useQuery({
    queryKey: ["lab-img", slot.slot, slot.version],
    queryFn: () => adminImageUrl(password ?? "", `/admin/lab/img/${slot.slot}?v=${slot.version}`),
    enabled: slot.status === "done" && slot.version > 0 && Boolean(password),
    staleTime: Infinity,
    gcTime: 5 * 60_000,
  });
  return q.data ?? null;
}

const SlotCard = memo(function SlotCard({
  slot,
  index,
  working,
  gamePreview,
  onRetry,
  onMask,
  disabled,
}: {
  slot: LabSlot;
  index: number;
  working: boolean;
  gamePreview: boolean;
  onRetry: (slot: number) => void;
  onMask: (slot: number, value: number) => void;
  disabled: boolean;
}) {
  const src = useLabImage(slot);
  const [mask, setMask] = useState<number>(slot.maskHeight);
  useEffect(() => setMask(slot.maskHeight), [slot.maskHeight]);

  return (
    <div
      className={cn(
        "pop-in rounded-3xl border p-3 transition-colors",
        working ? "border-primary/50 bg-primary/10 shadow-[0_0_30px_hsl(271_91%_65%/0.25)]" : "border-white/5 bg-black/20",
      )}
      style={{ animationDelay: `${index * 60}ms` }}
    >
      <div className="mb-3 flex items-center justify-between gap-2 px-1">
        <div className="min-w-0">
          <p className="font-display text-[10px] font-bold uppercase tracking-[0.18em] text-white/40">Look {index + 1}</p>
          <p className="truncate text-sm font-semibold">{slot.label}</p>
        </div>
        {slot.status === "done" && (
          <button type="button" onClick={() => onRetry(slot.slot)} disabled={disabled} className="chip-btn h-8 px-2" aria-label="Redraw">
            <RotateCcw className="h-3.5 w-3.5" />
          </button>
        )}
      </div>

      {slot.status === "done" && src ? (
        <ForeheadPreview src={src} maskHeight={mask} revealed={!gamePreview} label={gamePreview ? "WHO IS IT?" : null} />
      ) : (
        <div className="relative aspect-square w-full overflow-hidden rounded-[22px] border-2 border-white/10 bg-white/[0.03]">
          {working || (slot.status === "done" && !src) ? (
            <>
              <div className="shimmer absolute inset-0" />
              <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 text-center">
                <Loader2 className="h-7 w-7 animate-spin text-primary" />
                <p className="text-[11px] text-white/60">{working ? "Drawing…" : "Loading…"}</p>
              </div>
            </>
          ) : slot.status === "failed" ? (
            <div className="flex h-full flex-col items-center justify-center gap-2 p-4 text-center">
              <AlertTriangle className="h-7 w-7 text-[hsl(var(--neon-pink))]" />
              <p className="line-clamp-3 text-[11px] text-white/60">{slot.error ?? "Failed"}</p>
              <button type="button" onClick={() => onRetry(slot.slot)} disabled={disabled} className="chip-btn mt-1">
                <RotateCcw className="h-3.5 w-3.5" /> Retry
              </button>
            </div>
          ) : (
            <div className="flex h-full items-center justify-center text-white/20">
              <ImageOff className="h-8 w-8" />
            </div>
          )}
        </div>
      )}

      {slot.status === "done" && gamePreview && (
        <div className="mt-5 px-1">
          <div className="flex items-center justify-between text-[11px]">
            <span className="text-white/50">Mask</span>
            <span className="font-display tabular-nums text-[hsl(var(--neon-pink))]">{Math.round(mask)}%</span>
          </div>
          <Slider
            className="mt-2 [&_[role=slider]]:h-4 [&_[role=slider]]:w-4 [&_[role=slider]]:border-[hsl(var(--neon-pink))] [&>span:first-child>span]:bg-gradient-to-r [&>span:first-child>span]:from-[#ff006e] [&>span:first-child>span]:to-[#8338ec]"
            min={20}
            max={85}
            step={1}
            value={[mask]}
            onValueChange={(v) => setMask(v[0] ?? mask)}
            onValueCommit={(v) => onMask(slot.slot, v[0] ?? mask)}
          />
        </div>
      )}
    </div>
  );
});

function ShuffleRound({ lab, gamePreview }: { lab: Lab; gamePreview: boolean }) {
  const ready = useMemo(() => lab.slots.filter((s) => s.status === "done"), [lab.slots]);
  const [pick, setPick] = useState<{ slot: number; start: number } | null>(null);
  const [spin, setSpin] = useState<number>(0);

  const shuffle = useCallback(() => {
    if (ready.length === 0 || lab.hints.length === 0) return;
    const slot = ready[Math.floor(Math.random() * ready.length)]?.slot ?? 0;
    const maxStart = Math.max(0, lab.hints.length - 4);
    setPick({ slot, start: Math.floor(Math.random() * (maxStart + 1)) });
    setSpin((n) => n + 1);
  }, [ready, lab.hints.length]);

  const chosen = pick ? lab.slots.find((s) => s.slot === pick.slot) : undefined;
  const hints = pick ? lab.hints.slice(pick.start, pick.start + 4) : [];
  const canShuffle = ready.length > 0 && lab.hints.length >= 4;

  return (
    <section className="glass rounded-[28px] p-6">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h3 className="font-display text-base font-bold">Shuffle round</h3>
          <p className="text-sm text-muted-foreground">1 random forehead + a random window of 4 hints, hardest → easiest.</p>
        </div>
        <button type="button" onClick={shuffle} disabled={!canShuffle} className="arcade-btn">
          <Shuffle className="h-4 w-4" /> Shuffle
        </button>
      </div>

      {chosen && pick ? (
        <div key={spin} className="pop-in mt-6 grid items-start gap-6 sm:grid-cols-[220px_1fr]">
          <ShuffleImage slot={chosen} gamePreview={gamePreview} />
          <div>
            <p className="text-xs uppercase tracking-wider text-muted-foreground">
              {chosen.label} · hints {pick.start + 1}–{pick.start + hints.length}
            </p>
            <div className="mt-3 grid grid-cols-2 gap-2">
              {hints.map((h, i) => (
                <div
                  key={`${spin}-${i}`}
                  className="pop-in rounded-2xl border border-white/10 bg-gradient-to-br from-white/[0.07] to-white/[0.02] p-3"
                  style={{ animationDelay: `${150 + i * 180}ms` }}
                >
                  <p className="font-display text-[10px] font-bold text-[hsl(var(--neon-amber))]">{(i + 1) * 2}s</p>
                  <p className="mt-1 text-sm font-semibold leading-snug">{h}</p>
                </div>
              ))}
            </div>
            <p className="mt-3 text-xs text-white/35">In the game these reveal at 2s, 4s, 6s and 8s.</p>
          </div>
        </div>
      ) : (
        <p className="mt-6 rounded-2xl border border-dashed border-white/10 py-8 text-center text-sm text-white/35">
          {canShuffle ? "Hit Shuffle to deal a sample round." : "Available once at least 1 forehead and the hints are ready."}
        </p>
      )}
    </section>
  );
}

function ShuffleImage({ slot, gamePreview }: { slot: LabSlot; gamePreview: boolean }) {
  const src = useLabImage(slot);
  if (!src) return <div className="shimmer aspect-square w-full rounded-[22px]" />;
  return <ForeheadPreview src={src} maskHeight={slot.maskHeight} revealed={!gamePreview} label={gamePreview ? "WHO IS IT?" : null} />;
}

function CostCard({ doneCount }: { doneCount: number }) {
  const [before, setBefore] = useState<string>("");
  const [after, setAfter] = useState<string>("");
  const b = Number(before);
  const a = Number(after);
  const valid = before !== "" && after !== "" && Number.isFinite(b) && Number.isFinite(a) && b > a && doneCount > 0;
  const perImage = valid ? (b - a) / doneCount : 0;
  const fmt = (n: number) => n.toLocaleString(undefined, { maximumFractionDigits: n < 10 ? 2 : 0 });

  return (
    <section className="glass rounded-[28px] p-6">
      <div className="flex items-center gap-3">
        <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-br from-[#fbbf24] to-[#ea580c] shadow-[0_0_20px_rgba(251,191,36,0.35)]">
          <Calculator className="h-5 w-5" />
        </div>
        <div>
          <h3 className="font-display text-base font-bold">Credit cost check</h3>
          <p className="text-sm text-muted-foreground">One run = {IMAGE_COUNT} image generations + 1 hint request.</p>
        </div>
      </div>

      <ol className="mt-5 space-y-1.5 text-sm text-white/65">
        <li>1. Note your Rork credit balance <span className="text-white">before</span> you hit Run test.</li>
        <li>2. When all 5 are done, note the balance <span className="text-white">after</span>.</li>
        <li>3. Type both below — we do the math.</li>
      </ol>

      <div className="mt-4 grid grid-cols-2 gap-3">
        {[
          { label: "Before", value: before, set: setBefore },
          { label: "After", value: after, set: setAfter },
        ].map((f) => (
          <label key={f.label} className="block">
            <span className="text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">{f.label}</span>
            <input
              inputMode="decimal"
              value={f.value}
              onChange={(e) => f.set(e.target.value.replace(/[^\d.]/g, ""))}
              placeholder="0"
              className="mt-1 h-11 w-full rounded-xl border border-white/10 bg-black/30 px-3 font-display text-sm tabular-nums outline-none focus:border-primary"
            />
          </label>
        ))}
      </div>

      <div className="mt-4 grid grid-cols-3 gap-2 text-center">
        {[
          { label: "Per forehead", value: valid ? fmt(perImage) : "—" },
          { label: "Next 100", value: valid ? fmt(perImage * 100) : "—" },
          { label: `To ${ROSTER_GOAL.toLocaleString()}`, value: valid ? fmt(perImage * (ROSTER_GOAL - EXISTING)) : "—" },
        ].map((s) => (
          <div key={s.label} className="rounded-2xl border border-white/5 bg-black/25 px-2 py-3">
            <p className={cn("font-display text-lg font-black tabular-nums", valid ? "text-[hsl(var(--neon-amber))]" : "text-white/25")}>{s.value}</p>
            <p className="mt-0.5 text-[10px] uppercase tracking-wider text-white/40">{s.label}</p>
          </div>
        ))}
      </div>
      <p className="mt-3 text-xs text-white/35">
        Based on {doneCount} finished image{doneCount === 1 ? "" : "s"}. The {ROSTER_GOAL.toLocaleString()} figure covers the {(ROSTER_GOAL - EXISTING).toLocaleString()} new
        foreheads needed beyond your {EXISTING} existing ones. Hint text is a rounding error.
      </p>
    </section>
  );
}

export function LabTab() {
  const { api } = useAdmin();
  const qc = useQueryClient();
  const [name, setName] = useState<string>("Tom Cruise");
  const [phase, setPhase] = useState<Phase>("idle");
  const [workingSlot, setWorkingSlot] = useState<number | null>(null);
  const [hintsWorking, setHintsWorking] = useState<boolean>(false);
  const [gamePreview, setGamePreview] = useState<boolean>(true);
  const [confirmOpen, setConfirmOpen] = useState<boolean>(false);
  const cancelled = useRef<boolean>(false);

  const labQuery = useQuery({
    queryKey: LAB_KEY,
    queryFn: () => api<{ lab: Lab | null }>("/admin/lab"),
  });
  const lab = labQuery.data?.lab ?? null;
  const busy = phase !== "idle" || workingSlot !== null || hintsWorking;
  const doneCount = lab?.slots.filter((s) => s.status === "done").length ?? 0;
  const failedCount = lab?.slots.filter((s) => s.status === "failed").length ?? 0;

  useEffect(() => {
    if (lab?.name) setName(lab.name);
  }, [lab?.name]);

  useEffect(() => {
    cancelled.current = false;
    return () => {
      cancelled.current = true;
    };
  }, []);

  const setLab = useCallback((next: Lab | null) => qc.setQueryData(LAB_KEY, { lab: next }), [qc]);

  const drawSlot = useCallback(
    async (slot: number): Promise<boolean> => {
      setWorkingSlot(slot);
      try {
        const res = await api<{ lab: Lab | null }>(`/admin/lab/slot/${slot}`, { method: "POST", body: {} });
        setLab(res.lab);
        return true;
      } catch (err) {
        const message = err instanceof Error ? err.message : "Generation failed";
        const fresh = await api<{ lab: Lab | null }>("/admin/lab").catch(() => null);
        if (fresh) setLab(fresh.lab);
        toast.error(`Look ${slot + 1}: ${message}`);
        return false;
      } finally {
        setWorkingSlot(null);
      }
    },
    [api, setLab],
  );

  const writeHints = useCallback(async () => {
    setHintsWorking(true);
    try {
      const res = await api<{ lab: Lab | null }>("/admin/lab/hints", { method: "POST", body: {} });
      setLab(res.lab);
    } catch (err) {
      toast.error(`Hints: ${err instanceof Error ? err.message : "failed"}`);
    } finally {
      setHintsWorking(false);
    }
  }, [api, setLab]);

  const run = useCallback(async () => {
    const clean = name.trim();
    if (!clean) return;
    setConfirmOpen(false);
    setPhase("starting");
    try {
      const started = await api<{ lab: Lab | null }>("/admin/lab/start", { method: "POST", body: { name: clean } });
      setLab(started.lab);
      if (!started.lab) throw new Error("Couldn't start the test");
      if (started.lab.refs.length === 0) toast("No TMDB photo found — the AI will draw from memory.");

      setPhase("hints");
      const hintsDone = writeHints();

      setPhase("images");
      let ok = 0;
      for (const s of started.lab.slots) {
        if (cancelled.current) break;
        if (await drawSlot(s.slot)) ok += 1;
      }
      await hintsDone;
      if (!cancelled.current) toast.success(`Test done — ${ok} of ${started.lab.slots.length} foreheads drawn`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Test failed");
    } finally {
      setPhase("idle");
    }
  }, [api, name, setLab, writeHints, drawSlot]);

  const clear = useCallback(async () => {
    try {
      const res = await api<{ lab: Lab | null }>("/admin/lab", { method: "DELETE" });
      setLab(res.lab);
      toast("Test cleared");
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Couldn't clear");
    }
  }, [api, setLab]);

  const saveMask = useCallback(
    async (slot: number, value: number) => {
      try {
        const res = await api<{ lab: Lab | null }>(`/admin/lab/slot/${slot}`, { method: "PATCH", body: { maskHeight: Math.round(value) } });
        setLab(res.lab);
      } catch (err) {
        toast.error(err instanceof Error ? err.message : "Couldn't save mask");
      }
    },
    [api, setLab],
  );

  const onRunClick = () => {
    if (lab) setConfirmOpen(true);
    else void run();
  };

  const slots = lab?.slots ?? [];
  const progressIndex = workingSlot !== null ? workingSlot + 1 : doneCount;
  const statusLine =
    phase === "starting"
      ? "Finding reference photos on TMDB…"
      : phase !== "idle" && workingSlot !== null
        ? `Forehead ${workingSlot + 1} of ${slots.length}…${hintsWorking ? " · writing 20 hints" : ""}`
        : hintsWorking
          ? "Writing 20 hints…"
          : lab
            ? `${doneCount} of ${slots.length} foreheads · ${lab.hints.length} hints${failedCount ? ` · ${failedCount} failed` : ""}`
            : "No test yet";

  return (
    <div className="space-y-6">
      <section className="glass relative overflow-hidden rounded-[28px] p-6">
        <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-[#34d399]/20 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-24 left-1/3 h-56 w-56 rounded-full bg-[#8338ec]/25 blur-3xl" />
        <div className="relative flex flex-col gap-5 lg:flex-row lg:items-end lg:justify-between">
          <div className="flex items-start gap-3">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-[#34d399] to-[#3a86ff] shadow-[0_0_24px_rgba(52,211,153,0.45)]">
              <FlaskConical className="h-5 w-5" />
            </div>
            <div>
              <h2 className="font-display text-lg font-bold">Test Lab</h2>
              <p className="max-w-lg text-sm text-muted-foreground">
                5 different forehead looks + a 20-hint pool for one star. Test results stay here only — never in the game, Pending, Library or packs.
              </p>
            </div>
          </div>

          <div className="flex flex-col gap-3 sm:flex-row sm:items-center">
            <input
              value={name}
              onChange={(e) => setName(e.target.value)}
              disabled={busy}
              placeholder="Celebrity name"
              className="h-12 w-full rounded-2xl border border-white/10 bg-black/30 px-4 font-semibold outline-none transition focus:border-primary focus:shadow-[0_0_0_4px_hsl(271_91%_65%/0.18)] disabled:opacity-60 sm:w-60"
            />
            <button type="button" onClick={onRunClick} disabled={busy || !name.trim()} className="arcade-btn mint">
              {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
              {busy ? "Running" : "Run test"}
            </button>
          </div>
        </div>

        <div className="relative mt-6">
          <div className="flex items-center justify-between gap-3 text-sm">
            <p className={cn("font-semibold", busy ? "text-white" : "text-white/60")}>{statusLine}</p>
            <div className="flex items-center gap-4">
              <label className="flex items-center gap-2 text-xs font-semibold text-white/70">
                <Eye className="h-3.5 w-3.5" /> Game preview
                <Switch checked={gamePreview} onCheckedChange={setGamePreview} />
              </label>
              {lab && !busy && (
                <button type="button" onClick={() => void clear()} className="chip-btn">
                  <Trash2 className="h-3.5 w-3.5" /> Clear test
                </button>
              )}
            </div>
          </div>
          <div className="mt-3 flex gap-1.5">
            {Array.from({ length: IMAGE_COUNT }).map((_, i) => {
              const s = slots[i];
              const active = workingSlot === i;
              return (
                <div key={i} className="h-2 flex-1 overflow-hidden rounded-full bg-white/5">
                  <div
                    className={cn(
                      "h-full rounded-full transition-all duration-700",
                      s?.status === "done"
                        ? "w-full bg-gradient-to-r from-[#34d399] to-[#3a86ff]"
                        : s?.status === "failed"
                          ? "w-full bg-[hsl(var(--neon-pink))]"
                          : active
                            ? "w-2/3 animate-pulse bg-gradient-to-r from-[#ff006e] to-[#8338ec]"
                            : "w-0",
                    )}
                  />
                </div>
              );
            })}
          </div>
          {busy && phase === "images" && <p className="mt-2 text-xs text-white/35">Each forehead takes ~10–20 s. Keep this tab open. ({progressIndex}/{slots.length})</p>}
        </div>
      </section>

      {labQuery.isLoading ? (
        <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-5">
          {Array.from({ length: IMAGE_COUNT }).map((_, i) => (
            <div key={i} className="shimmer aspect-[3/4] rounded-3xl" />
          ))}
        </div>
      ) : slots.length === 0 ? (
        <section className="glass flex flex-col items-center justify-center rounded-[28px] py-16 text-center">
          <div className="wobble text-5xl">🧪</div>
          <p className="mt-4 font-display text-base font-bold">Ready when you are</p>
          <p className="mt-1 max-w-sm text-sm text-white/45">Check your Rork credit balance first, then hit Run test. The whole run takes about 1–2 minutes.</p>
        </section>
      ) : (
        <div className="grid grid-cols-2 gap-4 md:grid-cols-3 xl:grid-cols-5">
          {slots.map((s, i) => (
            <SlotCard
              key={s.slot}
              slot={s}
              index={i}
              working={workingSlot === s.slot}
              gamePreview={gamePreview}
              onRetry={(n) => void drawSlot(n)}
              onMask={(n, v) => void saveMask(n, v)}
              disabled={busy}
            />
          ))}
        </div>
      )}

      {lab && (
        <div className="grid gap-6 lg:grid-cols-[1.15fr_1fr]">
          <section className="glass rounded-[28px] p-6">
            <div className="flex items-center justify-between gap-3">
              <div>
                <h3 className="font-display text-base font-bold">Hint pool</h3>
                <p className="text-sm text-muted-foreground">Hardest at the top, easiest at the bottom.</p>
              </div>
              <button type="button" onClick={() => void writeHints()} disabled={busy} className="chip-btn">
                {hintsWorking ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <RotateCcw className="h-3.5 w-3.5" />} Rewrite
              </button>
            </div>
            {lab.hints.length === 0 ? (
              <div className="mt-5 space-y-2">
                {Array.from({ length: 6 }).map((_, i) => (
                  <div key={i} className={cn("h-10 rounded-xl", hintsWorking ? "shimmer" : "bg-white/[0.03]")} />
                ))}
                {!hintsWorking && <p className="pt-2 text-center text-xs text-white/35">No hints yet — hit Rewrite.</p>}
              </div>
            ) : (
              <ol className="mt-5 grid gap-1.5 sm:grid-cols-2">
                {lab.hints.map((h, i) => {
                  const t = lab.hints.length > 1 ? i / (lab.hints.length - 1) : 0;
                  return (
                    <li
                      key={`${i}-${h}`}
                      className="pop-in flex items-center gap-3 rounded-xl border border-white/5 bg-black/20 px-3 py-2"
                      style={{ animationDelay: `${i * 25}ms` }}
                    >
                      <span
                        className="flex h-6 w-6 shrink-0 items-center justify-center rounded-lg font-display text-[10px] font-bold text-white"
                        style={{ background: `hsl(${266 - t * 108} 80% ${48 + t * 6}%)` }}
                      >
                        {i + 1}
                      </span>
                      <span className="text-sm leading-snug">{h}</span>
                    </li>
                  );
                })}
              </ol>
            )}
          </section>

          <div className="space-y-6">
            <ShuffleRound lab={lab} gamePreview={gamePreview} />
            <CostCard doneCount={doneCount} />
          </div>
        </div>
      )}

      {!lab && !labQuery.isLoading && <CostCard doneCount={0} />}

      <AlertDialog open={confirmOpen} onOpenChange={setConfirmOpen}>
        <AlertDialogContent className="border-white/10 bg-[hsl(254_50%_9%)]">
          <AlertDialogHeader>
            <AlertDialogTitle>Replace the current test?</AlertDialogTitle>
            <AlertDialogDescription>
              This deletes the {doneCount} test forehead{doneCount === 1 ? "" : "s"} and hints for {lab?.name}, then spends credits on 5 new images + 1 hint request.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>Keep current</AlertDialogCancel>
            <AlertDialogAction onClick={() => void run()}>Run new test</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
