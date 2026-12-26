// Peta gerak tepat pada saat T, dalam ukuran kecil. Tiap titik memilih gerak yang paling cocok dari kedua arah.
uniform sampler2D maju,mundur,a0,a1;uniform vec2 ukA;uniform float T;
float beda(vec2 v){float e=0.,r=0.;float d[25];vec2 p0=u-T*v,p1=u+(1.-T)*v;
 for(int j=0;j<5;j++)for(int i=0;i<5;i++){vec2 k=(vec2(i,j)-2.)*1.2/ukA;float x=texture(a0,p0+k).r-texture(a1,p1+k).r;d[j*5+i]=x;r+=x;}r*=.5/25.;for(int i=0;i<25;i++)e+=min(.2,abs(d[i]-r));return e/25.;}
vec2 M(vec2 p){return texture(maju,p).xy/ukA;} vec2 R(vec2 p){return texture(mundur,p).xy/ukA;}
vec2 b;float e;
void coba(vec2 v){vec2 a=M(u-T*v),c=-R(u+(1.-T)*v);float s=min(length((a-v)*ukA),length((c-v)*ukA));float k=beda(v)+.006*min(s,8.);if(k<e){e=k;b=v;}}
void main(){e=1e9;b=vec2(0.);
 for(int n=0;n<5;n++){vec2 q=u+(n==0?vec2(0.):n==1?vec2(4.,0.):n==2?vec2(-4.,0.):n==3?vec2(0.,4.):vec2(0.,-4.))/ukA;
  vec2 v=M(q);v=M(q-T*v);v=M(q-T*v);coba(v);vec2 w=-R(q);w=-R(q+(1.-T)*w);w=-R(q+(1.-T)*w);coba(w);}
 o=vec4(b*ukA,e,1.);}
