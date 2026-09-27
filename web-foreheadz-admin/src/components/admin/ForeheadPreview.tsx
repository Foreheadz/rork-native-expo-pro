import { memo, useState } from "react";
import { ImageOff } from "lucide-react";

import { cn } from "@/lib/utils";

type Props = {
  src: string;
  maskHeight: number;
  revealed?: boolean;
  className?: string;
  label?: string | null;
};

/** Same framing as the iPhone game: square, top-aligned, bottom `maskHeight`% faded out. */
export function visibleFraction(maskHeight: number): number {
  return Math.min(Math.max(1 - maskHeight / 100, 0.15), 0.8);
}

function ForeheadPreviewBase({ src, maskHeight, revealed = false, className, label = "WHO IS IT?" }: Props) {
  const [failed, setFailed] = useState<boolean>(false);
  const [loaded, setLoaded] = useState<boolean>(false);
  const visible = visibleFraction(maskHeight) * 100;
  const mask = revealed
    ? "none"
    : `linear-gradient(to bottom, #000 0%, #000 ${Math.max(0, visible - 8)}%, transparent ${visible}%)`;

  return (
    <div className={cn("relative aspect-square w-full", className)}>
      <div className="absolute inset-0 rounded-[22px] bg-gradient-to-br from-[#a855f7] to-[#6366f1] opacity-30 blur-2xl" />
      <div className="relative h-full w-full overflow-hidden rounded-[22px] border-2 border-white/10 bg-white/[0.04] shadow-2xl shadow-black/50">
        {!loaded && !failed && <div className="shimmer absolute inset-0" />}
        {failed ? (
          <div className="flex h-full w-full items-center justify-center text-white/25">
            <ImageOff className="h-10 w-10" />
          </div>
        ) : (
          <img
            src={src}
            alt=""
            loading="lazy"
            draggable={false}
            onLoad={() => setLoaded(true)}
            onError={() => setFailed(true)}
            className={cn("h-full w-full object-cover transition-[opacity,mask-image] duration-300", loaded ? "opacity-100" : "opacity-0")}
            style={{
              objectPosition: "center 5%",
              filter: "contrast(1.1)",
              WebkitMaskImage: mask,
              maskImage: mask,
            }}
          />
        )}
        {!revealed && loaded && (
          <div
            className="pointer-events-none absolute inset-x-0 flex justify-center font-display text-5xl font-black text-white/[0.08]"
            style={{ bottom: "14%" }}
          >
            ?
          </div>
        )}
        {!revealed && (
          <div
            className="pointer-events-none absolute inset-x-0 border-t border-dashed border-[hsl(var(--neon-pink))]/40"
            style={{ top: `${visible}%` }}
          />
        )}
      </div>
      {label && (
        <div className="absolute -bottom-3 left-1/2 -translate-x-1/2 whitespace-nowrap rounded-full bg-gradient-to-r from-[#a855f7] to-[#6366f1] px-3 py-1 font-display text-[9px] font-bold tracking-[0.15em] text-white shadow-[0_0_16px_rgba(168,85,247,0.6)]">
          {label}
        </div>
      )}
    </div>
  );
}

export const ForeheadPreview = memo(ForeheadPreviewBase);
