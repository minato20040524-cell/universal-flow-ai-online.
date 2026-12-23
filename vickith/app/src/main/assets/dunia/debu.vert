#version 300 es
precision highp float; uniform vec2 ukuran; uniform float fokus, jam; uniform vec3 geser; uniform mat3 basis; uniform vec4 percik[4]; out vec4 vW;
float h(float n){return fract(sin(n*12.9898)*43758.5453);}
void main(){float i=float(gl_VertexID);vec3 p;float a,z;
 if(gl_VertexID<260){vec3 q=vec3(h(i),h(i+300.),h(i+700.))*9.;p=transpose(basis)*(mod(q-geser,9.)-4.5);p.z-=1.;z=.006+.010*h(i+50.);a=.55*smoothstep(-6.,-3.,p.z)*smoothstep(-.5,-1.4,p.z);vW=vec4(mix(vec3(1.,.72,.76),vec3(.8,.88,1.),h(i+9.)),a);}
 else{int k=(gl_VertexID-260)/90;float s=percik[k].w,b=float(gl_VertexID);if(s<=0.||s>=1.){gl_Position=vec4(2.);gl_PointSize=0.;return;}
  vec3 d=normalize(vec3(h(b),h(b+31.),h(b+77.))*2.-1.);float e=1.-pow(1.-s,3.);p=percik[k].xyz+d*(.12+1.1*h(b+5.))*e+vec3(0.,-.25*s*s,0.);z=.010*(1.-s)*(.4+h(b+3.));vW=vec4(mix(vec3(1.),vec3(1.,.66,.72),h(b+4.)),1.6*(1.-s));}
 float m=min(ukuran.x,ukuran.y);gl_Position=vec4(p.x*fokus*2.*m/ukuran.x,p.y*fokus*2.*m/ukuran.y,-p.z*1.0002-.02,-p.z);float px=z*fokus*m/max(.2,-p.z)*2.;vW.a*=min(1.,px*px/4.);gl_PointSize=clamp(px,2.,m*.03);}
