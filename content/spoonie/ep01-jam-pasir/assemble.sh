#!/bin/bash
# Builds SFX and joins rendered frames into the final 1080x1920 Short.
# Usage: assemble.sh FRAMES_DIR OUT.mp4   (frame numbers match scene.py at 24 fps)
set -euo pipefail
FRAMES=$1 OUT=$2
TMP=$(mktemp -d)
# frames rendered "on twos": reuse the previous frame where one is missing
for i in $(seq 2 432); do
  f=$(printf "%s/f_%04d.png" "$FRAMES" "$i"); prev=$(printf "f_%04d.png" $((i - 1)))
  [ -e "$f" ] || ln -s "$prev" "$f"
done
FONT=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
sec() { awk "BEGIN{printf \"%d\", $1/24*1000}"; }  # frame -> ms

sfx() {  # name duration expression
  ffmpeg -v error -y -f lavfi -i "aevalsrc='$3':s=44100:d=$2" -ac 1 "$TMP/$1.wav"
}
sfx tick 0.04 "0.5*sin(2*PI*2400*t)*exp(-120*t)"
sfx whoop 0.25 "0.6*sin(2*PI*(300+2400*t)*t)*exp(-6*t)"
sfx slowwhoop 0.6 "0.5*sin(2*PI*(120+500*t)*t)*exp(-3*t)"
sfx rush 0.5 "0.35*(random(0)*2-1)*(1-t/0.5)"
sfx ding 1.5 "0.6*sin(2*PI*1568*t)*exp(-3*t)+0.3*sin(2*PI*3136*t)*exp(-5*t)"
sfx boom 0.6 "0.9*sin(2*PI*(90-60*t)*t)*exp(-6*t)+0.4*(random(0)*2-1)*exp(-14*t)"
sfx pop 0.08 "0.5*sin(2*PI*(500-3000*t)*t)*exp(-40*t)"
sfx munch 0.1 "0.3*(random(0)*2-1)*exp(-35*t)"

# event list: sound frame
EVENTS=""
for f in $(seq 6 12 284); do EVENTS+="tick $f "; done      # clock ticking until the ding
for f in 66 124 164 190; do EVENTS+="whoop $f "; done       # Spoonie flips
EVENTS+="slowwhoop 266 rush 274 ding 290 boom 296 "
for f in 305 307 309 311 313; do EVENTS+="pop $f "; done   # blobs landing
for f in $(seq 384 8 416); do EVENTS+="munch $f "; done    # snail eats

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
  -map "[out]" -t 18 "$TMP/sfx.wav"

ffmpeg -v error -y -framerate 24 -i "$FRAMES/f_%04d.png" -i "$TMP/sfx.wav" \
  -vf "scale=1080:1920:flags=lanczos,\
drawtext=fontfile=$FONT:text='JANGAN SAMPAI':fontsize=72:fontcolor=white:borderw=7:bordercolor=black:x=(w-tw)/2:y=150:enable='lt(t,4)',\
drawtext=fontfile=$FONT:text='PASIRNYA HABIS':fontsize=72:fontcolor=white:borderw=7:bordercolor=black:x=(w-tw)/2:y=240:enable='lt(t,4)',\
drawtext=fontfile=$FONT:text='spoonie':fontsize=34:fontcolor=white@0.6:x=(w-tw)/2:y=h-140" \
  -c:v libx264 -pix_fmt yuv420p -crf 18 -c:a aac -b:a 160k -shortest "$OUT"
rm -rf "$TMP"
echo "wrote $OUT"
