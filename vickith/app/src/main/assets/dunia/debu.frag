#version 300 es
precision highp float; in vec4 vW; out vec4 o; void main(){float r=length(gl_PointCoord-.5)*2.;float a=pow(max(0.,1.-r),2.2)*vW.a;o=vec4(sqrt(vW.rgb/8.)*a*1.6,0.);}
