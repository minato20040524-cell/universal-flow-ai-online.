in vec3 vP, vN, vL; flat in vec2 vI; out vec4 o; uniform vec4 kilat; uniform float depan, tampak;
void main(){
 adaBintang=false;kabur=9.;vec3 n=normalize(vN),v=normalize(vP);float a=abs(dot(n,v));if(dot(n,v)>0.)n=-n;vec3 V=basis*v,N=basis*n;float F=.05+.95*pow(1.-a,3.5);
 vec3 r=reflect(v,n);float kotak=smoothstep(.62,.97,dot(r,normalize(vec3(-.5,.8,.35))))+.35*smoothstep(.80,.99,dot(r,normalize(vec3(.7,.1,.7))));
 vec3 c=langit(reflect(V,N))*F*.9+vec3(1.,.96,.97)*kotak*.55;
 // Cahaya di dalam permata: inti yang terang, lebih dalam warnanya ke ujung bawah, tiap faset membias berbeda.
 float faset=.45+.55*fract(sin(dot(floor(vN*3.+.5),vec3(12.9,78.2,37.7)))*43758.5);float inti=exp(-dot(vL-vec3(0.,.04,0.),vL-vec3(0.,.04,0.))*60.);
 vec3 dalam=mix(vec3(.52,.16,.27),vec3(.95,.50,.56),smoothstep(-.2,.12,vL.y));c+=dalam*(.10+.30*faset)*(.6+.4*kilat.w);
 c+=langit(refract(V,N,.66)).rgb*vec3(1.,.72,.78)*.35;c+=vec3(1.,.86,.88)*kilat.w*inti*(.35+.9*a);c+=vec3(1.,.90,.92)*F*.22;
 o=vec4(sandi(c).rgb,(depan>.5?.66+.34*F:.92)*tampak);}
