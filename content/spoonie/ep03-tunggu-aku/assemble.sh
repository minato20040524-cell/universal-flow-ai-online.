#!/bin/bash
# Composites the Spoonie layer over the reversed park plate, with the user's narration, captions, SFX and grain.
# Usage: assemble.sh PLATE_DIR FRAMES_DIR VOICE.wav OUT.mp4
#   PLATE_DIR: p_0001.jpg.. (reversed plate, 30 fps); FRAMES_DIR: RGBA f_0001.png..f_0360.png from scene.py
# Plate: Pexels video 38867809 (park footpath walk), played in reverse, Pexels license. Credit it in the description.
set -euo pipefail
PLATE=$1 FRAMES=$2 VOICE=$3 OUT=$4
TMP=$(mktemp -d)
FONT=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
DUR=12
HIT=10.03  # frame 302: Spoonie lands on the lens and the plate freezes
ms() { awk "BEGIN{printf \"%d\", ($1-1)/30*1000}"; }  # frame -> ms

sfx() {  # name duration expression
  ffmpeg -v error -y -f lavfi -i "aevalsrc='$3':s=44100:d=$2" -ac 1 "$TMP/$1.wav"
}
sfx step 0.04 "0.12*sin(2*PI*1100*t)*exp(-110*t)"
sfx whoosh 0.5 "0.3*(random(0)*2-1)*sin(PI*t/0.5)*(0.5+0.5*sin(2*PI*3*t))"
sfx pant 0.18 "0.08*(random(0)*2-1)*sin(PI*t/0.18)"
sfx boing 0.35 "0.4*sin(2*PI*(260+160*sin(2*PI*14*t))*t)*exp(-7*t)"
sfx splat 0.25 "0.6*sin(2*PI*(140-300*t)*t)*exp(-18*t)+0.25*(random(0)*2-1)*exp(-25*t)"
sfx squeak 0.5 "0.3*sin(2*PI*(1700-900*t)*t)*exp(-3*t)"

EVENTS="whoosh 1 "
for f in $(seq 4 6 150) $(seq 155 9 200) $(seq 245 4 272); do EVENTS+="step $f "; done
for f in $(seq 212 14 240); do EVENTS+="pant $f "; done
EVENTS+="boing 274 whoosh 276 splat 302 squeak 306 "

inputs=() filters="" n=0
set -- $EVENTS
while [ $# -gt 0 ]; do
  inputs+=(-i "$TMP/$1.wav")
  d=$(ms "$2")
  filters+="[$n]adelay=${d}|${d}[a$n];"
  n=$((n + 1)); shift 2
done
mix=$(for i in $(seq 0 $((n - 1))); do printf "[a%d]" "$i"; done)
ffmpeg -v error -y "${inputs[@]}" -filter_complex "${filters}${mix}amix=inputs=$n:normalize=0,alimiter=limit=0.8,apad[out]" \
  -map "[out]" -t $DUR "$TMP/sfx.wav"

cap() {  # text start end -> drawtext for a narration caption
  echo "drawtext=fontfile=$FONT:text='$1':fontsize=60:fontcolor=white:borderw=6:bordercolor=black:x=(w-tw)/2:y=330:enable='between(t,$2,$3)',"
}
CAPS=$(cap "Spoonie has one rule..." 0 1.65)$(cap "never get left behind." 1.76 3.25)\
$(cap "Tiny legs." 3.34 4.2)$(cap "Big dreams." 4.28 5.15)$(cap "Cardio..." 5.22 6.12)\
$(cap "was never his thing." 6.2 7.48)$(cap "So he found a shortcut." 7.55 9.02)$(cap "Never." 9.1 9.98)\
$(cap "Never. Left." 10.04 10.8)$(cap "Never. Left. Behind." 10.85 $DUR)

# plate freezes at the hit; Spoonie layer softened and greyed toward the overcast plate; glow + shared grain;
# a short shake when he hits the lens; hook text from frame 1.
SHAKE="between(t,$HIT,$HIT+0.35)*(1-(t-$HIT)/0.35)"
ffmpeg -v error -y -framerate 30 -i "$PLATE/p_%04d.jpg" -framerate 30 -i "$FRAMES/f_%04d.png" -i "$VOICE" -i "$TMP/sfx.wav" \
  -f lavfi -t $DUR -i "anoisesrc=color=pink:amplitude=0.03:seed=7" -filter_complex "\
[0:v]trim=end_frame=302,setpts=PTS-STARTPTS,tpad=stop_mode=clone:stop=58,format=yuv420p[plate];\
[1:v]format=rgba,colorbalance=rs=-0.01:bs=0.02:rh=-0.01:bh=0.02,eq=contrast=0.95:saturation=0.9,\
gblur=sigma=0.6,split[sp][spglow];\
[spglow]gblur=sigma=12,colorchannelmixer=aa=0.15[glow];\
[plate][sp]overlay=format=auto[c0];[c0][glow]overlay=format=auto,\
crop=w=iw-32:h=ih-32:x='16+14*sin(t*95)*$SHAKE':y='16+14*cos(t*80)*$SHAKE',scale=1080:1920:flags=lanczos,\
noise=alls=4:allf=t,\
drawtext=fontfile=$FONT:text='WAIT FOR ME!!':fontsize=96:fontcolor=white:borderw=8:bordercolor=black:x=(w-tw)/2:y=170:enable='lt(t,2.5)',\
${CAPS}\
drawtext=fontfile=$FONT:text='spoonie':fontsize=34:fontcolor=white@0.6:x=(w-tw)/2:y=h-140,format=yuv420p[v];\
[4:a]lowpass=f=900,volume=0.5[amb];[2:a]volume=1.0[vo];\
[vo][3:a][amb]amix=inputs=3:normalize=0,alimiter=limit=0.95[a]" \
  -map "[v]" -map "[a]" -t $DUR -r 30 -c:v libx264 -crf 17 -preset slow -c:a aac -b:a 192k "$OUT"
rm -rf "$TMP"
echo "wrote $OUT"
