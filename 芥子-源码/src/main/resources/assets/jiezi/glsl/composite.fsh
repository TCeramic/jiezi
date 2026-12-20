#version 150
in vec2 uv; out vec4 outColor; uniform sampler2D uTex, uBloom, uZ; uniform float uExposure;
vec3 tone(vec3 x){ x*=uExposure; vec3 a=x*(2.51*x+.03), b=x*(2.43*x+.59)+.14; return clamp(a/b,0.,1.); }
void main(){
  vec4 c=texture(uTex,uv); vec3 b=texture(uBloom,uv).rgb; float a=clamp(c.a,0.,1.); vec3 col=a>0.001?c.rgb/a:vec3(0.);
  vec3 o=pow(tone(col+b*.55),vec3(1./2.2)); vec3 g=pow(tone(b*.6),vec3(1./2.2)); float ga=max(g.r,max(g.g,g.b))*.85;
  // 光晕溢出物体之外时以加色方式叠在画面上
  outColor=vec4(o*a+g*(1.-a)*.85, a+ga*(1.-a)*.25); gl_FragDepth=a>.5?texture(uZ,uv).r:1.;
}
