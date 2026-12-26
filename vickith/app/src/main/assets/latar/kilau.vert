#version 300 es
// Kilau kristal dan serbuk yang melayang: satu titik per butir. Yang sedang padam tidak digambar sama sekali.
precision highp float;precision highp sampler2D;
layout(location=0) in vec4 t;layout(location=1) in vec4 r;out vec3 w;flat out float jenis;
uniform sampler2D peta;uniform vec2 ukuran,miring;uniform vec4 bingkai;uniform float jam,angin,guncang,redup,opasitas,terang,lebar;
void main(){
  float rasio=ukuran.x/ukuran.y,k,besar;vec2 s;jenis=t.w;
  if(t.w<.5){
    // Bidang kristal menangkap cahaya saat sudutnya pas, jadi kilaunya berpindah mengikuti kemiringan.
    float d=textureLod(peta,t.xy,0.).r;vec2 p=t.xy-miring*vec2(.42,.36)*(d-.28);
    s=((p-vec2(.5,.66)-miring*vec2(.52,.42))*vec2(1.,1.125)+bingkai.xy*vec2(1.,1.))*bingkai.z/.90;
    float a=.5+.5*sin(r.x*6.283+dot(miring,vec2(190.,150.)*(.7+.6*r.w))+jam*(.4+.35*r.y));a*=a;a*=a;a*=a;k=t.z*a*a*(1.+2.2*guncang);besar=(.016+.020*r.z)*(.75+.5*a);w=mix(vec3(1.),vec3(1.,.80,.86),r.y)*1.25;
  }else{
    // Serbuk: makin dekat makin besar dan makin jauh bergesernya.
    float L=t.z,tinggi=1./rasio+.1;s=vec2(t.x*1.1+.03*sin(angin*.11+L*9.+t.y*7.),t.y*tinggi+angin*.012*(1.+L*2.))-miring*(.9+1.9*L);
    s=vec2(fract(s.x/1.1),fract(s.y/tinggi))*vec2(1.1,tinggi)-vec2(.55,tinggi*.5);
    float a=.5+.5*sin(jam*(.6+1.6*r.x)+r.y*40.+dot(miring,vec2(60.,40.)));k=(.15+.85*a*a)*(.30+.22*L)*(.75+2.*guncang);besar=.007+.012*r.z*r.z+.030*L*L;w=mix(vec3(.86,.88,1.),vec3(1.,.82,.87),step(.72,L));
  }
  w*=k*opasitas*min(terang,1.2)*redup;gl_PointSize=max(3.,besar*lebar);
  gl_Position=k<.012?vec4(3.,3.,0.,1.):vec4(s.x*2.,-s.y*rasio*2.,0.,1.);}
