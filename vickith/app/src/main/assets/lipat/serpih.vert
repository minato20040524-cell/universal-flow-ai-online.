#version 300 es
// Layar yang melipat diri menjadi permata. Setiap serpih tahu tempatnya di layar dan tempatnya di permata.
precision highp float;
layout(location=0) in vec4 titik;   // sudut serpih di layar 0..1 (y ke bawah), lalu titik beratnya
layout(location=1) in vec3 tujuan;  // sudut yang sama di permata
layout(location=2) in vec3 pusat;   // titik berat di permata
layout(location=3) in vec4 acak;    // sudut ke-n dari tiga, lalu tiga angka acak
uniform float k,rasio,putar,susut; uniform vec2 asal;
out vec3 vP,vB; out vec2 vU; out float vF,vA;
const float PI=3.14159265;
mat3 rotY(float a){float c=cos(a),s=sin(a);return mat3(c,0.,-s,0.,1.,0.,s,0.,c);}
mat3 rotX(float a){float c=cos(a),s=sin(a);return mat3(1.,0.,0.,0.,c,s,0.,-s,c);}
mat3 rotZ(float a){float c=cos(a),s=sin(a);return mat3(c,s,0.,-s,c,0.,0.,0.,1.);}
mat3 poros(vec3 n,float a){float c=cos(a),s=sin(a),d=1.-c;return mat3(c+n.x*n.x*d,n.y*n.x*d+n.z*s,n.z*n.x*d-n.y*s,n.x*n.y*d-n.z*s,c+n.y*n.y*d,n.z*n.y*d+n.x*s,n.x*n.z*d+n.y*s,n.y*n.z*d-n.x*s,c+n.z*n.z*d);}
vec3 datar(vec2 u){return vec3((u.x-.5)*rasio,.5-u.y,0.);}
float halus(float x){x=clamp(x,0.,1.);return x*x*x*(x*(x*6.-15.)+10.);}
void main(){
  // Lipatan menjalar dari titik yang disentuh.
  vec2 r=(titik.zw-asal)*vec2(rasio,1.);float jauh=length(r)/length(max(asal,1.-asal)*vec2(rasio,1.));
  float mulai=.52*jauh+.05*acak.y,f=clamp(k/.72*1.57-mulai,0.,1.),e=halus(f),busur=sin(PI*f)*sin(PI*f);
  mat3 g=rotZ(.14)*rotX(.34)*rotY(putar);
  vec3 a=datar(titik.xy),a0=datar(titik.zw),b=g*tujuan*susut,b0=g*pusat*susut,c=mix(a0,b0,e);
  float s=1.9*e*(1.-e);c.xy=mat2(cos(s),sin(s),-sin(s),cos(s))*c.xy;c.z+=busur*(.20+.10*acak.w);
  // Serpih berbalik searah gelombang, seperti sisik yang tersapu.
  vec2 q=r/max(length(r),.001);vec3 n=normalize(vec3(q.y,q.x,0.)+.30*(acak.yzw-.5));
  vec3 p=c+poros(n,2.*PI*e)*mix(a-a0,b-b0,e)*(1.-.06*busur);
  vP=p;vU=titik.xy;vF=f;vA=acak.y;vB=vec3(acak.x<.5,acak.x>.5&&acak.x<1.5,acak.x>1.5);
  const float D=1.7;float w=(D-p.z)/D;gl_Position=vec4(p.x*2./rasio,p.y*2.,(-p.z*.5)*w,w);}
