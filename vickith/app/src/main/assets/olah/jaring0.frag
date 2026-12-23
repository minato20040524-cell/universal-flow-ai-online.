// Jaring HD, lapis 0. Angkanya hasil latihan; dibuat oleh tulis_jaring.py.
uniform sampler2D t;
layout(location=1) out vec4 o2;
ivec2 z;ivec2 k;float a(int x,int y){return dot(texelFetch(t,clamp(k+ivec2(x,y),ivec2(0),z),0).rgb,Y);}
void main(){z=textureSize(t,0)-1;k=ivec2(gl_FragCoord.xy);
vec4 r0=vec4(.0356,-.0046,.0215,.0368);
vec4 r1=vec4(.0323,.0655,-.0578,.0391);
{float a=a(-1,-1);r0+=vec4(.0990,.0149,.3936,.0338)*a;r1+=vec4(.0243,.0150,.1439,.3106)*a;}
{float a=a(0,-1);r0+=vec4(-.3304,.0616,.2403,-.1650)*a;r1+=vec4(.0072,-.0384,.5288,-.2826)*a;}
{float a=a(1,-1);r0+=vec4(-.1748,.0772,-.0314,.1195)*a;r1+=vec4(.1574,.1360,-.1208,-.0740)*a;}
{float a=a(-1,0);r0+=vec4(.0125,.1821,-.3073,.0256)*a;r1+=vec4(-.1386,-.0241,-.3024,.3781)*a;}
{float a=a(0,0);r0+=vec4(-.3906,-.5225,-.3377,.3980)*a;r1+=vec4(.4867,-.3071,.2603,-.0851)*a;}
{float a=a(1,0);r0+=vec4(.4306,.1104,-.0642,.3400)*a;r1+=vec4(-.3423,-.4064,-.0483,-.3560)*a;}
{float a=a(-1,1);r0+=vec4(-.0509,-.0381,-.0094,-.1983)*a;r1+=vec4(.1209,.0205,-.0596,-.0094)*a;}
{float a=a(0,1);r0+=vec4(.2689,.2595,.0488,-.4813)*a;r1+=vec4(-.0174,.3849,.0216,.0772)*a;}
{float a=a(1,1);r0+=vec4(.1361,-.0231,.0812,-.0723)*a;r1+=vec4(-.3254,.1816,-.0156,.0235)*a;}
o=r0;o2=r1;}
