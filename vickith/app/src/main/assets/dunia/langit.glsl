#version 300 es
precision highp float; precision highp sampler2D;
// Langit di sekitar lubang hitam. Lintasan cahaya dihitung sekali di CPU (Dunia.kt) dan dibaca dari tabel,
// jadi pembelokan gravitasinya nyata, tajam di resolusi penuh, dan tetap ringan.
uniform sampler2D tabelU, tabelE, serat; uniform vec3 kam; uniform mat3 basis; uniform vec2 ukuran, pusat; uniform float jam, fokus, terang;
const float BC=2.598076, BM=22., FM=11., RI=2.35, RO=15.;
const vec3 PERAK=vec3(.86,.92,1.), MAWAR=vec3(1.,.60,.66), BARA=vec3(.30,.16,.42);
float kabur=1.; // pelunakan pantulan
bool adaBintang=true; // pantulan pada logam tidak memuat bintang, supaya permukaannya bersih
// Turunan layar tidak dijamin di dalam cabang: nilai rusak diganti nol sebelum dipakai memilih tingkat tekstur.
vec2 aman(vec2 g,float b){return vec2(abs(g.x)<=b?g.x:(g.x>b?b:(g.x<-b?-b:0.)),abs(g.y)<=b?g.y:(g.y>b?b:(g.y<-b?-b:0.)));}
float acak(vec2 p){vec3 q=fract(vec3(p.xyx)*.1031);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
float petaB(float b){return b<BC?.5-.5*sqrt((BC-b)/BC):.5+.5*sqrt(min(1.,(b-BC)/(BM-BC)));}
// Tidak ada continue/break di perulangan mana pun: sebagian driver berputar tanpa akhir pada pola itu.
vec3 lapisBintang(vec2 q,float s,float k){float n=16.+k*k*24.;vec2 g=q*n+s*31.;vec2 i=floor(g);float r=acak(i+k*91.),e=max(0.,(r-.965)/.035);vec2 c=fract(g)-.5-.6*(vec2(acak(i+3.),acak(i+8.))-.5);
  float l=length(c)/n,w=(.75+1.2*e*e)/ukuran.x;return mix(PERAK,vec3(1.,.80,.74),acak(i+5.))*(1.-smoothstep(0.,w,l))*(.10+e*e*e*e*2.6)*(1.-.22*k)*step(.965,r);}
vec3 bintang(vec3 d){vec3 h=vec3(0.),a=abs(d);vec2 q;float s;if(a.z>a.x&&a.z>a.y){q=d.xy/a.z;s=sign(d.z);}else if(a.x>a.y){q=d.yz/a.x;s=2.*sign(d.x);}else{q=d.xz/a.y;s=4.*sign(d.y);}
 h+=lapisBintang(q,s,0.)+lapisBintang(q,s,1.)+lapisBintang(q,s,2.);
 vec3 w3=pow(a,vec3(6.));w3/=w3.x+w3.y+w3.z;float t=clamp(log2(380./ukuran.x)+kabur*.5-.5,0.,6.);vec4 f=textureLod(serat,d.yz*.16,t)*w3.x+textureLod(serat,d.xz*.16+.3,t)*w3.y+textureLod(serat,d.xy*.16+.6,t)*w3.z,m=textureLod(serat,d.yz*.37+.2,t)*w3.x+textureLod(serat,d.xz*.37+.5,t)*w3.y+textureLod(serat,d.xy*.37+.8,t)*w3.z;float awan=smoothstep(.40,.85,f.r*.65+m.r*.35);
 h+=awan*mix(vec3(.010,.016,.045),vec3(.060,.022,.050),m.g)*(.4+1.3*m.r);return h;}
// Gas piringan pada jari-jari r dan sudut az. Kecepatan putar berbeda tiap jari-jari, dua fase bersilang.
vec2 fase(float m,float r,float a1,vec2 ga,vec2 gr){float ph=fract(jam/18.+m*.5),k=a1+ph*18.*.42/pow(r,1.5)*2.2,b=1.-abs(2.*ph-1.);
 return b*vec2(textureGrad(serat,vec2(k*2.+.13*r,r*.23+m*.37),vec2(ga.x*2.,gr.x*.23),vec2(ga.y*2.,gr.y*.23)).r,textureGrad(serat,vec2(k*3.+.31*r,r*.83+m*.21),vec2(ga.x*3.,gr.x*.83),vec2(ga.y*3.,gr.y*.83)).g);}
vec4 gas(float r,float az,vec3 titik,vec3 arah){
 float n=0.,halus=0.,a1=az/6.2831853,a2=fract(a1+.5)-.5;vec2 ga=abs(dFdx(a1))+abs(dFdy(a1))<=abs(dFdx(a2))+abs(dFdy(a2))?vec2(dFdx(a1),dFdy(a1)):vec2(dFdx(a2),dFdy(a2)),gr=vec2(dFdx(r),dFdy(r));ga=aman(ga,.08)*kabur*.7;gr=aman(gr,1.5)*kabur*.7;
 vec2 nh=fase(0.,r,a1,ga,gr)+fase(1.,r,a1,ga,gr);n=nh.x;halus=nh.y;
 float s=smoothstep(.30,.78,n*.62+halus*.38);float tepi=smoothstep(RI,RI+.55,r)*smoothstep(RO,5.5,r);
 float suhu=pow(RI/r,1.6);vec3 v=normalize(vec3(-titik.z,0.,titik.x));float beta=.62/sqrt(r);float dop=1./(1.-beta*dot(v,-arah)*1.15);dop=dop*dop*dop;
 vec3 w=mix(BARA,vec3(.86,.40,.50),smoothstep(.05,.24,suhu));w=mix(w,vec3(1.,.74,.60),smoothstep(.20,.50,suhu));w=mix(w,vec3(1.,.93,.86),smoothstep(.45,1.,suhu));w=mix(w,PERAK*1.1,smoothstep(1.3,2.8,dop)*.6);
 float k=tepi*(.05+1.9*s*s*s);return vec4(w*k*(.10+1.75*suhu)*mix(1.,dop,.75),min(1.,tepi*(.18+.95*s)));}
// Perpotongan ke-k berkas cahaya dengan piringan. al menjadi 0 bila berkasnya sudah berakhir.
void potong(float k,float f1,float a,float b,float fb,vec3 er,vec3 tv,vec3 rd,inout vec3 h,inout float al,inout float lanjut){
 float f=f1+k*3.14159265,g=f+a,u=b>BM?max(0.,sin(min(g,3.14159265))/b):textureLod(tabelU,vec2(fb,min(g,FM)/FM),0.).r;
 if(g>FM||u<=.0005||u>=.75)lanjut=0.;float r=1./max(u,.0005);
 if(lanjut>.5&&al>.02&&r>=RI&&r<=RO){vec3 p=r*(cos(f)*er+sin(f)*tv);vec4 q=gas(r,atan(p.z,p.x),p,rd);h+=al*q.rgb;al*=1.-q.a;}}
vec3 langit(vec3 rd){
 float D=length(kam);vec3 er=kam/D;float c=dot(rd,er);vec3 tv=rd-c*er;float s=max(length(tv),1e-5);tv/=s;float b=D*s,a=acos(clamp(-c,-1.,1.)),fb=petaB(b);
 vec3 h=vec3(0.);float al=1.;float f1=atan(-er.y,tv.y);if(f1<0.)f1+=3.14159265;
 float lanjut=1.;potong(0.,f1,a,b,fb,er,tv,rd,h,al,lanjut);if(lanjut>.5&&al>.02)potong(1.,f1,a,b,fb,er,tv,rd,h,al,lanjut);if(lanjut>.5&&al>.02)potong(2.,f1,a,b,fb,er,tv,rd,h,al,lanjut);
 if(adaBintang&&(b>BC*1.03||c>0.)){float e=b>BM?3.14159265:textureLod(tabelE,vec2(fb,.5),0.).r;float f=e-a;h+=al*bintang(cos(f)*er+sin(f)*tv);}
 return h*terang;}
vec4 sandi(vec3 c){return vec4(sqrt(clamp(c/8.,0.,1.)),1.);}
