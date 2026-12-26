#version 300 es
precision mediump float;in vec3 w;flat in float jenis;out vec4 o;
void main(){vec2 p=gl_PointCoord*2.-1.;float d=dot(p,p);if(d>1.)discard;float t=1.-d,k;
  if(jenis<.5){vec2 a=abs(p);k=exp(-d*42.)*1.2+t*t*(.62*exp(-a.x*22.)*exp(-a.y*3.6)+.62*exp(-a.y*22.)*exp(-a.x*3.6))+.05*t*t;}
  else k=exp(-d*7.)*t;
  o=vec4(min(w*k,1.),1.);}
