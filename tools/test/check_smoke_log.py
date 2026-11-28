#!/usr/bin/env python3
"""Parses run/logs/latest.log after tools/test/smoke_aviation.sh and prints PASS/FAIL per check.
Usage: python3 tools/test/check_smoke_log.py [logfile]   (exit code 1 if any FAIL)"""
import re, sys

path = sys.argv[1] if len(sys.argv) > 1 else "run/logs/latest.log"
try:
    lines = open(path, encoding="utf-8", errors="replace").read().splitlines()
except OSError as e:
    print("FAIL cannot read log:", e); sys.exit(1)
text = "\n".join(lines)
results = []

def check(name, ok, detail=""):
    results.append(ok)
    print(("PASS " if ok else "FAIL ") + name + (("  -- " + detail) if detail else ""))

def has(tag): return ("SMOKE:RESULT:" + tag) in text
def block(begin, end):
    out, on = [], False
    for l in lines:
        if "SMOKE:" + begin in l: on = True
        if on: out.append(l)
        if on and "SMOKE:" + end in l: break
    return out

check("smoke script started", "SMOKE:BEGIN" in text)
check("smoke script finished (END marker)", "SMOKE:END" in text, "server may have crashed or timed out")
check("server stopped cleanly", "Stopping server" in text)
check("mod loaded", "Drones in Minecraft loaded" in text)

# T1
check("T1 autonomous shahed neutralised (shot down or crashed)", has("T1_AUTONOMOUS_GONE"))
check("T1 PVO survived", has("T1_PVO_SURVIVED"), "shahed reached and destroyed the turret" if has("T1_PVO_DESTROYED") else "")
# T2
check("T2 loiter: still flying after 10 s", has("T2_FLYING_AFTER_10S"))
check("T2 self-destructs without a PVO", has("T2_SELF_DESTRUCTED"), "still alive after 70 s" if has("T2_STILL_ALIVE_AFTER_70S_BAD") else "")
# T3
check("T3 palianytsia present during grace", has("T3_PALIANYTSIA_PRESENT"))
check("T3 palianytsia exploded on damage", has("T3_PALIANYTSIA_EXPLODED"))
m = re.findall(r"\[Server\] SMOKE:|(\w+) has (\d+) \[cnt\]", text)
scores = dict((a, int(b)) for a, b in re.findall(r"(\w+) has (\d+) \[cnt\]", text))
print("     scores:", scores)
check("T3 structure had blocks before", scores.get("before", 0) > 1000, str(scores.get("before")))
check("T3 mega blast destroyed blocks", has("T3_BLOCKS_DESTROYED"))
check("T3 blast radius limited (corners remain)", has("T3_CORNERS_REMAIN"), "everything vanished or blast never ran")
# T4
check("T4 radar block placed", has("T4_RADAR_BLOCK_PLACED"))
check("T4 radar screen alive", has("T4_SCREEN_ALIVE"))
# T5
check("T5 palyanyk-2 spawned and alive", has("T5_PLANE_ALIVE"))
check("T5 bomb exploded on landing", has("T5_BOMB_GONE") and not has("T5_BOMB_NOT_EXPLODED"))
check("T5 bomb made a crater", has("T5_BOMB_CRATER"))
check("T5 plane survived 5 damage", has("T5_PLANE_SURVIVED_5_DAMAGE"))

# generic log health
n = sum(1 for l in lines if "Can't keep up" in l)
check("no \"Can't keep up\" lag warnings", n == 0, f"{n} warnings" if n else "")
if n:
    for l in [l for l in lines if "Can't keep up" in l][:5]: print("     ", l)
NOISE = re.compile(r"authlib|minecraftservices|UnknownHostException|No key layers|sessionserver|yggdrasil|Yggdrasil|java\\.net\\.|sun\\.net|java\\.base/")
exc = [i for i, l in enumerate(lines) if not NOISE.search(l) and re.search(r"Exception|\tat [\w.$]+\(|Caused by:|Exception in thread|ERROR\]|/ERROR", l)]
check("no exceptions / stack traces / ERROR lines", not exc, f"{len(exc)} suspicious lines" if exc else "")
for i in exc[:8]: print("     ", lines[i][:200])
bad = [l for l in lines if re.search(r"Mixin apply failed|InvalidInjectionException|MixinTransformerError|Unknown registry key|Failed to load registries|Unbound values in registry|Registry .* not found|Failed to parse|Couldn't parse|Unknown element", l, re.I)]
check("no mixin / registry / datapack errors", not bad, f"{len(bad)} lines" if bad else "")
for l in bad[:8]: print("     ", l[:200])
unk = [l for l in lines if re.search(r"Unknown entity type|Unknown or incomplete command|Unknown block type|Invalid or unknown entity", l)]
check("all summoned ids exist (no 'unknown entity/command')", not unk)
for l in unk[:8]: print("     ", l[:200])
tests = [l for l in lines if re.search(r"Test (passed|failed)", l)]
p = sum("Test passed" in l for l in tests); f = sum("Test failed" in l for l in tests)
print(f"     console 'Test passed': {p}, 'Test failed': {f}  (informational)")
total = len(results); passed = sum(results)
print(f"\n{passed}/{total} checks passed")
sys.exit(0 if passed == total else 1)
