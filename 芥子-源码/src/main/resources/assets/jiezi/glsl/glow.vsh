#version 150
in vec3 Position; in vec4 Color; in vec2 UV0; uniform mat4 uVP; out vec4 vC; out vec2 vU;
void main(){ vC=Color; vU=UV0; gl_Position=uVP*vec4(Position,1.); }
