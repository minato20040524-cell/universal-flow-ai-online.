// Membersihkan bintik dan kotak kompresi: frame lama digeser mengikuti gerak, lalu dirata-rata hanya bila cocok.
uniform sampler2D f1,lalu,mundur,maju;uniform vec2 ukA,px;uniform float kuat,n;
void main(){vec4 z=texture(f1,u);vec3 c=z.rgb;vec3 ff=texture(mundur,u).xyz;vec2 v=ff.xy/ukA,q=u+v;
 float balik=length((v+texture(maju,q).xy/ukA)*ukA);vec3 h=texture(lalu,q).rgb;
 vec3 a=c,b=c,m=c;for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){if(i==0&&j==0)continue;vec3 x=texture(f1,u+vec2(i,j)*px).rgb;a=min(a,x);b=max(b,x);m+=x;}m/=9.;
 vec3 hj=clamp(h,a-n*.7,b+n*.7);float d=max(max(abs(h.r-c.r),abs(h.g-c.g)),abs(h.b-c.b));
 vec2 dl=step(vec2(0.),q)*step(q,vec2(1.));
 float w=kuat*exp(-d*d/(n*n*9.))*(1.-smoothstep(.8,2.5,balik))*dl.x*dl.y*(1.-smoothstep(.03,.07,ff.z));
 o=vec4(mix(c,hj,w),z.a);}
