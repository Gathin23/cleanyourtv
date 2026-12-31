"""Write the festival file the app ships, and the picker page, from holidays.json.

    python holidays/make.py [picks.json]

Without an argument it uses holidays/picks.json when that exists, otherwise the suggested notice of
each festival. picks.json is what the picker page's "Copy my choices" button gives:
{"gudi": "week", "pola": "day", "parsi": "off", ...}. Anything left out keeps its suggestion.
"""
import json
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
ASSET = HERE.parent / "app/src/main/assets/marathi.txt"
PICKER = HERE / "picker.html"
MONTHLY = [
    ("sankashti", "संकष्टी चतुर्थी", "Sankashti, with the moonrise time", "day"),
    ("angarki", "अंगारकी चतुर्थी", "Sankashti on a Tuesday", "week"),
    ("ekadashi", "एकादशी", "The other Ekadashis", "day"),
]


def main(argv):
    data = json.loads((HERE / "holidays.json").read_text("utf-8"))
    source = pathlib.Path(argv[1]) if len(argv) > 1 else HERE / "picks.json"
    picks = json.loads(source.read_text("utf-8")) if len(argv) > 1 or source.exists() else {}
    festivals = data["festivals"]
    known = {f["id"] for f in festivals} | {m[0] for m in MONTHLY}
    wrong = [f"{k}: {v}" for k, v in picks.items() if k not in known or v not in ("week", "day", "off")]
    if wrong:
        sys.exit("not a festival id with week, day or off: " + ", ".join(wrong))

    def notice(key, suggested):
        return picks.get(key, suggested)

    out = [
        "# मराठी सण आणि सुट्ट्या · dates for Mumbai. Written by holidays/make.py.",
        "# festival | id | name | week, day or off | dates      (week = countdown from 7 days before)",
        "version | 1 | " + data["updated"],
    ]
    for f in festivals:
        out.append(" | ".join(["festival", f["id"], f["mr"], notice(f["id"], f["notice"]), " ".join(f["dates"])]))
    for key, _, _, suggested in MONTHLY:
        out.append(f"notice | {key} | {notice(key, suggested)}")
    out.append("# date@moonrise in Mumbai")
    years = sorted({day[:4] for day, _ in data["sankashti"]})
    for y in years:
        out.append("sankashti | " + " ".join(f"{d}@{t}" for d, t in data["sankashti"] if d[:4] == y))
    for y in years:
        out.append("ekadashi | " + " ".join(d for d in data["ekadashi"] if d[:4] == y))
    out += ["# Bank holidays, official list only", "bank | " + " ".join(data["bank"])]
    ASSET.write_text("\n".join(out) + "\n", "utf-8", newline="\n")

    # The page always starts from the suggestions, so nobody's own choices end up in it.
    split = next(i for i, f in enumerate(festivals) if f["id"] == "newyear")
    bank = set(data["bank"])
    rows = [[f["id"], f["mr"], f["en"], f["dates"], f["notice"], f["dates"][0] in bank] for f in festivals]
    monthly = [[k, mr, en, [], n, False] for k, mr, en, n in MONTHLY]
    groups = [["Marathi and Hindu festivals", rows[:split]], ["National days and other holidays", rows[split:]],
              ["Every month", monthly]]
    page = PICKER.read_text("utf-8")
    start, end = "/*data*/", "/*end*/"
    head, rest = page.split(start, 1)
    page = head + start + json.dumps(groups, ensure_ascii=False) + end + rest.split(end, 1)[1]
    PICKER.write_text(page, "utf-8", newline="\n")
    print(f"{ASSET.name}: {len(festivals)} festivals, {len(picks)} picks applied")


if __name__ == "__main__":
    main(sys.argv)
