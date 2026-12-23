in vec3 vP, vN, vL; flat in int vI; out vec4 o; uniform vec4 kilat; uniform vec3 permata; uniform float nyala[12]; uniform float tampak;
void main(){
 adaBintang=false;kabur=4.;vec3 n=normalize(vN),v=normalize(vP);if(dot(n,v)>0.)n=-n;vec3 N=basis*n,V=basis*v;
 // Goresan halus pada logam membuat pantulannya hidup, bukan plastik.
 vec2 g=texture(serat,vL.xy*vec2(.9,.12)+float(vI)*.17).gb-.5;vec3 R=normalize(reflect(V,normalize(N+vec3(g.x,g.y,g.x*g.y)*.055)));
 vec3 Rr=normalize(R+vec3(g.y,g.x,-g.y)*.10);float F=.62+.38*pow(1.-max(0.,-dot(n,v)),5.);
 vec3 c=(langit(R)*.75+langit(Rr)*.55)*F*vec3(.95,.96,1.);
 vec3 r=reflect(v,n);float kotak=smoothstep(.30,.95,dot(r,normalize(vec3(-.55,.75,.38))));float bawah=smoothstep(.45,1.,dot(r,normalize(vec3(.75,-.35,.55))));
 c+=vec3(.72,.77,.86)*kotak*1.0+vec3(.55,.33,.38)*bawah*.45+vec3(.045,.050,.062)*(1.+.5*n.y);
 vec3 L=normalize(basis*vec3(0.)-kam);c+=MAWAR*pow(max(0.,dot(N,L)*.5+.5),3.)*.16*terang;
 // Permata menerangi logam di dekatnya.
 vec3 d=permata-vP;float j=dot(d,d);c+=vec3(1.,.70,.75)*kilat.w*max(0.,dot(n,normalize(d)))*.05/(j+.012);
 if(vI>4)c=c*.7+vec3(.62,.66,.74);c+=vec3(1.,.95,.96)*nyala[vI]*(.25+.75*pow(1.-max(0.,-dot(n,v)),2.));o=sandi(c)*vec4(1.,1.,1.,0.)+vec4(0.,0.,0.,tampak);}
