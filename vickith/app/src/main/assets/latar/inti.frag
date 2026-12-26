#version 300 es
// Bintang di jantung permata, sama dengan bintang perpindahan ke Velkith.
precision highp float;in vec2 u;out vec4 o;uniform vec2 ukuran;uniform vec4 permata;uniform vec3 warna;uniform float jam,kuat;
void main(){vec2 p=(vec2(u.x,1.-u.y)*ukuran-permata.xy)/permata.z;float r=length(p);if(r>.9)discard;float n=.94+.06*sin(jam*4.);
 vec3 x=mix(warna,vec3(1.),.75)*exp(-r*r*2600.)*2.4+warna*(.0020/(r*r+.0030))*smoothstep(.85,0.,r)*.55+mix(warna,vec3(1.),.4)*(exp(-abs(p.y)*190.)*exp(-abs(p.x)*6.5)+.5*exp(-abs(p.x)*190.)*exp(-abs(p.y)*10.))*.8;
 o=vec4(min(x*n*kuat,1.),0.);}
