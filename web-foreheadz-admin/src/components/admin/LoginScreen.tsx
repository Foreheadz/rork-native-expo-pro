import { useState, type FormEvent } from "react";
import { Loader2, Lock } from "lucide-react";

import { useAdmin } from "@/hooks/useAdmin";
import { cn } from "@/lib/utils";

export function LoginScreen() {
  const { login } = useAdmin();
  const [value, setValue] = useState<string>("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<boolean>(false);
  const [shake, setShake] = useState<number>(0);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!value || busy) return;
    setBusy(true);
    setError(null);
    try {
      await login(value);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Couldn't sign in");
      setShake((s) => s + 1);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="stars relative flex min-h-screen items-center justify-center px-6">
      <form
        key={shake}
        onSubmit={submit}
        className={cn("glass pop-in w-full max-w-sm rounded-[28px] p-8 text-center shadow-2xl shadow-black/60", shake > 0 && "animate-[wobble_0.4s_ease-in-out_1]")}
      >
        <img src="/foreheadz-logo.png" alt="Foreheadz" className="mx-auto h-24 w-24 rounded-3xl shadow-[0_0_40px_rgba(168,85,247,0.55)]" />
        <h1 className="mt-6 font-display text-2xl font-black tracking-tight">
          <span className="neon-text">FOREHEADZ</span>
        </h1>
        <p className="mt-1 text-sm text-muted-foreground">Forehead studio · admin only</p>

        <div className="relative mt-8">
          <Lock className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-white/40" />
          <input
            type="password"
            autoFocus
            value={value}
            onChange={(e) => setValue(e.target.value)}
            placeholder="Admin password"
            className="h-12 w-full rounded-2xl border border-white/10 bg-black/30 pl-11 pr-4 text-sm outline-none transition focus:border-primary focus:shadow-[0_0_0_4px_hsl(271_91%_65%/0.2)]"
          />
        </div>
        {error && <p className="mt-3 text-sm font-medium text-[hsl(var(--neon-pink))]">{error}</p>}

        <button type="submit" disabled={!value || busy} className="arcade-btn mt-6 w-full">
          {busy ? <Loader2 className="h-4 w-4 animate-spin" /> : "Enter studio"}
        </button>
      </form>
    </div>
  );
}
