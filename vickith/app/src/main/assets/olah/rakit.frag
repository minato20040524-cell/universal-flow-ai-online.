// Memperbesar gambar dengan kurva kubik lalu menambahkan serat halus temuan jaring. Hanya terangnya yang ditambah.
uniform sampler2D t,sisa;uniform float kuat;
vec4 bobot(float f){const float A=-.75;vec4 d=vec4(1.+f,f,1.-f,2.-f);return vec4(((A*d.x-5.*A)*d.x+8.*A)*d.x-4.*A,((A+2.)*d.y-(A+3.))*d.y*d.y+1.,((A+2.)*d.z-(A+3.))*d.z*d.z+1.,((A*d.w-5.*A)*d.w+8.*A)*d.w-4.*A);}
float r(ivec2 p,ivec2 z){p=clamp(p,ivec2(0),z*2-1);vec4 v=texelFetch(sisa,p/2,0);int k=(p.y%2)*2+p.x%2;return k==0?v.x:k==1?v.y:k==2?v.z:v.w;}
void main(){ivec2 z=textureSize(t,0);vec2 q=u*vec2(z)-.5,i=floor(q),f=q-i;vec4 x=bobot(f.x),y=bobot(f.y);vec3 c=vec3(0.);
 for(int b=0;b<4;b++)for(int a=0;a<4;a++)c+=texelFetch(t,clamp(ivec2(i)+ivec2(a,b)-1,ivec2(0),z-1),0).rgb*x[a]*y[b];
 vec2 g=u*vec2(z)*2.-.5,j=floor(g),h=g-j;ivec2 n=ivec2(j);
 float s=mix(mix(r(n,z),r(n+ivec2(1,0),z),h.x),mix(r(n+ivec2(0,1),z),r(n+ivec2(1,1),z),h.x),h.y);
 o=vec4(clamp(c+s*kuat,0.,1.),1.);}
