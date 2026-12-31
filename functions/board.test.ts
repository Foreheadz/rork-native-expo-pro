import { expect, test } from "bun:test";
import { cleanName } from "./board";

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
