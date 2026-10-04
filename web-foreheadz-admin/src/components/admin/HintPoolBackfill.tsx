import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { ListChecks, Loader2 } from "lucide-react";
import { toast } from "sonner";

import { useAdmin } from "@/hooks/useAdmin";
import type { Celeb } from "@/lib/backend";

/** One tap writes a 20-hint pool (hardest → easiest) for every approved star missing one or running short. */
export function HintPoolBackfill() {
  const { api } = useAdmin();
  const queryClient = useQueryClient();
  const [running, setRunning] = useState(false);
  const [progress, setProgress] = useState({ done: 0, total: 0, name: "" });
  const [summary, setSummary] = useState<string | null>(null);

  const backfill = async () => {
    if (running) return;
    setRunning(true);
    setSummary(null);
    try {
      const targets: Celeb[] = [];
      let offset = 0;
      for (;;) {
        const page = await api<{ celebs: Celeb[]; total: number }>(`/admin/celebs?status=approved&limit=500&offset=${offset}`);
        targets.push(...page.celebs.filter((c) => c.hintPool.length < 20));
        offset += page.celebs.length;
        if (page.celebs.length === 0 || offset >= page.total) break;
      }
      if (targets.length === 0) {
        setSummary("Every approved celebrity already has a full 20-hint pool.");
        return;
      }
      setProgress({ done: 0, total: targets.length, name: targets[0].name });
      let failed = 0;
      for (const [index, celeb] of targets.entries()) {
        setProgress({ done: index, total: targets.length, name: celeb.name });
        try {
          await api("/admin/hints/pool", { method: "POST", body: { id: celeb.id } });
        } catch {
          failed += 1;
        }
      }
      setProgress((p) => ({ ...p, done: targets.length }));
      const written = targets.length - failed;
      if (failed === 0) toast.success(`Wrote ${written} hint pool${written === 1 ? "" : "s"}`);
      else toast.warning(`${written} pool${written === 1 ? "" : "s"} written · ${failed} failed — run again to retry`);
      setSummary(failed === 0 ? `Wrote ${written} pool${written === 1 ? "" : "s"}.` : `${written} written · ${failed} failed — run again to retry.`);
      queryClient.invalidateQueries({ queryKey: ["counts"] });
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Backfill failed");
    } finally {
      setRunning(false);
    }
  };

  return (
    <section className="rounded-3xl border border-white/10 bg-white/[0.03] p-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="flex items-center gap-2 font-display text-sm font-black uppercase tracking-wider text-white">
            <ListChecks className="h-4 w-4 text-primary" /> Hint pools
          </p>
          <p className="mt-1 text-xs text-white/50">
            Writes 20 hardest → easiest hints per approved star, so games can deal a fresh slice of 4 every round.
          </p>
        </div>
        <button type="button" onClick={backfill} disabled={running} className="arcade-btn mint">
          {running ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <ListChecks className="h-3.5 w-3.5" />}
          {running ? `Writing ${Math.min(progress.done + 1, progress.total)}/${progress.total}…` : "Backfill pools"}
        </button>
      </div>
      {running && progress.total > 0 && (
        <div className="mt-4">
          <div className="h-1.5 overflow-hidden rounded-full bg-white/10">
            <div
              className="h-full rounded-full bg-gradient-to-r from-[#a855f7] to-[#4f46e5] transition-all duration-300"
              style={{ width: `${(progress.done / progress.total) * 100}%` }}
            />
          </div>
          <p className="mt-1.5 truncate text-xs text-white/45">{progress.name}</p>
        </div>
      )}
      {!running && summary && <p className="mt-3 text-xs text-white/45">{summary}</p>}
    </section>
  );
}
