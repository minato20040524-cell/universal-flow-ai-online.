#version 300 es
precision highp float;
layout(location=0) in vec3 titik; layout(location=1) in vec3 normal; layout(location=2) in float nomor;
uniform mat4 letak[12]; uniform vec2 ukuran; uniform float fokus; uniform float nyala[12]; out vec3 vP, vN, vL; flat out vec2 vI; // nomor keping dan nyalanya
void main(){int i=clamp(int(nomor+.5),0,11);vec4 p=letak[i]*vec4(titik,1.);vP=p.xyz;vL=titik;vN=mat3(letak[i])*normal;vI=vec2(float(i),nyala[i]);float m=min(ukuran.x,ukuran.y);
 gl_Position=vec4(p.x*fokus*2.*m/ukuran.x,p.y*fokus*2.*m/ukuran.y,-p.z*1.0002-.02,-p.z);}
