#version 150
in vec3 vP, vN, vW; centroid in vec4 vC; centroid in vec2 vUV, vL; in vec4 vSh, vLo; in float vGlow; out vec4 outColor;
uniform sampler2D uAtlas, uDepth; uniform sampler2DShadow uShMap, uLoMap; uniform int uLayer; uniform vec4 uHeld, uHit; uniform float uRad, uRain, uShOn;
//#common
float tap(sampler2DShadow m,vec4 c,float bias,float rad){ if(any(greaterThan(abs(c.xy),vec2(1.)))) return 1.; vec3 q=c.xyz*.5+.5; q.z-=bias; float a=h13(vec3(gl_FragCoord.xy,1.))*6.283,s=0.;
  for(int i=0;i<8;i++){ float f=(float(i)+.5)/8.; vec2 o=vec2(cos(a+float(i)*2.4),sin(a+float(i)*2.4))*sqrt(f)*rad; s+=texture(m,vec3(q.xy+o,q.z)); } return s/8.; }
void main(){
  if(gl_FragCoord.z>texelFetch(uDepth,ivec2(gl_FragCoord.xy),0).r+1e-7) discard;
  vec4 t=texture(uAtlas,vUV,-.6); if(uLayer==1&&t.a<.35) discard;
  vec3 N=normalize(vN), V=normalize(-vW), L=uSunDir; float sky=vL.y*vL.y, up=N.y*.5+.5; vec3 alb=lin(t.rgb*vC.rgb); float a=1.;
  float nl=max(dot(N,L),0.), sh=nl>0.? tap(uLoMap,vLo,.0012,.0035):1.; if(uShOn>.5&&nl>0.) sh*=tap(uShMap,vSh,.0011,.0016);
  if(uLayer==2){ float w=step(vC.b,.999)*step(t.a,.95); vec2 q=vP.xz*.55; vec3 n=normalize(N+w*vec3(vn(vec3(q,uTime*.7))-.5,0.,vn(vec3(q+9.,uTime*.6))-.5)*.35*step(.5,N.y));
    float fr=.03+.97*pow(clamp(1.-dot(n,V),0.,1.),5.); vec3 refl=env(reflect(-V,n),.05); float nl2=max(dot(n,L),0.); vec3 body=mix(soft(alb),alb,.62)*.78*(uSunCol*nl2*sh*.8+mix(uGndCol,uSkyCol,up)*sky*.9);
    outColor=vec4(mix(body,refl*sky,fr*w)+uSunCol*sh*pow(max(dot(reflect(-L,n),V),0.),180.)*3.*w,mix(t.a,.76,w)); outColor.rgb*=outColor.a; return; }
  vec3 c=uSunCol*nl*sh*smoothstep(.15,.8,vL.y)+mix(uGndCol*.75,soft(mix(uHorCol,uSkyCol,.6)),up)*sky*.95+vec3(.004);
  float b=pow(vL.x,2.6); c+=vec3(1.35,.66,.24)*b*(1.1+1.9*uNight);
  vec3 hd=uHeld.xyz-((vP-vec3(0.,.72,0.))/64.+vec3(0.,.72,0.)); c+=vec3(1.5,.82,.36)*1.5*uHeld.w*max(dot(N,normalize(hd))*.8+.2,0.)/(1.+dot(hd,hd)*1.1);
  c*=mix(1.,.82,uRain); vec3 o=alb*c; o+=alb*smoothstep(.985,1.,vL.x)*1.6*(.4+uNight);
  o+=vec3(1.6,1.0,.42)*vGlow*vGlow*1.5;
  if(uHit.w>0.){ float d=length(vP.xz-uHit.xz), k=abs(d-(2.2+.5*sin(uTime*3.))); o+=vec3(1.6,1.15,.55)*uHit.w*(exp(-k*k*5.)+.22*exp(-d*d*.2))*step(abs(vP.y-uHit.y),9.); }
  float rim=pow(clamp(1.-dot(N,V),0.,1.),3.); o+=rim*uSkyCol*.10*sky; outColor=vec4(clamp(o,0.,30.),a);
}
