// Rata-rata keraguan gerak per petak.
uniform sampler2D t;
void main(){float s=0.;vec2 q=floor(u*16.)/16.;for(int j=0;j<8;j++)for(int i=0;i<8;i++)s+=min(1.,texture(t,q+(vec2(i,j)+.5)/128.).z);s=min(s/64.,.999)*255.;o=vec4(floor(s)/255.,fract(s),0.,1.);}
