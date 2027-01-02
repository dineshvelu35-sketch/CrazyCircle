"""Lists lines in more/<deck>/*.txt that repeat another hand-written line (any language) or break a lint rule."""
import glob, os, re, sys
import build_content as B

def main(decks):
    seen = {}
    for deck, t, parts in B.hand_rows():
        for k in range(4):
            seen.setdefault((k, parts[k]), []).append(deck)
    for f in sorted(glob.glob("more/*/*.txt")):
        if decks and f.split("/")[1] not in decks:
            continue
        for n, line in enumerate(open(f, encoding="utf-8").read().splitlines(), 1):
            if not line.strip():
                continue
            p = [x.strip() for x in line.split(" | ")]
            if len(p) != 5 or p[4] not in ("1", "2", "3"):
                print(f"{f}:{n} BAD FORMAT: {line[:80]}"); continue
            for k in range(4):
                if len(seen.get((k, p[k]), [])) > 1:
                    print(f"{f}:{n} DUP[{k}]: {p[0][:70]}"); break
            typ = "dare" if os.path.basename(f).startswith("d") else "truth"
            en = p[0]
            for name, rx in (("unsafe", B.UNSAFE), ("risky", B.DANGER), ("hedge", B.HEDGE)):
                m = rx.search(en)
                if m: print(f"{f}:{n} {name} '{m.group(0)}': {en[:70]}")
            if typ == "dare" and B.SOMEONE.search(en):
                print(f"{f}:{n} someone: {en[:70]}")
            deck = f.split("/")[1]
            if B.KISS.search(en) and deck not in ("friends_18", "couples_18"):
                print(f"{f}:{n} kiss outside 18+: {en[:70]}")
            if "{name}" in en and not all("{name}" in x for x in p[1:4]):
                print(f"{f}:{n} {{name}} missing in a translation: {en[:70]}")
            if "—" in line:
                print(f"{f}:{n} em dash")

if __name__ == "__main__":
    main(sys.argv[1:])
