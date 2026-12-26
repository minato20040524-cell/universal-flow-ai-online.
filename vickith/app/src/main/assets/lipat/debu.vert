#version 300 es
// Serbuk kristal yang ikut tersedot atau tersebar.
precision highp float;
uniform float k,rasio,tinggi,arah; uniform vec2 asal; out float vT;
float h(float n){return fract(sin(n*127.1)*43758.5453);}
void main(){
  float i=float(gl_VertexID);vec2 u=vec2(h(i),h(i+71.));float jauh=length((u-asal)*vec2(rasio,1.));
  float f=clamp((k*1.75-.42*jauh-.25*h(i+13.)),0.,1.),e=f*f*(3.-2.*f);
  vec2 p=vec2((u.x-.5)*rasio,.5-u.y);float s=2.6*e*arah;p=mat2(cos(s),sin(s),-sin(s),cos(s))*p*(1.-e);
  float z=.45*sin(3.14159*f)*(h(i+29.)-.25),w=(1.7-z)/1.7;vT=sin(3.14159*f)*(.35+.65*h(i+5.));
  gl_Position=vec4(p.x*2./rasio,p.y*2.,-z*.5*w,w);gl_PointSize=tinggi*(.0022+.0050*h(i+43.)*h(i+17.))/w;}
