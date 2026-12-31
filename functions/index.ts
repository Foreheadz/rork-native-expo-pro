// Foreheadz backend: admin forehead generation pipeline + public feed for the iOS app.
import { LAB_LOOKS, findTmdbPhoto, findTmdbPhotos, generateForehead, generateHintPool, generateHints, type AIEnv } from "./_lib/ai";
import type { CelebDTO, LabDTO } from "./catalog";

export { Catalog } from "./catalog";

type Env = AIEnv & {
  DO: Fetcher;
  ADMIN_PASSWORD: string;
};

const BASE44_URL = "https://base44.app/api/apps/69a4a6e103289c5333a9aeab/entities/Celebrity?limit=5000";
const BASE44_APP_ID = "69a4a6e103289c5333a9aeab";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, PUT, PATCH, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Admin-Password",
};

function json(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), { status, headers: { ...CORS, "Content-Type": "application/json" } });
}

function noStore(data: unknown, status = 200): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...CORS, "Content-Type": "application/json", "Cache-Control": "no-store" },
  });
}

function catalogRequest(path: string, init: RequestInit): Request {
  const req = new Request(`https://internal${path}`, init);
  req.headers.set("X-Rork-DO-Class", "Catalog");
  req.headers.set("X-Rork-DO-Id", "main");
  return req;
}

async function op<T>(env: Env, body: Record<string, unknown>): Promise<{ status: number; data: T }> {
  const res = await env.DO.fetch(
    catalogRequest("/op", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body) }),
  );
  return { status: res.status, data: (await res.json()) as T };
}

async function putImage(env: Env, id: string, bytes: Uint8Array, mime: string): Promise<void> {
  const res = await env.DO.fetch(
    catalogRequest(`/image/${id}`, { method: "PUT", headers: { "Content-Type": mime }, body: bytes }),
  );
  if (!res.ok) throw new Error("Couldn't save the image");
}

let base44Cache: { at: number; names: Set<string> } | null = null;

/** Lower-cased names already live in Base44 (cached for 5 minutes). */
async function base44Names(): Promise<Set<string>> {
  if (base44Cache && Date.now() - base44Cache.at < 5 * 60_000) return base44Cache.names;
  try {
    const res = await fetch(BASE44_URL, { headers: { "X-App-Id": BASE44_APP_ID } });
    if (!res.ok) throw new Error(`base44 ${res.status}`);
    const rows = (await res.json()) as { name?: string }[];
    const names = new Set(rows.map((r) => (r.name ?? "").trim().toLowerCase().replace(/\s+/g, " ")).filter(Boolean));
    base44Cache = { at: Date.now(), names };
    return names;
  } catch (err) {
    console.warn("Base44 roster fetch failed", String(err));
    return base44Cache?.names ?? new Set();
  }
}

function key(name: string): string {
  return name.trim().toLowerCase().replace(/\s+/g, " ");
}

async function whereExists(env: Env, name: string): Promise<"base44" | "admin" | null> {
  const [b44, own] = await Promise.all([base44Names(), op<{ exists: boolean }>(env, { op: "exists", name })]);
  if (own.data.exists) return "admin";
  if (b44.has(key(name))) return "base44";
  return null;
}

function withAbsoluteImage(c: CelebDTO, origin: string): CelebDTO & { imageUrl: string } {
  return { ...c, imageUrl: `${origin}${c.imagePath}` };
}

async function handleGenerate(env: Env, name: string, pack?: string | null): Promise<Response> {
  const clean = name.trim().replace(/\s+/g, " ");
  if (!clean) return json({ error: "Missing name" }, 400);
  const existing = await whereExists(env, clean);
  if (existing) return json({ skipped: true, reason: existing === "base44" ? "Already in Base44" : "Already in your list" });

  const tmdb = await findTmdbPhoto(env, clean);
  const hints = await generateHints(env, clean, tmdb);
  const animated = hints.gender === "animated";
  const image = await generateForehead(env, clean, animated ? null : tmdb.refUrl, animated);

  const id = `fz_${crypto.randomUUID().replace(/-/g, "").slice(0, 20)}`;
  await putImage(env, id, image.bytes, image.mime);
  const created = await op<{ celeb?: CelebDTO; error?: string }>(env, {
    op: "create",
    id,
    name: clean,
    hints: hints.hints,
    category: hints.category,
    gender: hints.gender,
    difficulty: hints.difficulty,
    maskHeight: 65,
    mime: image.mime,
    refUrl: tmdb.refUrl,
    pack: pack ?? null,
  });
  if (created.status === 409) return json({ skipped: true, reason: "Already in your list" });
  if (!created.data.celeb) return json({ error: created.data.error ?? "Couldn't save" }, 500);
  return json({ celeb: created.data.celeb, tmdbFound: Boolean(tmdb.refUrl) });
}

async function handleRegenerate(env: Env, id: string, what: string): Promise<Response> {
  const got = await op<{ celeb?: CelebDTO }>(env, { op: "get", id });
  const celeb = got.data.celeb;
  if (!celeb) return json({ error: "Not found" }, 404);
  const patch: Partial<CelebDTO> = {};
  const tmdb = await findTmdbPhoto(env, celeb.name);
  if (what === "hints" || what === "both") {
    const h = await generateHints(env, celeb.name, tmdb);
    patch.hints = h.hints;
  }
  if (what === "image" || what === "both") {
    const animated = celeb.gender === "animated";
    const refUrl = animated ? null : tmdb.refUrl ?? celeb.refUrl;
    const image = await generateForehead(env, celeb.name, refUrl, animated);
    await putImage(env, id, image.bytes, image.mime);
    patch.refUrl = refUrl;
  }
  const updated = await op<{ celeb?: CelebDTO }>(env, { op: "update", id, patch });
  return json({ celeb: updated.data.celeb });
}

/**
 * Test Lab: builds up to 5 forehead variants + a 20-hint pool for one name.
 * Stored in separate lab tables — never in the roster, Pending/Library, packs, or the public feed.
 * The admin page drives it one step per request so no single request runs too long.
 */
async function handleLab(request: Request, env: Env, path: string): Promise<Response | null> {
  if (path === "/admin/lab" && request.method === "GET") {
    const r = await op<{ lab: LabDTO }>(env, { op: "labGet" });
    return json(r.data);
  }
  if (path === "/admin/lab" && request.method === "DELETE") {
    const r = await op<{ lab: LabDTO }>(env, { op: "labClear" });
    return json(r.data);
  }
  if (path === "/admin/lab/start" && request.method === "POST") {
    const { name } = (await request.json()) as { name?: string };
    const clean = (name ?? "").trim().replace(/\s+/g, " ");
    if (!clean) return json({ error: "Enter a name to test" }, 400);
    const { refs } = await findTmdbPhotos(env, clean, LAB_LOOKS.length);
    const r = await op<{ lab: LabDTO }>(env, {
      op: "labStart",
      name: clean,
      refs,
      looks: LAB_LOOKS.map((l) => ({ id: l.id, label: l.label })),
    });
    return json(r.data);
  }
  if (path === "/admin/lab/hints" && request.method === "POST") {
    const state = await op<{ lab: LabDTO }>(env, { op: "labGet" });
    const lab = state.data.lab;
    if (!lab) return json({ error: "Start a test first" }, 400);
    const tmdb = await findTmdbPhoto(env, lab.name);
    const hints = await generateHintPool(env, lab.name, tmdb, 20);
    const r = await op<{ lab: LabDTO }>(env, { op: "labHints", hints });
    return json(r.data);
  }

  const slotMatch = path.match(/^\/admin\/lab\/slot\/(\d)$/);
  if (slotMatch) {
    const slot = Number(slotMatch[1]);
    if (request.method === "PATCH") {
      const { maskHeight } = (await request.json()) as { maskHeight?: number };
      const r = await op<{ lab: LabDTO }>(env, { op: "labMask", slot, maskHeight });
      return json(r.data);
    }
    if (request.method === "POST") {
      const state = await op<{ lab: LabDTO }>(env, { op: "labGet" });
      const lab = state.data.lab;
      const meta = lab?.slots.find((s) => s.slot === slot);
      const look = LAB_LOOKS.find((l) => l.id === meta?.look);
      if (!lab || !meta || !look) return json({ error: "Start a test first" }, 400);
      try {
        const image = await generateForehead(env, lab.name, meta.refUrl, false, look.direction);
        const res = await env.DO.fetch(
          catalogRequest(`/lab-image/${slot}`, { method: "PUT", headers: { "Content-Type": image.mime }, body: image.bytes }),
        );
        if (!res.ok) throw new Error("Couldn't save the image");
        return json((await res.json()) as { lab: LabDTO });
      } catch (err) {
        const message = err instanceof Error ? err.message : "Generation failed";
        const r = await op<{ lab: LabDTO }>(env, { op: "labSlotFail", slot, error: message });
        return json({ ...r.data, error: message }, 502);
      }
    }
  }

  const imgMatch = path.match(/^\/admin\/lab\/img\/(\d)$/);
  if (imgMatch && request.method === "GET") {
    const res = await env.DO.fetch(catalogRequest(`/lab-image/${imgMatch[1]}`, { method: "GET" }));
    const headers = new Headers(res.headers);
    for (const [k, v] of Object.entries(CORS)) headers.set(k, v);
    return new Response(res.body, { status: res.status, headers });
  }
  return null;
}

async function handleAdmin(request: Request, env: Env, path: string, url: URL): Promise<Response> {
  const supplied = request.headers.get("X-Admin-Password") ?? "";
  if (!env.ADMIN_PASSWORD) return json({ error: "ADMIN_PASSWORD is not set on the server" }, 500);
  if (supplied !== env.ADMIN_PASSWORD) return json({ error: "Wrong password" }, 401);

  if (path === "/admin/login") return json({ ok: true });

  if (path.startsWith("/admin/lab")) {
    const lab = await handleLab(request, env, path);
    if (lab) return lab;
  }

  // Worldwide Daily board moderation.
  if (path === "/admin/board" && request.method === "GET") {
    const r = await op(env, { op: "boardAdminList", daily: url.searchParams.get("daily") });
    return json(r.data, r.status);
  }
  if (path === "/admin/board/hide" && request.method === "POST") {
    const body = (await request.json()) as Record<string, unknown>;
    const r = await op(env, { op: "boardAdminHide", device: body.device, daily: body.daily ?? null, mode: body.mode ?? null, hidden: body.hidden === true });
    return json(r.data, r.status);
  }

  if (path === "/admin/counts" && request.method === "GET") {
    const r = await op<{ counts: Record<string, number> }>(env, { op: "counts" });
    return json(r.data);
  }

  if (path === "/admin/celebs" && request.method === "GET") {
    const status = url.searchParams.get("status") === "approved" ? "approved" : "pending";
    const limit = Number(url.searchParams.get("limit") ?? 500);
    const offset = Number(url.searchParams.get("offset") ?? 0);
    const r = await op<{ celebs: CelebDTO[]; total: number }>(env, { op: "list", status, limit, offset });
    return json(r.data);
  }

  if (path === "/admin/check" && request.method === "POST") {
    const { names } = (await request.json()) as { names?: string[] };
    const results: Record<string, string | null> = {};
    for (const n of (names ?? []).slice(0, 200)) results[n] = await whereExists(env, n);
    return json({ results });
  }

  if (path === "/admin/generate" && request.method === "POST") {
    const { name, pack } = (await request.json()) as { name?: string; pack?: string | null };
    return handleGenerate(env, name ?? "", pack);
  }

  // Writes the 20-hint pool (hardest → easiest) for one celebrity.
  if (path === "/admin/hints/pool" && request.method === "POST") {
    const { id } = (await request.json()) as { id?: string };
    if (!id) return json({ error: "Missing celebrity" }, 400);
    const got = await op<{ celeb?: CelebDTO }>(env, { op: "get", id });
    const celeb = got.data.celeb;
    if (!celeb) return json({ error: "Not found" }, 404);
    const tmdb = await findTmdbPhoto(env, celeb.name);
    const hints = await generateHintPool(env, celeb.name, tmdb, 20);
    const r = await op<{ celeb?: CelebDTO; error?: string }>(env, { op: "update", id, patch: { hintPool: hints } });
    if (!r.data.celeb) return json({ error: r.data.error ?? "Couldn't save the pool" }, 500);
    return json({ celeb: r.data.celeb });
  }

  // Pack rosters + membership changes for the admin site's Packs tab.
  if (path === "/admin/packs" && request.method === "GET") {
    const r = await op<{ members: CelebDTO[] }>(env, { op: "packs" });
    return json(r.data);
  }

  if (path === "/admin/packs/assign" && request.method === "POST") {
    const { id, name, pack } = (await request.json()) as { id?: string; name?: string; pack?: string | null };
    const r = await op<{ celeb?: CelebDTO; error?: string }>(env, {
      op: "assignPack",
      id,
      name,
      pack: pack ?? null,
    });
    return json(r.data, r.status);
  }

  // Bulk import of the bundled roster: raw image upload first, then the record.
  const imgPut = path.match(/^\/admin\/image\/([A-Za-z0-9_]+)$/);
  if (imgPut && request.method === "PUT") {
    const bytes = new Uint8Array(await request.arrayBuffer());
    if (bytes.length === 0) return json({ error: "Empty body" }, 400);
    const mime = request.headers.get("Content-Type") ?? "image/jpeg";
    await env.DO.fetch(catalogRequest(`/image/${imgPut[1]}`, { method: "PUT", headers: { "Content-Type": mime }, body: bytes }));
    return json({ ok: true });
  }

  if (path === "/admin/import" && request.method === "POST") {
    const item = (await request.json()) as Record<string, unknown>;
    const r = await op(env, { op: "import", ...item });
    return json(r.data, r.status);
  }

  const match = path.match(/^\/admin\/celebs\/([A-Za-z0-9_]+)(\/regenerate)?$/);
  if (match) {
    const id = match[1];
    if (match[2] && request.method === "POST") {
      const { what } = (await request.json()) as { what?: string };
      return handleRegenerate(env, id, what ?? "image");
    }
    if (request.method === "PATCH") {
      const { patch } = (await request.json()) as { patch?: Partial<CelebDTO> };
      const r = await op<{ celeb?: CelebDTO; error?: string }>(env, { op: "update", id, patch: patch ?? {} });
      return json(r.data, r.status);
    }
    if (request.method === "DELETE") {
      const r = await op<{ ok: boolean }>(env, { op: "delete", id });
      return json(r.data);
    }
  }

  return json({ error: "not found" }, 404);
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    const path = url.pathname.replace(/^\/~api/, "");

    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: CORS });

    try {
      if (path === "/ping") return json({ ok: true, now: new Date().toISOString() });

      // Public feed for the iOS app: approved + in-game records, plus names to hide
      // (deleted or switched off) so local copies stop appearing in the game too.
      if (path === "/feed" && request.method === "GET") {
        const r = await op<{ celebs: CelebDTO[]; hidden?: string[] }>(env, { op: "feed" });
        const origin = url.origin;
        const celebs = r.data.celebs.map((c) => {
          const full = withAbsoluteImage(c, origin);
          return {
            id: full.id,
            name: full.name,
            image_url: full.imageUrl,
            hints: full.hints,
            category: full.category,
            gender: full.gender,
            difficulty: full.difficulty,
            maskHeight: full.maskHeight,
            in_game: full.inGame,
            pack: full.pack,
            // Optional extra: older app versions ignore it, so it's only sent when a pool exists.
            hint_pool: full.hintPool.length > 0 ? full.hintPool : undefined,
          };
        });
        return new Response(JSON.stringify({ celebrities: celebs, hidden: r.data.hidden ?? [] }), {
          headers: { ...CORS, "Content-Type": "application/json", "Cache-Control": "no-store" },
        });
      }

      const img = path.match(/^\/img\/([A-Za-z0-9_]+)$/);
      if (img && request.method === "GET") {
        const res = await env.DO.fetch(catalogRequest(`/image/${img[1]}`, { method: "GET" }));
        const headers = new Headers(res.headers);
        for (const [k, v] of Object.entries(CORS)) headers.set(k, v);
        return new Response(res.body, { status: res.status, headers });
      }

      // Worldwide Daily board (anonymous device ids, no sign-in).
      if (path === "/board/submit" && request.method === "POST") {
        const body = (await request.json()) as Record<string, unknown>;
        const country = (request as Request & { cf?: { country?: string } }).cf?.country ?? request.headers.get("CF-IPCountry");
        const r = await op(env, {
          op: "boardSubmit",
          device: body.device,
          daily: body.daily,
          name: body.name,
          correct: body.correct,
          points: body.points,
          seconds: body.seconds,
          country,
        });
        return noStore(r.data, r.status);
      }
      if (path === "/board/solo" && request.method === "POST") {
        const body = (await request.json()) as Record<string, unknown>;
        const country = (request as Request & { cf?: { country?: string } }).cf?.country ?? request.headers.get("CF-IPCountry");
        const r = await op(env, {
          op: "boardSoloSubmit",
          device: body.device,
          mode: body.mode,
          name: body.name,
          score: body.score,
          correct: body.correct,
          country,
        });
        return noStore(r.data, r.status);
      }
      if (path === "/board/solo" && request.method === "GET") {
        const r = await op(env, { op: "boardSolo", mode: url.searchParams.get("mode"), device: url.searchParams.get("device") });
        return noStore(r.data, r.status);
      }
      if (path === "/board/daily" && request.method === "GET") {
        const r = await op(env, { op: "boardDaily", daily: url.searchParams.get("daily"), device: url.searchParams.get("device") });
        return noStore(r.data, r.status);
      }
      if (path === "/board/name" && request.method === "POST") {
        const body = (await request.json()) as Record<string, unknown>;
        const r = await op(env, { op: "boardRename", device: body.device, name: body.name });
        return noStore(r.data, r.status);
      }
      if (path === "/board/streaks" && request.method === "GET") {
        const r = await op(env, { op: "boardStreaks", device: url.searchParams.get("device") });
        return noStore(r.data, r.status);
      }

      if (path.startsWith("/admin/")) return await handleAdmin(request, env, path, url);

      return json({ error: "not found" }, 404);
    } catch (err) {
      const message = err instanceof Error ? err.message : "Something went wrong";
      console.error("request failed", path, message);
      return json({ error: message }, 500);
    }
  },
} satisfies ExportedHandler<Env>;
