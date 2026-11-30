#!/bin/bash
S=$1
until grep -q 'Done (' logs/latest.log 2>/dev/null; do sleep 2; done
sleep 3
echo "forceload add -112 -112 111 111"
sleep 30
echo "gamerule advance_time false"; echo "gamerule spawn_mobs false"; echo "gamerule advance_weather false"
echo "time set 6000"; echo "weather clear"
echo "setworldspawn -10 -60 24"
i=0
while IFS= read -r line; do echo "$line"; i=$((i+1)); if (( i % 300 == 0 )); then sleep 1; fi; done < $S/donetsk_cmds.txt
sleep 20
echo "forceload remove all"
echo "save-all flush"
sleep 10
echo "stop"
