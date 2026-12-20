#version 150
in vec4 vC; in vec2 vU; uniform sampler2D uDepth; out vec4 outColor;
void main(){ if(gl_FragCoord.z>texelFetch(uDepth,ivec2(gl_FragCoord.xy),0).r) discard; float r=dot(vU,vU); float i=(exp(-r*4.2)-.015)*vC.a; if(i<=0.) discard; outColor=vec4(vC.rgb*i,min(1.,i)); }
