#version 300 es
precision highp float; in float vT; out vec4 o; uniform vec3 warna; uniform float pudar;
void main(){vec2 p=gl_PointCoord*2.-1.;float d=dot(p,p);o=vec4(mix(warna,vec3(1.),.55)*exp(-d*4.5)*vT*pudar,0.);}
