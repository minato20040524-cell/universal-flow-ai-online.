#version 300 es
// Kisi yang melengkung mengikuti kedalaman lukisan. Pergeseran dihitung per titik kisi, bukan per piksel, jadi GPU hampir tidak bekerja.
precision highp float;precision highp sampler2D;
layout(location=0) in vec2 t;out vec2 q,pc,s;out float gelap;
uniform sampler2D peta;uniform vec2 ukuran,miring;uniform vec4 bingkai;uniform float jam,guncang;
void main(){
  float r=ukuran.x/ukuran.y;s=vec2(t.x-.5,(.5-t.y)/r);
  vec2 p=vec2(.5,.66)+(s*.90/bingkai.z-bingkai.xy)*vec2(1.,1./1.125)+miring*vec2(.52,.42);
  vec2 g=miring*vec2(.42,.36);float d=.45;q=p;for(int i=0;i<5;i++){d=textureLod(peta,q,0.).r;q=p+g*(d-.28);}
  // Cincin bernapas pelan; saat HP digoyang gelombangnya merambat keluar seperti riak di air.
  vec2 h=(p-vec2(.493,.19))*vec2(1.,2.75);float a=atan(h.y,h.x),l=length(h);vec2 n=h/(l+1e-3);
  float riak=sin(l*34.-jam*8.5)+.6*sin(a*3.+jam*5.1)+.4*sin(a*7.-jam*6.3);
  pc=p+g*.10+vec2(sin(a*5.+jam*.7),cos(a*4.-jam*.6))*.0011+n*vec2(1.,.45)*.0135*guncang*riak;
  gelap=1.25-.5*length(s*vec2(1.,.55));gl_Position=vec4(t*2.-1.,0.,1.);}
