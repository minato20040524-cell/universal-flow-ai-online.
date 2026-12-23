// Frame antara pada saat T (0..1) dari dua frame asli, menurut peta gerak pada saat itu.
// Bagian yang tertutup di satu frame diambil hanya dari frame yang memperlihatkannya.
uniform sampler2D f0,f1,peta,tutup;uniform vec2 ukA,px;uniform float T;
float beda(vec2 v){vec2 p0=u-T*v,p1=u+(1.-T)*v;float e=0.;for(int n=0;n<9;n++){vec2 k=vec2(n%3-1,n/3-1)*2.*px;e+=min(.25,dot(abs(texture(f0,p0+k).rgb-texture(f1,p1+k).rgb),vec3(.3333)));}return e/9.;}
void main(){vec2 b=texture(peta,u).xy/ukA;float e=beda(b);
 // Di tepi benda, gerak tetangga dipakai hanya bila jelas lebih cocok.
 if(e>.02)for(int n=0;n<4;n++){vec2 v=texture(peta,u+(n==0?vec2(1.5,0.):n==1?vec2(-1.5,0.):n==2?vec2(0.,1.5):vec2(0.,-1.5))/ukA).xy/ukA;float k=beda(v)+.012;if(k<e){e=k;b=v;}}
 vec3 w=vec3(0.);for(int j=0;j<3;j++)for(int i=0;i<3;i++)w+=texture(tutup,u+(vec2(i,j)-1.)*.9/ukA).xyz*(i==1?2.:1.)*(j==1?2.:1.)/16.;
 vec3 c0=texture(f0,u-T*b).rgb,c1=texture(f1,u+(1.-T)*b).rgb;float w0=(1.-T)*w.x*w.x,w1=T*w.y*w.y;float k=w1/max(w0+w1,1e-5);
 vec3 c=mix(c0,c1,k);
 // Gerak yang tidak bisa dilacak: campuran polos, lebih baik samar daripada sobek.
 vec3 p=mix(texture(f0,u).rgb,texture(f1,u).rgb,T);
 o=vec4(mix(c,p,w.z*smoothstep(.05,.12,e)*.8),1.);}
