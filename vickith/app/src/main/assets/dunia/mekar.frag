#version 300 es
precision highp float; in vec2 u; out vec4 o; uniform sampler2D asal; uniform vec2 langkah; uniform float ambang;
// Mengecilkan sambil mengaburkan; tingkat pertama hanya mengambil yang benar-benar terang.
vec3 a(vec2 d){vec3 c=texture(asal,u+d*langkah).rgb;c*=c;if(ambang>0.){float l=max(c.r,max(c.g,c.b))*8.;c*=smoothstep(ambang,ambang*3.,l);}return c;}
void main(){vec3 c=a(vec2(0.))*.20;c+=(a(vec2(1.,1.))+a(vec2(-1.,1.))+a(vec2(1.,-1.))+a(vec2(-1.,-1.)))*.125;c+=(a(vec2(2.2,0.))+a(vec2(-2.2,0.))+a(vec2(0.,2.2))+a(vec2(0.,-2.2)))*.075;o=vec4(sqrt(c),1.);}
