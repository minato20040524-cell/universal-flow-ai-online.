#!/bin/bash
# Builds SFX and joins rendered frames into the final 1080x1920 Short.
# Usage: assemble.sh FRAMES_DIR OUT.mp4   (frame numbers match scene.py at 24 fps)
set -euo pipefail
FRAMES=$1 OUT=$2
TMP=$(mktemp -d)
FONT=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
DUR=22.5
sec() { awk "BEGIN{printf \"%d\", $1/24*1000}"; }  # frame -> ms

sfx() {  # name duration expression
  ffmpeg -v error -y -f lavfi -i "aevalsrc='$3':s=44100:d=$2" -ac 1 "$TMP/$1.wav"
}
sfx tick 0.04 "0.4*sin(2*PI*2400*t)*exp(-120*t)"
sfx whoop 0.25 "0.6*sin(2*PI*(300+2400*t)*t)*exp(-6*t)"
sfx boing 0.35 "0.5*sin(2*PI*(180+120*sin(2*PI*14*t))*t)*exp(-7*t)"
sfx slowwhoop 0.6 "0.5*sin(2*PI*(120+500*t)*t)*exp(-3*t)"
sfx rush 0.6 "0.35*(random(0)*2-1)*(1-t/0.6)"
sfx zoom 0.3 "0.4*(random(0)*2-1)*t/0.3"
sfx ding 1.5 "0.6*sin(2*PI*1568*t)*exp(-3*t)+0.3*sin(2*PI*3136*t)*exp(-5*t)"
sfx jiggle 0.6 "0.35*sin(2*PI*(140+40*sin(2*PI*20*t))*t)"
sfx boom 0.7 "0.9*sin(2*PI*(90-60*t)*t)*exp(-6*t)+0.45*(random(0)*2-1)*exp(-12*t)"
sfx pop 0.08 "0.5*sin(2*PI*(500-3000*t)*t)*exp(-40*t)"
sfx munch 0.1 "0.3*(random(0)*2-1)*exp(-35*t)"
# sad trombone: three short falling notes and a long wobbling one
sfx wah 2.4 "0.35*(sin(2*PI*if(lt(t,0.4),294,if(lt(t,0.8),277,if(lt(t,1.2),262,247+6*sin(2*PI*6*t))))*t))*(1-0.5*mod(t,0.4)/0.4*lt(t,1.2))*if(gt(t,1.2),exp(-(t-1.2)),1)"

EVENTS=""
for f in $(seq 6 12 360); do EVENTS+="tick $f "; done      # clock ticking until the ding
for f in 118 192 214 232; do EVENTS+="boing $f "; done      # hops
for f in 132 200 222 240; do EVENTS+="whoop $f "; done      # Spoonie flips
EVENTS+="slowwhoop 325 rush 337 zoom 363 ding 372 jiggle 380 boom 392 "
for f in 398 400 402 404 406 408; do EVENTS+="pop $f "; done # splats landing
EVENTS+="wah 470 "
for f in $(seq 506 6 534); do EVENTS+="munch $f "; done     # snail eats

inputs=() filters="" n=0
set -- $EVENTS
while [ $# -gt 0 ]; do
  inputs+=(-i "$TMP/$1.wav")
  ms=$(sec "$2")
  filters+="[$n]adelay=${ms}|${ms}[a$n];"
  n=$((n + 1)); shift 2
done
mix=$(for i in $(seq 0 $((n - 1))); do printf "[a%d]" "$i"; done)
ffmpeg -v error -y "${inputs[@]}" -filter_complex "${filters}${mix}amix=inputs=$n:normalize=0,alimiter=limit=0.8,apad[out]" \
  -map "[out]" -t $DUR "$TMP/sfx.wav"

ffmpeg -v error -y -framerate 24 -i "$FRAMES/f_%04d.png" -i "$TMP/sfx.wav" \
  -vf "scale=1080:1920:flags=lanczos,\
drawtext=fontfile=$FONT:text='JANGAN SAMPAI':fontsize=72:fontcolor=white:borderw=7:bordercolor=black:x=(w-tw)/2:y=150:enable='lt(t,2.5)',\
drawtext=fontfile=$FONT:text='PASIRNYA HABIS':fontsize=72:fontcolor=white:borderw=7:bordercolor=black:x=(w-tw)/2:y=240:enable='lt(t,2.5)',\
drawtext=fontfile=$FONT:text='spoonie':fontsize=34:fontcolor=white@0.6:x=(w-tw)/2:y=h-140" \
  -c:v libx264 -pix_fmt yuv420p -crf 18 -c:a aac -b:a 160k -shortest "$OUT"
rm -rf "$TMP"
echo "wrote $OUT"
