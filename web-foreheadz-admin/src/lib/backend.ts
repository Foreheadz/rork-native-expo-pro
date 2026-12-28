/** Same-origin path to the Foreheadz backend (no CORS needed). */
export const BACKEND_PATH = "/~api";

export type Category = "actor" | "musician" | "athlete" | "politician" | "other";
export type Gender = "male" | "female" | "animated";
export type Difficulty = "easy" | "medium" | "hard";

/** A celebrity made in the admin studio. */
export type Celeb = {
  id: string;
  name: string;
  hints: string[];
  /** Pool of up to 20 progressively easier hints. Empty when not written yet. */
  hintPool: string[];
  category: Category | null;
  gender: Gender | null;
  difficulty: Difficulty | null;
  maskHeight: number;
  status: "pending" | "approved";
  inGame: boolean;
  imagePath: string;
  refUrl: string | null;
  pack: string | null;
  createdAt: number;
  updatedAt: number;
  approvedAt: number | null;
};

export type CelebPatch = Partial<
  Pick<Celeb, "name" | "hints" | "hintPool" | "category" | "gender" | "difficulty" | "maskHeight" | "status" | "inGame" | "pack">
>;

/** The purchasable celebrity packs — ids must match the iOS app's PackCatalog. */
export type Pack = { id: string; title: string; emoji: string; tagline: string; target?: number };

export const PACKS: Pack[] = [
  { id: "pack_music_1", title: "Music Icons", emoji: "🎤", tagline: "Chart-toppers & legends" },
  { id: "pack_sports_1", title: "Sports Legends", emoji: "🏆", tagline: "GOATs of every game" },
  { id: "pack_toons", title: "Toon Universe", emoji: "🎨", tagline: "Cartoons & anime faces" },
  { id: "pack_creators", title: "Reality & Web", emoji: "📺", tagline: "Creators & TV faces" },
  { id: "pack_movies", title: "Movie Icons", emoji: "🎬", tagline: "Blockbuster legends" },
  { id: "pack_screen_legends", title: "Screen Legends", emoji: "⭐", tagline: "Hollywood royalty", target: 28 },
  { id: "pack_tv_favorites", title: "TV Favorites", emoji: "🛋️", tagline: "Binge-watch regulars", target: 28 },
  { id: "pack_rising_stars", title: "Rising Stars", emoji: "🚀", tagline: "The new A-list", target: 28 },
  { id: "pack_action_heroes", title: "Action Heroes", emoji: "💥", tagline: "Stunts, capes & car chases", target: 28 },
];

export const PACK_TARGET = 25;

/** One forehead slot in the Test Lab. */
export type LabSlot = {
  slot: number;
  look: string;
  label: string;
  status: "queued" | "done" | "failed";
  error: string | null;
  maskHeight: number;
  version: number;
  refUrl: string | null;
};

/** The current Test Lab run (isolated from the roster and the game feed). */
export type Lab = {
  name: string;
  refs: string[];
  hints: string[];
  slots: LabSlot[];
  startedAt: number;
};

/** Loads an admin-only image (needs the password header, so plain <img src> can't be used). */
export async function adminImageUrl(password: string, path: string): Promise<string> {
  const res = await fetch(`${BACKEND_PATH}${path}`, { headers: { "X-Admin-Password": password } });
  if (!res.ok) throw new ApiError(`Image failed (${res.status})`, res.status);
  return URL.createObjectURL(await res.blob());
}

export class ApiError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

const PASSWORD_KEY = "foreheadz-admin-pass";

export function loadPassword(): string | null {
  try {
    return localStorage.getItem(PASSWORD_KEY);
  } catch {
    return null;
  }
}

export function savePassword(password: string | null): void {
  try {
    if (password) localStorage.setItem(PASSWORD_KEY, password);
    else localStorage.removeItem(PASSWORD_KEY);
  } catch {
    // storage unavailable (private mode) — session-only login
  }
}

/** Authenticated JSON request to an /admin route. */
export async function adminFetch<T>(password: string, path: string, init?: { method?: string; body?: unknown }): Promise<T> {
  const send = () =>
    fetch(`${BACKEND_PATH}${path}`, {
      method: init?.method ?? "GET",
      headers: {
        "X-Admin-Password": password,
        ...(init?.body !== undefined ? { "Content-Type": "application/json" } : {}),
      },
      body: init?.body !== undefined ? JSON.stringify(init.body) : undefined,
    });
  let res = await send();
  // The backend occasionally answers a brief 503 while it spins up; the request never ran, so retry.
  for (let attempt = 0; attempt < 3 && res.status === 503; attempt++) {
    await new Promise((r) => setTimeout(r, 800 * (attempt + 1)));
    res = await send();
  }
  let data: unknown = null;
  try {
    data = await res.json();
  } catch {
    throw new ApiError(res.status === 503 ? "Server is waking up — try again in a few seconds" : "Unexpected server response", res.status);
  }
  if (!res.ok) {
    const message = (data as { error?: string } | null)?.error ?? `Request failed (${res.status})`;
    throw new ApiError(message, res.status);
  }
  return data as T;
}

export function imageSrc(celeb: Pick<Celeb, "imagePath">): string {
  return `${BACKEND_PATH}${celeb.imagePath}`;
}

/** Splits pasted text into unique, cleaned names (newlines, commas, semicolons, tabs). */
export function parseNames(raw: string): string[] {
  const seen = new Set<string>();
  const out: string[] = [];
  for (const part of raw.split(/[\n,;\t]+/)) {
    const name = part.replace(/^\s*(?:\d+[.)]|[-•*])\s*/, "").trim().replace(/\s+/g, " ");
    if (!name || name.length > 80) continue;
    const key = name.toLowerCase();
    if (seen.has(key)) continue;
    seen.add(key);
    out.push(name);
  }
  return out;
}
