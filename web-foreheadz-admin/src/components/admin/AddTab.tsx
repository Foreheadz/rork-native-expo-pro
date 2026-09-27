import { useMemo, useState } from "react";
import { AlertTriangle, Check, CircleSlash, Loader2, RotateCcw, Sparkles, Trash2, Wand2 } from "lucide-react";

import { useGenerator, type Job } from "@/hooks/useGenerator";
import { imageSrc, parseNames } from "@/lib/backend";
import { cn } from "@/lib/utils";
import { ForeheadPreview } from "./ForeheadPreview";

const EXAMPLES = ["Zendaya", "Jacob Elordi", "Sabrina Carpenter", "Pedro Pascal", "Bad Bunny", "Caitlin Clark"];

function StatusIcon({ status }: { status: Job["status"] }) {
  switch (status) {
    case "working":
      return <Loader2 className="h-4 w-4 animate-spin text-[hsl(var(--neon-violet))]" />;
    case "done":
      return <Check className="h-4 w-4 text-[hsl(var(--neon-mint))]" />;
    case "skipped":
      return <CircleSlash className="h-4 w-4 text-white/40" />;
    case "failed":
      return <AlertTriangle className="h-4 w-4 text-[hsl(var(--neon-pink))]" />;
    default:
      return <div className="h-2 w-2 rounded-full bg-white/25" />;
  }
}

function JobRow({ job, onRetry }: { job: Job; onRetry: (id: string) => void }) {
  const label =
    job.status === "queued"
      ? "Waiting…"
      : job.status === "working"
        ? "Finding photo · drawing forehead · writing hints"
        : job.status === "done"
          ? (job.message ?? "Ready for review")
          : (job.message ?? job.status);

  return (
    <div
      className={cn(
        "pop-in flex items-center gap-3 rounded-2xl border px-3 py-2.5 transition-colors",
        job.status === "working" ? "border-primary/40 bg-primary/10" : "border-white/5 bg-white/[0.03]",
      )}
    >
      <div className="h-12 w-12 shrink-0 overflow-hidden rounded-xl bg-white/5">
        {job.celeb ? (
          <img src={imageSrc(job.celeb)} alt="" className="h-full w-full object-cover" style={{ objectPosition: "center 5%" }} />
        ) : job.status === "working" ? (
          <div className="shimmer h-full w-full" />
        ) : (
          <div className="flex h-full w-full items-center justify-center">
            <StatusIcon status={job.status} />
          </div>
        )}
      </div>
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <p className="truncate font-semibold">{job.name}</p>
          {job.celeb && <StatusIcon status={job.status} />}
        </div>
        <p
          className={cn(
            "truncate text-xs",
            job.status === "failed" ? "text-[hsl(var(--neon-pink))]" : job.status === "done" && job.message ? "text-[hsl(var(--neon-amber))]" : "text-muted-foreground",
          )}
        >
          {label}
        </p>
      </div>
      {job.status === "failed" && (
        <button type="button" onClick={() => onRetry(job.id)} className="chip-btn">
          <RotateCcw className="h-3.5 w-3.5" /> Retry
        </button>
      )}
    </div>
  );
}

export function AddTab({ onReview }: { onReview: () => void }) {
  const { jobs, stats, enqueue, retry, retryFailed, clearFinished, cancelQueued } = useGenerator();
  const [text, setText] = useState<string>("");
  const names = useMemo(() => parseNames(text), [text]);
  const lastDone = useMemo(() => jobs.find((j) => j.status === "done" && j.celeb), [jobs]);
  const busy = stats.queued + stats.working > 0;

  const start = () => {
    if (names.length === 0) return;
    enqueue(names);
    setText("");
  };

  return (
    <div className="grid gap-6 lg:grid-cols-[1.1fr_1fr]">
      <section className="glass rounded-[28px] p-6">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-2xl bg-gradient-to-br from-[#ff006e] to-[#8338ec] shadow-[0_0_20px_rgba(255,0,110,0.45)]">
            <Wand2 className="h-5 w-5" />
          </div>
          <div>
            <h2 className="font-display text-lg font-bold">Make new foreheads</h2>
            <p className="text-sm text-muted-foreground">One per line or comma-separated. Existing names are skipped.</p>
          </div>
        </div>

        <textarea
          value={text}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && (e.metaKey || e.ctrlKey)) start();
          }}
          rows={10}
          placeholder={"Zendaya\nJacob Elordi\nSabrina Carpenter"}
          className="mt-5 w-full resize-none rounded-2xl border border-white/10 bg-black/30 p-4 font-mono text-sm leading-relaxed outline-none transition placeholder:text-white/20 focus:border-primary focus:shadow-[0_0_0_4px_hsl(271_91%_65%/0.18)]"
        />

        <div className="mt-3 flex flex-wrap gap-2">
          {EXAMPLES.map((n) => (
            <button
              key={n}
              type="button"
              onClick={() => setText((t) => (t.trim() ? `${t.trim()}\n${n}` : n))}
              className="rounded-full border border-white/10 bg-white/5 px-3 py-1 text-xs text-white/60 transition hover:border-primary/50 hover:text-white active:scale-95"
            >
              + {n}
            </button>
          ))}
        </div>

        <div className="mt-6 flex items-center justify-between gap-4">
          <p className="text-sm text-muted-foreground">
            {names.length === 0 ? "No names yet" : `${names.length} name${names.length === 1 ? "" : "s"} ready`}
            <span className="ml-2 hidden text-white/30 sm:inline">⌘↵ to start</span>
          </p>
          <button type="button" onClick={start} disabled={names.length === 0} className="arcade-btn coral">
            <Sparkles className="h-4 w-4" /> Generate
          </button>
        </div>

        <div className="mt-8 grid grid-cols-4 gap-2 text-center text-[11px] font-semibold uppercase tracking-wider text-white/40">
          {["TMDB photo", "AI forehead", "AI hints", "You approve"].map((step, i) => (
            <div key={step} className="rounded-xl border border-white/5 bg-white/[0.02] px-2 py-3">
              <div className="font-display text-base text-white/80">{i + 1}</div>
              {step}
            </div>
          ))}
        </div>
      </section>

      <section className="glass flex min-h-[460px] flex-col rounded-[28px] p-6">
        <div className="flex items-center justify-between gap-3">
          <div>
            <h2 className="font-display text-lg font-bold">Queue</h2>
            <p className="text-sm text-muted-foreground">
              {jobs.length === 0
                ? "Nothing running"
                : `${stats.done} made · ${stats.skipped} skipped · ${stats.failed} failed${busy ? ` · ${stats.queued + stats.working} to go` : ""}`}
            </p>
          </div>
          <div className="flex gap-2">
            {stats.failed > 0 && (
              <button type="button" onClick={retryFailed} className="chip-btn">
                <RotateCcw className="h-3.5 w-3.5" /> Retry all
              </button>
            )}
            {stats.queued > 0 && (
              <button type="button" onClick={cancelQueued} className="chip-btn">
                Stop
              </button>
            )}
            {!busy && jobs.length > 0 && (
              <button type="button" onClick={clearFinished} className="chip-btn">
                <Trash2 className="h-3.5 w-3.5" /> Clear
              </button>
            )}
          </div>
        </div>

        {busy && (
          <div className="mt-4 h-2 overflow-hidden rounded-full bg-white/5">
            <div
              className="h-full rounded-full bg-gradient-to-r from-[#ff006e] via-[#8338ec] to-[#3a86ff] transition-all duration-700"
              style={{ width: `${Math.max(6, ((jobs.length - stats.queued - stats.working) / Math.max(1, jobs.length)) * 100)}%` }}
            />
          </div>
        )}

        {lastDone?.celeb && (
          <div className="pop-in mt-5 flex items-center gap-5 rounded-3xl border border-white/5 bg-black/20 p-4" key={lastDone.id}>
            <div className="w-28 shrink-0">
              <ForeheadPreview src={imageSrc(lastDone.celeb)} maskHeight={lastDone.celeb.maskHeight} label={null} />
            </div>
            <div className="min-w-0">
              <p className="text-xs uppercase tracking-wider text-muted-foreground">Latest</p>
              <p className="truncate font-display text-lg font-bold">{lastDone.celeb.name}</p>
              <p className="mt-1 line-clamp-2 text-xs text-white/50">{lastDone.celeb.hints.join(" · ")}</p>
              <button type="button" onClick={onReview} className="mt-2 text-xs font-bold text-[hsl(var(--neon-pink))] hover:underline">
                Review in Pending →
              </button>
            </div>
          </div>
        )}

        <div className="mt-4 flex-1 space-y-2 overflow-y-auto pr-1" style={{ maxHeight: 520 }}>
          {jobs.length === 0 ? (
            <div className="flex h-full flex-col items-center justify-center py-16 text-center text-white/30">
              <div className="wobble text-5xl">🧠</div>
              <p className="mt-3 text-sm">Paste some names and hit Generate.</p>
              <p className="text-xs">Each forehead takes about 10–20 seconds.</p>
            </div>
          ) : (
            jobs.map((job) => <JobRow key={job.id} job={job} onRetry={retry} />)
          )}
        </div>
      </section>
    </div>
  );
}
