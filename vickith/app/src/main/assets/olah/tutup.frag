// Bagian yang tertutup: berapa besar tiap frame dipercaya di titik ini, dan seberapa ragu geraknya.
uniform sampler2D maju,mundur,peta;uniform vec2 ukA;uniform float T;
vec2 M(vec2 p){return texture(maju,p).xy/ukA;} vec2 R(vec2 p){return texture(mundur,p).xy/ukA;}
void main(){vec3 z=texture(peta,u).xyz;vec2 b=z.xy/ukA,p0=u-T*b,p1=u+(1.-T)*b,m=M(p0),r=-R(p1);
 // Bolak-balik: titik yang terlihat di kedua frame kembali ke tempatnya.
 float s0=length((m+R(p0+m))*ukA)+.7*length((m-b)*ukA),s1=length((-r+M(p1-r))*ukA)+.7*length((r-b)*ukA);
 vec2 d0=step(vec2(0.),p0)*step(p0,vec2(1.)),d1=step(vec2(0.),p1)*step(p1,vec2(1.));
 float w0=(1.02-smoothstep(1.,4.,s0))*(d0.x*d0.y+.001),w1=(1.02-smoothstep(1.,4.,s1))*(d1.x*d1.y+.001);
 float hilang=smoothstep(2.,6.,min(s0,s1));
 o=vec4(w0,w1,max(hilang,smoothstep(.03,.08,z.z)),1.);}
