// Terang gambar dalam ukuran kecil, dirata-rata supaya tidak berkedip.
uniform sampler2D t;uniform vec2 px;
void main(){float s=0.;for(int j=0;j<4;j++)for(int i=0;i<4;i++)s+=dot(texture(t,u+(vec2(i,j)-1.5)*px*.25).rgb,Y);o=vec4(s/16.);}
