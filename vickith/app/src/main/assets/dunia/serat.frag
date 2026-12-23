#version 300 es
precision highp float; in vec2 u; out vec4 o;
float h(vec2 p,float n){p=mod(p,n);vec3 q=fract(vec3(p.xyx)*.1031+n*.017);q+=dot(q,q.yzx+33.33);return fract((q.x+q.y)*q.z);}
float d(vec2 p,float n){vec2 i=floor(p),f=fract(p);f=f*f*f*(f*(f*6.-15.)+10.);return mix(mix(h(i,n),h(i+vec2(1,0),n),f.x),mix(h(i+vec2(0,1),n),h(i+vec2(1,1),n),f.x),f.y);}
float awan(vec2 p,float n){float a=.5,s=0.;for(int i=0;i<6;i++){s+=a*d(p*n,n);n*=2.;a*=.52;}return s/.97;}
float bubung(vec2 p,float n){float a=.5,s=0.;for(int i=0;i<6;i++){s+=a*(1.-abs(2.*d(p*n+n,n)-1.));n*=2.;a*=.5;}return s;}
void main(){vec2 w=vec2(awan(u,3.),awan(u+.37,3.))*.22;o=vec4(awan(u+w,4.),bubung(u+w*.6,5.)*1.05-.12,awan(u.yx+.5,16.),1.);}
