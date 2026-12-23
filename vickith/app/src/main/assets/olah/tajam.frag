// Penajam dua lapis: serat halus dan bentuk. Hanya terang yang diubah, sama besar untuk merah, hijau, dan biru,
// jadi warnanya tetap. Bintik tidak ikut ditajamkan, dan tepi yang sudah kuat tidak diberi lingkar.
uniform sampler2D t;uniform vec2 px;uniform float jari,kuat,n;
float a(vec2 p){return dot(texture(t,u+p*px).rgb,Y);}
float inti(float d,float m){return d*smoothstep(m*.6,m*2.2,abs(d));}
void main(){vec4 z=texture(t,u);float y=dot(z.rgb,Y),r=jari;
 float e=a(vec2(r,0.)),w=a(vec2(-r,0.)),s=a(vec2(0.,r)),v=a(vec2(0.,-r)),k=r*.7071,q0=a(vec2(k,k)),q1=a(vec2(-k,k)),q2=a(vec2(k,-k)),q3=a(vec2(-k,-k));
 float g1=(y*2.+e+w+s+v+q0+q1+q2+q3)/10.;
 float R=r*2.4,D=R*.7071;float b0=a(vec2(R,0.)),b1=a(vec2(-R,0.)),b2=a(vec2(0.,R)),b3=a(vec2(0.,-R)),b4=a(vec2(D,D)),b5=a(vec2(-D,D)),b6=a(vec2(D,-D)),b7=a(vec2(-D,-D));
 float g2=(b0+b1+b2+b3+b4+b5+b6+b7+g1*4.)/12.;
 float lo=min(y,min(min(min(e,w),min(s,v)),min(min(q0,q1),min(q2,q3)))),hi=max(y,max(max(max(e,w),max(s,v)),max(max(q0,q1),max(q2,q3))));
 float jarak=max(hi,max(max(b0,b1),max(b2,b3)))-min(lo,min(min(b0,b1),min(b2,b3)));
 float g=1.-.62*smoothstep(.18,.60,jarak);
 float d=kuat*g*(1.9*inti(y-g1,n)+.55*inti(g1-g2,n));
 float ruang=.010+.05*(hi-lo);float x=clamp(y+d,lo-ruang,hi+ruang);
 // Gelap dan terang yang ekstrem tidak didorong lebih jauh.
 x=mix(y,x,smoothstep(0.,.05,y)*smoothstep(1.,.94,y));
 o=vec4(clamp(z.rgb+(x-y),0.,1.),z.a);}
