"""Adds the ForeheadThumbnail Quick Look thumbnail extension by cloning ForeheadPreview's
project objects (their IDs all start with "XX"). Safe to re-run."""
import pathlib, re, shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent / "ios-foreheadz"
pbx = ROOT / "Foreheadz.xcodeproj/project.pbxproj"
text = pbx.read_text()
if "ForeheadThumbnail" in text:
    raise SystemExit("already added")

lines = text.split("\n")
EMBED = next(re.match(r"\t\t(\w+)", l)[1] for l in lines
             if "Embed Foundation Extensions */ = {" in l)
new_id = lambda s: re.sub(r"\bXX(?=\w{22}\b)", "TH", s)
rename = lambda s: (new_id(s).replace("ForeheadPreview", "ForeheadThumbnail")
                    .replace("foreheadpreview", "foreheadthumbnail"))

# 1. Find every top-level XX object (except the shared embed phase).
out, i, cloned = [], 0, set()
while i < len(lines):
    m = re.match(r"\t\t(XX\w{22}) .*= \{", lines[i])
    if m and m[1] != EMBED:
        j = i
        if not lines[i].endswith("};"):
            while lines[j] != "\t\t};":
                j += 1
        block = lines[i:j + 1]
        cloned.add(m[1])
        out += block + [rename(l) for l in block]
        i = j + 1
    else:
        out.append(lines[i])
        i += 1

# 2. Where shared objects list a cloned one, list its twin too.
final, owner = [], None
for line in out:
    top = re.match(r"\t\t(\w{24}) .*= \{", line)
    if top:
        owner = top[1]
    final.append(line)
    ref = re.match(r"\t{3,}(XX\w{22}) (/\*.*\*/)?,$", line)
    if ref and ref[1] in cloned and owner and not owner.startswith(("XX", "TH")):
        final.append(rename(line))
result = "\n".join(final)
# TargetAttributes entry, when present.
result = re.sub(r"(\t{4})(XX\w{22}) = \{\n((?:\t{5}.*\n)+)\t{4}\};\n",
                lambda m: m[0] + rename(m[0]), result)
pbx.write_text(result)

src, dst = ROOT / "ForeheadPreview", ROOT / "ForeheadThumbnail"
dst.mkdir()
shutil.copytree(src / "Assets.xcassets", dst / "Assets.xcassets")
plist = (src / "Info.plist").read_text()
plist = plist.replace("com.apple.quicklook.preview", "com.apple.quicklook.thumbnail")
plist = plist.replace("PreviewViewController", "ThumbnailProvider")
plist = re.sub(r"\t\t\t<key>QLSupportsSearchableItems</key>\n\t\t\t<false/>",
               "\t\t\t<key>QLThumbnailMinimumDimension</key>\n\t\t\t<integer>0</integer>", plist)
(dst / "Info.plist").write_text(plist)
