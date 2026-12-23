#version 300 es
// Permata yang membuka diri menjadi video: tiap serpih lepas satu per satu sesuai kemajuan, terbang, berbalik, lalu terkunci di tempatnya.
precision highp float;
layout(location=0) in vec4 titik;layout(location=1) in vec3 tujuan;layout(location=2) in vec3 pusat;layout(location=3) in vec4 acak;layout(location=4) in float lepas;
uniform vec2 ukuran;uniform vec4 kotak;uniform vec4 permata;uniform float putar,jam,muncul;
out vec3 vP,vB;out vec2 vU,vL;out float vF,vA;
mat3 rotY(float a){float c=cos(a),s=sin(a);return mat3(c,0.,-s,0.,1.,0.,s,0.,c);}
mat3 rotX(float a){float c=cos(a),s=sin(a);return mat3(1.,0.,0.,0.,c,s,0.,-s,c);}
mat3 rotZ(float a){float c=cos(a),s=sin(a);return mat3(c,s,0.,-s,c,0.,0.,0.,1.);}
mat3 poros(vec3 n,float a){float c=cos(a),s=sin(a),d=1.-c;return mat3(c+n.x*n.x*d,n.y*n.x*d+n.z*s,n.z*n.x*d-n.y*s,n.x*n.y*d-n.z*s,c+n.y*n.y*d,n.z*n.y*d+n.x*s,n.x*n.z*d+n.y*s,n.y*n.z*d-n.x*s,c+n.z*n.z*d);}
float halus(float x){x=clamp(x,0.,1.);return x*x*x*(x*(x*6.-15.)+10.);}
void main(){
  float f=clamp(lepas,0.,1.),e=halus(f),busur=sin(3.14159*f);busur*=busur;
  mat3 g=rotZ(.10*sin(jam*.5))*rotX(.38+.06*sin(jam*.7))*rotY(putar);float napas=1.+.018*sin(jam*1.6+acak.y*6.);
  vec3 b=g*tujuan*permata.z*napas*muncul,b0=g*pusat*permata.z*napas*muncul;b.xy=b.xy*vec2(1.,-1.)+permata.xy;b0.xy=b0.xy*vec2(1.,-1.)+permata.xy;
  // Serpih yang hampir lepas terangkat sedikit dari permatanya.
  float siap=permata.w*max(0.,1.-abs(lepas)*(1.-step(0.,lepas)))*step(lepas,0.);vec3 arah=normalize(vec3(b0.xy-permata.xy,b0.z)+1e-4);b+=arah*siap;b0+=arah*siap;
  vec3 a=vec3(kotak.xy+titik.xy*kotak.zw,0.),a0=vec3(kotak.xy+titik.zw*kotak.zw,0.);vec3 c=mix(b0,a0,e);
  float w=permata.z;vec2 t=normalize(a0.xy-b0.xy+vec2(.01,0.));c.xy+=vec2(-t.y,t.x)*busur*w*.16*(acak.z-.5)*2.;c.z+=busur*w*(.22+.20*acak.w);
  vec3 n=normalize(vec3(t.y,-t.x,0.)+.5*(acak.yzw-.5));vec3 p=c+poros(n,6.2831853*(1.-e))*mix(b-b0,a-a0,e);
  vP=vec3(p.x,-p.y,p.z)/w;vU=titik.xy;vL=p.xy;vF=f;vA=acak.y;vB=vec3(acak.x<.5,acak.x>.5&&acak.x<1.5,acak.x>1.5);
  float D=ukuran.x*2.2,k=D/(D-p.z);vec2 m=permata.xy;vec2 q=mix(p.xy,m+(p.xy-m)*k,1.-e);vL=mix(q,p.xy,e);
  gl_Position=vec4(q.x/ukuran.x*2.-1.,1.-q.y/ukuran.y*2.,-p.z/ukuran.x*.4-.02,1.);}
