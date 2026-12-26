#version 300 es
// Tempat hasil: gambar asli yang masih samar, dan tepi yang menyala sejauh kemajuan sebenarnya.
precision highp float;precision highp sampler2D;
in vec2 u;out vec4 o;
uniform sampler2D asli;uniform vec2 ukuran;uniform vec4 kotak;uniform float maju,jam,muncul,sudut,rapat,penuh;
float sdf(vec2 p,vec2 b,float r){vec2 q=abs(p)-b+r;return length(max(q,0.))+min(max(q.x,q.y),0.)-r;}
void main(){
  vec2 p=vec2(u.x,1.-u.y)*ukuran,c=kotak.xy+kotak.zw*.5,b=kotak.zw*.5,q=p-c;float d=sdf(q,b,sudut);if(d>rapat*26.)discard;
  vec3 a=texture(asli,(p-kotak.xy)/kotak.zw).rgb;float y=dot(a,vec3(.3,.59,.11));float isi=smoothstep(.5,-.5,d);
  vec3 x=mix(vec3(y),a,.25)*.26+vec3(.02,.022,.03);float garis=(p.y-kotak.y)/kotak.w,sapu=fract(jam*.22)*1.3-.15;x+=vec3(1.,.80,.84)*.16*exp(-abs(garis-sapu)*22.)*step(garis,sapu);
  vec4 k=vec4(x,1.)*isi*.965;
  // Keliling dari tengah atas, searah jarum jam.
  float s=b.x*2.,t=b.y*2.,l;vec2 n=q/b;if(-n.y>=abs(n.x))l=q.x>=0.?q.x:s*2.+t*2.+q.x;else if(n.x>=abs(n.y))l=b.x+q.y+b.y;else if(n.y>=abs(n.x))l=b.x+t+(b.x-q.x);else l=b.x+t+s+(b.y-q.y);
  float kel=2.*(s+t),f=l/kel,ya=smoothstep(.004,-.004,f-maju)*step(.0005,maju);ya=max(ya,penuh);
  float tepi=exp(-abs(d)/(rapat*.75)),pijar=exp(-abs(d)/(rapat*5.)),kepala=exp(-abs(l-maju*kel)/(rapat*16.))*step(.0005,maju)*(1.-penuh);
  vec3 w=mix(vec3(1.,.77,.80),vec3(1.),.5+.5*sin(f*19.+jam*2.));vec3 z=vec3(.75,.78,.86)*tepi*.22+w*(tepi*1.05+pijar*.24)*ya+vec3(1.,.92,.93)*(pijar*1.0+tepi)*kepala*(.8+.2*sin(jam*9.));
  z+=w*penuh*pijar*.5;o=vec4(min(k.rgb+z,1.)*muncul,max(k.a,max(max(z.r,z.g),z.b)*.6)*muncul);}
