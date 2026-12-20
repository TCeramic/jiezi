#version 150
in vec3 Position; in vec4 Color; in vec2 UV0; in ivec2 UV2; in vec3 Normal;
uniform mat4 uShM; uniform vec3 uTile; out vec2 vUV;
void main(){ vUV=UV0; gl_Position=uShM*vec4(Position+uTile,1.); }
