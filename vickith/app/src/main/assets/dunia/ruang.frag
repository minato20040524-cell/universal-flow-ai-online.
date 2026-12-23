in vec2 u; out vec4 o; uniform float lorong, mulut, laju;
// Lubang cacing sungguhan: tabung berjari-jari 1 yang berbelok (sumbu B*z*z), kamera di porosnya.
// Mengembalikan jarak ke dinding; h = titik pada penampang tabung.
float tabung(vec2 p,vec2 B,float R,float akhir,out vec2 h){float z=.02,lb=length(B),lp=length(p);for(int i=0;i<18;i++){h=p*z-B*z*z;float g=max(R-length(h),0.),k=lp+2.*lb*z;z=min(akhir*1.02,z+2.*g/(k+sqrt(k*k+4.*lb*g)+1e-3));}h=p*z-B*z*z;return z;}
vec4 kain(vec2 k){float b=fract(k.x+.5);vec2 dx=dFdx(k),dy=dFdy(k),ex=vec2(dFdx(b),dx.y),ey=vec2(dFdy(b),dy.y);bool j=abs(dx.x)+abs(dy.x)>abs(ex.x)+abs(ey.x);if(j){dx=ex;dy=ey;}dx=aman(dx,4.);dy=aman(dy,4.);
 float la=tingkat(dx*vec2(2.,.075),dy*vec2(2.,.075)),lb=tingkat(dx*vec2(3.,.105),dy*vec2(3.,.105)),lc=tingkat(dx*vec2(9.,.030),dy*vec2(9.,.030));
 float x=textureLod(serat,k*vec2(2.,.075),la).r;vec2 w=vec2((x-.5)*.22,(x-.5)*.10);
 return vec4(x,textureLod(serat,k*vec2(3.,.105)+w+.3,lb).g,textureLod(serat,k*vec2(3.,.105)+w+vec2(.3,.336),lb).g,textureLod(serat,k*vec2(9.,.030)+w,lc).b);}
// jalan: jauh yang sudah ditempuh; depan: cahaya baru sampai di kedalaman ini; zE: jarak mulut.
vec3 terowongan(vec2 p,vec2 B,float zE,float jalan,float depan){
 const vec3 UNGU=vec3(.16,.09,.30),MAWARL=vec3(.95,.48,.56),EMASL=vec3(1.,.80,.62),PUTIH=vec3(1.,.90,.86);
 vec2 h;float z=min(tabung(p,B,1.,zE,h),zE);float s=z+jalan;vec4 n=kain(vec2(atan(h.y,h.x)/6.2831853+s*.021,s));
 float awan=smoothstep(.30,.80,n.x),urat=smoothstep(.42,.95,n.y),lekuk=clamp(.5+2.6*(n.y-n.z),0.,1.6);
 float ujung=exp(-(zE-z)*.16),redam=exp(-z*.040),sampai=.13+.87*smoothstep(depan-3.,depan+5.,z);
 vec3 c=mix(UNGU*.35,MAWARL,awan*urat)*(.10+.9*awan)*(.25+lekuk);c+=EMASL*urat*urat*lekuk*.50*(.35+awan);
 c+=PUTIH*pow(smoothstep(.55,.92,n.w),3.)*.55*(.3+awan);
 float g=abs(fract(s/7.)-.5)*7.;c+=mix(EMASL,MAWARL,.4)*(exp(-g*g*26.)*.75+exp(-g*2.6)*.16)*(.25+1.2*n.x*urat);        // cincin cahaya tiap 7 satuan
 c*=(redam*.68+ujung*1.15)*sampai*smoothstep(.0,1.6,z);
 // Selubung gas tipis yang lebih dekat: memberi kedalaman saat berbelok.
 float zd=tabung(p,B,.58,zE,h);if(zd<min(z,zE)){float sd=zd*1.+jalan*1.25;vec4 m=kain(vec2(atan(h.y,h.x)/6.2831853-sd*.028,sd*1.3+3.));float t=smoothstep(.52,.90,m.x)*smoothstep(.45,.95,m.y);
  c=mix(c,vec3(.05,.03,.08),t*.35*sampai)+mix(MAWARL,EMASL,m.y)*t*t*1.05*(exp(-zd*.06)*.5+exp(-(zE-zd)*.16))*smoothstep(depan-3.,depan+5.,zd)*smoothstep(.3,2.,zd);}
 return c;}
void main(){
 vec2 p=(gl_FragCoord.xy-.5*ukuran)/min(ukuran.x,ukuran.y);vec2 q=p-pusat;vec3 rd=normalize(vec3(q,-fokus));vec3 c;
 if(lorong>0.){
  float t=(-.9+sqrt(.81+5.*laju))/2.5,zE=1./mulut;                                         // detik pembuka, dari laju
  float b=1.-smoothstep(0.,1.05,t);vec2 B=.040*b*vec2(cos(.9+t*1.6),sin(.9+t*1.6));vec2 e=p-B*zE;float r=length(e),tepi=mulut;
  vec2 h;float z=tabung(p,B,.999,zE,h);
  if(r<tepi&&z>=zE*.995){float k=r/tepi;float lihat=atan(r,fokus),mata=mix(1.75*asin(min(k,.9999))/1.5708+.12*k,lihat,smoothstep(.55,2.2,mulut));vec2 d=r>1e-4?e/r:vec2(0.);
   c=langit(basis*vec3(d*sin(mata),-cos(mata)));c+=mix(PERAK,MAWAR,.45)*pow(k,26.)*1.0*smoothstep(2.4,.8,mulut);}
  else c=terowongan(p,B,zE,laju*9.,mix(26.,-6.,smoothstep(-.04,.34,t)));
  float dekat=z>=zE*.9?1.:exp(-(zE*.9-z)*.9);c+=mix(PERAK,MAWAR,.45)*1.25*exp(-abs(r-tepi)/(.005+.020*tepi))*smoothstep(tepi*.93,tepi,r)*dekat;
 }else c=langit(basis*rd);
 o=sandi(c);}
