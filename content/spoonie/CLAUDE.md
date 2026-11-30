# Spoonie content rules

- The main character of every video is named **Spoonie** (blocky cream/teal toy, mismatched googly eyes,
  buck tooth, orange traffic-cone hat, green sprout, spoon in the chest pocket). Always use this name.
- Every video carries the watermark **`spoonie`**, like the reference channel's: lowercase, DejaVuSans-Bold,
  34 px on a 1080x1920 frame, white at 60% opacity, centred horizontally, 140 px above the bottom edge,
  visible for the whole video. In ffmpeg:
  `drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf:text='spoonie':fontsize=34:fontcolor=white@0.6:x=(w-tw)/2:y=h-140`
- On-screen text and narration are in English unless the user asks otherwise.
- Credit Pexels footage (videographer + video id) in assemble.sh and in the video description.
- Narration: send the user the narration text first; they record the voice and send it back; only then
  build and time the video to their recording.
