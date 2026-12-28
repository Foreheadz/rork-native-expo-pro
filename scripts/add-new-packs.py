"""One-off: adds the four 25-face packs (Dec 2026) to both apps and the admin site."""
import pathlib, json

PACKS = [
 ("pack_screen_legends","Screen Legends","⭐","Hollywood royalty","Al Pacino|Robert De Niro|Jack Nicholson|Meryl Streep|Morgan Freeman|Clint Eastwood|Sean Connery|Helen Mirren|Jodie Foster|Sigourney Weaver|Diane Lane|Sally Field|Gary Oldman|Christopher Walken|Ed Harris|Tommy Lee Jones|Ian McKellen|Michelle Yeoh|Viola Davis|Cate Blanchett|Nicole Kidman|Kevin Costner|Mel Gibson|Emma Thompson|Sam Elliott"),
 ("pack_tv_favorites","TV Favorites","🛋️","Binge-watch regulars","Jennifer Aniston|Courteney Cox|Lisa Kudrow|Bryan Cranston|Jason Bateman|Steve Carell|Tina Fey|Jon Hamm|Neil Patrick Harris|Kristen Bell|Bob Saget|Claire Danes|Sarah Paulson|Giancarlo Esposito|David Harbour|Norman Reedus|Jon Bernthal|Quinta Brunson|Jeremy Allen White|Ayo Edebiri|Aubrey Plaza|Bill Hader|Andy Samberg|Jason Sudeikis|Kristen Wiig"),
 ("pack_rising_stars","Rising Stars","🚀","The new A-list","Timothée Chalamet|Jenna Ortega|Sydney Sweeney|Jacob Elordi|Austin Butler|Florence Pugh|Anya Taylor-Joy|Glen Powell|Millie Bobby Brown|Finn Wolfhard|Gaten Matarazzo|Noah Schnapp|Joe Keery|Bella Ramsey|Ana de Armas|Saoirse Ronan|Elle Fanning|Taron Egerton|Nicholas Hoult|Daisy Ridley|John Boyega|Dylan O'Brien|Lily Collins|Lee Jung-jae|Dev Patel"),
 ("pack_action_heroes","Action Heroes","💥","Stunts, capes & car chases","Harrison Ford|Bruce Willis|Bruce Lee|Jason Statham|Vin Diesel|Jason Momoa|Henry Cavill|Gal Gadot|Tom Hardy|Idris Elba|Liam Neeson|Daniel Craig|Pierce Brosnan|Christian Bale|Mark Wahlberg|Matt Damon|Kurt Russell|Samuel L. Jackson|Russell Crowe|Charlize Theron|Halle Berry|Zoe Saldaña|Tom Holland|Tom Hiddleston|Mark Ruffalo"),
]
assert all(len(p[4].split("|")) == 25 for p in PACKS)
names = [n for p in PACKS for n in p[4].split("|")]
assert len(set(names)) == 100
q = lambda s: json.dumps(s, ensure_ascii=False)
ids = ", ".join(q(p[0]) for p in PACKS)

def edit(path, old, new):
    p = pathlib.Path(path); s = p.read_text()
    assert s.count(old) == 1, (path, old, s.count(old))
    p.write_text(s.replace(old, new))

# Android catalog
k = "android-foreheadz/app/src/main/java/com/rork/foreheadz/model/PackCatalog.kt"
blocks = "".join(f'        Pack({q(i)}, {q(t)}, {q(e)}, {q(g)}, setOf(\n            {", ".join(q(n) for n in m.split("|"))},\n        )),\n' for i,t,e,g,m in PACKS)
edit(k, "\n    )\n\n    private val combiningMarks", "\n" + blocks.rstrip("\n") + "\n    )\n\n    private val combiningMarks")

# iOS catalog: insert before the array closes, matching the existing Pack initializer
sw = pathlib.Path("ios-foreheadz/Foreheadz/Models/PackCatalog.swift"); s = sw.read_text()
close = s.index("\n    ]\n")
head = s[:close].rstrip()
if not head.endswith(","): head += ","
blocks = "".join(f'''
        Pack(
            id: {q(i)},
            title: {q(t)},
            emoji: {q(e)},
            tagline: {q(g)},
            names: [
                {", ".join(q(n) for n in m.split("|"))}
            ]
        ),''' for i,t,e,g,m in PACKS)
sw.write_text(head + blocks + s[close:])

edit("android-foreheadz/app/src/main/java/com/rork/foreheadz/services/StoreService.kt",
     '"pack_toons", "pack_creators", "pack_movies",\n', f'"pack_toons", "pack_creators", "pack_movies",\n        {ids},\n')
edit("ios-foreheadz/Foreheadz/Services/StoreService.swift",
     '"pack_toons", "pack_creators", "pack_movies",\n', f'"pack_toons", "pack_creators", "pack_movies",\n        {ids},\n')

# Admin: new packs with a 25 target
b = "web-foreheadz-admin/src/lib/backend.ts"
edit(b, "export type Pack = { id: string; title: string; emoji: string; tagline: string };",
        "export type Pack = { id: string; title: string; emoji: string; tagline: string; target?: number };")
edit(b, 'tagline: "Blockbuster legends" },\n', 'tagline: "Blockbuster legends" },\n' + "".join(
     f'  {{ id: {q(i)}, title: {q(t)}, emoji: {q(e)}, tagline: {q(g)}, target: 25 }},\n' for i,t,e,g,_ in PACKS))
