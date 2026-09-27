import createContextHook from "@nkzw/create-context-hook";
import { useCallback, useMemo, useState } from "react";

import { adminFetch, loadPassword, savePassword } from "@/lib/backend";

/** Holds the admin password and exposes an authenticated fetch. */
export const [AdminProvider, useAdmin] = createContextHook(() => {
  const [password, setPassword] = useState<string | null>(() => loadPassword());

  const login = useCallback(async (candidate: string) => {
    await adminFetch<{ ok: boolean }>(candidate, "/admin/login", { method: "POST", body: {} });
    savePassword(candidate);
    setPassword(candidate);
  }, []);

  const logout = useCallback(() => {
    savePassword(null);
    setPassword(null);
  }, []);

  const api = useCallback(
    async <T,>(path: string, init?: { method?: string; body?: unknown }): Promise<T> => {
      if (!password) throw new Error("Not signed in");
      try {
        return await adminFetch<T>(password, path, init);
      } catch (err) {
        if ((err as { status?: number }).status === 401) logout();
        throw err;
      }
    },
    [password, logout],
  );

  return useMemo(() => ({ password, isAuthed: Boolean(password), login, logout, api }), [password, login, logout, api]);
});
