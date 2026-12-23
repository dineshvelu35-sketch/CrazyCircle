#!/usr/bin/env python3
"""Walks the installed debug build through every feature on an emulator (offline) using adb + uiautomator.

Each step prints PASS/FAIL with the texts it saw, saves a screenshot to $OUT, and the run ends with a
logcat crash scan. Exit code 1 if any step failed. Based on WordNest's tour."""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

PKG = "com.crazycircle.truthordare"
OUT = os.environ.get("OUT", "screenshots")
os.makedirs(OUT, exist_ok=True)
results = []
W, H = 1080, 2400


def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True).stdout.decode("utf-8", errors="replace")


def screen_size():
    global W, H
    m = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
    if m:
        W, H = int(m.group(1)), int(m.group(2))


def dump():
    for _ in range(4):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("exec-out", "cat", "/sdcard/ui.xml")
        if "<hierarchy" in xml:
            break
        time.sleep(1)
    nodes = []
    try:
        for n in ET.fromstring(xml).iter("node"):
            for t in (n.get("text") or "", n.get("content-desc") or ""):
                m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds") or "")
                if t and m:
                    x1, y1, x2, y2 = map(int, m.groups())
                    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
                    if 0 < cy < H and 0 < cx < W and y2 > y1:
                        nodes.append((t, cx, cy))
    except ET.ParseError:
        pass
    # the emulator's own launcher sometimes stalls; tap Wait
    for t, x, y in nodes:
        if t == "Wait":
            adb("shell", "input", "tap", str(x), str(y))
            time.sleep(2)
            return dump()
    return nodes


def texts():
    return [t for t, _, _ in dump()]


def shot(name):
    with open(f"{OUT}/{name}.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def swipe_up():
    adb("shell", "input", "swipe", str(W // 2), str(int(H * 0.72)), str(W // 2), str(int(H * 0.30)), "350")
    time.sleep(0.8)


def swipe_down():
    # starts low on the screen so it never lands on the bottle or the wheel (a drag there spins them)
    adb("shell", "input", "swipe", str(W // 2), str(int(H * 0.70)), str(W // 2), str(int(H * 0.92)), "300")
    time.sleep(0.7)


def tap(label, scroll=5, exact=False, wait=1.4):
    for i in range(scroll + 1):
        for t, x, y in dump():
            if (t == label) if exact else (label.lower() in t.lower()):
                adb("shell", "input", "tap", str(x), str(y))
                time.sleep(wait)
                return True
        if i < scroll:
            swipe_up()
    return False


def top():
    for _ in range(7):
        swipe_down()


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.2)


def step(name, ok, detail=""):
    results.append(ok)
    print(f"{'PASS' if ok else 'FAIL'}  {name}  {detail}", flush=True)


def expect(name, needles, shot_name=None, scroll=0):
    seen = []
    for i in range(scroll + 1):
        seen = texts()
        if all(any(n.lower() in t.lower() for t in seen) for n in needles):
            break
        if i < scroll:
            swipe_up()
    ok = all(any(n.lower() in t.lower() for t in seen) for n in needles)
    if shot_name:
        shot(shot_name)
    step(name, ok, f"expected={needles} visible={seen[:22]}")
    return ok


def pixel_luma(png_path, x, y):
    try:
        from PIL import Image
        im = Image.open(png_path).convert("RGB")
        r, g, b = im.getpixel((x, y))
        return 0.299 * r + 0.587 * g + 0.114 * b
    except Exception as e:
        print("pixel check skipped:", e)
        return None


def launch():
    adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
    time.sleep(5)


def leave_share():
    """The system share sheet lives in our task, so relaunching alone can bring it back. Back out until it is gone."""
    for _ in range(4):
        back()
        seen = " ".join(texts()).lower()
        if "sharing" not in seen and "share with" not in seen and "nearby share" not in seen:
            break
    launch()


def home():
    tap("Home", scroll=0, exact=True)
    top()


def spin(name=None):
    """Group turns start with the bottle. Spins it if it is waiting and returns who it landed on."""
    top()
    if not any(t.startswith("Who's next?") for t in texts()):
        return None
    tap("Spin", scroll=3, exact=True, wait=6.5)
    top()
    who = next((x.split(",")[0] for x in texts() if x.endswith("your turn")), "?")
    if name:
        shot(name)
    return who


def started_activity(since_marker):
    log = adb("logcat", "-d", "-s", "ActivityTaskManager:I")
    tail = log.split(since_marker)[-1] if since_marker and since_marker in log else log
    return [l for l in tail.splitlines() if "START u0" in l]


def main():
    screen_size()
    adb("logcat", "-c")
    adb("shell", "am", "force-stop", PKG)
    launch()

    # ---- home (light theme by default on the emulator) ----
    expect("home opens", ["CrazyCircle", "Quick play", "Pick a game mode"], "01_home_light")
    step("no points on home", not any("points" in t.lower() for t in texts()))
    top()
    home_all = set()
    for _ in range(3):
        home_all |= set(texts())
        swipe_up()
    step("no today's challenge, daily surprise or reminder on home",
         not any(("urprise" in t) or ("eminder" in t) or ("Today's challenge" in t) for t in home_all))
    top()

    # ---- quick play: the bottle picks first, then truth, favourite, timer, complete ----
    tap("Quick play", scroll=0)
    expect("group turn starts with the bottle", ["Who's next? Spin the bottle", "Spin"], "02a_bottle_first")
    who = spin("02b_bottle_landed")
    step("bottle lands on a player", who not in (None, "?"), f"who={who}")
    expect("game table after spin", ["your turn", "Truth", "Dare"], "02_game")
    seen = texts()
    step("only Truth or Dare after the spin (no mystery, rapid fire or game tools)",
         not any(t in seen for t in ("Mystery", "Rapid Fire", "Game tools", "Spin the wheel", "Mystery box")), f"visible={seen}")
    tap("Truth", scroll=0, exact=True)
    expect("truth card shown", ["Completed", "Skip", "TRUTH"], "03_truth")
    tap("Save to favourites", scroll=2)
    tap("Start timer", scroll=2, wait=3.5)
    expect("timer runs", ["Stop"])
    tap("Stop", scroll=0, exact=True)
    tap("Completed", scroll=2, exact=True)
    top()
    expect("next turn needs the bottle again", ["Who's next? Spin the bottle"])
    nxt = spin()
    step("bottle never picks the same player twice in a row", nxt not in (None, "?", who), f"{who} -> {nxt}")

    # turn 2: the other player takes a dare
    tap("Dare", scroll=0, exact=True)
    expect("dare card", ["Completed"], "04_dare", scroll=1)
    tap("Skip", scroll=2, exact=True)
    spin()

    # turn 3: first player, second truth in a row (and the share sheet)
    tap("Truth", scroll=0, exact=True)
    if tap("Share", scroll=2, exact=True):
        tap("Share as picture", scroll=0)
        time.sleep(2)
        shot("06_share_sheet")
        leave_share()
    expect("back in game after sharing", ["Completed"], scroll=2)
    tap("Completed", scroll=2, exact=True)
    spin()

    # turn 4: the other player
    tap("Truth", scroll=0, exact=True)
    tap("Completed", scroll=2, exact=True)
    third = spin("07a_third_turn")

    # turn 5: first player picked Truth twice, so only Dare is allowed now
    top()
    seen = texts()
    step("third pick is forced after two truths in a row",
         any("picked Truth twice in a row" in t for t in seen), f"who={third} visible={seen[:12]}")
    shot("07b_forced_dare")
    tap("Truth", scroll=0, exact=True, wait=1.0)
    step("Truth is blocked this turn", not any(t == "Completed" for t in texts()))
    tap("Dare", scroll=0, exact=True)
    expect("Dare still works", ["Completed"], "07c_forced_dare_card", scroll=1)
    tap("Completed", scroll=2, exact=True)
    spin()

    # ---- save and resume ----
    tap("Play", scroll=0, exact=True)
    spin()
    tap("Dare", scroll=0, exact=True, wait=2.5)
    adb("shell", "am", "force-stop", PKG)
    launch()
    expect("resume card after restart", ["Resume your game"], "14_resume", scroll=2)
    tap("Resume your game", scroll=2)
    expect("resumed with the same card", ["Completed", "DARE"], scroll=2)
    tap("Completed", scroll=2, exact=True)
    top()

    # ---- leaving a game: save and exit keeps it in Saved games ----
    def leave_and_save():
        top()
        tap("End game", scroll=0)
        tap("Save and exit", scroll=1)

    leave_and_save()
    shot("15_modes")
    seen_all = set()
    for _ in range(8):
        seen_all |= set(texts())
        swipe_up()
    shot("15b_modes")
    decks = ["Classic", "Kids", "Family", "Teens", "Friends", "Friends Funny", "Friends 18+", "Best Friends", "College",
             "Hostel", "Couples Romantic", "Couples 18+", "Party", "Crazy", "Office", "Travel"]
    missing = [d for d in decks if d not in seen_all]
    step("all 16 decks listed, plus Saved games", not missing and "Saved games" in seen_all, f"missing={missing}")
    top()

    # ---- decks: kids, couples 18+ (age gate + consent note), friends 18+, couples romantic, custom ----
    tap("Kids", scroll=2, exact=True)
    expect("setup screen with the house rule", ["Who's playing?", "Turn order", "House rule", "Start game"], "16_setup", scroll=3)
    tap("Challenging", scroll=3, exact=True)
    tap("Start game", scroll=3)
    spin()
    tap("Truth", scroll=1, exact=True)
    expect("kids game card", ["Completed"], scroll=2)
    leave_and_save()
    tap("Couples 18+", scroll=5, exact=True)
    expect("age check", ["Adults only", "never explicit"], "17_age")
    tap("Yes, I'm 18+", scroll=0)
    expect("couples 18+ setup", ["Couples 18+", "Start game"], "17b_couples18_setup", scroll=4)
    tap("Start game", scroll=4)
    spin()
    tap("Dare", scroll=1, exact=True)
    expect("couples 18+ card", ["Completed"], "18_couples", scroll=2)
    leave_and_save()
    tap("Friends 18+", scroll=5, exact=True)
    expect("friends 18+ opens without asking again", ["Friends 18+", "Start game"], scroll=4)
    tap("Challenging", scroll=3, exact=True)
    tap("Start game", scroll=4)
    spin()
    tap("Dare", scroll=1, exact=True)
    expect("friends 18+ challenging dare", ["Completed", "Skip"], "18b_friends18", scroll=2)
    hedges = ("if they agree", "if they say yes", "if you're comfortable", "if they're okay", "if it's fine to share")
    seen = " ".join(texts()).lower()
    step("challenging dare speaks plainly", not any(h in seen for h in hedges), seen[:160])
    leave_and_save()
    tap("Couples Romantic", scroll=5, exact=True)
    tap("Start game", scroll=4)
    spin()
    tap("Truth", scroll=1, exact=True)
    expect("couples romantic card", ["Completed"], "18c_romantic", scroll=2)
    leave_and_save()
    tap("Best Friends", scroll=5, exact=True)
    tap("Start game", scroll=4)
    spin()
    tap("Dare", scroll=1, exact=True)
    expect("best friends card", ["Completed"], "18d_bestfriends", scroll=2)
    leave_and_save()
    tap("Custom", scroll=6, exact=True)
    tap("Start game", scroll=4)
    spin()
    tap("Truth", scroll=1, exact=True, wait=0.2)
    expect("custom mode asks for challenges first", ["Add a few of your own"])
    leave_and_save()

    # ---- group play: 3 players, the bottle picks fairly, no scores or winner ----
    tap("Party", scroll=6, exact=True)
    tap("Group (2-30)", scroll=1)
    tap("Add player", scroll=4)
    tap("Player 3", scroll=2)
    adb("shell", "input", "text", "Amma")
    back()
    found = tap("Spin the wheel", scroll=4, exact=True)
    seen = texts()
    step("turn order offers the bottle and the wheel, not round the circle",
         found and "Spin the bottle" in seen and not any("ound the circle" in t for t in seen), f"seen={seen[:20]}")
    tap("Start game", scroll=4)
    expect("wheel game starts with the wheel", ["Who's next? Spin the wheel", "Amma"], "32_group_game")
    seen = texts()
    step("the wheel is drawn", "wheel" in seen, f"seen={seen[:12]}")
    order = []
    named_ok = True
    for t in range(9):
        who = spin("32b_spin" if t == 0 else None) or "?"
        order.append(who)
        kind = "Truth" if (t // 3) % 2 == 0 else "Dare"   # alternate so nobody gets forced
        tap(kind, scroll=1, exact=True)
        card = texts()
        if kind == "Dare" and any("{name}" in x or "someone" in x.lower() for x in card):
            named_ok = False
            step("dare text names a player", False, f"card={card}")
        if t == 3:
            shot("33_wheel_dare")
            label = "DARE" if kind == "Dare" else "TRUTH"
            expect(f"{kind} button deals a {label} card", [label, "Completed"], scroll=2)
        tap("Completed", scroll=3, exact=True)
    rounds = [order[i:i + 3] for i in range(0, 9, 3)]
    no_repeat = all(a != b for a, b in zip(order, order[1:]))
    once_each = all(len(set(r)) == 3 and "?" not in r for r in rounds)
    step("fair bottle: nobody twice in a row, everyone once per round", no_repeat and once_each, f"order={order}")
    top()
    seen = texts()
    scorey = re.compile(r"\b(\d+ ?pts|\d+ points|wins!?|winner|score(board)?)\b", re.I)
    step("no scores, points or winner anywhere", not any(scorey.search(t) for t in seen), f"visible={seen[:10]}")
    expect("game keeps going after 3 rounds", ["Round 4", "Who's next? Spin the wheel"])
    tap("Players", scroll=0, exact=True)
    expect("players screen", ["Players", "3 at the table", "Amma", "Player 1"], "34_players")
    tap("Edit name Amma", scroll=2)
    tap("Amma", scroll=0, exact=True, wait=0.8)
    adb("shell", "input", "keyevent", "123")  # cursor to the end
    for _ in range(8):
        adb("shell", "input", "keyevent", "67")
    adb("shell", "input", "text", "Ammu")
    tap("Save", scroll=0, exact=True)
    tap("Remove player Player 2", scroll=2)
    tap("Name", scroll=3, exact=True)
    adb("shell", "input", "text", "Ravi")
    back()
    tap("Add player", scroll=3, exact=True)
    expect("edited players", ["Ammu", "Ravi"], "35_players_edited", scroll=2)
    ok = not any(t == "Player 2" for t in texts())
    step("removed player is gone", ok)
    tap("Back to the game", scroll=4)
    leave_and_save()
    tap("Party, 3 players", scroll=2)
    expect("resumed saved group game", ["Ammu"], "36_resumed_group")
    top()
    tap("End game", scroll=0)
    tap("End without saving", scroll=1)
    expect("ending goes home", ["Quick play"])
    tap("Play", scroll=0, exact=True)
    step("ended game is not saved", not any("Party, 3 players" in t for t in texts()))

    # ---- solo: no bottle, no score ----
    top()
    tap("Classic", scroll=3, exact=True)
    tap("Just me", scroll=1)
    tap("Your name", scroll=1)
    adb("shell", "input", "text", "Dinesh")
    back()
    tap("Start game", scroll=4)
    expect("solo game skips the bottle", ["Dinesh, your turn"], "37_solo")
    for _ in range(2):
        tap("Dare", scroll=1, exact=True)
        tap("Completed", scroll=3, exact=True)
        top()
    tap("End game", scroll=0)
    tap("End without saving", scroll=1)
    expect("solo ends without a score screen", ["Quick play"], "38_solo_end")

    # ---- settings: my challenges ----
    tap("Settings", scroll=0, exact=True)
    tap("My challenges", scroll=3)
    tap("Type your truth or dare", scroll=1)
    adb("shell", "input", "text", "Sing%slike%sa%scrow")
    back()  # close keyboard
    tap("Add a challenge", scroll=1)
    expect("custom challenge saved", ["Sing like a crow"], "19_custom")
    back()
    tap("Play", scroll=0, exact=True)
    tap("Custom, 2 players", scroll=3)
    spin()
    tap("Truth", scroll=1, exact=True)
    expect("custom card plays", ["Sing like a crow"], scroll=1)
    tap("Completed", scroll=2, exact=True)

    # ---- rewards ----
    tap("Rewards", scroll=0, exact=True)
    expect("rewards", ["badges", "Current streak", "Achievements", "First card"], "20_rewards", scroll=2)
    step("no points on rewards", not any("points" in t.lower() for t in texts()))
    tap("Favourites", scroll=2, exact=True)
    expect("favourite listed", ["Play this card"], scroll=2)
    tap("History", scroll=2, exact=True)
    expect("history listed", ["Done", "Skipped"], "21_history", scroll=2)

    home()

    # ---- settings toggles ----
    tap("Settings", scroll=0, exact=True)
    tap("Sound", scroll=2, exact=True)
    tap("Vibration", scroll=2, exact=True)
    shot("23_settings")
    all_settings = set()
    for _ in range(4):
        all_settings |= set(texts())
        swipe_up()
    step("no reminder or starting level in settings",
         not any(("eminder" in t) or ("level" in t.lower()) for t in all_settings), f"seen={sorted(all_settings)[:30]}")
    top()

    # ---- theme: dark, then back to light (pixel check proves no inversion) ----
    tap("Theme", scroll=1, exact=True)
    tap("Midnight Charm (dark)", scroll=0)
    home()
    shot("24_home_dark")
    luma = pixel_luma(f"{OUT}/24_home_dark.png", 20, H // 2)
    step("dark theme paints dark background", luma is not None and luma < 60, f"luma={luma}")
    tap("Settings", scroll=0, exact=True)
    tap("Theme", scroll=1, exact=True)
    tap("Sunshine Pop (light)", scroll=0)
    home()
    shot("25_home_light_again")
    luma = pixel_luma(f"{OUT}/25_home_light_again.png", 20, H // 2)
    step("light theme paints light background", luma is not None and luma > 200, f"luma={luma}")
    tap("Switch theme", scroll=0)
    time.sleep(1)
    shot("26_toggle_dark")
    luma = pixel_luma(f"{OUT}/26_toggle_dark.png", 20, H // 2)
    step("header toggle switches to dark", luma is not None and luma < 60, f"luma={luma}")
    tap("Switch theme", scroll=0)

    # ---- theme inversion: phone in dark mode with "force dark" on, app set to light must stay light ----
    adb("shell", "cmd", "uimode", "night", "yes")
    adb("shell", "setprop", "debug.hwui.force_dark", "true")
    adb("shell", "am", "force-stop", PKG)
    launch()
    home()
    shot("26b_force_dark_light_app")
    luma = pixel_luma(f"{OUT}/26b_force_dark_light_app.png", 20, H // 2)
    step("light theme is not inverted when the phone forces dark mode", luma is not None and luma > 200, f"luma={luma}")
    tap("Settings", scroll=0, exact=True)
    tap("Theme", scroll=1, exact=True)
    tap("Same as phone", scroll=0)
    home()
    shot("26c_force_dark_follow_phone")
    luma = pixel_luma(f"{OUT}/26c_force_dark_follow_phone.png", 20, H // 2)
    step("following a dark phone shows Midnight Charm, not an inverted light theme", luma is not None and luma < 60, f"luma={luma}")
    adb("shell", "setprop", "debug.hwui.force_dark", "false")
    adb("shell", "cmd", "uimode", "night", "no")
    adb("shell", "am", "force-stop", PKG)
    launch()
    tap("Settings", scroll=0, exact=True)
    tap("Theme", scroll=1, exact=True)
    tap("Sunshine Pop (light)", scroll=0)
    home()

    # ---- languages ----
    for lang, home_word, name in (("தமிழ்", "முகப்பு", "27_tamil"), ("తెలుగు", "హోమ్", "28_telugu"), ("हिन्दी", "होम", "29_hindi")):
        tap("Settings", scroll=0) or tap("அமைப்புகள்", scroll=0) or tap("సెట్టింగ్స్", scroll=0) or tap("सेटिंग्स", scroll=0)
        top()
        for label in ("Language", "மொழி", "భాష", "भाषा"):
            if tap(label, scroll=0, exact=True):
                break
        tap(lang, scroll=0, exact=True, wait=4)
        for h in ("Home", "முகப்பு", "హోమ్", "होम"):
            if tap(h, scroll=0, exact=True):
                break
        top()
        expect(f"{lang} UI", [home_word], name)
        swipe_up(); swipe_up()
        shot(name + "_daily")
    for s in ("सेटिंग्स",):
        tap(s, scroll=0)
    top()
    tap("भाषा", scroll=0, exact=True)
    tap("English", scroll=0, exact=True, wait=4)
    tap("Home", scroll=0, exact=True)
    expect("back to English", ["Quick play"])

    # ---- refer and explore open something and come back ----
    tap("Settings", scroll=0, exact=True)
    adb("logcat", "-c")
    tap("Refer a friend", scroll=4)
    time.sleep(2)
    shot("30_refer")
    starts = started_activity("")
    step("refer opens the share sheet", any("SEND" in l or "CHOOSER" in l or "Resolver" in l or "Chooser" in l for l in starts),
         "; ".join(starts[-3:]))
    back()
    launch()
    adb("logcat", "-c")
    tap("Explore more apps", scroll=4)
    time.sleep(2)
    shot("31_explore")
    starts = started_activity("")
    store_hit = any(("market:" in l) or ("play.google.com" in l) or ("VIEW" in l) for l in starts)
    toast = any("store" in t.lower() for t in texts())
    step("explore opens our Play developer page (or says no store)", store_hit or toast, "; ".join(starts[-3:]))
    back()
    launch()
    expect("app still alive after leaving", ["Settings"])

    # ---- back button walks home ----
    tap("Rewards", scroll=0, exact=True)
    back()
    expect("back goes home", ["Quick play"], scroll=0)

    # ---- crash scan ----
    log = adb("logcat", "-d")
    # only crashes inside our own process count (uiautomator itself sometimes crashes mid-dump)
    lines = log.splitlines()
    crashes = [lines[i] for i, l in enumerate(lines) if "FATAL EXCEPTION" in l
               and any(f"Process: {PKG}" in x for x in lines[i + 1:i + 4])]
    anr = [l for l in log.splitlines() if "ANR in " + PKG in l]
    step("no crashes in logcat", not crashes and not anr, "; ".join((crashes + anr)[:5]))
    if crashes:
        idx = log.find("FATAL EXCEPTION")
        print(log[idx: idx + 4000])

    passed = sum(results)
    print(f"\nTOUR RESULT: {passed}/{len(results)} steps passed")
    sys.exit(0 if all(results) else 1)


if __name__ == "__main__":
    main()
