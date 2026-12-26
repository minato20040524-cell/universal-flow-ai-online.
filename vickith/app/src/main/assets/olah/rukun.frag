// Median vektor berbobot: gerak yang sendirian ikut tetangganya, batas benda tetap tajam.
uniform sampler2D t,A;uniform vec2 px;uniform float s;
void main(){vec3 f[13];float w[13];float y=texture(A,u).r;
 vec2 K[13]=vec2[13](vec2(0.),vec2(-1.,0.),vec2(1.,0.),vec2(0.,-1.),vec2(0.,1.),vec2(-1.,-1.),vec2(1.,-1.),vec2(-1.,1.),vec2(1.,1.),vec2(-2.,0.),vec2(2.,0.),vec2(0.,-2.),vec2(0.,2.));
 for(int i=0;i<13;i++){vec2 q=u+K[i]*px;f[i]=texture(t,q).xyz;float d=texture(A,q).r-y;w[i]=exp(-d*d*180.)/(.006+f[i].z);}
 float b=1e9;vec3 h=f[0];for(int i=0;i<13;i++){float c=0.;for(int j=0;j<13;j++)c+=w[j]*min(length(f[i].xy-f[j].xy)*s,8.);if(c<b){b=c;h=f[i];}}
 // Rata-rata hanya dengan tetangga yang searah.
 vec3 r=vec3(0.);float n=0.;for(int i=0;i<13;i++){float k=w[i]*exp(-length(f[i].xy-h.xy)*s*2.);r+=f[i]*k;n+=k;}o=vec4(r/max(n,1e-6),1.);}
