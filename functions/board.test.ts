import { expect, test } from "bun:test";
import { cleanName, validSoloScore } from "./board";

test("keeps innocent names", () => {
  for (const name of ["Essex", "Cumberland", "Dickson", "Ignazio", "Titswell", "Canal Kid", "TONY", "Player2"]) {
    expect(cleanName(name)).toBe(name);
  }
});

test("replaces offensive names", () => {
  for (const name of ["sex", "S3x God", "f u c k", "Sh1tHead", "big cum", "dickhead", "nazi", "a$$hole"]) {
    expect(cleanName(name)).toBe("Player");
  }
});

test("accepts scores the game can produce", () => {
  // Gauntlet: three instant answers, streak bonuses 0 + 10 + 20, first milestone 50.
  expect(validSoloScore("gauntlet", 380, 3)).toBe(true);
  expect(validSoloScore("beat_the_clock", 50, 1)).toBe(true);
  expect(validSoloScore("infinite", 90, 1)).toBe(true);
});

test("rejects impossible scores", () => {
  expect(validSoloScore("gauntlet", 381, 3)).toBe(false);
  expect(validSoloScore("gauntlet", 500, 31)).toBe(false);
  expect(validSoloScore("infinite", 101, 1)).toBe(false);
  expect(validSoloScore("infinite", 50, 0)).toBe(false);
  expect(validSoloScore("team", 50, 1)).toBe(false);
});
