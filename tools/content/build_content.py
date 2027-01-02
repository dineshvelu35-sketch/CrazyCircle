#!/usr/bin/env python3
"""Builds CrazyCircle's offline challenge files from the hand-written pools.

Writes app/src/main/assets/content/{meta.tsv,en.txt,ta.txt,te.txt,hi.txt} (one challenge per line,
same line number in every file) and docs/CONTENT_REPORT.md. Fails if a count is off, a line repeats
in any language, a placeholder is left over, or an unsafe word slips in.

meta.tsv columns: type (truth or dare), level (1-3), tag bitmask, flags (f = funny, r = rapid fire, h = hand-written
deck card, n = names another player with {name}), key

Tag letters (bit order KFTCHRLPXOVYZBMQ):
  K kids, F family, T teens, C college, H hostel, R friends, L couples 18+, P party, X crazy, O office,
  V travel, Y friends funny, Z friends 18+, B best friends, M couples romantic, Q classic.
Pool notation: * = every non-adult deck, A = every non-adult deck except Kids, L = couples (romantic),
W = couples 18+ only, Z = friends 18+ only. Adult cards (L or Z) never carry any other letter.
"""
import itertools, os, random, re, sys
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import p_truth as PT, p_dare as PD, p_daily as PY  # noqa: E402
import h1_classic_kids_family_teens as H1, h2_friends as H2, h3_college_hostel_couples as H3, h4_party_crazy_office_travel as H4, h5_more as H5  # noqa: E402,E501
import named_dares as ND
import p_bold as PB
import more as MORE6  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "content")
LANGS = ("en", "ta", "te", "hi")
BASE_TARGET = {"truth": 6450, "dare": 11200}   # v1.5 totals; v1.6 adds the more/ cards on top


def _more_count(typ):
    return sum(len([l for l in t.get(typ, "").strip().splitlines() if l.strip()]) for t in MORE6.tables().values())


TARGET = {t: BASE_TARGET[t] + _more_count(t) for t in BASE_TARGET}   # 17,650 in all. Funny acts and group games are dares now.

BITS = {c: 1 << i for i, c in enumerate("KFTCHRLPXOVYZBMQ")}
GEN = set("KFTCHRPXOVYBQ")
ADULT = GEN - {"K"}          # "A": everything except Kids (name kept from v1; it is not 18+)
EIGHTEEN = {"L", "Z"}
HAND_DECKS = {"classic": "Q", "kids": "K", "family": "F", "teens": "T", "friends": "R", "friends_funny": "Y",
              "friends_18": "Z", "best_friends": "B", "college": "C", "hostel": "H", "couples_romantic": "M",
              "couples_18": "L", "party": "P", "crazy": "X", "office": "O", "travel": "V"}


def tagset(s):
    s = s.strip()
    out = set()
    if "*" in s:
        out |= GEN
    if "A" in s:
        out |= ADULT
    for c in s:
        if c == "L":
            out.add("M")          # pool "L" = couples, romantic side (also shown in Couples 18+)
        elif c == "W":
            out.add("L")          # couples 18+ only
        elif c == "R":
            out |= {"R", "Y", "B"}
        elif c in BITS:
            out.add(c)
    return out


def parse(block, cols=4):
    rows = []
    for line in block.strip().splitlines():
        parts = [p.strip() for p in line.split(" | ")]
        if len(parts) < cols:
            raise SystemExit(f"bad line: {line}")
        texts = parts[:4]
        tags, flags, lvl = GEN, "", 1
        if len(parts) >= 5:
            t = parts[4].split(",")
            tags = tagset(t[0])
            flags = t[1] if len(t) > 1 else ""
        if len(parts) >= 6:
            lvl = int(parts[5])
        hio = parts[6] if len(parts) >= 7 else None
        rows.append({"t": texts, "tags": tags, "flags": flags, "lvl": lvl, "hio": hio,
                     "raw": parts[4].split(",")[0] if len(parts) >= 5 else "*"})
    return rows


def tfill(q, t):
    """Put a topic into a question. Hindi and Telugu take the oblique form before postpositions;
    quoted slots and {td} keep the plain form."""
    out = []
    for k in range(4):
        tpl, direct = q["t"][k], t["t"][k]
        obl = direct
        if k == 3 and t.get("hio"):
            obl = t["hio"]
        elif k == 2:
            obl = re.sub("లు$", "ల", direct)
        out.append(tpl.replace('"{t}"', '"' + direct + '"').replace("{td}", direct).replace("{t}", obl))
    return tuple(out)


TE_POST = re.compile(r"(?<=\S) (లాగా|లా|ని|కి|కు|తో)(?=[\s.,?!:]|$)")


def te_attach(s):
    """Telugu writes case markers joined to the word: రాజులా, "కొబ్బరికాయ"కి, కామెంటేటర్‌లాగా."""
    def j(m):
        prev = s[m.start() - 1]
        return ("\u200c" if prev == "\u0c4d" else "") + m.group(1)
    return TE_POST.sub(j, s).replace("వాళ్లులాగా", "వాళ్లలాగా").replace("వాళ్లులా", "వాళ్లలా")


def fill(tpl, **kw):
    return tuple(tpl[i].format(**{k: v[i] for k, v in kw.items()}) for i in range(4))


def mask(tags):
    m = 0
    for c in tags:
        m |= BITS[c]
    return m


class Item:
    __slots__ = ("type", "text", "tags", "lvl", "flags", "key", "special", "grp")

    def __init__(self, typ, text, tags, lvl, flags, key):
        self.type, self.text, self.tags, self.lvl, self.flags, self.key = typ, text, tags, lvl, flags, key
        self.special = tags != GEN and tags != ADULT  # narrower than "everyone": keep these first
        self.grp = None


ADULT_Q_SKIP = re.compile(r"cried|nobody was watching|in this group|younger self|as a child|parents")


def hand_rows():
    """Every hand-written line as (deck, type, parts), after the fixes in named_dares.py: dares name another
    player ({name}), confessions filed as dares become truths, actions filed as truths become dares."""
    rows = []
    tables = [(m.HAND, True) for m in (H1, H2, H3, H4)] + [(H5.MORE, True), (MORE6.tables(), False)]
    for table, fix in tables:   # the v1.6 more/ cards are written clean, so the old fixes never touch them
        for deck, d in table.items():
            for typ in ("truth", "dare"):
                for line in [l for l in d.get(typ, "").strip().splitlines() if l.strip()]:
                    parts = [p.strip() for p in line.split(" | ")]
                    if len(parts) not in (5, 6):
                        raise SystemExit(f"bad hand line: {line}")
                    en, t = parts[0], typ
                    if not fix:
                        rows.append((deck, t, parts))
                        continue
                    for old, new in list(ND.NAMED.items()) + list(ND.REWORD.items()):
                        if t == "dare" and en.startswith(old.rstrip(".")[:60]):
                            parts[:4] = [x.strip().replace("{p}", "{name}") for x in new.split(" | ")]
                            break
                    if parts[0] in ND.DIRECT:
                        parts[:4] = [x.strip() for x in ND.DIRECT[parts[0]].split(" | ")]
                    if t == "dare" and any(en.startswith(x.rstrip(".")) for x in ND.TO_TRUTH):
                        t = "truth"
                    if t == "truth" and en in ND.TO_DARE:
                        parts[:4] = [x.strip() for x in ND.TO_DARE[en].split(" | ")]
                        t = "dare"
                    rows.append((deck, t, parts))
    return rows


def hand(typ):
    """Hand-written cards of one type. A card belongs to its own deck, and to any extra decks named in an
    optional last column (+deck,+deck)."""
    out = []
    for deck, t, parts in hand_rows():
        if t != typ:
            continue
        decks = [deck] + ([x.strip().lstrip("+") for x in parts[5].split(",")] if len(parts) == 6 else [])
        tags = {HAND_DECKS[x] for x in decks}
        if tags & EIGHTEEN and not tags <= EIGHTEEN:
            raise SystemExit(f"18+ card shared with a non-18+ deck: {parts[0]}")
        funny = "friends_funny" in decks
        n = sum(1 for it in out if it.key.startswith(f"h.{deck}.{typ[0]}"))
        out.append(Item(typ, tuple(parts[:4]), tags, int(parts[4]), "fh" if funny else "h", f"h.{deck}.{typ[0]}{n}"))
    return out


# ---------------- Challenging (v1.4) ----------------
BOLD_GROUPS = {"btrait", "bconf", "bfix", "broast", "bact", "bhard"}
HI_K = {"m": "का", "mp": "के", "f": "की"}
HI_O = {"m": "के", "mp": "के", "f": "की"}


def parse_traits():
    out = []
    for line in PB.TRAITS.strip().splitlines():
        en, ta, te, hi, hio, g = [x.strip() for x in line.split(" | ")]
        out.append({"en": en, "ta": ta, "te": te, "hi": hi, "hio": hio, "k": HI_K[g], "o": HI_O[g]})
    return out


def trait_fill(tpl, x):
    return (tpl[0].replace("{x}", x["en"]),
            tpl[1].replace("{x}", x["ta"]),
            re.sub(r"\{x\} (?=గురించి|విషయంలో)", re.sub("లు$", "ల", x["te"]) + " ", tpl[2]).replace("{x}", x["te"]),
            tpl[3].replace("{xo}", x["hio"]).replace("{x}", x["hi"]).replace("{k}", x["k"]).replace("{o}", x["o"]))


def bold_fixed(block, typ, key):
    return [Item(typ, tuple(r["t"]), r["tags"], r["lvl"], "h", f"{key}{i}") for i, r in enumerate(parse(block))]


def bold_truths():
    g = defaultdict(list)
    traits = parse_traits()
    for qi, q in enumerate(PB.TRAIT_TRUTHS):
        for xi, x in enumerate(traits):
            g["btrait"].append(Item("truth", trait_fill(q, x), set(ADULT), 3, "", f"bt.{qi}.{xi}"))
    for qi, q in enumerate(PB.PARTNER_TRUTHS):
        for xi, x in enumerate(traits):
            g["btrait"].append(Item("truth", trait_fill(q, x), {"M"}, 3, "", f"bp.{qi}.{xi}"))
    for qi, q in enumerate(parse(PB.CONFESS)):
        for ti, t in enumerate(parse(PT.TOPICS)):
            if t["t"][0] not in PB.JUICY:
                continue
            couple = "M" in t["tags"] or "L" in t["tags"]
            if couple and "c" in q["flags"]:
                continue
            tags = q["tags"] & t["tags"]
            if tags:
                g["bconf"].append(Item("truth", tfill(q, t), tags, 3, "", f"bc.{qi}.{ti}"))
    g["bfix"] = (bold_fixed(PB.BOLD_TRUTHS, "truth", "bf.t") + bold_fixed(PB.KIDS_TRUTHS, "truth", "bf.kt") +
                 bold_fixed(PB.COUPLE_TRUTHS, "truth", "bf.ct") + bold_fixed(PB.FRIENDS18_TRUTHS, "truth", "bf.zt") +
                 bold_fixed(PB.COUPLE18_TRUTHS, "truth", "bf.wt") +
                 bold_fixed(PB.HUMOUR_TRUTHS, "truth", "bf.ht"))
    return g


def bold_dares():
    g = defaultdict(list)
    for xi, x in enumerate(parse_traits()):
        g["broast"].append(Item("dare", trait_fill(PB.ROAST_DARE, x), set(ADULT), 3, "f", f"br.{xi}"))
        g["broast"].append(Item("dare", trait_fill(PB.PARTNER_ROAST, x), {"M"}, 3, "f", f"bpr.{xi}"))
    for ci, c in enumerate(parse(PD.CATEGORIES)):
        g["bhard"].append(Item("dare", tuple(PB.HARD_GAME[k].replace("{c}", c["t"][k]) for k in range(4)), set(GEN), 3,
                               "", f"bh.{ci}"))
    acts = parse(PD.ACTIONS)
    for ti, tpl in enumerate(PB.ACT_T):
        for ai, a in enumerate(acts):
            if "t" not in a["flags"] or "as if" in a["t"][0] or (ti == 0 and "{name}" in a["t"][0]):
                continue
            tags = a["tags"] & tagset(tpl[4])
            if tags:
                g["bact"].append(Item("dare", tuple(tpl[i].replace("{a}", a["t"][i]) for i in range(4)), tags, 3, "f", f"ba.{ti}.{ai}"))
    g["bfix"] = (bold_fixed(PB.BOLD_DARES, "dare", "bf.d") + bold_fixed(PB.KIDS_DARES, "dare", "bf.kd") +
                 bold_fixed(PB.COUPLE_DARES, "dare", "bf.cd") + bold_fixed(PB.FRIENDS18_DARES, "dare", "bf.zd") +
                 bold_fixed(PB.COUPLE18_DARES, "dare", "bf.wd") +
                 bold_fixed(PB.HUMOUR_DARES, "dare", "bf.hd"))
    return g


# ---------------- truths ----------------
def truths():
    g = defaultdict(list)
    wr = parse(PT.WOULD_RATHER)
    for (i, a), (j, b) in itertools.combinations(enumerate(wr), 2):
        tags = a["tags"] & b["tags"]
        qa, qb = list(a["t"]), list(b["t"])
        qa[1], qb[1] = qa[1][:-2] + "தா", qb[1][:-2] + "தா"
        qa[2], qb[2] = qa[2][:-1] + "మా", qb[2][:-1] + "మా"
        g["wr"].append(Item("truth", fill(PT.WOULD_RATHER_T, a=qa, b=qb), tags,
                            max(a["lvl"], b["lvl"]), "fr", f"wr.{i}.{j}"))
    qs, topics = parse(PT.TOPIC_Q), parse(PT.TOPICS)
    for qi, q in enumerate(qs):
        for ti, t in enumerate(topics):
            person, couple = "p" in t["flags"], "M" in t["tags"] or t["tags"] & EIGHTEEN
            if person and "n" in q["flags"]:
                continue
            if couple and "c" in q["flags"]:
                continue
            if t["tags"] & EIGHTEEN:
                # 18+ topics only meet couple-friendly questions that read well with them
                if "L" not in q["raw"] or ADULT_Q_SKIP.search(q["t"][0]):
                    continue
                g["topic"].append(Item("truth", tfill(q, t), set(t["tags"]), max(q["lvl"], t["lvl"], 2), "",
                                       f"tq.{qi}.{ti}"))
                continue
            tags = q["tags"] & t["tags"]
            if not tags:
                continue
            g["topic"].append(Item("truth", tfill(q, t),
                                   tags, max(q["lvl"], t["lvl"]), "", f"tq.{qi}.{ti}"))
    for ti, t in enumerate(parse(PT.MOST_LIKELY)):
        g["likely"].append(Item("truth", fill(PT.MOST_LIKELY_T, t=t["t"]), t["tags"], 1, "f", f"ml.{ti}"))
    pools = {"FOODS": parse(PT.FOODS), "PLACES": parse(PT.PLACES), "POWERS": parse(PT.POWERS), "JOBS": parse(PT.JOBS)}
    for name, rows in pools.items():
        for k, tpl in enumerate(PT.PAIR_TEMPLATES[name]):
            for (i, a), (j, b) in itertools.combinations(enumerate(rows), 2):
                g["pick"].append(Item("truth", fill(tpl, a=a["t"], b=b["t"]), GEN, 1, "r", f"pk.{name[:2]}{k}.{i}.{j}"))
    for name in ("FOODS", "PLACES"):
        for i, x in enumerate(pools[name]):
            g["rate"].append(Item("truth", fill(PT.RATE_T, x=x["t"]), GEN, 1, "r", f"rt.{name[:2]}.{i}"))
    g["hand"] = hand("truth")
    g.update(bold_truths())
    # Would-you-rather and quick picks share the filler slot, so the bold Challenging cards fit in 6,450.
    g["easyfill"] = g.pop("wr") + g.pop("pick")
    return g, ["hand", "topic", "likely", "rate"] + sorted(BOLD_GROUPS & set(g)), "easyfill"


# ---------------- dares ----------------
def dares():
    g = defaultdict(list)
    acts, styles = parse(PD.ACTIONS), parse(PD.STYLES)
    for ai, a in enumerate(acts):
        for si, s in enumerate(styles):
            tags = a["tags"] & (s["tags"] | {"M"})
            g["like"].append(Item("dare", fill(PD.LIKE_T, a=a["t"], s=s["t"]), tags, max(a["lvl"], s["lvl"]), "f",
                                  f"lk.{ai}.{si}"))
    cons = parse(PD.CONSTRAINTS)
    for pi, p in enumerate(parse(PD.PHYSICAL)):
        for ci, c in enumerate(cons):
            if "m" in c["flags"]:
                g["phys"].append(Item("dare", fill(PD.WITH_T, p=p["t"], c=c["t"]), GEN, max(p["lvl"], c["lvl"]), "",
                                      f"ph.{pi}.{ci}"))
    for li, l in enumerate(parse(PD.LIMITS)):
        for ai, a in enumerate(acts):
            if "t" in a["flags"]:
                g["limit"].append(Item("dare", fill(PD.LIMIT_T, a=a["t"], l=l["t"]), a["tags"],
                                       max(a["lvl"], l["lvl"]), "", f"li.{li}.{ai}"))
    topics = parse(PT.TOPICS)
    for qi, q in enumerate(parse(PD.TOPIC_DARES)):
        for ti, t in enumerate(topics):
            tags = q["tags"] & t["tags"]
            if tags:
                g["tdare"].append(Item("dare", tfill(q, t), tags,
                                       max(q["lvl"], t["lvl"]), "", f"td.{qi}.{ti}"))
    g["hand"] = hand("dare")
    return g, ["hand", "phys", "limit", "tdare"], "like"


# ---------------- funny ----------------
def funnies():
    g = defaultdict(list)
    objs, styles = parse(PD.OBJECTS), parse(PD.STYLES)
    for oi, o in enumerate(objs):
        for si, s in enumerate(styles):
            g["sell"].append(Item("funny", fill(PD.SELL_T, o=o["t"], s=s["t"]), GEN, max(2, s["lvl"]), "f",
                                  f"se.{oi}.{si}"))
    for qi, q in enumerate(parse(PD.OBJECT_FUNNY)):
        for oi, o in enumerate(objs):
            g["obj"].append(Item("funny", tuple(q["t"][k].format(o=o["t"][k]) for k in range(4)), GEN, q["lvl"], "f",
                                 f"of.{qi}.{oi}"))
    imps = parse(PD.IMPRESSIONS)
    for qi, q in enumerate(parse(PD.IMPRESSION_FUNNY)):
        for ii, i in enumerate(imps):
            g["imp"].append(Item("funny", tuple(q["t"][k].format(i=i["t"][k]) for k in range(4)), GEN, q["lvl"], "f",
                                 f"if.{qi}.{ii}"))
    for qi, q in enumerate(parse(PD.TOPIC_FUNNY)):
        for ti, t in enumerate(parse(PT.TOPICS)):
            tags = q["tags"] & t["tags"]
            if tags:
                g["tfun"].append(Item("funny", tfill(q, t), tags,
                                      max(q["lvl"], t["lvl"]), "f", f"tf.{qi}.{ti}"))
    return g, ["obj", "imp", "tfun"], "sell"


# ---------------- mini-games ----------------
def minis():
    g = defaultdict(list)
    cats = parse(PD.CATEGORIES)
    for qi, q in enumerate(parse(PD.CAT_GAMES)):
        for ci, c in enumerate(cats):
            g["cat"].append(Item("mini", tuple(q["t"][k].format(c=c["t"][k]) for k in range(4)), GEN, q["lvl"], "",
                                 f"cg.{qi}.{ci}"))
    for ki, kk in enumerate(parse(PD.CONSTRAINTS)):
        if "s" not in kk["flags"]:
            continue
        for ci, c in enumerate(cats):
            g["catcon"].append(Item("mini", fill(PD.CAT_CONS_T, c=c["t"], k=kk["t"]), GEN, max(2, kk["lvl"]), "",
                                    f"cc.{ki}.{ci}"))
    for qi, q in enumerate(parse(PD.IMPRESSION_GAMES)):
        for ii, i in enumerate(parse(PD.IMPRESSIONS)):
            g["impg"].append(Item("mini", tuple(q["t"][k].format(i=i["t"][k]) for k in range(4)), GEN, q["lvl"], "f",
                                  f"ig.{qi}.{ii}"))
    for qi, q in enumerate(parse(PD.OBJECT_GAMES)):
        for oi, o in enumerate(parse(PD.OBJECTS)):
            g["objg"].append(Item("mini", tuple(q["t"][k].format(o=o["t"][k]) for k in range(4)), GEN, q["lvl"], "",
                                  f"og.{qi}.{oi}"))
    for qi, q in enumerate(parse(PD.STYLE_GAMES)):
        for si, s in enumerate(parse(PD.STYLES)):
            g["styg"].append(Item("mini", tuple(q["t"][k].format(s=s["t"][k]) for k in range(4)), GEN,
                                  max(q["lvl"], s["lvl"]), "f", f"sg.{qi}.{si}"))
    for qi, q in enumerate(parse(PD.TOPIC_GAMES)):
        for ti, t in enumerate(parse(PT.TOPICS)):
            tags = q["tags"] & t["tags"]
            if tags:
                g["topg"].append(Item("mini", tfill(q, t), tags,
                                      max(q["lvl"], t["lvl"]), "", f"tg.{qi}.{ti}"))
    return g, ["cat", "impg", "objg", "styg", "topg"], "catcon"


# ---------------- daily ----------------
def parse_people():
    out = []
    for line in PY.PEOPLE.strip().splitlines():
        en, ta, te, hi, flags = [p.strip() for p in line.split(" | ")]
        forms = [[x.strip() for x in s.split(" ; ")] for s in (ta, te, hi)]
        # form index: 0 dat, 1 soc, 2 abl, 3 ask
        out.append({"en": en, "f": forms, "flags": flags})
    return out


def person(p, form):
    return (p["en"], p["f"][0][form], p["f"][1][form], p["f"][2][form])


def dailies():
    g = defaultdict(list)
    people = parse_people()
    msgs = [[x.strip() for x in l.split(" | ")] for l in PY.MESSAGES.strip().splitlines()]
    for pi, p in enumerate(people):
        for mi, m in enumerate(msgs):
            if "g" in p["flags"] and m[4] == "i":
                continue
            g["send"].append(Item("daily", fill(PY.SEND_T, p=person(p, 0), m=tuple(m[:4])), GEN, 1, "", f"ds.{pi}.{mi}"))
    acts = parse(PY.ACTIVITIES)
    for pi, p in enumerate(people):
        if "n" not in p["flags"]:
            continue
        for ai, a in enumerate(acts):
            g["with"].append(Item("daily", fill(PY.WITH_PERSON_T, p=person(p, 1), a=a["t"]), GEN, 1, "", f"dw.{pi}.{ai}"))
    for pi, p in enumerate(people):
        if "g" in p["flags"]:
            continue
        for si, s in enumerate(parse(PY.SKILLS)):
            g["learn"].append(Item("daily", fill(PY.LEARN_T, p=person(p, 2), s=s["t"]), GEN, 1, "", f"dl.{pi}.{si}"))
    for pi, p in enumerate(people):
        for xi, x in enumerate(parse(PY.PHOTOS)):
            g["photo"].append(Item("daily", fill(PY.PHOTO_T, p=person(p, 0), x=x["t"]), GEN, 1, "", f"dp.{pi}.{xi}"))
    qs, topics = parse(PT.TOPIC_Q), parse(PT.TOPICS)
    for pi, p in enumerate(people):
        if "g" in p["flags"]:
            continue
        for qi, q in enumerate(qs):
            if "K" not in q["tags"] or "group" in q["t"][0] or "parents" in q["t"][0]:
                continue
            for ti, t in enumerate(topics):
                if "K" not in t["tags"] or ("p" in t["flags"] and "n" in q["flags"]):
                    continue
                qtext = tfill(q, t)
                g["ask"].append(Item("daily", fill(PY.ASK_T, p=person(p, 3), q=qtext), GEN, 1, "", f"da.{pi}.{qi}.{ti}"))
    return g, ["send", "with", "learn", "photo"], "ask"


# ---------------- selection + checks ----------------
UNSAFE = re.compile(r"\b(alcohol|beer|wine|drunk|vodka|cigarette|smoke weed|lick|naked|strip|sexy|sex|knife|"
                    r"blade|fire|lighter|slap|punch|hit someone|choke|stranger|prank call|(?<!WiFi )password|address|"
                    r"bully|fat|ugly|stupid|idiot|religion|caste|bed(room)?|undress|body shots?)\b", re.I)
KISS = re.compile(r"\bkiss", re.I)
# a dare must name the other player ({name}) instead of "someone", "the person on your left" and so on
SOMEONE = re.compile(r"(?<!like )\b(someone|somebody|the person (on|to) your (left|right)|the person opposite|"
                     r"the person next to you|a volunteer|whoever|someone here)\b", re.I)

# No hedging inside a card: the house rule at setup covers consent and skipping for every card.
HEDGE = re.compile(r"\b(if (you're|you are|they're|they are|both of you are|you're both|your partner is) "
                   r"(comfortable|okay|ok|fine|up for it)|if they (agree|say yes)|if you both agree|if you want( to)?|"
                   r"if possible|if it's (fine|okay) to share|only if|keep it (decent|sweet|clean)|nothing mean|"
                   r"you can skip|or do two dares instead|with their okay|you approve it first|they show you first|as long as|"
                   r"is okay with it|(you're|you are) both comfortable)\b", re.I)
# Nothing that can hurt: breath holding, spinning, eating odd things, heights, fire, water challenges.
DANGER = re.compile(r"\b(hold your breath|spin (around|yourself|in circles)|dizzy|raw (egg|onion|chilli)|chill?i|"
                    r"hot sauce|wasabi|drink\w* \w+ in one go|chug|ice cube|ice water|stand on (a|the) (chair|table|sofa)|(?<!pretend to )climb|"
                    r"jump (off|from)|handstand|headstand|cartwheel|blindfold(ed)? (and )?walk|swallow|candle|"
                    r"spoonful of (salt|sugar|chilli)|outside alone|run outside)\b", re.I)
# Dares where two people touch. The app tags these "Both say yes".
CONTACT = re.compile(r"\b(kiss(es)?|hug|back hug|hold(ing)? (hands|{name}'s hand|your partner's hand|your partner close)|"
                     r"lap|shoulder rub|rub {name}'s shoulders|shoulder massage|massage|tickl\w*|cheek to cheek|"
                     r"slow-dance|back to back|hands on shoulders|feed your partner|into {name}'s ear|into their ear|"
                     r"fingers through|palm|noses almost touching|piggyback|ear|jawline|knees touching|on your hand or arm|head on|"
                     r"partner's shoulder|wrist|forehead|spa treatment|feed you|on your face|(style|brush|braid)\w* (your|{name}'s|your partner's) hair)\b",
                     re.I)


def is_contact(it):
    if it.type != "dare":
        return False
    en = it.text[0].replace("flying kiss", "").replace("blow a kiss", "")
    return bool(CONTACT.search(en))


def pick(groups, fixed, filler, target, seed):
    rng = random.Random(seed)
    for name, its in groups.items():
        for it in its:
            it.grp = name
    chosen = [it for name in fixed for it in groups[name]]
    need = target - len(chosen)
    pool = groups[filler]
    if need > len(pool):
        raise SystemExit(f"{filler}: need {need}, only {len(pool)}")
    if need < 0:
        raise SystemExit(f"fixed groups already exceed target {target}: {len(chosen)}")
    special = [it for it in pool if it.special]
    rest = [it for it in pool if not it.special]
    rng.shuffle(special)
    rng.shuffle(rest)
    take = special[:need]
    take += rest[:need - len(take)]
    return chosen + take


def main():
    all_items, report = [], []
    for typ, seed in (("truth", 11), ("dare", 12)):
        if typ == "truth":
            groups, fixed, filler = truths()
        else:
            groups, fixed, _ = dares()
            fg, ffixed, _ = funnies()
            mg, mfixed, mfill = minis()
            groups.update(fg)
            groups.update(mg)
            fixed = fixed + ffixed + mfixed + [mfill]
            groups.update(bold_dares())
            fixed = [f for f in fixed if f != "catcon"] + sorted(BOLD_GROUPS & set(groups))
            groups["fill"] = groups.pop("like") + groups.pop("sell") + groups.pop("catcon")
            filler = "fill"
            for its in groups.values():
                for it in its:
                    it.type = "dare"
        # Hand-written lines win: a composed line that reads the same as one (in any language) is dropped.
        handtext = [set(it.text[k] for it in groups.get("hand", [])) for k in range(4)]
        for gname in list(groups):
            if gname != "hand":
                groups[gname] = [it for it in groups[gname] if not any(it.text[k] in handtext[k] for k in range(4))]
        items = pick(groups, fixed, filler, TARGET[typ], seed)
        # Challenging is only the bold stuff: hand-written cards and the v1.4 pools. Older template cards that
        # sat at level 3 (sell a torch, invent a festival) are Medium now. 18+ topic cards keep their level.
        for it in items:
            if it.lvl == 3 and it.grp != "hand" and it.grp not in BOLD_GROUPS and not it.tags & EIGHTEEN:
                it.lvl = 2
        avail = {k: len(v) for k, v in groups.items()}
        used = Counter(it.grp for it in items)
        report.append((typ, len(items), avail, used))
        all_items += items

    for it in all_items:
        en = it.text[0]
        it.text = (en[:1].upper() + en[1:], it.text[1], te_attach(it.text[2]), it.text[3])
    errors = []
    for li, lang in enumerate(LANGS):
        seen = {}
        for it in all_items:
            s = re.sub(r"\s+", " ", it.text[li]).strip()
            if s in seen:
                errors.append(f"duplicate {lang}: {s}")
            seen[s] = 1
            if "{" in s.replace("{name}", "") or "}" in s.replace("{name}", ""):
                errors.append(f"placeholder left {lang}: {s}")
            if "\u2014" in s:
                errors.append(f"em dash {lang}: {s}")
            if "\n" in s or "\t" in s:
                errors.append(f"newline/tab {lang}: {s}")
    keys = Counter(it.key for it in all_items)
    errors += [f"duplicate key {k}" for k, c in keys.items() if c > 1]
    for it in all_items:
        m = UNSAFE.search(it.text[0])
        if m:
            errors.append(f"unsafe word '{m.group(0)}': {it.text[0]}")
        if not it.tags:
            errors.append(f"no audience: {it.text[0]}")
        if KISS.search(it.text[0]) and not it.tags <= EIGHTEEN:
            errors.append(f"kiss outside 18+: {it.text[0]}")
        if it.tags & EIGHTEEN and not it.tags <= EIGHTEEN:
            errors.append(f"18+ card leaks into other decks {sorted(it.tags)}: {it.text[0]}")
        m = HEDGE.search(it.text[0])
        if m:
            errors.append(f"hedging '{m.group(0)}': {it.text[0]}")
        m = DANGER.search(it.text[0])
        if m:
            errors.append(f"risky task '{m.group(0)}': {it.text[0]}")
        if it.type == "dare" and SOMEONE.search(it.text[0]):
            errors.append(f"dare names nobody in particular: {it.text[0]}")
        if "{name}" in it.text[0] and not all("{name}" in x for x in it.text):
            errors.append(f"{{name}} missing in a translation: {it.text[0]}")
    for typ, n, *_ in report:
        if n != TARGET[typ]:
            errors.append(f"{typ}: {n} != {TARGET[typ]}")
    if errors:
        print("\n".join(errors[:60]))
        raise SystemExit(f"{len(errors)} problems")

    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "meta.tsv"), "w", encoding="utf-8") as f:
        for it in all_items:
            flags = it.flags + ("n" if "{name}" in it.text[0] else "")   # n = names another player
            flags += "c" if is_contact(it) else ""                         # c = touching, both say yes first
            f.write(f"{it.type}\t{it.lvl}\t{mask(it.tags)}\t{flags or '-'}\t{it.key}\n")
    for li, lang in enumerate(LANGS):
        with open(os.path.join(OUT, f"{lang}.txt"), "w", encoding="utf-8") as f:
            for it in all_items:
                f.write(re.sub(r"\s+", " ", it.text[li]).strip() + "\n")

    # report
    lines = ["# CrazyCircle content report", "",
             "Generated by `tools/content/build_content.py`. Every line exists in English, Tamil, Telugu and Hindi.",
             "No line repeats in any language (checked on every build).", "",
             "| Type | Count | Easy | Medium | Challenging | Kids-safe | 18+ only |", "|---|---|---|---|---|---|---|"]
    for typ, n, avail, used in report:
        its = [i for i in all_items if i.type == typ]
        lv = Counter(i.lvl for i in its)
        lines.append(f"| {typ} | {n} | {lv[1]} | {lv[2]} | {lv[3]} | {sum('K' in i.tags for i in its)} | "
                     f"{sum(bool(i.tags & EIGHTEEN) for i in its)} |")
    lines += ["", f"**Total: {len(all_items)}**", "", "## Mode coverage (items each mode can draw from)", "",
              "| Mode tag | Truths | Dares | Funny | Mini-games |", "|---|---|---|---|---|"]
    decks = [("Classic", "Q"), ("Kids", "K"), ("Family", "F"), ("Teens", "T"), ("Friends", "R"),
             ("Friends Funny", "Y"), ("Friends 18+", "ZR"), ("Best Friends", "B"), ("College", "C"),
             ("Hostel", "H"), ("Couples Romantic", "M"), ("Couples 18+", "LM"), ("Party", "P"), ("Crazy", "X"),
             ("Office", "O"), ("Travel", "V")]
    lines[-2:] = ["| Deck | Hand-written truths | Hand-written dares | Truths E/M/C | Dares E/M/C |", "|---|---|---|---|---|"]
    for name, cs in decks:
        own = cs[0]
        hw = [sum(1 for i in all_items if i.type == t and i.grp == "hand" and own in i.tags) for t in ("truth", "dare")]
        row = ["/".join(str(sum(1 for i in all_items if i.type == t and set(cs) & i.tags and i.lvl == lv)) for lv in (1, 2, 3))
               for t in ("truth", "dare")]
        lines.append(f"| {name} | {hw[0]} | {hw[1]} | " + " | ".join(row) + " |")
    lines += ["", "## How each type is built", ""]
    for typ, n, avail, used in report:
        lines.append(f"- **{typ}**: " + ", ".join(f"{k} {used.get(k, 0)} of {avail[k]}" for k in sorted(avail)))
    lines += ["", "Every deck has at least 20 truths and 20 dares written by hand for it (the `hand` group), spread over",
              "the three levels; the app serves those first. A hand-written card can sit in two decks when it fits both.",
              "Each card has exactly one level, so Easy, Medium and Challenging never share a card. The rest are built",
              "from hand-written pools with templates that carry the right grammatical case for each language.",
              "18+ cards carry only 18+ letters, so no other deck can draw them."]
    os.makedirs(os.path.join(ROOT, "docs"), exist_ok=True)
    with open(os.path.join(ROOT, "docs", "CONTENT_REPORT.md"), "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
