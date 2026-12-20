#version 150
in vec2 uv; out vec4 outColor; uniform sampler2D uTex; uniform vec2 uDir; uniform int uBright;
void main(){ vec4 s=vec4(0.); float w=0.;
  for(int i=-6;i<=6;i++){ float g=exp(-float(i*i)/14.); vec4 c=texture(uTex,uv+uDir*float(i)); if(uBright==1){ float l=max(c.r,max(c.g,c.b)); c.rgb*=smoothstep(1.05,2.6,l); } c=min(c,vec4(8.)); s+=c*g; w+=g; }
  outColor=s/w; }
