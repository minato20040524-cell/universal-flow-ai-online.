#version 300 es
precision highp float; in vec2 u; out vec4 o; uniform sampler2D asal, m1, m2, m3, m4; uniform vec2 ukuran; uniform float redup, jam, silau, tajam;
vec3 b(sampler2D s,vec2 p){vec3 c=texture(s,p).rgb;return c*c*8.;}
void main(){vec2 d=u-.5;vec3 c=b(asal,u);if(silau>.01){vec2 g=d*.006*silau;c.r=b(asal,u+g).r;c.b=b(asal,u-g).b;}
 // Ketajaman dikembalikan saat gambar dalam lebih kecil daripada layar.
 if(tajam>0.){vec2 g=.75/vec2(textureSize(asal,0));vec3 p=b(asal,u+vec2(g.x,0.)),q=b(asal,u-vec2(g.x,0.)),r=b(asal,u+vec2(0.,g.y)),s=b(asal,u-vec2(0.,g.y));c=clamp(c+(c-(p+q+r+s)*.25)*tajam,min(c,min(min(p,q),min(r,s))),max(c,max(max(p,q),max(r,s)))*1.15);}
 c+=b(m1,u)*.16+b(m2,u)*.20+b(m3,u)*.24+b(m4,u)*.30*(1.+silau);
 c*=redup;c*=1.-.38*dot(d,d)*1.6;c=c*(2.51*c+.03)/(c*(2.43*c+.59)+.14);c=pow(clamp(c,0.,1.),vec3(1./2.1));
 vec3 q=fract(vec3(gl_FragCoord.xyx)*.1031+jam);q+=dot(q,q.yzx+33.33);c+=(fract((q.x+q.y)*q.z)-.5)/200.;o=vec4(c,1.);}
