#version 300 es
precision highp float; in vec2 u; out vec4 o; uniform sampler2D serat;
// Awan antariksa hanya bergantung arah pandang, jadi dihitung sekali saat aplikasi dibuka lalu dibaca dari peta.
void main(){float b=(u.x-.5)*6.2831853,l=(u.y-.5)*3.14159265;vec3 d=vec3(cos(l)*cos(b),sin(l),cos(l)*sin(b)),w3=pow(abs(d),vec3(6.));w3/=w3.x+w3.y+w3.z;const float t=.5;
 vec4 f=textureLod(serat,d.yz*.16,t)*w3.x+textureLod(serat,d.xz*.16+.3,t)*w3.y+textureLod(serat,d.xy*.16+.6,t)*w3.z,m=textureLod(serat,d.yz*.37+.2,t)*w3.x+textureLod(serat,d.xz*.37+.5,t)*w3.y+textureLod(serat,d.xy*.37+.8,t)*w3.z;
 o=vec4(sqrt(smoothstep(.40,.85,f.r*.65+m.r*.35)*mix(vec3(.010,.016,.045),vec3(.060,.022,.050),m.g)*(.4+1.3*m.r)*8.),1.);}
