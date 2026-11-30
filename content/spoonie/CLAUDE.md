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
- Hook: Spoonie must be on screen and moving in frame 1, with a curiosity hook in the first 1-2 s
  (ep02 opened on an empty mug for 1.7 s and only 18% of viewers stayed). No empty establishing shots.
- Hook technique (research/hooks.md): frame 1 shows Spoonie mid-action on the story's best beat, with his goal
  and obstacle readable within 1 s; 3-5 words of text that add to the image, shown from frame 1 to 2.5 s; an SFX
  on frame 1; narration starts by 0.3 s and never opens with an introduction ("This is Spoonie"); a visual change
  every 2-3 s; the ending loops back into the opening. Viewed-vs-swiped < 60% means change only the first second.
