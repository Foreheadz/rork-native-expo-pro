#!/usr/bin/env python3
"""Replaces hint pools the AI wrote about the wrong person (Bender the robot got producer
Lawrence Bender; Ryder from PAW Patrol got Winona Ryder). Pools go hardest → easiest.

Run: rork env run -- python3 scripts/fix-mismatched-pools.py
"""
import json
import os
import urllib.request

BACKEND = "https://native-expo-pro-backend.rork.app"
UA = {"User-Agent": "Mozilla/5.0 (ForeheadzAdmin fix)"}
PASSWORD = os.environ["ADMIN_PASSWORD"]

FIXES = {
    "fz_9d0aa6c7d4664e6f9ad9": {
        "hints": [
            "Late-90s animated sci-fi sitcom star",
            "Foul-mouthed industrial robot",
            "Planet Express delivery crew member",
            "Futurama's 'Bite my shiny metal ass!'",
        ],
        "hintPool": [
            "Late-1990s animated sitcom character",
            "Created by Matt Groening's team",
            "Voiced by John DiMaggio",
            "Built in Tijuana, Mexico",
            "Serial number 2716057",
            "Full name Bender Bending Rodríguez",
            "Runs on alcohol as fuel",
            "Habitual thief and con artist",
            "Chain-smoking cigar enthusiast",
            "Dreams of becoming a folk singer",
            "Best friends with delivery boy Fry",
            "Works for Professor Farnsworth",
            "Lives in a tiny closet apartment",
            "Detachable head and limbs",
            "Antenna on a cylindrical head",
            "Gray robot with visor eyes",
            "Threatens to build his own theme park",
            "Planet Express ship crew member",
            "Futurama's wisecracking robot",
            "'Bite my shiny metal ass!'",
        ],
    },
    "fz_2539a6946edd471abc55": {
        "hintPool": [
            "2010s Canadian animated series star",
            "Preschool television protagonist",
            "Ten-year-old tech whiz",
            "Lives in Adventure Bay",
            "Runs operations from the Lookout tower",
            "Carries a high-tech PupPad",
            "Spiky brown hair, red-and-white vest",
            "Rescues Mayor Goodway's chicken Chickaletta",
            "Foils schemes of Mayor Humdinger",
            "Rides a red all-terrain vehicle",
            "Starred in two theatrical movies",
            "Commands six rescue puppies",
            "Team includes Chase and Marshall",
            "Also leads Rubble, Rocky, Zuma, Skye",
            "Says 'No job is too big'",
            "'No pup is too small!'",
            "Young boy directing animal squad",
            "Calls his team to the Lookout",
            "'PAW Patrol, ready for action!'",
            "Human leader of PAW Patrol",
        ],
    },
}

for cid, patch in FIXES.items():
    req = urllib.request.Request(
        f"{BACKEND}/admin/celebs/{cid}",
        data=json.dumps({"patch": patch}).encode(),
        headers={**UA, "Content-Type": "application/json", "X-Admin-Password": PASSWORD},
        method="PATCH",
    )
    with urllib.request.urlopen(req, timeout=60) as r:
        celeb = json.load(r).get("celeb") or {}
    print(celeb.get("name"), len(celeb.get("hintPool") or []), celeb.get("hints"))
