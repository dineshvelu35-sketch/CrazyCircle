"""Usage: python3 fixlines.py  (reads FIX dict from fixes.txt: 'file:line => new line')"""
import sys
fixes = {}
for raw in open(sys.argv[1], encoding="utf-8").read().splitlines():
    if " => " in raw:
        loc, new = raw.split(" => ", 1)
        f, n = loc.rsplit(":", 1)
        fixes.setdefault(f, {})[int(n)] = new
for f, m in fixes.items():
    lines = open(f, encoding="utf-8").read().splitlines()
    for n, new in m.items():
        lines[n - 1] = new
    open(f, "w", encoding="utf-8").write("\n".join(lines) + "\n")
print("fixed", sum(len(m) for m in fixes.values()))
