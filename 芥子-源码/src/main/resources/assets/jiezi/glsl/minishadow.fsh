#version 150
in vec2 vUV; uniform sampler2D uAtlas; uniform int uLayer; out vec4 outColor;
void main(){ if(uLayer==1&&texture(uAtlas,vUV).a<.35) discard; outColor=vec4(1.); }
