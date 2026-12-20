#version 150
in vec3 vP, vN, vW; in vec4 vT; centroid in vec2 vUV; in vec4 vLo; out vec4 outColor;
uniform sampler2D uAlb, uNrm, uOrm, uDepth; uniform sampler2DShadow uLoMap; uniform float uS, uThin, uGlow, uOuter, uReveal, uSkyVis, uSweep, uCore, uGrow; uniform vec4 uHeld;
//#common
float tap(vec4 c,float bias){ if(any(greaterThan(abs(c.xy),vec2(1.)))) return 1.; vec3 q=c.xyz*.5+.5; q.z-=bias; float a=h13(vec3(gl_FragCoord.xy,1.))*6.283,s=0.;
  for(int i=0;i<10;i++){ float f=(float(i)+.5)/10.; vec2 o=vec2(cos(a+float(i)*2.4),sin(a+float(i)*2.4))*sqrt(f)*.0038; s+=texture(uLoMap,vec3(q.xy+o,q.z)); } return s/10.; }
void main(){
  if(gl_FragCoord.z>texelFetch(uDepth,ivec2(gl_FragCoord.xy),0).r+1e-7) discard;
  if(uSweep<1.){ float a=abs(atan(vP.x,-(vP.y-.72)))/3.14159265; if(a>uSweep) discard; }
  if(uGrow<1.&&vP.y>uGrow*2.6-.1) discard;
  vec4 al=texture(uAlb,vUV); vec3 orm=texture(uOrm,vUV).rgb, nm=texture(uNrm,vUV).xyz*2.-1.; vec3 V=normalize(-vW), G=normalize(vN); bool back=dot(G,V)<0.; if(back) G=-G;
  vec3 T=vT.xyz-G*dot(vT.xyz,G); T=dot(T,T)<1e-8?vec3(1.,0.,0.):normalize(T); vec3 B=cross(normalize(vN),T)*vT.w; nm.xy*=1.25; vec3 N=normalize(T*nm.x+B*nm.y+G*nm.z);
  vec3 alb=lin(al.rgb)*mix(.80,.66,step(.01,uThin)), L=uSunDir; float rough=clamp(orm.g,.08,1.), met=orm.b, ao=orm.r, nl=max(dot(N,L),0.), sh=tap(vLo,.0009);
  vec3 amb=mix(uGndCol,soft(mix(uHorCol,uSkyCol,.65)),N.y*.5+.5), H=normalize(L+V); float a2=rough*rough; a2*=a2; float nh=max(dot(N,H),0.), nv=max(dot(N,V),.001), dd=nh*nh*(a2-1.)+1.;
  vec3 F0=mix(vec3(.045),alb,met), F=F0+(1.-F0)*pow(clamp(1.-dot(H,V),0.,1.),5.); float D=a2/(3.1416*dd*dd), k=(rough+1.)*(rough+1.)/8., Vis=.25/((nl*(1.-k)+k)*(nv*(1.-k)+k));
  vec3 c=alb*(1.-met)*(uSunCol*nl*sh+amb*ao*1.0);
  c+=uSunCol*sh*nl*min(D*Vis,12.)*F; vec3 Fe=F0+(max(vec3(1.-rough),F0)-F0)*pow(clamp(1.-nv,0.,1.),5.); c+=env(reflect(-V,N),rough)*Fe*ao*mix(.65,1.,met);
  if(uThin>0.){ float bl=max(dot(-N,L),0.); vec3 tr=pow(alb,vec3(1.5))*vec3(1.1,.80,.66); float far=mix(1.,.35+.65*sh,1.); c+=tr*uSunCol*(bl*.62*far+pow(max(dot(-V,L),0.),6.)*.9*far)*uThin; c+=alb*amb*.12*uThin; }
  c*=uSkyVis; vec3 hd=uHeld.xyz-vP; c+=alb*vec3(1.4,.75,.32)*uHeld.w*max(dot(N,normalize(hd))*.75+.25,0.)/(1.+dot(hd,hd)*1.6);
  float core=uCore/(.10+dot(vP-vec3(0.,.16,0.),vP-vec3(0.,.16,0.))*2.6); vec3 cd=normalize(vec3(0.,.30,0.)-vP); c+=alb*vec3(1.5,.86,.34)*core*(max(dot(N,cd),0.)+(uThin>0.?.55*max(dot(-N,cd),0.)+.12:0.))*ao;
  c+=al.a*uGlow*(uThin>0.?vec3(1.0,.55,.42):vec3(1.7,1.1,.42));
  float al2=1.; if(uOuter>.5){ float d=length(vW), y=vW.y+10.*(fbm(vec3(vW.xz*.013+uTime*.010,7.))-.5)*2.; al2=uReveal*exp(-max(d-70.,0.)*.0026)*mix(.05,1.,smoothstep(-2.,40.,y)); c=mix(c*.80,soft(uHorCol)*1.02,.42*(1.-exp(-max(d-60.,0.)*.004))); }
  if(any(isnan(c))) c=vec3(0.); outColor=vec4(clamp(c,0.,30.)*al2,al2);
}
