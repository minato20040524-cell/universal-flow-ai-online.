#version 300 es
// Latar hidup: satu lukisan dengan kedalaman. Kepala, cincin, dan ruang di belakangnya bergeser berbeda saat HP dimiringkan.
precision highp float;precision highp sampler2D;
in vec2 u;out vec4 o;
uniform sampler2D foto,peta;uniform vec2 ukuran,miring;uniform vec4 bingkai;uniform float jam,angin,guncang,redup,opasitas,terang;
float acak(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float riak(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(acak(i),acak(i+vec2(1.,0.)),f.x),mix(acak(i+vec2(0.,1.)),acak(i+1.),f.x),f.y);}
const vec3 MALAM=vec3(.032,.038,.052);
// Serbuk kristal: tiap lapis punya jarak sendiri, jadi ikut bergeser dengan kecepatan berbeda.
float serbuk(vec2 p,float s,float dalam,float n){p+=miring*dalam;p.y-=angin*.012*(1.+n);p.x+=.03*sin(angin*.11+n*2.+p.y*3.);vec2 q=p*s,i=floor(q),f=fract(q)-.5;float h=acak(i+n*17.);
 vec2 t=(vec2(acak(i+3.1),acak(i+8.7))-.5)*.62;float d=length(f-t),k=.5+.5*sin(jam*(.6+1.6*acak(i+5.))+h*40.+dot(miring,vec2(60.,40.)));return step(.80,h)*exp(-d*d*(150.+520.*acak(i+1.9)))*(.15+.85*k*k);}
void main(){
  float r=ukuran.x/ukuran.y;vec2 s=vec2(u.x-.5,(.5-u.y)/r);
  // Layar ke lukisan: lebar layar memuat 0.90 lebar lukisan pada zoom satu; HP pendek dan tablet menutup menurut tingginya.
  float muat=.90*max(1.,.45/r*.0+1.)/bingkai.z;vec2 p=vec2(.5,.66)+(s*muat-bingkai.xy)*vec2(1.,1./1.125);
  vec2 g=miring*vec2(.42,.36);p+=miring*vec2(.52,.42);float d=.45;vec2 q=p;
  for(int i=0;i<4;i++){d=texture(peta,q).r;q=p+g*(d-.28);}
  vec3 m=texture(peta,q).rgb;
  // Cincin bergetar dan retakannya merenggang saat HP digoyang.
  vec2 kp=floor(p*vec2(1.,1.125)*30.+riak(p*9.)*2.);vec2 pc=p+g*.10+vec2(riak(p*26.+jam*.9)-.5,riak(p*26.+9.-jam*.8)-.5)*.0014+(vec2(acak(kp),acak(kp+4.))-.5)*.062*guncang;
  float c0=texture(peta,pc).g,c=max(m.g*(1.-guncang*.5),c0*step(m.r,.5));q=mix(q,pc,clamp(c*1.4,0.,1.));
  vec2 pecah=(q-vec2(.5,.38))*.006*guncang;vec3 x=vec3(texture(foto,q+pecah).r,texture(foto,q).g,texture(foto,q-pecah).b);
  // Di luar lukisan: ruangnya diteruskan dengan warna yang sama, tubuh menghilang ke gelap.
  float bawah=smoothstep(1.,.62,q.y);vec2 tepi=clamp(q,vec2(.02),vec2(.98));float luar=length((q-tepi)*vec2(1.,1.125));
  vec3 ruang=MALAM*(1.25-.5*length(s*vec2(1.,.55)));vec3 teruskan=mix(ruang,textureLod(foto,tepi,6.5).rgb,exp(-luar*4.2));
  x=mix(teruskan,x,smoothstep(.0,-.05,max(max(-q.x,q.x-1.),-q.y)));x=mix(ruang,x,bawah);
  float y=dot(x,vec3(.3,.59,.11));
  // Cahaya cincin: menyala pelan, kadang berdenyut di satu ruas.
  float ruas=riak(vec2(atan(q.y-.19,q.x-.49)*2.2,jam*.7)),nyala=c*(.35+.75*ruas*ruas+1.8*guncang);x+=vec3(1.,.93,.92)*nyala*(.10+.62*y);
  vec2 h=(p-vec2(.493,.19))*vec2(1.,1.125);float lingkar=abs(length(h*vec2(1.,2.45))-.228);x+=vec3(.62,.60,.78)*exp(-lingkar*15.)*(.050+.030*sin(jam*.8)+.22*guncang)*(1.-.6*m.r);
  // Kilau di kristal: berpindah dari sisi ke sisi mengikuti kemiringan, seperti batu sungguhan.
  if(m.b>.02){vec2 k=mat2(.8,.6,-.6,.8)*q*vec2(1.,1.125)*66.;vec2 i=floor(k);float a=acak(i)*6.283,t=.5+.5*sin(a+dot(miring,vec2(210.,170.))+jam*.55+riak(k*.23)*7.);vec2 f=fract(k)-.5-(vec2(acak(i+2.),acak(i+6.))-.5)*.72;
   float bintang=exp(-dot(f,f)*90.)+.7*exp(-abs(f.x)*36.)*exp(-abs(f.y)*8.)+.7*exp(-abs(f.y)*36.)*exp(-abs(f.x)*8.);
   x+=mix(vec3(1.),vec3(1.,.80,.86),acak(i+4.))*m.b*smoothstep(.10,.42,y)*pow(t,14.)*(bintang*1.15+.05)*(1.+2.5*guncang)*step(.66,acak(i+11.));
   x+=vec3(.75,.80,1.)*m.b*y*.16*pow(.5+.5*sin(q.x*26.+q.y*14.-jam*.6+miring.x*70.),6.);}
  vec3 deb=vec3(.86,.88,1.)*(serbuk(s,9.,1.6,1.)*.50+serbuk(s,17.,.9,2.)*.34)+vec3(1.,.82,.87)*serbuk(s,5.,2.6,3.)*.42;x+=deb*(.75+2.2*guncang);
  x=mix(ruang,x,opasitas)*terang*redup;
  // Terang tinggi digulung halus supaya tidak pernah pecah menjadi putih datar.
  vec3 z=max(x-.75,0.);x=min(x,.75)+z/(1.+z*2.4);x+=(acak(gl_FragCoord.xy+fract(jam)*61.)-.5)/255.*1.5;o=vec4(x,1.);}
