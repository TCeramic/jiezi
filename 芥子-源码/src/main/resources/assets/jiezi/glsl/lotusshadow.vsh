#version 150
in vec3 Position; in vec2 UV0; in vec4 Normal; in vec4 Tangent; in ivec2 Bone; in vec2 Weight;
uniform mat4 uLoM, uModel, uBones[8]; uniform int uSkin;
void main(){ mat4 m=uModel; if(uSkin==1) m=uModel*(uBones[Bone.x]*Weight.x+uBones[Bone.y]*Weight.y); gl_Position=uLoM*(m*vec4(Position,1.)); }
