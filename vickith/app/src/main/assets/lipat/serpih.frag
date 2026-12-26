#version 300 es
precision highp float;
in vec3 vP,vB; in vec2 vU; in float vF,vA; out vec4 o;
uniform sampler2D layar; uniform float k,pudar,susut; uniform vec3 warna;
// Studio gelap: dua lampu panjang, satu lampu warna, dan pantulan lantai.
vec3 studio(vec3 r){
  float a=smoothstep(.10,.0,abs(r.x*.8+r.y*.35-.32))*smoothstep(-.3,.5,r.z+.4),b=smoothstep(.05,.0,abs(r.x*.7-r.y*.5+.48));
  return vec3(1.,.98,.97)*(1.5*a+.8*b)+warna*(.9*pow(max(0.,dot(r,normalize(vec3(-.7,-.35,.3)))),6.)+.35*pow(max(0.,dot(r,normalize(vec3(.4,.9,-.1)))),4.))+vec3(.05,.055,.07)*(.6+.4*r.y);}
void main(){
  vec3 n=normalize(cross(dFdx(vP),dFdy(vP))),v=normalize(vec3(0.,0.,1.7)-vP);float depan=gl_FrontFacing?1.:0.;if(dot(n,v)<0.)n=-n;
  float w=smoothstep(0.,.20,vF),jadi=smoothstep(.70,1.,vF),c=clamp(dot(n,v),0.,1.),fr=.04+.96*pow(1.-c,4.);vec3 r=reflect(-v,n);
  float d=min(vB.x,min(vB.y,vB.z)),t=fwidth(d)+1e-4,garis=1.-smoothstep(t*.4,t*1.5,d),serong=1.-smoothstep(.02,.055,d);
  // Tepi serpih diasah miring: di sana pantulannya datang dari arah lain, jadi kacanya terlihat tebal.
  vec3 ns=normalize(n+.55*vec3(vB.x-vB.y,vB.z-vB.x,.2)*serong),rs=reflect(-v,ns);
  vec3 asli=texture(layar,vU).rgb;vec2 g=n.xy*.006*w;vec3 kaca=vec3(texture(layar,vU+g).r,texture(layar,vU).g,texture(layar,vU-g).b);
  float cahaya=.50+.70*pow(max(0.,dot(n,normalize(vec3(.35,.55,.75)))),1.5);
  vec3 muka=kaca*cahaya*1.15+studio(rs)*(.16+.84*fr);
  vec3 balik=kaca*.14+warna*.05+studio(rs)*(.22+.70*fr);
  vec3 x=mix(balik,muka,depan);
  // Setelah terkunci, cahaya dari dalam permata berkedip antarsisi.
  float api=pow(.5+.5*sin(dot(r,vec3(5.1,3.7,4.3))+vA*19.),7.);
  x+=jadi*(warna*(.10+.16*(1.-c))+mix(warna,vec3(1.),.6)*api*.55);
  x+=mix(vec3(1.),warna,.5)*garis*(.10+.55*max(0.,dot(ns,normalize(vec3(-.4,.7,.5)))))*smoothstep(0.,.10,vF);
  // Alur potongan menyala sesaat sebelum serpih terangkat.
  float alur=smoothstep(0.,.02,vF)*(1.-smoothstep(.03,.26,vF));x+=warna*(garis*.9+exp(-d*13.)*.35)*alur;
  float bara=smoothstep(.76,.97,k);x=mix(x,x*(1.+2.*bara)+warna*bara*(.35+.65*fr),bara);
  x=mix(asli,x,w);vec3 y=max(x-.80,0.);x=mix(x,min(x,.80)+y/(1.+y*3.2),w);
  o=vec4(x,1.)*pudar;}
