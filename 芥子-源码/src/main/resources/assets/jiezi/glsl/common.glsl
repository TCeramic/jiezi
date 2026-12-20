uniform vec3 uSunDir, uSunCol, uSkyCol, uHorCol, uGndCol;
uniform float uTime, uNight;
float h13(vec3 p){ p=fract(p*.1031); p+=dot(p,p.zyx+31.32); return fract((p.x+p.y)*p.z); }
float vn(vec3 p){ vec3 i=floor(p),f=fract(p); f=f*f*(3.-2.*f);
  return mix(mix(mix(h13(i),h13(i+vec3(1,0,0)),f.x),mix(h13(i+vec3(0,1,0)),h13(i+vec3(1,1,0)),f.x),f.y),
             mix(mix(h13(i+vec3(0,0,1)),h13(i+vec3(1,0,1)),f.x),mix(h13(i+vec3(0,1,1)),h13(i+vec3(1,1,1)),f.x),f.y),f.z); }
float fbm(vec3 p){ float a=.5,s=0.; for(int i=0;i<4;i++){ s+=a*vn(p); p=p*2.03+17.; a*=.5; } return s; }
vec3 lin(vec3 c){ return pow(max(c,vec3(0.)),vec3(2.2)); }
vec3 soft(vec3 c){ return mix(vec3(dot(c,vec3(.30,.55,.15))),c,.50); }
vec3 env(vec3 d,float rough){ float h=d.y; vec3 c=mix(soft(uHorCol),mix(soft(uSkyCol),uSkyCol,.5),pow(clamp(h,0.,1.),.5)); c=mix(c,uGndCol,smoothstep(.08+rough*.3,-.25-rough*.4,h));
  float s=max(dot(d,uSunDir),0.); return c+uSunCol*(pow(s,mix(420.,10.,rough))*mix(7.,.35,rough)); }
// 外面的世界隔着空气：越远越淡，流云成带
float veil(vec3 rel,float seed){ float d=length(rel); float a=exp(-max(d-70.,0.)*.0019); float m=fbm(vec3(rel.xz*.0075+uTime*.006,rel.y*.028+seed)); float band=smoothstep(.46,.78,m+.16*exp(-pow((rel.y-26.)/26.,2.))); return a*(1.-.72*band*smoothstep(60.,190.,d)); }
