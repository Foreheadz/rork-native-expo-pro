/**
 * Worldwide Daily Challenge board, stored in the Catalog Durable Object's SQLite
 * (tables prefixed `board_`, never mixed with the celebrity roster).
 *
 * Players are anonymous: each phone sends a random device id it made on first launch.
 * One score per device per Daily; a second one is ignored.
 */

export const ROUND_SECONDS = 8;
const DAY_MS = 86_400_000;
const ERA = Date.UTC(2026, 0, 1, 12);

/** Same rule as the apps: the Daily runs local noon → noon; #1 started 2026-01-01. */
export function serverDailyNumber(now = Date.now()): number {
  const anchor = new Date(now - 12 * 3600_000);
  const day = Date.UTC(anchor.getUTCFullYear(), anchor.getUTCMonth(), anchor.getUTCDate(), 12);
  return Math.max(1, Math.round((day - ERA) / DAY_MS) + 1);
}

/** The points formula the game uses (seconds already rounded to tenths). */
export function expectedPoints(seconds: number): number {
  return Math.max(1, Math.ceil((1 - seconds / ROUND_SECONDS) * 100 - 1e-9));
}

/** Single Player modes (same raw values as the apps). */
const SOLO_MODES = ["infinite", "beat_the_clock", "gauntlet"];

/** The most a game with this many right answers can score: fastest answers, unbroken streak. */
export function maxSoloScore(mode: string, correct: number): number {
  const perAnswer = mode === "beat_the_clock" ? 50 : 100;
  const milestones = (correct >= 3 ? 50 : 0) + (correct >= 5 ? 100 : 0) + (correct >= 7 ? 150 : 0);
  // A wrong answer resets the streak but the milestones can be earned again, at most once per run.
  return correct * perAnswer + (10 * correct * (correct - 1)) / 2 + milestones;
}

export function validSoloScore(mode: string, score: number, correct: number): boolean {
  if (!SOLO_MODES.includes(mode)) return false;
  const limit = mode === "gauntlet" ? 30 : 1000;
  if (!Number.isInteger(correct) || correct < 1 || correct > limit) return false;
  return Number.isInteger(score) && score > 0 && score <= maxSoloScore(mode, correct);
}

/** Blocked anywhere in a name, even spaced out: these don't turn up inside real names. */
const BLOCKED_ANYWHERE = [
  "fuck", "shit", "bitch", "cunt", "pussy", "nigg", "faggot", "whore", "hitler", "porn",
  "penis", "vagina", "asshole", "jizz", "dickhead", "cocksuck", "cumslut", "retarded",
];

/** Blocked only as a whole word, so Essex, Cumberland or Dickson keep their names. */
const BLOCKED_WORDS = new Set([
  "dick", "dicks", "cock", "cocks", "fag", "fags", "slut", "sluts", "rape", "rapist", "nazi",
  "bastard", "retard", "kys", "twat", "wank", "wanker", "cum", "boob", "boobs", "tits", "anal", "sex",
]);

/** Trims, caps at 20 characters and replaces anything offensive with "Player". */
export function cleanName(raw: unknown): string {
  const name = String(raw ?? "")
    // eslint-disable-next-line no-control-regex
    .replace(/[\u0000-\u001F\u007F-\u009F\u200B-\u200F\u202A-\u202E]/g, "")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, 20)
    .trim();
  if (!name) return "Player";
  const folded = name
    .normalize("NFD")
    .replace(/\p{Diacritic}/gu, "")
    .toLowerCase()
    .replace(/0/g, "o").replace(/1/g, "i").replace(/3/g, "e").replace(/4/g, "a").replace(/5/g, "s").replace(/\$/g, "s").replace(/@/g, "a");
  const words = folded.split(/[^a-z]+/).filter(Boolean);
  const joined = words.join("");
  if (BLOCKED_ANYWHERE.some((w) => joined.includes(w))) return "Player";
  if (BLOCKED_WORDS.has(joined) || words.some((w) => BLOCKED_WORDS.has(w))) return "Player";
  return name;
}

export function validDevice(raw: unknown): string | null {
  const id = String(raw ?? "");
  return /^[A-Za-z0-9-]{8,64}$/.test(id) ? id : null;
}

function validCountry(raw: unknown): string | null {
  const c = String(raw ?? "").toUpperCase();
  return /^[A-Z]{2}$/.test(c) && c !== "XX" && c !== "T1" ? c : null;
}

type Sql = DurableObjectStorage["sql"];

export function boardSchema(sql: Sql): void {
  sql.exec(`
    CREATE TABLE IF NOT EXISTS board_players (
      device TEXT PRIMARY KEY,
      name TEXT NOT NULL,
      country TEXT,
      streak INTEGER NOT NULL DEFAULT 0,
      best_streak INTEGER NOT NULL DEFAULT 0,
      last_daily INTEGER NOT NULL DEFAULT 0,
      last_correct INTEGER NOT NULL DEFAULT 0,
      hidden INTEGER NOT NULL DEFAULT 0,
      updated_at INTEGER NOT NULL
    );
    CREATE TABLE IF NOT EXISTS board_scores (
      device TEXT NOT NULL,
      daily INTEGER NOT NULL,
      correct INTEGER NOT NULL,
      points INTEGER NOT NULL,
      tenths INTEGER NOT NULL,
      hidden INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL,
      PRIMARY KEY (device, daily)
    );
    CREATE INDEX IF NOT EXISTS board_scores_rank ON board_scores (daily, points DESC, tenths ASC);
    CREATE INDEX IF NOT EXISTS board_players_streak ON board_players (streak DESC);
    CREATE TABLE IF NOT EXISTS board_solo (
      device TEXT NOT NULL,
      mode TEXT NOT NULL,
      score INTEGER NOT NULL,
      correct INTEGER NOT NULL,
      hidden INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL,
      PRIMARY KEY (device, mode)
    );
    CREATE INDEX IF NOT EXISTS board_solo_rank ON board_solo (mode, score DESC, created_at ASC);
  `);
}

type ScoreRow = { device: string; points: number; tenths: number; correct: number; name: string; country: string | null; created_at: number };

/** Visible scores: neither the score nor its player is hidden. */
const VISIBLE = "s.hidden = 0 AND p.hidden = 0";

function standing(sql: Sql, daily: number, device: string) {
  const totals = sql
    .exec<{ total: number; solved: number }>(
      `SELECT COUNT(*) AS total, COALESCE(SUM(s.correct), 0) AS solved
       FROM board_scores s JOIN board_players p ON p.device = s.device
       WHERE s.daily = ? AND ${VISIBLE}`,
      daily,
    )
    .one();
  const mine = sql
    .exec<{ points: number; tenths: number; correct: number }>(
      "SELECT points, tenths, correct FROM board_scores WHERE device = ? AND daily = ?",
      device,
      daily,
    )
    .toArray()[0];
  let rank: number | null = null;
  let beaten: number | null = null;
  if (mine) {
    const ahead = sql
      .exec<{ n: number }>(
        `SELECT COUNT(*) AS n FROM board_scores s JOIN board_players p ON p.device = s.device
         WHERE s.daily = ? AND ${VISIBLE} AND s.device != ?
           AND (s.points > ? OR (s.points = ? AND s.tenths < ?))`,
        daily, device, mine.points, mine.points, mine.tenths,
      )
      .one().n;
    const behind = sql
      .exec<{ n: number }>(
        `SELECT COUNT(*) AS n FROM board_scores s JOIN board_players p ON p.device = s.device
         WHERE s.daily = ? AND ${VISIBLE} AND s.device != ?
           AND (s.points < ? OR (s.points = ? AND s.tenths > ?))`,
        daily, device, mine.points, mine.points, mine.tenths,
      )
      .one().n;
    rank = ahead + 1;
    const others = Math.max(0, totals.total - 1);
    beaten = others === 0 ? 100 : Math.round((behind / others) * 100);
  }
  const player = sql
    .exec<{ streak: number; best_streak: number; last_correct: number }>(
      "SELECT streak, best_streak, last_correct FROM board_players WHERE device = ?",
      device,
    )
    .toArray()[0];
  return {
    daily,
    total: totals.total,
    solved: totals.solved,
    solvedPercent: totals.total === 0 ? 0 : Math.round((totals.solved / totals.total) * 100),
    rank,
    percentBeaten: beaten,
    correct: mine ? mine.correct === 1 : null,
    streak: player ? currentStreak(player, serverDailyNumber()) : 0,
    bestStreak: player?.best_streak ?? 0,
  };
}

/** A streak is current only while its last solve is today's or yesterday's Daily. */
function currentStreak(p: { streak: number; last_correct: number }, today: number): number {
  return p.last_correct >= today - 1 ? p.streak : 0;
}

function toEntry(r: ScoreRow, rank: number, device: string) {
  return {
    rank,
    name: r.name,
    country: r.country,
    points: r.points,
    seconds: r.tenths / 10,
    correct: r.correct === 1,
    me: r.device === device,
  };
}

type SoloRow = { device: string; score: number; correct: number; created_at: number; name: string; country: string | null; hidden: number; player_hidden: number };

const SOLO_SELECT = `SELECT s.device, s.score, s.correct, s.created_at, s.hidden, p.hidden AS player_hidden, p.name, p.country
  FROM board_solo s JOIN board_players p ON p.device = s.device`;

/** The all-time top 100 for one mode, plus the asking player's own best and rank. */
function soloBoard(sql: Sql, mode: string, device: string) {
  const entry = (r: SoloRow, rank: number) => ({ rank, name: r.name, country: r.country, score: r.score, correct: r.correct, me: r.device === device });
  const top = sql
    .exec<SoloRow>(`${SOLO_SELECT} WHERE s.mode = ? AND ${VISIBLE} ORDER BY s.score DESC, s.created_at ASC LIMIT 100`, mode)
    .toArray()
    .map((r, i) => entry(r, i + 1));
  const total = sql
    .exec<{ n: number }>(`SELECT COUNT(*) AS n FROM board_solo s JOIN board_players p ON p.device = s.device WHERE s.mode = ? AND ${VISIBLE}`, mode)
    .one().n;
  let me = top.find((e) => e.me) ?? null;
  if (!me && device) {
    const mine = sql.exec<SoloRow>(`${SOLO_SELECT} WHERE s.mode = ? AND s.device = ?`, mode, device).toArray()[0];
    if (mine) {
      const ahead = sql
        .exec<{ n: number }>(
          `SELECT COUNT(*) AS n FROM board_solo s JOIN board_players p ON p.device = s.device
           WHERE s.mode = ? AND ${VISIBLE} AND s.device != ? AND (s.score > ? OR (s.score = ? AND s.created_at < ?))`,
          mode, device, mine.score, mine.score, mine.created_at,
        )
        .one().n;
      me = entry(mine, ahead + 1);
    }
  }
  return { mode, total, top, me };
}

export function boardOp(sql: Sql, op: string, body: Record<string, unknown>): Response | null {
  const today = serverDailyNumber();
  switch (op) {
    case "boardSubmit": {
      const device = validDevice(body.device);
      const daily = Number(body.daily);
      if (!device) return Response.json({ error: "Bad device" }, { status: 400 });
      // Every time zone sits within a day of the server; offline scores may arrive a few days late.
      if (!Number.isInteger(daily) || daily < today - 3 || daily > today + 1) {
        return Response.json({ error: "That Daily isn't open" }, { status: 400 });
      }
      const correct = body.correct === true;
      const seconds = Math.round(Number(body.seconds) * 10) / 10;
      const points = Number(body.points);
      if (correct) {
        if (!Number.isFinite(seconds) || seconds <= 0 || seconds > ROUND_SECONDS) {
          return Response.json({ error: "Impossible time" }, { status: 422 });
        }
        if (!Number.isInteger(points) || Math.abs(points - expectedPoints(seconds)) > 1) {
          return Response.json({ error: "Points don't match the time" }, { status: 422 });
        }
      } else if (points !== 0) {
        return Response.json({ error: "A miss scores 0" }, { status: 422 });
      }
      const name = cleanName(body.name);
      const country = validCountry(body.country);
      const now = Date.now();
      const existing = sql.exec("SELECT 1 FROM board_scores WHERE device = ? AND daily = ?", device, daily).toArray();
      const player = sql
        .exec<{ streak: number; best_streak: number; last_daily: number; last_correct: number }>(
          "SELECT streak, best_streak, last_daily, last_correct FROM board_players WHERE device = ?",
          device,
        )
        .toArray()[0];
      if (existing.length > 0) {
        // Keep the name fresh, but never a second score.
        sql.exec("UPDATE board_players SET name = ?, updated_at = ? WHERE device = ?", name, now, device);
        return Response.json({ accepted: false, duplicate: true, ...standing(sql, daily, device) });
      }
      sql.exec(
        "INSERT INTO board_scores (device, daily, correct, points, tenths, created_at) VALUES (?, ?, ?, ?, ?, ?)",
        device, daily, correct ? 1 : 0, correct ? points : 0, correct ? Math.round(seconds * 10) : ROUND_SECONDS * 10, now,
      );
      let streak = player?.streak ?? 0;
      let lastCorrect = player?.last_correct ?? 0;
      const lastDaily = Math.max(player?.last_daily ?? 0, daily);
      // Streaks only move forward in Daily order; a late offline score for an older Daily leaves them alone.
      if (!player || daily > (player.last_daily ?? 0)) {
        if (correct) {
          streak = lastCorrect === daily - 1 ? streak + 1 : 1;
          lastCorrect = daily;
        } else {
          streak = 0;
        }
      }
      const best = Math.max(player?.best_streak ?? 0, streak);
      sql.exec(
        `INSERT INTO board_players (device, name, country, streak, best_streak, last_daily, last_correct, updated_at)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(device) DO UPDATE SET name = excluded.name, country = COALESCE(excluded.country, board_players.country),
           streak = excluded.streak, best_streak = excluded.best_streak, last_daily = excluded.last_daily,
           last_correct = excluded.last_correct, updated_at = excluded.updated_at`,
        device, name, country, streak, best, lastDaily, lastCorrect, now,
      );
      return Response.json({ accepted: true, duplicate: false, ...standing(sql, daily, device) });
    }

    case "boardDaily": {
      const daily = Number.isInteger(Number(body.daily)) && Number(body.daily) > 0 ? Number(body.daily) : today;
      const device = validDevice(body.device) ?? "";
      const rows = sql
        .exec<ScoreRow>(
          `SELECT s.device, s.points, s.tenths, s.correct, s.created_at, p.name, p.country
           FROM board_scores s JOIN board_players p ON p.device = s.device
           WHERE s.daily = ? AND s.correct = 1 AND ${VISIBLE}
           ORDER BY s.points DESC, s.tenths ASC, s.created_at ASC LIMIT 100`,
          daily,
        )
        .toArray();
      const top = rows.map((r, i) => toEntry(r, i + 1, device));
      const stand = device ? standing(sql, daily, device) : null;
      let me = top.find((e) => e.me) ?? null;
      if (!me && device && stand?.rank) {
        const row = sql
          .exec<ScoreRow>(
            `SELECT s.device, s.points, s.tenths, s.correct, s.created_at, p.name, p.country
             FROM board_scores s JOIN board_players p ON p.device = s.device WHERE s.device = ? AND s.daily = ?`,
            device, daily,
          )
          .toArray()[0];
        if (row) me = toEntry(row, stand.rank, device);
      }
      const totals = stand ?? standing(sql, daily, "");
      return Response.json({
        daily,
        total: totals.total,
        solved: totals.solved,
        solvedPercent: totals.solvedPercent,
        top,
        me,
        percentBeaten: stand?.percentBeaten ?? null,
      });
    }

    case "boardStreaks": {
      const device = validDevice(body.device) ?? "";
      const rows = sql
        .exec<{ device: string; name: string; country: string | null; streak: number; best_streak: number }>(
          `SELECT device, name, country, streak, best_streak FROM board_players
           WHERE hidden = 0 AND streak > 0 AND last_correct >= ?
           ORDER BY streak DESC, updated_at ASC LIMIT 100`,
          today - 1,
        )
        .toArray();
      const top = rows.map((r, i) => ({ rank: i + 1, name: r.name, country: r.country, streak: r.streak, best: r.best_streak, me: r.device === device }));
      let me = top.find((e) => e.me) ?? null;
      if (!me && device) {
        const p = sql
          .exec<{ name: string; country: string | null; streak: number; best_streak: number; last_correct: number; updated_at: number; hidden: number }>(
            "SELECT name, country, streak, best_streak, last_correct, updated_at, hidden FROM board_players WHERE device = ? AND last_daily > 0",
            device,
          )
          .toArray()[0];
        if (p) {
          const s = currentStreak(p, today);
          const ahead = s > 0
            ? sql.exec<{ n: number }>(
                `SELECT COUNT(*) AS n FROM board_players WHERE hidden = 0 AND last_correct >= ? AND device != ?
                 AND (streak > ? OR (streak = ? AND updated_at < ?))`,
                today - 1, device, s, s, p.updated_at,
              ).one().n
            : null;
          me = { rank: ahead === null ? 0 : ahead + 1, name: p.name, country: p.country, streak: s, best: p.best_streak, me: true };
        }
      }
      return Response.json({ today, top, me });
    }

    case "boardSoloSubmit": {
      const device = validDevice(body.device);
      const mode = String(body.mode ?? "");
      if (!device || !SOLO_MODES.includes(mode)) return Response.json({ error: "Bad request" }, { status: 400 });
      const score = Number(body.score);
      const correct = Number(body.correct);
      if (!validSoloScore(mode, score, correct)) return Response.json({ error: "Impossible score" }, { status: 422 });
      const now = Date.now();
      sql.exec(
        `INSERT INTO board_players (device, name, country, updated_at) VALUES (?, ?, ?, ?)
         ON CONFLICT(device) DO UPDATE SET name = excluded.name, country = COALESCE(excluded.country, board_players.country)`,
        device, cleanName(body.name), validCountry(body.country), now,
      );
      // One row per player and mode: only a better score replaces it.
      sql.exec(
        `INSERT INTO board_solo (device, mode, score, correct, created_at) VALUES (?, ?, ?, ?, ?)
         ON CONFLICT(device, mode) DO UPDATE SET score = excluded.score, correct = excluded.correct, created_at = excluded.created_at
         WHERE excluded.score > board_solo.score`,
        device, mode, score, correct, now,
      );
      return Response.json(soloBoard(sql, mode, device));
    }

    case "boardSolo": {
      const mode = String(body.mode ?? "");
      if (!SOLO_MODES.includes(mode)) return Response.json({ error: "Bad mode" }, { status: 400 });
      return Response.json(soloBoard(sql, mode, validDevice(body.device) ?? ""));
    }

    case "boardRename": {
      const device = validDevice(body.device);
      if (!device) return Response.json({ error: "Bad device" }, { status: 400 });
      const name = cleanName(body.name);
      sql.exec("UPDATE board_players SET name = ? WHERE device = ?", name, device);
      return Response.json({ ok: true, name });
    }

    // ---- Admin moderation ----
    case "boardAdminList": {
      const daily = Number.isInteger(Number(body.daily)) && Number(body.daily) > 0 ? Number(body.daily) : today;
      const rows = sql
        .exec<{ device: string; daily: number; points: number; tenths: number; correct: number; hidden: number; created_at: number; name: string; country: string | null; player_hidden: number; streak: number }>(
          `SELECT s.device, s.daily, s.points, s.tenths, s.correct, s.hidden, s.created_at, p.name, p.country, p.hidden AS player_hidden, p.streak
           FROM board_scores s JOIN board_players p ON p.device = s.device
           WHERE s.daily = ? ORDER BY s.correct DESC, s.points DESC, s.tenths ASC, s.created_at ASC LIMIT 300`,
          daily,
        )
        .toArray();
      const hiddenPlayers = sql
        .exec<{ device: string; name: string; country: string | null }>("SELECT device, name, country FROM board_players WHERE hidden = 1 ORDER BY updated_at DESC LIMIT 200")
        .toArray();
      const totals = sql.exec<{ n: number }>("SELECT COUNT(*) AS n FROM board_scores WHERE daily = ?", daily).one().n;
      return Response.json({
        daily,
        today,
        total: totals,
        scores: rows.map((r) => ({
          device: r.device,
          name: r.name,
          country: r.country,
          points: r.points,
          seconds: r.tenths / 10,
          correct: r.correct === 1,
          hidden: r.hidden === 1,
          playerHidden: r.player_hidden === 1,
          streak: r.streak,
          createdAt: r.created_at,
        })),
        hiddenPlayers,
        solo: sql
          .exec<SoloRow & { mode: string }>(
            `SELECT s.mode, s.device, s.score, s.correct, s.created_at, s.hidden, p.hidden AS player_hidden, p.name, p.country
             FROM board_solo s JOIN board_players p ON p.device = s.device ORDER BY s.mode, s.score DESC LIMIT 300`,
          )
          .toArray(),
      });
    }

    case "boardAdminHide": {
      const device = validDevice(body.device);
      if (!device) return Response.json({ error: "Bad device" }, { status: 400 });
      const hidden = body.hidden === true ? 1 : 0;
      if (typeof body.mode === "string" && SOLO_MODES.includes(body.mode)) {
        sql.exec("UPDATE board_solo SET hidden = ? WHERE device = ? AND mode = ?", hidden, device, body.mode);
      } else if (body.daily !== undefined && body.daily !== null) {
        sql.exec("UPDATE board_scores SET hidden = ? WHERE device = ? AND daily = ?", hidden, device, Number(body.daily));
      } else {
        sql.exec("UPDATE board_players SET hidden = ? WHERE device = ?", hidden, device);
      }
      return Response.json({ ok: true });
    }

    default:
      return null;
  }
}
