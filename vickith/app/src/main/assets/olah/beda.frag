// Selisih dua frame per petak, disimpan 16 bit dalam dua saluran.
uniform sampler2D a,b;
void main(){float s=0.;vec2 q=floor(u*16.)/16.;for(int j=0;j<12;j++)for(int i=0;i<12;i++){vec2 p=q+(vec2(i,j)+.5)/192.;s+=abs(texture(a,p).r-texture(b,p).r);}s=min(s/144.,.999)*255.;o=vec4(floor(s)/255.,fract(s),0.,1.);}
