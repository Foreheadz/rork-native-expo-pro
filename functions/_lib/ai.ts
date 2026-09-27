/** AI + TMDB helpers for the forehead generation pipeline (same recipe as Base44). */

export type AIEnv = {
  EXPO_PUBLIC_TOOLKIT_URL: string;
  EXPO_PUBLIC_RORK_TOOLKIT_SECRET_KEY: string;
  TMDB_API_KEY: string;
};

export type TmdbMatch = {
  refUrl: string | null;
  tmdbName: string | null;
  gender: "male" | "female" | null;
  department: string | null;
};

export type HintResult = {
  hints: string[];
  category: "actor" | "musician" | "athlete" | "politician" | "other";
  gender: "male" | "female" | "animated";
  difficulty: "easy" | "medium" | "hard";
};

const IMAGE_MODEL = "google/gemini-3.1-flash-image";
const TEXT_MODEL = "google/gemini-3.8-flash";

export function imagePrompt(name: string, animated: boolean): string {
  if (animated) {
    return `Close-up portrait of the animated character ${name}, in their original official art style. Frame shows from the top of the head down to just below the eyebrows — include full eyebrows but NO eyes visible, cut off right below the eyebrows. Very dark background. Dramatic lighting. Square 1:1 composition, no text, no watermarks. Match the character's real colors, hair and features exactly.`;
  }
  return `Hyperrealistic close-up studio portrait of ${name}. Frame shows from the top of the head down to just below the eyebrows — include full eyebrows but NO eyes visible, cut off right below the eyebrows. Front-facing. Very dark background. Dramatic side lighting. Square 1:1 composition. Photorealistic, 8k, no text, no watermarks. Match the hair color, hairline, skin tone, forehead and eyebrows of the reference photo and the real person exactly.`;
}

/** Looks up the person on TMDB and returns their best profile photo. */
export async function findTmdbPhoto(env: AIEnv, name: string): Promise<TmdbMatch> {
  const empty: TmdbMatch = { refUrl: null, tmdbName: null, gender: null, department: null };
  if (!env.TMDB_API_KEY) return empty;
  const key = env.TMDB_API_KEY.trim();
  const isBearer = key.length > 60;
  const url = new URL("https://api.themoviedb.org/3/search/person");
  url.searchParams.set("query", name);
  url.searchParams.set("include_adult", "false");
  if (!isBearer) url.searchParams.set("api_key", key);
  const res = await fetch(url.toString(), {
    headers: isBearer ? { Authorization: `Bearer ${key}`, accept: "application/json" } : { accept: "application/json" },
  });
  if (!res.ok) {
    console.warn("TMDB search failed", res.status);
    if (res.status === 401) throw new Error("TMDB rejected the API key — double-check TMDB_API_KEY");
    return empty;
  }
  const data = (await res.json()) as {
    results?: { name?: string; profile_path?: string | null; gender?: number; known_for_department?: string; popularity?: number }[];
  };
  const results = (data.results ?? []).slice(0, 10);
  const person = results.find((r) => r.profile_path) ?? results[0];
  if (!person) return empty;
  return {
    refUrl: person.profile_path ? `https://image.tmdb.org/t/p/h632${person.profile_path}` : null,
    tmdbName: person.name ?? null,
    gender: person.gender === 1 ? "female" : person.gender === 2 ? "male" : null,
    department: person.known_for_department ?? null,
  };
}

function toBase64(bytes: Uint8Array): string {
  let binary = "";
  const step = 0x8000;
  for (let i = 0; i < bytes.length; i += step) {
    binary += String.fromCharCode(...bytes.subarray(i, i + step));
  }
  return btoa(binary);
}

function fromBase64(b64: string): Uint8Array {
  const binary = atob(b64);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) out[i] = binary.charCodeAt(i);
  return out;
}

async function toolkit(env: AIEnv, body: unknown): Promise<unknown> {
  const base = (env.EXPO_PUBLIC_TOOLKIT_URL || "https://toolkit.rork.com").replace(/\/$/, "");
  if (!env.EXPO_PUBLIC_RORK_TOOLKIT_SECRET_KEY) throw new Error("Rork AI key is missing on the server");
  const res = await fetch(`${base}/v2/vercel/v1/chat/completions`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${env.EXPO_PUBLIC_RORK_TOOLKIT_SECRET_KEY}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(body),
  });
  if (!res.ok) {
    const text = await res.text();
    console.warn("toolkit error", res.status, text.slice(0, 300));
    if (res.status === 402) throw new Error("Out of Rork AI credits — top up to keep generating");
    if (res.status === 429) throw new Error("AI is busy (rate limited) — retry in a moment");
    throw new Error(`AI request failed (${res.status})`);
  }
  return res.json();
}

type ChatResponse = {
  choices?: {
    message?: {
      content?: string | null;
      images?: (string | { image_url?: { url?: string } })[];
    };
  }[];
};

/** Redraws the reference photo as a forehead-only portrait. Returns image bytes + mime. */
export async function generateForehead(
  env: AIEnv,
  name: string,
  refUrl: string | null,
  animated: boolean,
): Promise<{ bytes: Uint8Array; mime: string }> {
  const content: unknown[] = [];
  if (refUrl) {
    try {
      const ref = await fetch(refUrl);
      if (ref.ok) {
        const mime = ref.headers.get("Content-Type")?.split(";")[0] ?? "image/jpeg";
        const bytes = new Uint8Array(await ref.arrayBuffer());
        if (bytes.length < 3_000_000) {
          content.push({ type: "image_url", image_url: { url: `data:${mime};base64,${toBase64(bytes)}` } });
        }
      }
    } catch (err) {
      console.warn("reference download failed", String(err));
    }
  }
  content.push({ type: "text", text: imagePrompt(name, animated) });

  let lastError: Error | null = null;
  for (let attempt = 0; attempt < 2; attempt++) {
    const json = (await toolkit(env, {
      model: IMAGE_MODEL,
      modalities: ["text", "image"],
      messages: [{ role: "user", content }],
    })) as ChatResponse;
    const first = json.choices?.[0]?.message?.images?.[0];
    const dataUri = typeof first === "string" ? first : first?.image_url?.url;
    if (dataUri?.startsWith("data:")) {
      const comma = dataUri.indexOf(",");
      const mime = dataUri.slice(5, dataUri.indexOf(";"));
      return { bytes: fromBase64(dataUri.slice(comma + 1)), mime: mime || "image/png" };
    }
    lastError = new Error("AI returned no image — try regenerating");
  }
  throw lastError ?? new Error("AI returned no image");
}

/** Writes the 4 progressive hints and suggests category / gender / difficulty. */
export async function generateHints(env: AIEnv, name: string, tmdb: TmdbMatch | null): Promise<HintResult> {
  const context = tmdb?.department ? ` (TMDB lists them as known for: ${tmdb.department})` : "";
  const prompt = `Generate exactly 4 progressively easier hints for guessing the celebrity "${name}"${context}. Each hint must be SHORT — maximum 5 words. No full sentences. Do NOT include their name.
Hint 1: Very vague (job/era/genre)
Hint 2: Slightly more specific (nationality/era)
Hint 3: Well-known fact or role
Hint 4: Almost gives it away (signature role or song)

Also classify them:
- category: one of actor, musician, athlete, politician, other
- gender: male, female, or animated (animated = cartoon/anime/game character)
- difficulty: easy (household name worldwide), medium, or hard (niche)`;

  const json = (await toolkit(env, {
    model: TEXT_MODEL,
    messages: [{ role: "user", content: prompt }],
    response_format: {
      type: "json_schema",
      json_schema: {
        name: "celebrity_hints",
        strict: true,
        schema: {
          type: "object",
          additionalProperties: false,
          properties: {
            hints: { type: "array", items: { type: "string" }, minItems: 4, maxItems: 4 },
            category: { type: "string", enum: ["actor", "musician", "athlete", "politician", "other"] },
            gender: { type: "string", enum: ["male", "female", "animated"] },
            difficulty: { type: "string", enum: ["easy", "medium", "hard"] },
          },
          required: ["hints", "category", "gender", "difficulty"],
        },
      },
    },
  })) as ChatResponse;

  const raw = json.choices?.[0]?.message?.content ?? "";
  const cleaned = raw.replace(/^```(?:json)?\s*/i, "").replace(/```\s*$/, "").trim();
  let parsed: Partial<HintResult> = {};
  try {
    parsed = JSON.parse(cleaned) as Partial<HintResult>;
  } catch {
    console.warn("hint JSON parse failed");
  }
  const hints = (parsed.hints ?? []).map((h) => String(h).trim()).filter(Boolean).slice(0, 4);
  while (hints.length < 4) hints.push(["Famous face", "Well known star", "Very recognizable", "Global celebrity"][hints.length]);
  return {
    hints,
    category: parsed.category ?? "other",
    gender: parsed.gender ?? tmdb?.gender ?? "male",
    difficulty: parsed.difficulty ?? "medium",
  };
}
