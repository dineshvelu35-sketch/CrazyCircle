"""v1.6 hand-written cards: 250 truths + 250 dares for every deck, one folder per deck (more/<deck>/t*.txt and d*.txt).
Line: en | ta | te | hi | level. Ideas gathered from many truth-or-dare lists (Seventeen, Mental Floss, Science of
People, Best Life, AhaSlides, Bustle, Marriage.com, MomJunction, College Transitions, truthordarequiz.com and more);
every line is written fresh for CrazyCircle, nothing is copied."""
import glob
import os

HERE = os.path.dirname(__file__)

DECKS = ["classic", "kids", "family", "teens", "friends", "friends_funny", "friends_18", "best_friends", "college",
         "hostel", "couples_romantic", "couples_18", "party", "crazy", "office", "travel"]


def tables():
    """more/<deck>/t*.txt hold truths, d*.txt hold dares (written in chunks, read in name order)."""
    out = {}
    for d in DECKS:
        folder = os.path.join(HERE, d)
        if not os.path.isdir(folder):
            continue
        read = lambda pat: "\n".join(open(f, encoding="utf-8").read() for f in sorted(glob.glob(os.path.join(folder, pat))))
        out[d] = {"truth": read("t*.txt"), "dare": read("d*.txt")}
    return out
