#version 150
in vec2 uv; out vec4 outColor; uniform float uAmt, uAspect, uDirn;
//#common
void main(){ vec2 p=(uv-.5)*vec2(uAspect,1.); float r=length(p), a=atan(p.y,p.x); float z=log(r+.03)*1.5-uTime*3.4*uDirn;
  // 一条由云织成的隧道：向内坠时云向外退，向外升时云向内收
  vec2 c2=vec2(cos(a),sin(a)); float n=fbm(vec3(c2*2.4,z)), st=fbm(vec3(c2*9.,z*.35+5.)), m=fbm(vec3(p*2.6,uTime*.8+4.));
  float k=clamp(uAmt*1.7-(1.-n)*.75*(1.-uAmt)-.35*(1.-uAmt)*(1.-st),0.,1.); k=k*k*(3.-2.*k);
  vec3 air=soft(uHorCol), base=mix(air,vec3(dot(air,vec3(.34)))*1.1,.35)+vec3(.006,.008,.014); vec3 c=base*(.52+.62*n+.30*st*smoothstep(.05,.6,r)+.12*m);
  float heart=exp(-r*r*7.); c+=heart*(base*.55+vec3(.20,.13,.055)*(.35+.65*uNight)); outColor=vec4(pow(clamp(c,0.,1.),vec3(1./2.2))*k,k); }
