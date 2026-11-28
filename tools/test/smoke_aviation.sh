#!/usr/bin/env bash
# Smoke test for the aviation features (autonomous shahed, palianytsia mega blast, radar, palyanyk-2, bomb).
# Usage (from repo root):
#   bash tools/test/smoke_aviation.sh | timeout 600 ./gradlew runServer --no-daemon -q
#   python3 tools/test/check_smoke_log.py
# Prints server console commands to stdout; waits for the NEW run/logs/latest.log to contain "Done (".
# Expects the default flat world (surface block at y=-61, free space from y=-60). Runs ~4-5 minutes.
set -u
LOG=run/logs/latest.log
MARK=$(mktemp)          # latest.log must be newer than this, otherwise it is a stale log of an earlier run
E=dronesinminecraft

c()  { echo "$*"; }                       # one console command
say_() { c "say SMOKE:$*"; }              # marker line in the log
wait_s() { sleep "$1"; }

# ---- wait for server start --------------------------------------------------------------------
for _ in $(seq 1 600); do
  if [ -f "$LOG" ] && [ "$LOG" -nt "$MARK" ] && grep -q 'Done (' "$LOG" && ! grep -q 'Stopping server' "$LOG"; then break; fi
  sleep 1
done
sleep 2
say_ BEGIN
c "gamerule doMobSpawning false"
c "gamerule doDaylightCycle false"
c "scoreboard objectives add cnt dummy"
# keep every test area loaded without players
c "forceload add -40 -40 140 140"
c "forceload add 290 290 340 340"
c "forceload add 390 290 420 340"
c "forceload add 1990 1990 2030 2030"
c "forceload add 20 -200 60 -150"
sleep 10

# ---- 1. PVO (auto) vs autonomous shahed 80 blocks away --------------------------------------
say_ T1_BEGIN_pvo_vs_autonomous
c "summon $E:pvo 0 -60 0 {AutoMode:1b}"
c "summon $E:autonomous_shahed 0 -60 80"
sleep 3
c "execute if entity @e[type=$E:autonomous_shahed] run say SMOKE:T1_mid shahed airborne"
sleep 20
c "execute if entity @e[type=$E:autonomous_shahed] run say SMOKE:RESULT:T1_AUTONOMOUS_STILL_ALIVE"
c "execute unless entity @e[type=$E:autonomous_shahed] run say SMOKE:RESULT:T1_AUTONOMOUS_GONE"
c "execute if entity @e[type=$E:pvo] run say SMOKE:RESULT:T1_PVO_SURVIVED"
c "execute unless entity @e[type=$E:pvo] run say SMOKE:RESULT:T1_PVO_DESTROYED"
c "kill @e[type=$E:autonomous_shahed]"
c "kill @e[type=$E:pvo]"
c "kill @e[type=$E:pvo_shell]"
say_ T1_END

# ---- 2. autonomous shahed with no PVO within 1000 blocks: loiter, then self-destruct (1200 ticks = 60 s)
say_ T2_BEGIN_no_pvo_loiter
c "summon $E:autonomous_shahed 2000 -60 2000"
sleep 10
c "execute if entity @e[type=$E:autonomous_shahed] run say SMOKE:RESULT:T2_FLYING_AFTER_10S"
c "execute unless entity @e[type=$E:autonomous_shahed] run say SMOKE:RESULT:T2_GONE_TOO_EARLY"
sleep 60
c "execute if entity @e[type=$E:autonomous_shahed] run say SMOKE:RESULT:T2_STILL_ALIVE_AFTER_70S_BAD"
c "execute unless entity @e[type=$E:autonomous_shahed] run say SMOKE:RESULT:T2_SELF_DESTRUCTED"
c "kill @e[type=$E:autonomous_shahed]"
say_ T2_END

# ---- 3. Palianytsia inside a big hollow stone-brick box: mega blast + lag check ---------------
say_ T3_BEGIN_palianytsia_megablast
c "fill 300 -60 300 329 -31 329 minecraft:stone_bricks hollow"
c "execute store result score before cnt run clone 300 -60 300 329 -31 329 400 -60 300"
c "execute store result score before cnt run fill 400 -60 300 429 -31 329 minecraft:air replace minecraft:stone_bricks"
c "scoreboard players get before cnt"
c "summon $E:palianytsia 315 -59 315"
sleep 5   # > 3 s explosion grace
c "execute if entity @e[type=$E:palianytsia] run say SMOKE:RESULT:T3_PALIANYTSIA_PRESENT"
c "execute unless entity @e[type=$E:palianytsia] run say SMOKE:RESULT:T3_PALIANYTSIA_MISSING"
c "damage @e[type=$E:palianytsia,limit=1] 5"
sleep 1
c "execute if entity @e[type=$E:palianytsia] run say SMOKE:RESULT:T3_PALIANYTSIA_NOT_EXPLODED"
c "execute unless entity @e[type=$E:palianytsia] run say SMOKE:RESULT:T3_PALIANYTSIA_EXPLODED"
sleep 15  # blast runs one shell per tick, ~25 ticks; give it room
c "execute store result score after cnt run fill 300 -60 300 329 -31 329 minecraft:air replace minecraft:stone_bricks"
c "scoreboard players get after cnt"
c "scoreboard players operation lost cnt = before cnt"
c "scoreboard players operation lost cnt -= after cnt"
c "scoreboard players get lost cnt"
c "execute if score lost cnt matches 1.. run say SMOKE:RESULT:T3_BLOCKS_DESTROYED"
c "execute if score lost cnt matches ..0 run say SMOKE:RESULT:T3_NO_BLOCKS_DESTROYED"
c "execute if score after cnt matches 1.. run say SMOKE:RESULT:T3_CORNERS_REMAIN"
c "fill 300 -60 300 329 -31 329 minecraft:air"
c "fill 400 -60 300 429 -31 329 minecraft:air"
say_ T3_END

# ---- 4. radar + screen + a flying shahed nearby ------------------------------------------------
say_ T4_BEGIN_radar
c "setblock 0 -60 10 $E:radar"
c "summon $E:radar_screen 4 -60 10"
c "summon $E:autonomous_shahed 30 -60 10"
sleep 6
c "execute if block 0 -60 10 $E:radar run say SMOKE:RESULT:T4_RADAR_BLOCK_PLACED"
c "execute unless block 0 -60 10 $E:radar run say SMOKE:RESULT:T4_RADAR_BLOCK_MISSING"
c "execute if entity @e[type=$E:radar_screen] run say SMOKE:RESULT:T4_SCREEN_ALIVE"
c "execute unless entity @e[type=$E:radar_screen] run say SMOKE:RESULT:T4_SCREEN_MISSING"
sleep 15
c "kill @e[type=$E:autonomous_shahed]"
c "kill @e[type=$E:radar_screen]"
c "setblock 0 -60 10 minecraft:air"
say_ T4_END

# ---- 5. Palyanyk-2 parked + bomb dropped from 20 blocks ----------------------------------------
say_ T5_BEGIN_plane_and_bomb
c "summon $E:palyanyk_2 40 -60 40"
sleep 3
c "execute if entity @e[type=$E:palyanyk_2] run say SMOKE:RESULT:T5_PLANE_ALIVE"
c "execute unless entity @e[type=$E:palyanyk_2] run say SMOKE:RESULT:T5_PLANE_MISSING"
c "fill 58 -61 58 62 -61 62 minecraft:dirt"
c "summon $E:palyanyk_bomb 60 -40 60"
sleep 3
c "execute if entity @e[type=$E:palyanyk_bomb] run say SMOKE:RESULT:T5_BOMB_STILL_FALLING_OR_STUCK"
sleep 5
c "execute unless entity @e[type=$E:palyanyk_bomb] run say SMOKE:RESULT:T5_BOMB_GONE"
c "execute if entity @e[type=$E:palyanyk_bomb] run say SMOKE:RESULT:T5_BOMB_NOT_EXPLODED"
c "execute unless block 60 -61 60 minecraft:dirt run say SMOKE:RESULT:T5_BOMB_CRATER"
c "execute if block 60 -61 60 minecraft:dirt run say SMOKE:RESULT:T5_NO_CRATER"
c "kill @e[type=$E:palyanyk_bomb]"
# flak vs plane: plane must survive a few hits, not crash the server
c "damage @e[type=$E:palyanyk_2,limit=1] 5"
c "execute if entity @e[type=$E:palyanyk_2] run say SMOKE:RESULT:T5_PLANE_SURVIVED_5_DAMAGE"
c "kill @e[type=$E:palyanyk_2]"
say_ T5_END

say_ END
sleep 3
c "save-all flush"
sleep 3
c "stop"
rm -f "$MARK"
