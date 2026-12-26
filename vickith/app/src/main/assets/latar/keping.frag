#version 300 es
precision highp float;precision highp sampler2D;
in vec3 vP,vB;in vec2 vU,vL;in float vF,vA;out vec4 o;
uniform sampler2D asli,hasil;uniform vec4 kotak;uniform vec3 warna;uniform float jam,sudut,maju,muncul;
vec3 studio(vec3 r){
  float a=smoothstep(.10,.0,abs(r.x*.8+r.y*.35-.32))*smoothstep(-.3,.5,r.z+.4),b=smoothstep(.05,.0,abs(r.x*.7-r.y*.5+.48));
  return vec3(1.,.98,.97)*(1.5*a+.8*b)+warna*(.9*pow(max(0.,dot(r,normalize(vec3(-.7,-.35,.3)))),6.)+.35*pow(max(0.,dot(r,normalize(vec3(.4,.9,-.1)))),4.))+vec3(.05,.055,.07)*(.6+.4*r.y);}
void main(){
  vec3 n=normalize(cross(dFdx(vP),dFdy(vP))+1e-9),v=vec3(0.,0.,1.);float depan=n.z>0.?1.:0.;if(n.z<0.)n=-n;
  float w=1.-smoothstep(.78,1.,vF),kaca=1.-smoothstep(.0,.55,vF),c=clamp(n.z,0.,1.),fr=.04+.96*pow(1.-c,4.);vec3 r=reflect(-v,n);
  float d=min(vB.x,min(vB.y,vB.z)),t=fwidth(d)+1e-4,garis=1.-smoothstep(t*.4,t*1.5,d),serong=1.-smoothstep(.02,.06,d);
  vec3 ns=normalize(n+.55*vec3(vB.x-vB.y,vB.z-vB.x,.2)*serong),rs=reflect(-v,ns);vec2 g=n.xy*.010*w;
  vec3 jadi=vec3(texture(hasil,vU+g).r,texture(hasil,vU).g,texture(hasil,vU-g).b),lama=texture(asli,vU+n.xy*.05).rgb;lama=mix(vec3(dot(lama,vec3(.3,.59,.11))),lama,.7)*.42;lama+=vec3(.10,.12,.19)*(.25+.75*pow(1.-c,1.5));
  vec3 x=mix(jadi,lama,kaca);float cahaya=.26+.80*pow(max(0.,dot(n,normalize(vec3(.35,.55,.75)))),1.5);x=x*mix(1.,cahaya,w)+studio(rs)*(.17+.83*fr)*w*(1.+.35*kaca);
  // Cahaya dari dalam permata; makin banyak yang selesai, makin terang sisanya.
  float api=pow(.5+.5*sin(dot(r,vec3(5.1,3.7,4.3))+vA*19.+jam*.9),7.);vec3 dalam=.5+.5*cos(6.283*(dot(n,vec3(.55,.35,.2))+vA*.35+vec3(0.,.33,.62)));x+=kaca*(warna*(.02+.13*(1.-c)+.16*maju)+dalam*.085*(.4+(1.-c))+mix(warna,vec3(1.),.7)*api*(.42+.30*maju));
  x+=mix(vec3(1.),warna,.4)*garis*(.05+.30*max(0.,dot(ns,normalize(vec3(-.4,.7,.5)))))*w;
  // Saat terkunci: tepinya menyala sekejap lalu menyatu.
  float kunci=smoothstep(.90,1.,vF)*0.+max(0.,1.-abs(vF-1.)*9.);x+=vec3(1.,.90,.92)*(garis*.9+exp(-d*12.)*.35)*kunci*step(vF,.9999);
  vec3 y=max(x-.85,0.);x=mix(x,min(x,.85)+y/(1.+y*3.),w);
  vec2 q=abs(vL-kotak.xy-kotak.zw*.5)-kotak.zw*.5+sudut;float s=length(max(q,0.))+min(max(q.x,q.y),0.)-sudut;float a=mix(1.,smoothstep(.6,-.6,s),step(.98,vF));
  o=vec4(x,1.)*a*muncul;}
