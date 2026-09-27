import { useEffect, useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Check, Eye, EyeOff, ImagePlus, Loader2, MessageSquareText, Trash2, Undo2 } from "lucide-react";
import { toast } from "sonner";

import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { Slider } from "@/components/ui/slider";
import { Switch } from "@/components/ui/switch";
import { useAdmin } from "@/hooks/useAdmin";
import { imageSrc, type Category, type Celeb, type CelebPatch, type Difficulty, type Gender, PACKS } from "@/lib/backend";
import { cn } from "@/lib/utils";
import { ForeheadPreview } from "./ForeheadPreview";

const CATEGORIES: Category[] = ["actor", "musician", "athlete", "politician", "other"];
const GENDERS: Gender[] = ["male", "female", "animated"];
const DIFFICULTIES: Difficulty[] = ["easy", "medium", "hard"];
const PACK_OPTIONS: { id: string | null; label: string }[] = [
  { id: null, label: "Free" },
  ...PACKS.map((p) => ({ id: p.id, label: `${p.emoji} ${p.title}` })),
];

function Segmented<T extends string>({ value, options, onChange }: { value: T | null; options: T[]; onChange: (v: T) => void }) {
  return (
    <div className="flex flex-wrap gap-1.5">
      {options.map((opt) => (
        <button
          key={opt}
          type="button"
          onClick={() => onChange(opt)}
          className={cn(
            "rounded-xl border px-3 py-1.5 text-xs font-semibold capitalize transition active:scale-95",
            value === opt
              ? "border-primary bg-primary/20 text-white shadow-[0_0_14px_hsl(271_91%_65%/0.35)]"
              : "border-white/10 bg-white/[0.03] text-white/55 hover:text-white",
          )}
        >
          {opt}
        </button>
      ))}
    </div>
  );
}

type Draft = {
  name: string;
  hints: string[];
  category: Category | null;
  gender: Gender | null;
  difficulty: Difficulty | null;
  maskHeight: number;
  pack: string | null;
};

function toDraft(c: Celeb): Draft {
  const hints = [...c.hints];
  while (hints.length < 4) hints.push("");
  return { name: c.name, hints: hints.slice(0, 4), category: c.category, gender: c.gender, difficulty: c.difficulty, maskHeight: c.maskHeight, pack: c.pack };
}

type Props = {
  celeb: Celeb | null;
  onClose: () => void;
  onChanged: (c: Celeb | null) => void;
};

/** Side panel to tune the mask, edit hints, regenerate, approve or delete. */
export function CelebEditor({ celeb, onClose, onChanged }: Props) {
  const { api } = useAdmin();
  const queryClient = useQueryClient();
  const [draft, setDraft] = useState<Draft | null>(celeb ? toDraft(celeb) : null);
  const [peek, setPeek] = useState<boolean>(false);

  useEffect(() => {
    setDraft(celeb ? toDraft(celeb) : null);
    setPeek(false);
  }, [celeb?.id, celeb?.updatedAt]); // eslint-disable-line react-hooks/exhaustive-deps

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["celebs"] });
    void queryClient.invalidateQueries({ queryKey: ["counts"] });
  };

  const buildPatch = (): CelebPatch => {
    if (!draft) return {};
    return {
      name: draft.name.trim(),
      hints: draft.hints.map((h) => h.trim()).filter(Boolean),
      category: draft.category,
      gender: draft.gender,
      difficulty: draft.difficulty,
      maskHeight: Math.round(draft.maskHeight),
      pack: draft.pack,
    };
  };

  const save = useMutation({
    mutationFn: (extra: CelebPatch) =>
      api<{ celeb: Celeb }>(`/admin/celebs/${celeb?.id}`, { method: "PATCH", body: { patch: { ...buildPatch(), ...extra } } }),
    onSuccess: (res, extra) => {
      refresh();
      if (extra.status === "approved") {
        toast.success(`${res.celeb.name} is live in the game`);
        onChanged(null);
      } else if (extra.status === "pending") {
        toast(`${res.celeb.name} moved back to Pending`);
        onChanged(null);
      } else {
        toast.success("Saved");
        onChanged(res.celeb);
      }
    },
    onError: (err: Error) => toast.error(err.message),
  });

  const regen = useMutation({
    mutationFn: (what: "image" | "hints") =>
      api<{ celeb: Celeb }>(`/admin/celebs/${celeb?.id}/regenerate`, { method: "POST", body: { what } }),
    onSuccess: (res, what) => {
      refresh();
      toast.success(what === "image" ? "New forehead drawn" : "New hints written");
      onChanged(res.celeb);
    },
    onError: (err: Error) => toast.error(err.message),
  });

  const remove = useMutation({
    mutationFn: () => api<{ ok: boolean }>(`/admin/celebs/${celeb?.id}`, { method: "DELETE" }),
    onSuccess: () => {
      refresh();
      toast(`${celeb?.name} deleted`);
      onChanged(null);
    },
    onError: (err: Error) => toast.error(err.message),
  });

  const toggleInGame = useMutation({
    mutationFn: (inGame: boolean) => api<{ celeb: Celeb }>(`/admin/celebs/${celeb?.id}`, { method: "PATCH", body: { patch: { inGame } } }),
    onSuccess: (res) => {
      refresh();
      toast(res.celeb.inGame ? `${res.celeb.name} is back in the game` : `${res.celeb.name} pulled from the game`);
      onChanged(res.celeb);
    },
    onError: (err: Error) => toast.error(err.message),
  });

  const busy = save.isPending || regen.isPending || remove.isPending || toggleInGame.isPending;
  const isApproved = celeb?.status === "approved";

  return (
    <Sheet open={Boolean(celeb)} onOpenChange={(open) => !open && onClose()}>
      <SheetContent side="right" className="w-full overflow-y-auto border-white/10 bg-[hsl(254_50%_8%)] p-0 sm:max-w-[520px]">
        {celeb && draft && (
          <div className="flex min-h-full flex-col">
            <SheetHeader className="px-6 pb-2 pt-6 text-left">
              <SheetTitle className="font-display text-xl font-black">{celeb.name}</SheetTitle>
              <SheetDescription>
                {isApproved ? (celeb.inGame ? "Live in the game" : "Approved · hidden from the game") : "Waiting for your review"}
              </SheetDescription>
            </SheetHeader>

            <div className="px-6">
              <div className="relative mx-auto mt-2 w-full max-w-[340px]">
                {regen.isPending && regen.variables === "image" && (
                  <div className="absolute inset-0 z-10 flex flex-col items-center justify-center gap-2 rounded-[22px] bg-black/60 backdrop-blur-sm">
                    <Loader2 className="h-8 w-8 animate-spin text-primary" />
                    <p className="text-xs text-white/70">Drawing a new forehead…</p>
                  </div>
                )}
                <ForeheadPreview src={imageSrc(celeb)} maskHeight={draft.maskHeight} revealed={peek} label={peek ? "FULL IMAGE" : "WHO IS IT?"} />
              </div>

              <div className="mt-8 rounded-2xl border border-white/5 bg-white/[0.03] p-4">
                <div className="flex items-center justify-between">
                  <p className="text-sm font-semibold">Mask</p>
                  <div className="flex items-center gap-3">
                    <span className="font-display text-sm tabular-nums text-[hsl(var(--neon-pink))]">{Math.round(draft.maskHeight)}%</span>
                    <button
                      type="button"
                      onPointerDown={() => setPeek(true)}
                      onPointerUp={() => setPeek(false)}
                      onPointerLeave={() => setPeek(false)}
                      className="chip-btn h-8 select-none"
                    >
                      {peek ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />} Hold to peek
                    </button>
                  </div>
                </div>
                <Slider
                  className="mt-4 [&_[role=slider]]:border-[hsl(var(--neon-pink))] [&_[role=slider]]:shadow-[0_0_12px_hsl(334_100%_55%/0.7)] [&>span:first-child>span]:bg-gradient-to-r [&>span:first-child>span]:from-[#ff006e] [&>span:first-child>span]:to-[#8338ec]"
                  min={20}
                  max={85}
                  step={1}
                  value={[draft.maskHeight]}
                  onValueChange={(v) => setDraft({ ...draft, maskHeight: v[0] ?? draft.maskHeight })}
                />
                <p className="mt-3 text-xs text-muted-foreground">Slide until no eyes show. Most foreheads land around 52–62%.</p>
              </div>

              <div className="mt-5 space-y-4">
                <div>
                  <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Name</label>
                  <input
                    value={draft.name}
                    onChange={(e) => setDraft({ ...draft, name: e.target.value })}
                    className="mt-1.5 h-11 w-full rounded-xl border border-white/10 bg-black/30 px-3 text-sm outline-none focus:border-primary"
                  />
                </div>

                <div>
                  <div className="flex items-center justify-between">
                    <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Hints · vague → obvious</label>
                    <button type="button" disabled={busy} onClick={() => regen.mutate("hints")} className="text-xs font-semibold text-primary hover:underline disabled:opacity-40">
                      {regen.isPending && regen.variables === "hints" ? "Writing…" : "Rewrite"}
                    </button>
                  </div>
                  <div className="mt-1.5 space-y-2">
                    {draft.hints.map((hint, i) => (
                      <div key={i} className="flex items-center gap-2">
                        <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-lg bg-white/5 font-display text-xs text-white/60">{i + 1}</span>
                        <input
                          value={hint}
                          onChange={(e) => {
                            const hints = [...draft.hints];
                            hints[i] = e.target.value;
                            setDraft({ ...draft, hints });
                          }}
                          className="h-10 w-full rounded-xl border border-white/10 bg-black/30 px-3 text-sm outline-none focus:border-primary"
                        />
                      </div>
                    ))}
                  </div>
                </div>

                <div>
                  <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Pack</label>
                  <div className="mt-1.5 flex flex-wrap gap-1.5">
                    {PACK_OPTIONS.map((opt) => (
                      <button
                        key={opt.id ?? "free"}
                        type="button"
                        onClick={() => setDraft({ ...draft, pack: opt.id })}
                        className={cn(
                          "rounded-xl border px-3 py-1.5 text-xs font-semibold transition active:scale-95",
                          draft.pack === opt.id
                            ? "border-primary bg-primary/20 text-white shadow-[0_0_14px_hsl(271_91%_65%/0.35)]"
                            : "border-white/10 bg-white/[0.03] text-white/55 hover:text-white",
                        )}
                      >
                        {opt.label}
                      </button>
                    ))}
                  </div>
                  <p className="mt-1.5 text-xs text-muted-foreground">Locked foreheads only appear for players who own the pack.</p>
                </div>

                <div>
                  <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Category</label>
                  <div className="mt-1.5">
                    <Segmented value={draft.category} options={CATEGORIES} onChange={(category) => setDraft({ ...draft, category })} />
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Type</label>
                    <div className="mt-1.5">
                      <Segmented value={draft.gender} options={GENDERS} onChange={(gender) => setDraft({ ...draft, gender })} />
                    </div>
                  </div>
                  <div>
                    <label className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Difficulty</label>
                    <div className="mt-1.5">
                      <Segmented value={draft.difficulty} options={DIFFICULTIES} onChange={(difficulty) => setDraft({ ...draft, difficulty })} />
                    </div>
                  </div>
                </div>

                {isApproved && (
                  <div className="flex items-center justify-between rounded-2xl border border-white/5 bg-white/[0.03] p-4">
                    <div>
                      <p className="text-sm font-semibold">In the game</p>
                      <p className="text-xs text-muted-foreground">Turn off to hide on the next app launch.</p>
                    </div>
                    <Switch checked={celeb.inGame} disabled={busy} onCheckedChange={(v) => toggleInGame.mutate(v)} />
                  </div>
                )}
              </div>
            </div>

            <div className="sticky bottom-0 mt-8 space-y-3 border-t border-white/10 bg-[hsl(254_50%_8%)]/95 px-6 py-5 backdrop-blur">
              <div className="flex flex-wrap gap-2">
                <button type="button" disabled={busy} onClick={() => regen.mutate("image")} className="chip-btn">
                  <ImagePlus className="h-3.5 w-3.5" /> New image
                </button>
                <button type="button" disabled={busy} onClick={() => regen.mutate("hints")} className="chip-btn">
                  <MessageSquareText className="h-3.5 w-3.5" /> New hints
                </button>
                {isApproved && (
                  <button type="button" disabled={busy} onClick={() => save.mutate({ status: "pending", inGame: false })} className="chip-btn">
                    <Undo2 className="h-3.5 w-3.5" /> Unapprove
                  </button>
                )}
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => {
                    if (window.confirm(`Delete ${celeb.name}? This can't be undone.`)) remove.mutate();
                  }}
                  className="chip-btn ml-auto text-[hsl(var(--neon-pink))] hover:text-[hsl(var(--neon-pink))]"
                >
                  <Trash2 className="h-3.5 w-3.5" /> Delete
                </button>
              </div>
              <div className="flex gap-3">
                <button type="button" disabled={busy} onClick={() => save.mutate({})} className="arcade-btn flex-1">
                  {save.isPending && !save.variables?.status ? <Loader2 className="h-4 w-4 animate-spin" /> : "Save"}
                </button>
                {!isApproved && (
                  <button type="button" disabled={busy || draft.hints.filter((h) => h.trim()).length < 4} onClick={() => save.mutate({ status: "approved" })} className="arcade-btn mint flex-[1.4]">
                    {save.isPending && save.variables?.status === "approved" ? <Loader2 className="h-4 w-4 animate-spin" /> : <Check className="h-4 w-4" />} Approve
                  </button>
                )}
              </div>
            </div>
          </div>
        )}
      </SheetContent>
    </Sheet>
  );
}
