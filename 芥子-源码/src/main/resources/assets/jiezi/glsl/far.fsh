#version 150
in vec2 uv; out vec4 outColor; uniform sampler2D uTex, uZ; uniform mat4 uInv; uniform float uReveal; uniform vec4 uLamp;
//#common
vec3 at(vec2 u){ vec4 q=uInv*vec4(u*2.-1.,texture(uZ,u).r*2.-1.,1.); return q.xyz/q.w; }
void main(){
  vec4 c=texture(uTex,uv); if(c.a<.01) discard; float z=texture(uZ,uv).r; vec3 p=at(uv); float d=length(p); vec2 e=1./vec2(textureSize(uTex,0));
  // 由深度还原体面：取较平缓的一侧，轮廓处不至于生出毛刺
  vec3 l=p-at(uv-vec2(e.x,0.)), r=at(uv+vec2(e.x,0.))-p, u=at(uv+vec2(0.,e.y))-p, b=p-at(uv-vec2(0.,e.y)); vec3 X=dot(l,l)<dot(r,r)?l:r, Y=dot(u,u)<dot(b,b)?u:b; vec3 N=normalize(cross(X,Y)+1e-9); if(dot(N,p)>0.) N=-N;
  float far=smoothstep(60.,150.,d), day=dot(uSunCol,vec3(.34)); vec3 col=c.rgb/max(c.a,.01);
  float sun=max(dot(N,uSunDir),0.); vec3 key=uSunCol/max(day,.05); col*=mix(vec3(1.),vec3(.66+.10*N.y)+key*.52*sun*smoothstep(.02,.4,day)+.10*(1.-smoothstep(.02,.4,day)),far);
  // 那一侧的我们手里也举着火：脸被它照亮
  if(uLamp.w>.004){ vec3 q=uLamp.xyz-p; float m=length(q), k=uLamp.w/(1.+m*m/2600.); col+=c.rgb/max(c.a,.01)*vec3(2.5,1.42,.60)*k*(.16+.84*max(dot(N,q/max(m,.01)),0.))*far; }
  float rim=0.; for(int i=0;i<4;i++){ vec2 o=vec2(i<2?float(i*2-1):0.,i<2?0.:float(i*2-5))*e*2.; rim+=step(texture(uTex,uv+o).a,.5); } vec3 hor=pow(soft(uHorCol)+.003,vec3(.4545)); col+=rim*.05*far*(hor+.06);
  // 隔着空气：整体偏向天边的颜色，云只缠在腰间
  float air=1.-exp(-max(d-60.,0.)*.0021); col=mix(col,hor*1.04,air*.62); float w=fbm(vec3(p.xz*.011+uTime*.008,p.y*.045+3.)); float belt=exp(-pow((p.y-14.)/17.,2.))*smoothstep(.40,.72,w);
  float a=c.a*uReveal*(1.-far*(.62*belt+.80*smoothstep(8.,-26.,p.y)));
  outColor=vec4(col*a,a); gl_FragDepth=a>.12?z:1.;
}
