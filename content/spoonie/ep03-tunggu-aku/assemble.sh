#!/bin/bash
# Composites the Spoonie layer over the reversed park plate, with the user's narration, styled captions, SFX and grain.
# Usage: assemble.sh PLATE_DIR FRAMES_DIR VOICE.wav OUT.mp4 FACECAM_DIR
#   FACECAM_DIR: RGBA fc_0061.png..fc_0121.png from scene.py --facecam (the 2-4 s close-up panel)
#   PLATE_DIR: p_0001.jpg.. (reversed plate, 30 fps)
#   FRAMES_DIR: RGBA f_0001.png..f_0360.png and events.json from scene.py (footfall frames for the step SFX)
# Plate: Pexels video 38867809 (park footpath walk), played in reverse, Pexels license. Credit it in the description.
set -euo pipefail
PLATE=$1 FRAMES=$2 VOICE=$3 OUT=$4 FC=$5
TMP=$(mktemp -d)
FONT=/usr/share/fonts/opentype/inter/InterDisplay-Black.otf
MARK=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf
DUR=12
HIT=10.03  # frame 302: Spoonie lands on the lens and the plate freezes
ms() { awk "BEGIN{printf \"%d\", ($1-1)/30*1000}"; }  # frame -> ms

# ---------- SFX, synthesized ----------
sfx() {  # name duration expression
  ffmpeg -v error -y -f lavfi -i "aevalsrc='$3':s=44100:d=$2" -ac 1 "$TMP/$1.wav"
}
sfx tapA 0.03 "0.16*sin(2*PI*2300*t)*exp(-160*t)+0.08*(random(0)*2-1)*exp(-300*t)"  # tiny plastic feet on grit
sfx tapB 0.03 "0.14*sin(2*PI*1900*t)*exp(-160*t)+0.08*(random(0)*2-1)*exp(-300*t)"
sfx whoosh 0.35 "0.25*(random(0)*2-1)*sin(PI*t/0.35)^2"
sfx scuff 0.22 "0.3*(random(0)*2-1)*exp(-14*t)*(0.5+0.5*sin(2*PI*35*t))"
sfx whoa 0.45 "0.18*sin(2*PI*(1300*t-700*t*t/0.45))*sin(PI*t/0.45)"  # slide-whistle down
sfx skid 0.35 "0.22*(random(0)*2-1)*(1-t/0.35)*(0.6+0.4*sin(2*PI*90*t))"
sfx huff 0.2 "0.12*(random(0)*2-1)*sin(PI*t/0.2)^2"
sfx ting 0.9 "(0.18*sin(2*PI*1568*t)+0.12*sin(2*PI*2093*t))*exp(-5*t)"  # idea!
sfx boing 0.4 "0.35*sin(2*PI*(220+180*sin(2*PI*12*t))*t)*exp(-6*t)"
sfx rise 0.8 "0.22*(random(0)*2-1)*(t/0.8)^2*(0.5+0.5*sin(2*PI*(8+30*t)*t))"
sfx splat 0.3 "0.55*sin(2*PI*(150-320*t)*t)*exp(-16*t)+0.3*(random(0)*2-1)*exp(-30*t)"
sfx clonk 0.25 "0.25*sin(2*PI*620*t)*exp(-22*t)+0.15*sin(2*PI*1410*t)*exp(-30*t)"
sfx squeak 1.3 "0.12*sin(2*PI*(1500*t-500*t*t/1.3))*(0.6+0.4*sin(2*PI*11*t))*exp(-1.2*t)"  # skin on glass
sfx pop 0.12 "0.4*sin(2*PI*(500+2500*t)*t)*exp(-30*t)"
sfx bird 0.5 "0.06*sin(2*PI*(3200+900*sin(2*PI*18*t))*t)*if(lt(mod(t,0.16),0.09),1,0)*exp(-3*t)"

EVENTS="whoosh 1 "
STEPS=$(python3 -c "import json,sys; print(' '.join(map(str, json.load(open(sys.argv[1]))['steps'])))" "$FRAMES/events.json")
i=0; for f in $STEPS; do [ $((i % 2)) -eq 0 ] && EVENTS+="tapA $f " || EVENTS+="tapB $f "; i=$((i + 1)); done
EVENTS+="scuff 187 whoa 188 skid 197 "
for f in $(seq 216 14 244); do EVENTS+="huff $f "; done
EVENTS+="ting 227 boing 272 rise 276 splat 302 clonk 303 squeak 312 "
EVENTS+="pop 61 whoosh 117 "
EVENTS+="bird 25 bird 95 bird 196 bird 250 "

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

# ---------- captions: pop in with a small overshoot; key lines in yellow ----------
cap() {  # text start end colour size
  local pop="min(1,(t-$2)*6)"
  echo "drawtext=fontfile=$FONT:text='$1':fontcolor=$4:fontsize='$5*(0.7+0.3*$pop+0.15*sin(PI*$pop))':\
borderw=8:bordercolor=0x111111:shadowx=0:shadowy=7:shadowcolor=black@0.45:\
x=(w-tw)/2:y=360-th/2:enable='between(t,$2,$3)',"
}
W=white Y=0xFFD21F
CAPS=$(cap "Spoonie has one rule..." 0.13 1.65 $W 62)$(cap "never get left behind." 1.76 3.25 $Y 70)\
$(cap "Tiny legs." 3.34 4.2 $W 74)$(cap "Big dreams." 4.28 5.15 $Y 80)$(cap "Cardio..." 5.22 6.12 $W 74)\
$(cap "was never his thing." 6.2 7.48 $W 66)$(cap "So he found a shortcut." 7.55 9.02 $Y 66)\
$(cap "NEVER." 9.1 9.98 $Y 96)$(cap "NEVER. LEFT." 10.04 10.8 $Y 96)$(cap "NEVER. LEFT. BEHIND." 10.85 $DUR $Y 82)

# hook sticker: red label that wobbles for the first 2.5 s
HOOK="drawtext=fontfile=$FONT:text='WAIT FOR ME!!':fontsize=88:fontcolor=white:box=1:boxcolor=0xE5262B:boxborderw=22:\
shadowx=0:shadowy=8:shadowcolor=black@0.4:x=(w-tw)/2+6*sin(t*38):y=150+4*sin(t*29):enable='lt(t,2.5)',"

# face-cam panel, 2-4 s: close-up render over a blurred patch of the path, white frame, slides in and out
P0=2.0 P1=4.03
PX="W-476+520*max(0\\,1-(t-$P0)/0.15)+520*max(0\\,(t-$P1+0.15)/0.15)"
PANEL_LABEL="drawtext=fontfile=$FONT:text='● SPOONIE CAM':fontsize=30:fontcolor=white:box=1:boxcolor=0xE5262B:boxborderw=8:\
x=$PX+20:y=540:enable='between(t,$P0,$P1)',"

# plate freezes at the hit; Spoonie layer softened toward the phone's sharpness; glow + shared grain;
# a short shake when he hits the lens.
SHAKE="between(t,$HIT,$HIT+0.35)*(1-(t-$HIT)/0.35)"
ffmpeg -v error -y -framerate 30 -i "$PLATE/p_%04d.jpg" -framerate 30 -i "$FRAMES/f_%04d.png" -i "$VOICE" -i "$TMP/sfx.wav" \
  -f lavfi -t $DUR -i "anoisesrc=color=pink:amplitude=0.03:seed=7" -framerate 30 -start_number 61 -i "$FC/fc_%04d.png" -filter_complex "\
[0:v]trim=end_frame=302,setpts=PTS-STARTPTS,tpad=stop_mode=clone:stop=58,format=yuv420p,split[plate][pbg];\
[pbg]crop=600:600:240:1200,scale=420:420,gblur=sigma=10,eq=brightness=-0.04[bg];\
[5:v]format=rgba,scale=420:420,setpts=PTS+$P0/TB[fcs];\
[bg][fcs]overlay=eof_action=pass,pad=436:436:8:8:white[panel];\
[1:v]format=rgba,eq=contrast=0.96:saturation=0.95,gblur=sigma=0.6,split[sp][spglow];\
[spglow]gblur=sigma=12,colorchannelmixer=aa=0.12[glow];\
[plate][sp]overlay=format=auto[c0];[c0][glow]overlay=format=auto,\
crop=w=iw-32:h=ih-32:x='16+14*sin(t*95)*$SHAKE':y='16+14*cos(t*80)*$SHAKE',scale=1080:1920:flags=lanczos,\
noise=alls=4:allf=t[base];\
[base][panel]overlay=x=$PX:y=520:enable='between(t,$P0,$P1)',${PANEL_LABEL}\
${HOOK}${CAPS}\
drawtext=fontfile=$MARK:text='spoonie':fontsize=34:fontcolor=white@0.6:x=(w-tw)/2:y=h-140,format=yuv420p[v];\
[4:a]lowpass=f=900,volume=0.5[amb];[2:a]volume=1.0[vo];\
[vo][3:a][amb]amix=inputs=3:normalize=0,alimiter=limit=0.95[a]" \
  -map "[v]" -map "[a]" -t $DUR -r 30 -c:v libx264 -crf 17 -preset slow -c:a aac -b:a 192k "$OUT"
rm -rf "$TMP"
echo "wrote $OUT"
