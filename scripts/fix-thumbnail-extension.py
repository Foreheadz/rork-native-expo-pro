"""Repairs what add-thumbnail-extension.py got wrong: it duplicated the app's Swift packages
and embed phase, and never defined the build file that embeds the thumbnail extension."""
import pathlib, re

pbx = pathlib.Path(__file__).resolve().parent.parent / "ios-foreheadz/Foreheadz.xcodeproj/project.pbxproj"
text = pbx.read_text()

# Whole objects to drop: duplicate packages and the second embed phase.
BAD = ["TH001A9A474630DFA5AA2EXX", "TH58A87C46960997EAFEF8XX", "THD63457E41125E77BACFDXX",
       "TH0C2F3BF62279B6A8D3C7XX", "TH5EB48DBE87E012384FECXX", "TH8F6E1A701EA04CDCEA3DXX",
       "TH56D7F10BAEE1D3529BF9XX", "TH8F321EBFA973C6F11275XX", "THED238044A53FF97CDB7CXX",
       "TH8618DA762832199DA68BXX"]
for i in BAD:
    text = re.sub(rf"^\t\t{i} [^\n]*\{{[^\n]*\}};\n", "", text, flags=re.M)  # one-line object
    text = re.sub(rf"^\t\t{i} [^\n]*\{{\n.*?^\t\t\}};\n", "", text, flags=re.M | re.S)  # block
    text = re.sub(rf"^\t{{3,}}{i}( /\*[^\n]*\*/)?,\n", "", text, flags=re.M)  # references

# Embed the thumbnail extension in the original phase.
xx = re.search(r"^\t\tXX2BD386AB6BDB3739C166XX [^\n]*\n", text, re.M)[0]
text = text.replace(xx, xx + xx.replace("XX2BD386", "TH2BD386").replace("XX8BF3A3", "TH8BF3A3")
                    .replace("ForeheadPreview", "ForeheadThumbnail"), 1)
ref = "\t\t\t\tXX2BD386AB6BDB3739C166XX /* ForeheadPreview.appex in Embed Foundation Extensions */,\n"
assert text.count(ref) == 1
text = text.replace(ref, ref + ref.replace("XX2BD386", "TH2BD386").replace("ForeheadPreview", "ForeheadThumbnail"))

# Every TH id that is referenced must be defined.
used = set(re.findall(r"\bTH\w{22}\b", text))
defined = set(re.findall(r"^\t\t(TH\w{22}) ", text, re.M))
assert used == defined, used ^ defined
pbx.write_text(text)
