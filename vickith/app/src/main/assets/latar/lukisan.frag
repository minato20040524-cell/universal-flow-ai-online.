#version 300 es
// Latar hidup: satu lukisan dengan kedalaman. Kepala, cincin, dan ruang di belakangnya bergeser berbeda saat HP dimiringkan.
precision highp float;precision highp sampler2D;
in vec2 q,pc,s;in float gelap;out vec4 o;
uniform sampler2D foto,peta;uniform float jam,guncang,redup,opasitas,terang;uniform vec2 miring;
void main(){
  vec3 m=texture(peta,q).rgb;float c=m.g*(1.-guncang*.5);
  if(m.r<.75)c=max(c,texture(peta,pc).g*step(m.r,.5));
  vec2 v=mix(q,pc,clamp(c*1.4,0.,1.));vec3 x=texture(foto,v,-.7).rgb;
  // Cahaya cincin terurai tipis selama digoyang.
  if(guncang>.02&&c>.02){vec2 e=(v-vec2(.5,.38))*.007*guncang;x=mix(x,vec3(texture(foto,v+e).r,x.g,texture(foto,v-e).b),min(1.,guncang*8.)*min(1.,c*4.));}
  vec3 ruang=vec3(.032,.038,.052)*gelap;
  // Di luar lukisan ruangnya diteruskan dengan warna yang sama; tubuh menghilang ke gelap.
  float tepi=max(max(-v.x,v.x-1.),-v.y);
  if(tepi>-.05){vec2 k=clamp(v,vec2(.02),vec2(.98));x=mix(mix(ruang,textureLod(foto,k,6.5).rgb,exp(-length((v-k)*vec2(1.,1.125))*4.2)),x,smoothstep(0.,-.05,tepi));}
  x=mix(ruang,x,smoothstep(.885,.68,v.y));float y=dot(x,vec3(.3,.59,.11));
  // Cahaya cincin: menyala pelan, kadang berdenyut di satu ruas.
  if(c>.01){float a=atan(v.y-.19,v.x-.49),ruas=.5+.28*sin(a*2.+jam*.7)+.22*sin(a*5.-jam*.45);x+=vec3(1.,.93,.92)*c*(.35+.75*ruas*ruas+.7*guncang)*(.02+.66*y);}
  if(v.y<.62){vec2 h=(v-vec2(.493,.19))*vec2(1.,1.125);x+=vec3(.62,.60,.78)*exp(-abs(length(h*vec2(1.,2.45))-.228)*15.)*(.050+.030*sin(jam*.8)+.14*guncang)*(1.-.6*m.r);}
  if(m.b>.02){float k=.5+.5*sin(v.x*26.+v.y*14.-jam*.6+miring.x*70.);k*=k;x+=vec3(.75,.80,1.)*m.b*y*.16*k*k*k;}
  x=mix(ruang,x,opasitas)*terang*redup;
  // Terang tinggi digulung halus supaya tidak pernah pecah menjadi putih datar.
  vec3 z=max(x-.75,0.);x=min(x,.75)+z/(1.+z*2.4);
  x+=(fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5)/255.*1.5;o=vec4(x,1.);}
