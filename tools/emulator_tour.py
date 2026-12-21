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
    adb("shell", "input", "swipe", str(W // 2), str(int(H * 0.30)), str(W // 2), str(int(H * 0.75)), "350")
    time.sleep(0.8)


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
    for _ in range(4):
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


def home():
    tap("Home", scroll=0, exact=True)
    top()


def main():
    screen_size()
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    adb("logcat", "-c")
    adb("shell", "am", "force-stop", PKG)
    launch()

    # ---- home (light theme by default on the emulator) ----
    expect("home opens", ["CrazyCircle", "Quick play", "Pick a game mode"], "01_home_light")
    expect("today's challenge on home", ["Today's challenge"], scroll=3)
    top()

    # ---- quick play: truth, favourite, timer, complete ----
    tap("Quick play", scroll=0)
    expect("game table", ["Truth", "Dare", "Mystery", "Rapid Fire"], "02_game")
    tap("Truth", scroll=0, exact=True)
    expect("truth card shown", ["Completed", "Skip", "TRUTH"], "03_truth")
    tap("Save to favourites", scroll=2)
    tap("Start timer", scroll=2, wait=3.5)
    expect("timer runs", ["Stop"])
    tap("Stop", scroll=0, exact=True)
    tap("Completed", scroll=2, exact=True)
    top()
    expect("turn passes after complete", ["your turn", "Pick your next challenge"])

    tap("Dare", scroll=0, exact=True)
    expect("dare card", ["Completed", "DARE"], "04_dare", scroll=1)
    tap("Skip", scroll=2, exact=True)
    top()

    tap("Mystery", scroll=0, exact=True)
    expect("mystery card hidden", ["Tap to reveal"], "05_mystery_hidden", scroll=1)
    tap("Tap to reveal", scroll=1)
    expect("mystery revealed", ["Completed"], scroll=1)
    tap("Completed", scroll=2, exact=True)
    top()

    # ---- share sheet opens and comes back ----
    tap("Truth", scroll=0, exact=True)
    if tap("Share", scroll=2, exact=True):
        tap("Share as picture", scroll=0)
        time.sleep(2)
        shot("06_share_sheet")
        back()
        launch()
    expect("back in game after sharing", ["Completed"], scroll=2)
    tap("Completed", scroll=2, exact=True)
    top()

    # ---- rapid fire ----
    tap("Rapid Fire", scroll=0, exact=True)
    tap("Start round", scroll=1)
    for _ in range(3):
        tap("Next", scroll=0, exact=True, wait=0.6)
    expect("rapid fire counting", ["3 answered"], "07_rapid")
    back()

    # ---- tools ----
    def tool(label, action, wait, expect_texts, name):
        top()
        ok = tap(label, scroll=4)
        if not ok:
            step(f"open {label}", False)
            return
        if action:
            tap(action, scroll=2, exact=True, wait=wait)
        expect(f"{label} works", expect_texts, name, scroll=3)

    tool("Spin the wheel", "Spin", 5.5, ["Completed"], "08_wheel")
    tap("Completed", scroll=2, exact=True)
    back()
    tool("Spin the bottle", "Spin", 6.5, ["The bottle picked"], "09_bottle")
    tap("Truth", scroll=2, exact=True)
    expect("bottle gives a card", ["Completed"], scroll=3)
    tap("Completed", scroll=3, exact=True)
    back()
    tool("Mystery box", "mystery box", 4.0, ["Completed"], "10_box")
    tap("Completed", scroll=3, exact=True)
    back()
    tool("Wild cards", "Draw a card", 1.5, ["Completed", "WILD CARD"], "11_wild")
    tap("Completed", scroll=3, exact=True)
    back()
    tool("Mini-games", "Draw a card", 1.5, ["Completed", "MINI-GAME"], "12_mini")
    tap("Completed", scroll=3, exact=True)
    back()
    tool("Surprise me", None, 1.0, ["your turn"], "13_surprise")
    back()

    # ---- save and resume ----
    tap("Play", scroll=0, exact=True)
    top()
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
    expect("mode picker with saved games", ["Saved games", "Classic", "Kids", "Hostel", "Office", "Travel"], "15_modes")

    # ---- modes: kids, couples (age gate), custom ----
    tap("Kids", scroll=2, exact=True)
    expect("setup screen", ["Who's playing?", "Turn order", "Start game"], "16_setup", scroll=3)
    tap("Challenging", scroll=3, exact=True)
    tap("Start game", scroll=3)
    tap("Truth", scroll=1, exact=True)
    expect("kids game card", ["Completed"], scroll=2)
    leave_and_save()
    tap("Couples 18+", scroll=4)
    expect("age check", ["Adults only"], "17_age")
    tap("Yes, I'm 18+", scroll=0)
    tap("Start game", scroll=4)
    tap("Dare", scroll=1, exact=True)
    expect("couples card", ["Completed"], "18_couples", scroll=2)
    leave_and_save()
    tap("Custom", scroll=5, exact=True)
    tap("Start game", scroll=4)
    tap("Truth", scroll=1, exact=True, wait=0.2)
    expect("custom mode asks for challenges first", ["Add a few of your own"])
    leave_and_save()

    # ---- multiplayer: 3 players, random but fair order, 3 rounds, winner ----
    tap("Party", scroll=4, exact=True)
    tap("Group (2-30)", scroll=1)
    tap("Add player", scroll=4)
    tap("Player 3", scroll=2)
    adb("shell", "input", "text", "Amma")
    back()
    tap("Random, but fair", scroll=3)
    tap("3 rounds", scroll=3)
    tap("Start game", scroll=4)
    expect("group game starts", ["your turn", "Amma"], "32_group_game")
    order = []
    for t in range(9):
        top()
        who = next((x.split(",")[0] for x in texts() if x.endswith("your turn")), "?")
        order.append(who)
        tap("Truth", scroll=1, exact=True)
        tap("Completed", scroll=3, exact=True)
    rounds = [order[i:i + 3] for i in range(0, 9, 3)]
    no_repeat = all(a != b for a, b in zip(order, order[1:]))
    once_each = all(len(set(r)) == 3 for r in rounds)
    step("fair turns: nobody twice in a row, everyone once per round", no_repeat and once_each, f"order={order}")
    expect("winner screen after 3 rounds", ["Final scores", "Play again, same players"], "33_winner", scroll=1)
    seen = texts()
    step("winner or tie announced", any(("wins!" in t) or ("tie" in t) for t in seen), f"visible={seen[:6]}")
    tap("Play again, same players", scroll=3)
    expect("rematch starts at zero", ["your turn", "Round 1 of 3"])
    tap("Scoreboard", scroll=0)
    expect("scoreboard lists players", ["Players and scores", "Amma", "Player 1"], "34_scoreboard")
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
    back()
    leave_and_save()
    tap("Party, 3 players", scroll=2)
    expect("resumed saved group game", ["your turn", "Ammu"], "36_resumed_group")
    tap("Scoreboard", scroll=0)
    tap("Finish and see the winner", scroll=4)
    expect("winner screen", ["Final scores"], scroll=1)
    tap("Close", scroll=4, exact=True)

    # ---- solo ----
    tap("Play", scroll=0, exact=True)
    tap("Classic", scroll=3, exact=True)
    tap("Just me", scroll=1)
    tap("Your name", scroll=1)
    adb("shell", "input", "text", "Dinesh")
    back()
    tap("Start game", scroll=4)
    expect("solo game", ["Dinesh, your turn"], "37_solo")
    for _ in range(2):
        tap("Dare", scroll=1, exact=True)
        tap("Completed", scroll=3, exact=True)
        top()
    tap("End game", scroll=0)
    tap("Finish and see my score", scroll=1)
    expect("solo score screen", ["You scored", "30 points"], "38_solo_result", scroll=1)
    tap("Close", scroll=4, exact=True)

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
    top()
    tap("Truth", scroll=1, exact=True)
    expect("custom card plays", ["Sing like a crow"], scroll=1)
    tap("Completed", scroll=2, exact=True)

    # ---- rewards ----
    tap("Rewards", scroll=0, exact=True)
    expect("rewards", ["points", "Current streak", "Achievements", "First card"], "20_rewards", scroll=2)
    tap("Favourites", scroll=2, exact=True)
    expect("favourite listed", ["Play this card"], scroll=2)
    tap("History", scroll=2, exact=True)
    expect("history listed", ["Done", "Skipped"], "21_history", scroll=2)

    # ---- daily challenge ----
    home()
    tap("Done", scroll=4, exact=True)
    expect("daily done", ["Done for today"], "22_daily", scroll=2)

    # ---- settings toggles ----
    tap("Settings", scroll=0, exact=True)
    tap("Sound", scroll=2, exact=True)
    tap("Vibration", scroll=2, exact=True)
    tap("Daily reminder", scroll=2, exact=True)
    expect("reminder on", ["Reminder time"], scroll=2)
    shot("23_settings")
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
    tap("Refer a friend", scroll=4)
    time.sleep(2)
    shot("30_refer")
    back()
    launch()
    tap("Explore more apps", scroll=4)
    time.sleep(2)
    shot("31_explore")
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
