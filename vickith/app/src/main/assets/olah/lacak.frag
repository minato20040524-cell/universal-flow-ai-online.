// Mencari ke mana tiap bagian gambar A bergerak di gambar B. Satuan gerak: piksel tingkat terbesar.
uniform sampler2D A,B,kasar;uniform vec2 uk,ukKasar;uniform float s,awal;
const vec2 K[13]=vec2[13](vec2(0.),vec2(-1.,0.),vec2(1.,0.),vec2(0.,-1.),vec2(0.,1.),vec2(-2.,-2.),vec2(2.,-2.),vec2(-2.,2.),vec2(2.,2.),vec2(-3.,0.),vec2(3.,0.),vec2(0.,-3.),vec2(0.,3.));
float a0[13];vec2 p;
// Selisih dengan terang rata-rata dikurangi sebagian: tahan terhadap kedipan cahaya.
float biaya(vec2 f){float r=0.;float d[13];for(int i=0;i<13;i++){d[i]=texture(B,(p+K[i]+f*s)/uk).r-a0[i];r+=d[i];}r*=.6/13.;float e=0.;for(int i=0;i<13;i++)e+=min(abs(d[i]-r),.16);
 vec2 q=p+f*s;vec2 k=max(vec2(0.),max(-q,q-uk));return e/13.+.004*min(8.,k.x+k.y);}
void main(){p=u*uk;for(int i=0;i<13;i++)a0[i]=texture(A,(p+K[i])/uk).r;
 vec2 f=vec2(0.);float e=biaya(f);
 if(awal<.5){vec2 g0=texture(kasar,u).xy;
  for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){vec2 g=texelFetch(kasar,clamp(ivec2(u*ukKasar)+ivec2(i,j),ivec2(0),ivec2(ukKasar)-1),0).xy;float c=biaya(g)+.0012*min(6.,length(g-g0)*s);if(c<e){e=c;f=g;}}
  float c=biaya(g0)-.0006;if(c<e){e=c;f=g0;}}
 else for(int j=-3;j<=3;j++)for(int i=-3;i<=3;i++){vec2 g=vec2(i,j)/s;float c=biaya(g)+.0008*length(vec2(i,j));if(c<e){e=c;f=g;}}
 // Penghalusan di bawah satu piksel (Lucas-Kanade) dengan jendela 5x5.
 float xx=1e-5,xy=0.,yy=1e-5;vec3 G[25];for(int j=0;j<5;j++)for(int i=0;i<5;i++){vec3 g=texture(A,(p+vec2(i,j)-2.)/uk).xyz;G[j*5+i]=g;xx+=g.y*g.y;xy+=g.y*g.z;yy+=g.z*g.z;}
 xx+=6e-4;yy+=6e-4;float det=xx*yy-xy*xy;
 for(int n=0;n<3;n++){float r=0.;float d[25];for(int j=0;j<5;j++)for(int i=0;i<5;i++){int k=j*5+i;d[k]=texture(B,(p+vec2(i,j)-2.+f*s)/uk).r-G[k].x;r+=d[k];}r*=.6/25.;vec2 b=vec2(0.);for(int k=0;k<25;k++)b+=(d[k]-r)*G[k].yz;
  vec2 v=-vec2(yy*b.x-xy*b.y,xx*b.y-xy*b.x)/det;v=clamp(v,-1.5,1.5);vec2 g=f+v/s;float c=biaya(g);if(c<e){e=c;f=g;}else break;}
 o=vec4(f,e,1.);}
