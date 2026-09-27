import { memo } from "react";
import { EyeOff } from "lucide-react";

import { imageSrc, PACKS, type Celeb } from "@/lib/backend";
import { cn } from "@/lib/utils";
import { ForeheadPreview } from "./ForeheadPreview";

const CelebCard = memo(function CelebCard({ celeb, onOpen, index }: { celeb: Celeb; onOpen: (c: Celeb) => void; index: number }) {
  const hidden = celeb.status === "approved" && !celeb.inGame;
  const made = celeb.id.startsWith("fz_");
  return (
    <button
      type="button"
      onClick={() => onOpen(celeb)}
      className={cn(
        "group pop-in rounded-[26px] border border-white/5 bg-white/[0.03] p-3 pb-4 text-left transition-all duration-200 hover:-translate-y-1 hover:border-primary/40 hover:bg-white/[0.06] hover:shadow-[0_18px_40px_-12px_rgba(168,85,247,0.45)] active:scale-[0.98]",
        hidden && "opacity-50",
      )}
      style={{ animationDelay: `${Math.min(index, 16) * 30}ms` }}
    >
      <ForeheadPreview src={imageSrc(celeb)} maskHeight={celeb.maskHeight} label={null} />
      <div className="mt-3 flex items-center gap-2 px-1">
        <p className="min-w-0 flex-1 truncate font-semibold">{celeb.name}</p>
        {hidden && <EyeOff className="h-3.5 w-3.5 shrink-0 text-white/50" />}
      </div>
      <div className="mt-1 flex items-center gap-1.5 px-1 text-[11px] capitalize text-muted-foreground">
        {celeb.pack && (
          <span className="rounded-md bg-[hsl(271_91%_65%)]/15 px-1.5 py-0.5 text-[9px] font-bold uppercase tracking-wide text-[hsl(271_91%_75%)]">
            {PACKS.find((p) => p.id === celeb.pack)?.emoji} {PACKS.find((p) => p.id === celeb.pack)?.title ?? celeb.pack}
          </span>
        )}
        <span
          className={cn(
            "rounded-md px-1.5 py-0.5 text-[9px] font-bold uppercase tracking-wide not-italic",
            made ? "bg-primary/20 text-primary" : "bg-white/10 text-white/60",
          )}
        >
          {made ? "Made" : "Built-in"}
        </span>
        <span>{celeb.category ?? "—"}</span>
        <span className="text-white/20">•</span>
        <span>{celeb.gender ?? "—"}</span>
        <span className="text-white/20">•</span>
        <span className="tabular-nums">{Math.round(celeb.maskHeight)}%</span>
      </div>
    </button>
  );
});

export function CelebGrid({ celebs, onOpen }: { celebs: Celeb[]; onOpen: (c: Celeb) => void }) {
  return (
    <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
      {celebs.map((c, i) => (
        <CelebCard key={c.id} celeb={c} onOpen={onOpen} index={i} />
      ))}
    </div>
  );
}

export function GridSkeleton() {
  return (
    <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4 xl:grid-cols-5">
      {Array.from({ length: 10 }).map((_, i) => (
        <div key={i} className="rounded-[26px] border border-white/5 bg-white/[0.03] p-3 pb-4">
          <div className="shimmer aspect-square rounded-[22px]" />
          <div className="shimmer mt-3 h-4 w-2/3 rounded" />
        </div>
      ))}
    </div>
  );
}
