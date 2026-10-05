import { DurableObject } from "cloudflare:workers";

/** Celebrity row as stored in SQLite. */
type Row = {
  id: string;
  name: string;
  name_key: string;
  hints: string;
  hint_pool: string | null;
  category: string | null;
  gender: string | null;
  difficulty: string | null;
  mask_height: number;
  status: string;
  in_game: number;
  image_version: number;
  image_mime: string | null;
  ref_url: string | null;
  pack: string | null;
  created_at: number;
  updated_at: number;
  approved_at: number | null;
};

/** Public shape returned to the admin site and the worker. */
export type CelebDTO = {
  id: string;
  name: string;
  hints: string[];
  /** Pool of up to 20 progressively easier hints. Empty when not written yet. */
  hintPool: string[];
  category: string | null;
  gender: string | null;
  difficulty: string | null;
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

const CHUNK = 900_000;

/** One forehead slot in the Test Lab (never part of the roster or feed). */
export type LabSlotDTO = {
  slot: number;
  look: string;
  label: string;
  status: "queued" | "done" | "failed";
  error: string | null;
  maskHeight: number;
  version: number;
  refUrl: string | null;
};

export type LabDTO = {
  name: string;
  refs: string[];
  hints: string[];
  slots: LabSlotDTO[];
  startedAt: number;
} | null;

type LabSlotRow = {
  slot: number;
  look: string;
  label: string;
  status: string;
  error: string | null;
  mask_height: number;
  version: number;
  mime: string | null;
  ref_url: string | null;
};

function toDTO(r: Row): CelebDTO {
  const parse = (raw: string | null): string[] => {
    try {
      const parsed: unknown = JSON.parse(raw ?? "[]");
      return Array.isArray(parsed) ? parsed.map((h) => String(h)) : [];
    } catch {
      return [];
    }
  };
  return {
    id: r.id,
    name: r.name,
    hints: parse(r.hints),
    hintPool: parse(r.hint_pool),
    category: r.category,
    gender: r.gender,
    difficulty: r.difficulty,
    maskHeight: r.mask_height,
    status: r.status === "approved" ? "approved" : "pending",
    inGame: r.in_game === 1,
    imagePath: `/img/${r.id}?v=${r.image_version}`,
    refUrl: r.ref_url,
    pack: r.pack,
    createdAt: r.created_at,
    updatedAt: r.updated_at,
    approvedAt: r.approved_at,
  };
}

export function nameKey(name: string): string {
  return name.trim().toLowerCase().replace(/\s+/g, " ");
}

// --- Daily Challenge rule -------------------------------------------------
// One shared face per UTC day, picked with a pure function of the date so the
// apps can compute the exact same face offline: FNV-1a 32-bit hash of the day
// key modulo the alphabetically sorted eligible roster. Day 1 = 2026-01-01 UTC.
// The iOS/Android apps reimplement these three functions; keep them in sync.

/** Days from 1970-01-01 UTC to 2026-01-01 UTC. */
const DAILY_EPOCH_DAYS = 20454;

export function dailyDayKey(at: number = Date.now()): string {
  return new Date(at).toISOString().slice(0, 10);
}

export function dailyDayNumber(at: number = Date.now()): number {
  return Math.floor(at / 86_400_000) - DAILY_EPOCH_DAYS + 1;
}

export function dailyHash(key: string): number {
  let h = 0x811c9dc5;
  for (let i = 0; i < key.length; i++) {
    h ^= key.charCodeAt(i);
    h = Math.imul(h, 0x01000193) >>> 0;
  }
  return h >>> 0;
}

/**
 * Single-instance store ("main") for admin-made celebrities and their images.
 * Images are split into ~900 KB chunks to stay under the 2 MB row limit.
 */
export class Catalog extends DurableObject {
  constructor(ctx: DurableObjectState, env: unknown) {
    super(ctx, env as never);
    this.ctx.storage.sql.exec(`
      CREATE TABLE IF NOT EXISTS celebs (
        id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        name_key TEXT NOT NULL UNIQUE,
        hints TEXT NOT NULL,
        category TEXT,
        gender TEXT,
        difficulty TEXT,
        mask_height REAL NOT NULL DEFAULT 65,
        status TEXT NOT NULL DEFAULT 'pending',
        in_game INTEGER NOT NULL DEFAULT 0,
        image_version INTEGER NOT NULL DEFAULT 1,
        image_mime TEXT,
        ref_url TEXT,
        created_at INTEGER NOT NULL,
        updated_at INTEGER NOT NULL,
        approved_at INTEGER
      );
      CREATE TABLE IF NOT EXISTS images (
        celeb_id TEXT NOT NULL,
        idx INTEGER NOT NULL,
        data BLOB NOT NULL,
        PRIMARY KEY (celeb_id, idx)
      );
      CREATE TABLE IF NOT EXISTS blocked (
        name_key TEXT PRIMARY KEY
      );
      CREATE TABLE IF NOT EXISTS lab_run (
        id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        refs TEXT NOT NULL,
        hints TEXT NOT NULL,
        started_at INTEGER NOT NULL
      );
      CREATE TABLE IF NOT EXISTS lab_slots (
        slot INTEGER PRIMARY KEY,
        look TEXT NOT NULL,
        label TEXT NOT NULL,
        status TEXT NOT NULL,
        error TEXT,
        mask_height REAL NOT NULL DEFAULT 58,
        version INTEGER NOT NULL DEFAULT 0,
        mime TEXT,
        ref_url TEXT
      );
      CREATE TABLE IF NOT EXISTS lab_images (
        slot INTEGER NOT NULL,
        idx INTEGER NOT NULL,
        data BLOB NOT NULL,
        PRIMARY KEY (slot, idx)
      );
    `);
    // Migration for tables created before packs existed.
    try {
      this.ctx.storage.sql.exec("ALTER TABLE celebs ADD COLUMN pack TEXT");
    } catch {
      // Column already exists.
    }
    // Migration for tables created before hint pools existed.
    try {
      this.ctx.storage.sql.exec("ALTER TABLE celebs ADD COLUMN hint_pool TEXT");
    } catch {
      // Column already exists.
    }
  }

  // ---- One-time repack (Oct 2026): seven 25-forehead packs ------------------
  // Splits the old Music/Sports packs into halves, trims Toon Universe and
  // Reality & Web to their 25 keepers (the rest return to the free pool), and
  // creates Movie Icons from 25 free actors. Idempotent, so a partial run just
  // finishes on the next boot.

  private static readonly repackFlag = "repack_v2_done";

  /** Case-, diacritic- and punctuation-tolerant key ("Beyoncé" == "Beyonce"). */
  private static foldName(name: string): string {
    return name
      .replace(/^\*+/, "")
      .normalize("NFD")
      .replace(/\p{Diacritic}/gu, "")
      .replace(/[^a-z0-9]+/gi, " ")
      .trim()
      .toLowerCase();
  }

  private static readonly repackLists = (() => {
    const set = (names: string[]) => new Set(names.map(Catalog.foldName));
    return {
      music1: set([
        "Taylor Swift", "Drake", "Adele", "Bruno Mars", "Billie Eilish", "Snoop Dogg",
        "Miley Cyrus", "Post Malone", "Jennifer Lopez", "Paul McCartney", "Nicki Minaj",
        "Harry Styles", "Celine Dion", "Kendrick Lamar", "Olivia Rodrigo", "Ozzy Osbourne",
        "Dua Lipa", "Morgan Wallen", "Pink", "Jay-Z", "Avril Lavigne", "Sabrina Carpenter",
        "Ice Cube", "Carrie Underwood", "Benson Boone",
      ]),
      music2: set([
        "Beyoncé", "Rihanna", "Ed Sheeran", "Justin Bieber", "Ariana Grande", "The Weeknd",
        "Lil Wayne", "Mick Jagger", "Sting", "Doja Cat", "Cardi B", "50 Cent",
        "Megan Thee Stallion", "Gwen Stefani", "John Legend", "Jon Bon Jovi", "Lenny Kravitz",
        "Reba McEntire", "Sam Smith", "Kesha", "Luke Combs", "Charlie Puth", "Hayley Williams",
        "The Kid LAROI", "Blue Ivy Carter",
      ]),
      sports1: set([
        "Michael Jordan", "Tiger Woods", "Stephen Curry", "Usain Bolt", "Rafael Nadal",
        "Lewis Hamilton", "Peyton Manning", "Conor McGregor", "Simone Biles", "Neymar Jr.",
        "Giannis Antetokounmpo", "Aaron Rodgers", "Ronda Rousey", "Max Verstappen",
        "Jude Bellingham", "Coco Gauff", "Victor Wembanyama", "Lamar Jackson", "Phil Mickelson",
        "Alex Morgan", "Nikola Jokić", "Khabib Nurmagomedov", "Bronny James", "Charles Leclerc",
        "Endrick",
      ]),
      sports2: set([
        "LeBron James", "Kobe Bryant", "Mike Tyson", "David Beckham", "Novak Djokovic",
        "Cristiano Ronaldo Jr.", "Josh Allen", "Rory McIlroy", "Megan Rapinoe", "Lando Norris",
        "Luka Dončić", "Eli Manning", "Jon Jones", "Carlos Alcaraz", "Lamine Yamal",
        "Angel Reese", "Ja Morant", "Joel Embiid", "Scottie Scheffler", "David Ortiz",
        "Anthony Edwards", "Breanna Stewart", "Cooper Flagg", "Ronald Acuña Jr.", "A'ja Wilson",
      ]),
      toons: set([
        "SpongeBob SquarePants", "Pikachu", "Shrek", "Bugs Bunny", "Elmo", "Kermit the Frog",
        "Goku", "Naruto Uzumaki", "Woody", "Minion", "Garfield", "Patrick Star", "Squidward",
        "Mr. Krabs", "Eric Cartman", "Gru", "Daffy Duck", "Dora the Explorer", "Po",
        "Charizard", "Perry the Platypus", "Ash Ketchum", "Bender", "Scrooge McDuck",
        "Monkey D. Luffy",
      ]),
      creatorsFree: set(["Jacob Sartorius", "Nidal Wonder", "Kylie Cantrall", "Jules LeBlanc", "Chip Gaines"]),
      movies: set([
        "Tom Hanks", "Leonardo DiCaprio", "Dwayne Johnson", "Will Smith", "Tom Cruise",
        "Brad Pitt", "Johnny Depp", "Robert Downey Jr.", "Arnold Schwarzenegger",
        "Sylvester Stallone", "Chris Evans", "Chris Hemsworth", "Chris Pratt", "Ryan Reynolds",
        "Hugh Jackman", "Keanu Reeves", "Jackie Chan", "Angelina Jolie", "Scarlett Johansson",
        "Emma Watson", "Jennifer Lawrence", "Zendaya", "Margot Robbie", "Anne Hathaway",
        "Julia Roberts",
      ]),
    };
  })();

  private async maybeRepack(): Promise<void> {
    if (await this.ctx.storage.get<number>(Catalog.repackFlag)) return;
    const L = Catalog.repackLists;
    const changes: string[] = [];
    const rows = this.ctx.storage.sql
      .exec<{ id: string; name: string; pack: string | null }>("SELECT id, name, pack FROM celebs")
      .toArray();
    for (const r of rows) {
      const key = Catalog.foldName(r.name);
      const current = r.pack || null;
      let next = current;
      switch (current) {
        case "pack_music":
          next = L.music1.has(key) ? "pack_music_1" : "pack_music_2";
          if (!L.music1.has(key) && !L.music2.has(key)) changes.push(`UNMATCHED music -> 2: ${r.name}`);
          break;
        case "pack_sports":
          next = L.sports1.has(key) ? "pack_sports_1" : L.sports2.has(key) ? "pack_sports_2" : null;
          if (!next && key !== "bo nix") changes.push(`UNMATCHED sports -> free: ${r.name}`);
          break;
        case "pack_toons":
          next = L.toons.has(key) ? "pack_toons" : null;
          break;
        case "pack_creators":
          next = L.creatorsFree.has(key) ? null : "pack_creators";
          break;
        case null:
          if (L.movies.has(key)) next = "pack_movies";
          else if (L.toons.has(key)) next = "pack_toons";
          else if (L.sports1.has(key)) next = "pack_sports_1";
          else if (L.sports2.has(key)) next = "pack_sports_2";
          else if (L.music1.has(key)) next = "pack_music_1";
          else if (L.music2.has(key)) next = "pack_music_2";
          break;
      }
      if (next !== current) {
        this.ctx.storage.sql.exec("UPDATE celebs SET pack = ? WHERE id = ?", next, r.id);
        changes.push(`${r.name}: ${current ?? "free"} -> ${next ?? "free"}`);
      }
    }
    const counts = this.ctx.storage.sql
      .exec<{ pack: string | null; n: number }>("SELECT pack, COUNT(*) AS n FROM celebs GROUP BY pack ORDER BY n DESC")
      .toArray()
      .map((c) => `${c.pack ?? "free"}=${c.n}`)
      .join(" ");
    console.log(`[repack] ${changes.length} change(s): ${changes.join(" | ") || "none"}`);
    console.log(`[repack] final: ${counts}`);
    await this.ctx.storage.put(Catalog.repackFlag, Date.now());
  }

  private row(id: string): Row | null {
    const rows = this.ctx.storage.sql.exec<Row>("SELECT * FROM celebs WHERE id = ?", id).toArray();
    return rows[0] ?? null;
  }

  private writeImage(id: string, bytes: Uint8Array): void {
    this.ctx.storage.sql.exec("DELETE FROM images WHERE celeb_id = ?", id);
    let idx = 0;
    for (let offset = 0; offset < bytes.length; offset += CHUNK) {
      const slice = bytes.slice(offset, offset + CHUNK);
      this.ctx.storage.sql.exec("INSERT INTO images (celeb_id, idx, data) VALUES (?, ?, ?)", id, idx, slice.buffer);
      idx += 1;
    }
  }

  private labState(): LabDTO {
    const run = this.ctx.storage.sql
      .exec<{ name: string; refs: string; hints: string; started_at: number }>("SELECT * FROM lab_run WHERE id = 'current'")
      .toArray()[0];
    if (!run) return null;
    const slots = this.ctx.storage.sql.exec<LabSlotRow>("SELECT * FROM lab_slots ORDER BY slot").toArray();
    const parse = (s: string): string[] => {
      try {
        const v: unknown = JSON.parse(s);
        return Array.isArray(v) ? v.map((x) => String(x)) : [];
      } catch {
        return [];
      }
    };
    return {
      name: run.name,
      refs: parse(run.refs),
      hints: parse(run.hints),
      startedAt: run.started_at,
      slots: slots.map((s) => ({
        slot: s.slot,
        look: s.look,
        label: s.label,
        status: s.status === "done" ? "done" : s.status === "failed" ? "failed" : "queued",
        error: s.error,
        maskHeight: s.mask_height,
        version: s.version,
        refUrl: s.ref_url,
      })),
    };
  }

  private labClear(): void {
    this.ctx.storage.sql.exec("DELETE FROM lab_images");
    this.ctx.storage.sql.exec("DELETE FROM lab_slots");
    this.ctx.storage.sql.exec("DELETE FROM lab_run");
  }

  private labOp(op: string, body: Record<string, unknown>): Response | null {
    switch (op) {
      case "labGet":
        return Response.json({ lab: this.labState() });
      case "labClear":
        this.labClear();
        return Response.json({ lab: null });
      case "labStart": {
        this.labClear();
        const looks = (body.looks ?? []) as { id: string; label: string }[];
        const refs = ((body.refs ?? []) as string[]).map(String);
        this.ctx.storage.sql.exec(
          "INSERT INTO lab_run (id, name, refs, hints, started_at) VALUES ('current', ?, ?, '[]', ?)",
          String(body.name ?? ""),
          JSON.stringify(refs),
          Date.now(),
        );
        looks.forEach((l, i) => {
          this.ctx.storage.sql.exec(
            "INSERT INTO lab_slots (slot, look, label, status, ref_url) VALUES (?, ?, ?, 'queued', ?)",
            i,
            l.id,
            l.label,
            refs.length > 0 ? refs[i % refs.length] : null,
          );
        });
        return Response.json({ lab: this.labState() });
      }
      case "labHints":
        this.ctx.storage.sql.exec("UPDATE lab_run SET hints = ? WHERE id = 'current'", JSON.stringify(body.hints ?? []));
        return Response.json({ lab: this.labState() });
      case "labSlotFail":
        this.ctx.storage.sql.exec(
          "UPDATE lab_slots SET status = 'failed', error = ? WHERE slot = ?",
          String(body.error ?? "Failed"),
          Number(body.slot),
        );
        return Response.json({ lab: this.labState() });
      case "labMask":
        this.ctx.storage.sql.exec(
          "UPDATE lab_slots SET mask_height = ? WHERE slot = ?",
          Math.min(Math.max(Number(body.maskHeight ?? 58), 20), 85),
          Number(body.slot),
        );
        return Response.json({ lab: this.labState() });
      default:
        return null;
    }
  }

  override async fetch(request: Request): Promise<Response> {
    await this.maybeRepack();
    const url = new URL(request.url);
    const parts = url.pathname.split("/").filter(Boolean);

    // Test Lab images: GET/PUT /lab-image/:slot (kept apart from roster images).
    if (parts[0] === "lab-image" && parts[1]) {
      const slot = Number(parts[1]);
      if (request.method === "PUT") {
        const bytes = new Uint8Array(await request.arrayBuffer());
        const mime = request.headers.get("Content-Type") ?? "image/png";
        this.ctx.storage.sql.exec("DELETE FROM lab_images WHERE slot = ?", slot);
        let idx = 0;
        for (let offset = 0; offset < bytes.length; offset += CHUNK) {
          this.ctx.storage.sql.exec(
            "INSERT INTO lab_images (slot, idx, data) VALUES (?, ?, ?)",
            slot,
            idx,
            bytes.slice(offset, offset + CHUNK).buffer,
          );
          idx += 1;
        }
        this.ctx.storage.sql.exec(
          "UPDATE lab_slots SET status = 'done', error = NULL, mime = ?, version = version + 1 WHERE slot = ?",
          mime,
          slot,
        );
        return Response.json({ lab: this.labState() });
      }
      const meta = this.ctx.storage.sql.exec<LabSlotRow>("SELECT * FROM lab_slots WHERE slot = ?", slot).toArray()[0];
      const chunks = this.ctx.storage.sql
        .exec<{ data: ArrayBuffer }>("SELECT data FROM lab_images WHERE slot = ? ORDER BY idx", slot)
        .toArray();
      if (!meta || chunks.length === 0) return new Response("not found", { status: 404 });
      const total = chunks.reduce((sum, c) => sum + c.data.byteLength, 0);
      const out = new Uint8Array(total);
      let offset = 0;
      for (const c of chunks) {
        out.set(new Uint8Array(c.data), offset);
        offset += c.data.byteLength;
      }
      return new Response(out, { headers: { "Content-Type": meta.mime ?? "image/png", "Cache-Control": "no-store" } });
    }

    // Binary image routes: GET/PUT /image/:id
    if (parts[0] === "image" && parts[1]) {
      const id = parts[1];
      if (request.method === "PUT") {
        const bytes = new Uint8Array(await request.arrayBuffer());
        const mime = request.headers.get("Content-Type") ?? "image/png";
        const existing = this.row(id);
        this.writeImage(id, bytes);
        if (existing) {
          this.ctx.storage.sql.exec(
            "UPDATE celebs SET image_version = image_version + 1, image_mime = ?, updated_at = ? WHERE id = ?",
            mime,
            Date.now(),
            id,
          );
        }
        return Response.json({ ok: true, celeb: existing ? toDTO(this.row(id) as Row) : null });
      }
      const r = this.row(id);
      const chunks = this.ctx.storage.sql
        .exec<{ data: ArrayBuffer }>("SELECT data FROM images WHERE celeb_id = ? ORDER BY idx", id)
        .toArray();
      if (!r || chunks.length === 0) return new Response("not found", { status: 404 });
      const total = chunks.reduce((sum, c) => sum + c.data.byteLength, 0);
      const out = new Uint8Array(total);
      let offset = 0;
      for (const c of chunks) {
        out.set(new Uint8Array(c.data), offset);
        offset += c.data.byteLength;
      }
      return new Response(out, {
        headers: {
          "Content-Type": r.image_mime ?? "image/png",
          "Cache-Control": "public, max-age=31536000, immutable",
        },
      });
    }

    if (request.method !== "POST" || parts[0] !== "op") return new Response("not found", { status: 404 });
    const body = (await request.json()) as Record<string, unknown>;
    const op = String(body.op ?? "");
    const now = Date.now();
    if (op.startsWith("lab")) {
      const res = this.labOp(op, body);
      if (res) return res;
    }

    switch (op) {
      case "exists": {
        const key = nameKey(String(body.name ?? ""));
        const rows = this.ctx.storage.sql.exec("SELECT id FROM celebs WHERE name_key = ?", key).toArray();
        return Response.json({ exists: rows.length > 0 });
      }
      case "create": {
        const name = String(body.name ?? "").trim();
        const key = nameKey(name);
        const dup = this.ctx.storage.sql.exec("SELECT id FROM celebs WHERE name_key = ?", key).toArray();
        if (dup.length > 0) return Response.json({ error: "duplicate" }, { status: 409 });
        this.ctx.storage.sql.exec("DELETE FROM blocked WHERE name_key = ?", key);
        this.ctx.storage.sql.exec(
          `INSERT INTO celebs (id, name, name_key, hints, category, gender, difficulty, mask_height, status, in_game,
             image_version, image_mime, ref_url, pack, created_at, updated_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'pending', 0, 1, ?, ?, ?, ?, ?)`,
          String(body.id),
          name,
          key,
          JSON.stringify(body.hints ?? []),
          (body.category as string | null) ?? null,
          (body.gender as string | null) ?? null,
          (body.difficulty as string | null) ?? "medium",
          Number(body.maskHeight ?? 65),
          (body.mime as string | null) ?? "image/png",
          (body.refUrl as string | null) ?? null,
          (body.pack as string | null) ?? null,
          now,
          now,
        );
        return Response.json({ celeb: toDTO(this.row(String(body.id)) as Row) });
      }
      case "list": {
        const status = String(body.status ?? "pending");
        const order = status === "approved" ? "approved_at DESC" : "created_at DESC";
        const limit = Math.min(Math.max(Number(body.limit ?? 500) || 500, 1), 2000);
        const offset = Math.max(Number(body.offset ?? 0) || 0, 0);
        const totalRows = this.ctx.storage.sql
          .exec<{ n: number }>("SELECT COUNT(*) AS n FROM celebs WHERE status = ?", status)
          .toArray();
        const rows = this.ctx.storage.sql
          .exec<Row>(`SELECT * FROM celebs WHERE status = ? ORDER BY ${order} LIMIT ? OFFSET ?`, status, limit, offset)
          .toArray();
        return Response.json({ celebs: rows.map(toDTO), total: totalRows[0]?.n ?? 0 });
      }
      case "counts": {
        const rows = this.ctx.storage.sql
          .exec<{ status: string; n: number }>("SELECT status, COUNT(*) AS n FROM celebs GROUP BY status")
          .toArray();
        const counts: Record<string, number> = { pending: 0, approved: 0 };
        for (const r of rows) counts[r.status] = r.n;
        return Response.json({ counts });
      }
      case "feed": {
        const rows = this.ctx.storage.sql
          .exec<Row>("SELECT * FROM celebs WHERE status = 'approved' AND in_game = 1 ORDER BY approved_at")
          .toArray();
        // Names the app should hide even though a local/Base44 copy exists:
        // deleted celebrities plus approved ones switched out of the game.
        const hiddenRows = this.ctx.storage.sql
          .exec<{ name_key: string }>(
            `SELECT name_key FROM blocked
             UNION
             SELECT name_key FROM celebs WHERE status = 'approved' AND in_game = 0`,
          )
          .toArray();
        return Response.json({ celebs: rows.map(toDTO), hidden: hiddenRows.map((r) => r.name_key) });
      }
      case "daily": {
        const at = Date.now();
        const date = dailyDayKey(at);
        const day = dailyDayNumber(at);
        const rows = this.ctx.storage.sql
          .exec<{ name: string }>(
            "SELECT name FROM celebs WHERE status = 'approved' AND in_game = 1 ORDER BY name_key",
          )
          .toArray();
        if (rows.length === 0) return Response.json({ date, day, name: null });
        const picked = rows[dailyHash(date) % rows.length];
        return Response.json({ date, day, name: picked.name });
      }
      case "get": {
        const r = this.row(String(body.id));
        return r ? Response.json({ celeb: toDTO(r) }) : Response.json({ error: "not found" }, { status: 404 });
      }
      case "update": {
        const id = String(body.id);
        const r = this.row(id);
        if (!r) return Response.json({ error: "not found" }, { status: 404 });
        const patch = (body.patch ?? {}) as Partial<CelebDTO>;
        const name = typeof patch.name === "string" && patch.name.trim() ? patch.name.trim() : r.name;
        const key = nameKey(name);
        if (key !== r.name_key) {
          const dup = this.ctx.storage.sql.exec("SELECT id FROM celebs WHERE name_key = ?", key).toArray();
          if (dup.length > 0) return Response.json({ error: "Another celebrity already has that name" }, { status: 409 });
        }
        const status = patch.status ?? (r.status as "pending" | "approved");
        const becameApproved = status === "approved" && r.status !== "approved";
        const inGame = patch.inGame ?? (becameApproved ? true : r.in_game === 1);
        if (status === "approved" && inGame) {
          this.ctx.storage.sql.exec("DELETE FROM blocked WHERE name_key = ?", key);
        }
        let hintPool: unknown = [];
        try {
          hintPool = JSON.parse(r.hint_pool ?? "[]");
        } catch {
          hintPool = [];
        }
        if (Array.isArray(patch.hintPool)) hintPool = patch.hintPool;
        this.ctx.storage.sql.exec(
          `UPDATE celebs SET name = ?, name_key = ?, hints = ?, hint_pool = ?, category = ?, gender = ?, difficulty = ?,
             mask_height = ?, status = ?, in_game = ?, ref_url = ?, pack = ?, updated_at = ?, approved_at = ? WHERE id = ?`,
          name,
          key,
          JSON.stringify(Array.isArray(patch.hints) ? patch.hints : JSON.parse(r.hints)),
          JSON.stringify(hintPool),
          patch.category !== undefined ? patch.category : r.category,
          patch.gender !== undefined ? patch.gender : r.gender,
          patch.difficulty !== undefined ? patch.difficulty : r.difficulty,
          typeof patch.maskHeight === "number" ? patch.maskHeight : r.mask_height,
          status,
          inGame ? 1 : 0,
          patch.refUrl !== undefined ? patch.refUrl : r.ref_url,
          patch.pack !== undefined ? patch.pack : r.pack,
          now,
          becameApproved ? now : r.approved_at,
          id,
        );
        return Response.json({ celeb: toDTO(this.row(id) as Row) });
      }
      case "packs": {
        // Every celebrity with a pack assignment (any status) — the admin site derives rosters and counts.
        const rows = this.ctx.storage.sql
          .exec<Row>("SELECT * FROM celebs WHERE pack IS NOT NULL ORDER BY name")
          .toArray();
        return Response.json({ members: rows.map(toDTO) });
      }
      case "assignPack": {
        const pack = body.pack == null || body.pack === "" ? null : String(body.pack);
        let target: Row | null = null;
        if (body.id) target = this.row(String(body.id));
        if (!target && body.name) {
          const rows = this.ctx.storage.sql
            .exec<Row>("SELECT * FROM celebs WHERE name_key = ?", nameKey(String(body.name)))
            .toArray();
          target = rows[0] ?? null;
        }
        if (!target) return Response.json({ error: "not found" }, { status: 404 });
        this.ctx.storage.sql.exec("UPDATE celebs SET pack = ?, updated_at = ? WHERE id = ?", pack, now, target.id);
        return Response.json({ celeb: toDTO(this.row(target.id) as Row) });
      }
      case "delete": {
        const id = String(body.id);
        const r = this.row(id);
        if (r) this.ctx.storage.sql.exec("INSERT OR REPLACE INTO blocked (name_key) VALUES (?)", r.name_key);
        this.ctx.storage.sql.exec("DELETE FROM images WHERE celeb_id = ?", id);
        this.ctx.storage.sql.exec("DELETE FROM celebs WHERE id = ?", id);
        return Response.json({ ok: true });
      }
      case "import": {
        // One-time/bulk entry point for the bundled roster: approved + in-game from the start.
        const name = String(body.name ?? "").trim();
        if (!name) return Response.json({ error: "missing name" }, { status: 400 });
        const key = nameKey(name);
        const dup = this.ctx.storage.sql.exec("SELECT id FROM celebs WHERE name_key = ?", key).toArray();
        if (dup.length > 0) return Response.json({ ok: true, created: false });
        this.ctx.storage.sql.exec("DELETE FROM blocked WHERE name_key = ?", key);
        const id = String(body.id ?? "") || `fz_${crypto.randomUUID().replace(/-/g, "").slice(0, 20)}`;
        this.ctx.storage.sql.exec(
          `INSERT INTO celebs (id, name, name_key, hints, category, gender, difficulty, mask_height, status, in_game,
             image_version, image_mime, ref_url, pack, created_at, updated_at, approved_at)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'approved', 1, 1, ?, ?, ?, ?, ?, ?)`,
          id,
          name,
          key,
          JSON.stringify(body.hints ?? []),
          (body.category as string | null) ?? null,
          (body.gender as string | null) ?? null,
          (body.difficulty as string | null) ?? "medium",
          Number(body.maskHeight ?? 65),
          (body.mime as string | null) ?? "image/jpeg",
          (body.refUrl as string | null) ?? null,
          (body.pack as string | null) ?? null,
          now,
          now,
          now,
        );
        return Response.json({ ok: true, created: true, celeb: toDTO(this.row(id) as Row) });
      }
      default:
        return Response.json({ error: `unknown op ${op}` }, { status: 400 });
    }
  }
}
