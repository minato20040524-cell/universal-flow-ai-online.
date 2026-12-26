#version 300 es
// Ruang di antara dua aplikasi: gelap, berbintang, dengan satu bintang di tengah tempat keduanya bertemu.
precision highp float;
in vec2 u; out vec4 o;
uniform float k,jam,rasio,pudar,arah,datang; uniform vec3 warna;
float acak(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float bintang(vec2 p,float s){vec2 i=floor(p*s),f=fract(p*s)-.5;float h=acak(i);vec2 q=f-(vec2(acak(i+7.1),acak(i+3.7))-.5)*.7;float d=length(q);
  return step(.86,h)*exp(-d*d*(260.+500.*acak(i+1.3)))*(.35+.65*sin(jam*1.7+h*40.)*sin(jam*1.7+h*40.));}
void main(){
  vec2 p=vec2((u.x-.5)*rasio,u.y-.5);float r=length(p);
  float buka=smoothstep(0.,.25,k),inti=smoothstep(.66,1.,k),napas=.94+.06*sin(jam*4.);
  vec3 x=vec3(.031,.035,.043);
  vec2 q=p*(1.+.35*k);float a=.25*k*arah;q=mat2(cos(a),sin(a),-sin(a),cos(a))*q;
  x+=vec3(.85,.88,1.)*(bintang(q,16.)*.55+bintang(q+3.7,31.)*.35)*buka;
  x+=warna*(.20*exp(-r*r*9.)+.06*exp(-abs(p.y+p.x*.25)*7.))*buka*(1.-.55*inti);
  // Bintang temu: titik, lingkar halus, dan garis lensa mendatar.
  float t=inti*inti*napas;
  x+=(mix(warna,vec3(1.),.75)*exp(-r*r*5200.)*3.+warna*(.0016/(r*r+.0022))*smoothstep(.55,0.,r)*.75+mix(warna,vec3(1.),.4)*exp(-abs(p.y)*340.)*exp(-abs(p.x)*9.)*.85)*t;
  // Saat mekar, satu cincin cahaya meluas.
  float z=1.-k,l=z*1.5;x+=warna*(exp(-pow((r-l)/(.0022+.006*z),2.))*.75+exp(-abs(r-l)*26.)*.16)*datang*smoothstep(0.,.03,z)*smoothstep(.42,.08,z);
  x+=(acak(gl_FragCoord.xy)-.5)/255.;o=vec4(min(x,1.),1.)*pudar;}
