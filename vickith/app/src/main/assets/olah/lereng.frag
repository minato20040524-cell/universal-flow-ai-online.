// Terang beserta kemiringannya: bahan pelacak gerak.
uniform sampler2D t;uniform vec2 px;
float a(float x,float y){return texture(t,u+vec2(x,y)*px).r;}
void main(){float l=a(-1.,0.),r=a(1.,0.),d=a(0.,-1.),h=a(0.,1.);float p=a(-1.,-1.),q=a(1.,-1.),v=a(-1.,1.),w=a(1.,1.);
 o=vec4(a(0.,0.),(2.*(r-l)+q-p+w-v)/8.,(2.*(h-d)+v-p+w-q)/8.,1.);}
