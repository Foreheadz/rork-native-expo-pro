import createContextHook from "@nkzw/create-context-hook";
import { useQueryClient } from "@tanstack/react-query";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { toast } from "sonner";

import type { Celeb } from "@/lib/backend";
import { useAdmin } from "./useAdmin";

export type JobStatus = "queued" | "working" | "done" | "skipped" | "failed";

export type Job = {
  id: string;
  name: string;
  status: JobStatus;
  message: string | null;
  celeb: Celeb | null;
  pack: string | null;
  startedAt: number | null;
};

const CONCURRENCY = 3;

type GenerateResponse = { celeb?: Celeb; skipped?: boolean; reason?: string; tmdbFound?: boolean };

/** Generation queue that survives tab switches. Runs up to 3 celebrities at once. */
export const [GeneratorProvider, useGenerator] = createContextHook(() => {
  const { api } = useAdmin();
  const queryClient = useQueryClient();
  const [jobs, setJobs] = useState<Job[]>([]);
  const running = useRef<Set<string>>(new Set());

  const patchJob = useCallback((id: string, patch: Partial<Job>) => {
    setJobs((prev) => prev.map((j) => (j.id === id ? { ...j, ...patch } : j)));
  }, []);

  const run = useCallback(
    async (job: Job) => {
      running.current.add(job.id);
      patchJob(job.id, { status: "working", startedAt: Date.now(), message: null });
      try {
        const res = await api<GenerateResponse>("/admin/generate", { method: "POST", body: { name: job.name, pack: job.pack } });
        if (res.skipped) {
          patchJob(job.id, { status: "skipped", message: res.reason ?? "Already in the game" });
        } else if (res.celeb) {
          patchJob(job.id, {
            status: "done",
            celeb: res.celeb,
            message: res.tmdbFound ? null : "No TMDB photo — drawn from AI memory",
          });
          void queryClient.invalidateQueries({ queryKey: ["celebs", "pending"] });
          void queryClient.invalidateQueries({ queryKey: ["counts"] });
          void queryClient.invalidateQueries({ queryKey: ["packs"] });
        } else {
          patchJob(job.id, { status: "failed", message: "No result" });
        }
      } catch (err) {
        const message = err instanceof Error ? err.message : "Failed";
        patchJob(job.id, { status: "failed", message });
        if (/credits/i.test(message)) toast.error(message);
      } finally {
        running.current.delete(job.id);
      }
    },
    [api, patchJob, queryClient],
  );

  // Pump the queue whenever jobs change.
  useEffect(() => {
    const active = jobs.filter((j) => j.status === "working").length;
    const slots = CONCURRENCY - active;
    if (slots <= 0) return;
    const next = jobs.filter((j) => j.status === "queued" && !running.current.has(j.id)).slice(0, slots);
    for (const job of next) void run(job);
  }, [jobs, run]);

  const enqueue = useCallback((names: string[], pack: string | null = null) => {
    setJobs((prev) => {
      const inQueue = new Set(prev.filter((j) => j.status !== "failed").map((j) => j.name.toLowerCase()));
      const fresh: Job[] = names
        .filter((n) => !inQueue.has(n.toLowerCase()))
        .map((name) => ({
          id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
          name,
          status: "queued",
          message: null,
          celeb: null,
          pack,
          startedAt: null,
        }));
      return [...fresh, ...prev.filter((j) => !(j.status === "failed" && names.some((n) => n.toLowerCase() === j.name.toLowerCase())))];
    });
  }, []);

  const retryFailed = useCallback(() => {
    setJobs((prev) => prev.map((j) => (j.status === "failed" ? { ...j, status: "queued", message: null } : j)));
  }, []);

  const retry = useCallback((id: string) => patchJob(id, { status: "queued", message: null }), [patchJob]);

  const clearFinished = useCallback(() => {
    setJobs((prev) => prev.filter((j) => j.status === "queued" || j.status === "working"));
  }, []);

  const cancelQueued = useCallback(() => {
    setJobs((prev) => prev.filter((j) => j.status !== "queued"));
  }, []);

  const stats = useMemo(() => {
    const s = { queued: 0, working: 0, done: 0, skipped: 0, failed: 0 };
    for (const j of jobs) s[j.status] += 1;
    return s;
  }, [jobs]);

  return { jobs, stats, enqueue, retry, retryFailed, clearFinished, cancelQueued };
});
