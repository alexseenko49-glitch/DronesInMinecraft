#!/bin/bash
S=$1
# wait for server ready
until grep -q 'Done (' run/logs/latest.log 2>/dev/null; do sleep 2; done
sleep 3
for gx in $(seq -272 256 305); do for gz in $(seq -272 256 95); do
  echo "forceload add $gx $gz $((gx+255>305?305:gx+255)) $((gz+255>95?95:gz+255))"; done; done
sleep 60
echo "gamerule advance_time false"; echo "gamerule doDaylightCycle false"
echo "gamerule spawn_mobs false"; echo "gamerule doMobSpawning false"
echo "gamerule advance_weather false"; echo "gamerule doWeatherCycle false"
echo "time set 6000"; echo "weather clear"
echo "setworldspawn 0 -60 6"
i=0
while IFS= read -r line; do echo "$line"; i=$((i+1)); if (( i % 200 == 0 )); then sleep 1; fi; done < $S/cmds.txt
sleep 45
for t in pvo shahed drone; do echo "execute if entity @e[type=dronesinminecraft:$t]"; done
echo "forceload remove all"
echo "save-all flush"
sleep 15
echo "stop"
