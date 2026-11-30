#!/bin/bash
# Composites the rendered Spoonie layer over the Pexels plate and adds SFX, title and grain.
# Usage: assemble.sh PLATE.mp4 FRAMES_DIR OUT.mp4   (frames are RGBA f_0001.png.. at 24 fps)
# Plate: "Cup of tea on wooden table" by Emrah on Pexels (video 15039552), Pexels license.
set -euo pipefail
PLATE=$1 FRAMES=$2 OUT=$3
TMP=$(mktemp -d)
FONT=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
DUR=20
sec() { awk "BEGIN{printf \"%d\", $1/24*1000}"; }  # frame -> ms

sfx() {  # name duration expression
  ffmpeg -v error -y -f lavfi -i "aevalsrc='$3':s=44100:d=$2" -ac 1 "$TMP/$1.wav"
}
sfx step 0.05 "0.25*sin(2*PI*900*t)*exp(-90*t)"
sfx sniff 0.12 "0.2*(random(0)*2-1)*sin(PI*t/0.12)"
sfx boing 0.35 "0.45*sin(2*PI*(260+160*sin(2*PI*14*t))*t)*exp(-7*t)"
sfx thump 0.12 "0.5*sin(2*PI*(160-500*t)*t)*exp(-30*t)"
sfx sizzle 0.6 "0.25*(random(0)*2-1)*exp(-4*t)*(0.6+0.4*sin(2*PI*60*t))"
sfx squeak 0.25 "0.4*sin(2*PI*(1400+1800*t)*t)*exp(-6*t)"
sfx flap 0.06 "0.2*(random(0)*2-1)*exp(-60*t)"
sfx blow 0.45 "0.22*(random(0)*2-1)*sin(PI*t/0.45)"
sfx wah 1.6 "0.25*sin(2*PI*if(lt(t,0.35),262,247+5*sin(2*PI*6*t))*t)*if(gt(t,0.35),exp(-1.5*(t-0.35)),1)"

EVENTS=""
for f in $(seq 42 7 110) $(seq 287 7 310) 405 410; do EVENTS+="step $f "; done
for f in 154 160 166; do EVENTS+="sniff $f "; done
EVENTS+="boing 200 thump 222 boing 238 thump 262 "
EVENTS+="sizzle 316 squeak 319 thump 332 sizzle 414 squeak 417 thump 430 "
for f in $(seq 326 4 350); do EVENTS+="flap $f "; done
for f in 362 376 390; do EVENTS+="blow $f "; done
EVENTS+="wah 462 "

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

# Spoonie layer: upscale, warm it toward the plate's golden haze, soften to the phone's sharpness,
# add a faint glow; then grain over the whole frame so both layers share one texture.
ffmpeg -v error -y -i "$PLATE" -framerate 24 -i "$FRAMES/f_%04d.png" -i "$TMP/sfx.wav" -filter_complex "\
[1:v]scale=1080:1920:flags=lanczos,format=rgba,\
colorbalance=rs=0.03:bs=-0.04:rh=0.05:gh=0.02:bh=-0.06,eq=contrast=0.94:saturation=0.9:brightness=0.01,\
gblur=sigma=0.7,split[sp][spglow];\
[spglow]gblur=sigma=12,colorchannelmixer=aa=0.18[glow];\
[0:v][sp]overlay=format=auto[comp0];[comp0][glow]overlay=format=auto,\
noise=alls=4:allf=t,\
drawtext=fontfile=$FONT:text='KETIKA TEHNYA':fontsize=70:fontcolor=white:borderw=7:bordercolor=black:x=(w-tw)/2:y=150:enable='lt(t,2.5)',\
drawtext=fontfile=$FONT:text='MASIH PANAS':fontsize=70:fontcolor=white:borderw=7:bordercolor=black:x=(w-tw)/2:y=240:enable='lt(t,2.5)',\
drawtext=fontfile=$FONT:text='spoonie':fontsize=34:fontcolor=white@0.6:x=(w-tw)/2:y=h-140,format=yuv420p[v];\
[0:a]volume=0.8[amb];[amb][2:a]amix=inputs=2:normalize=0,alimiter=limit=0.9[a]" \
  -map "[v]" -map "[a]" -t $DUR -c:v libx264 -crf 18 -c:a aac -b:a 160k "$OUT"
rm -rf "$TMP"
echo "wrote $OUT"
