#version 150
in vec3 Position; in vec2 UV0; in vec4 Normal; in vec4 Tangent; in ivec2 Bone; in vec2 Weight;
uniform mat4 uVP, uLoM, uModel, uBones[8]; uniform vec3 uPivot; uniform float uS, uSway; uniform int uSkin;
//#common
out vec3 vP, vN, vW; out vec4 vT; centroid out vec2 vUV; out vec4 vLo;
void main(){
  mat4 m=uModel; if(uSkin==1) m=uModel*(uBones[Bone.x]*Weight.x+uBones[Bone.y]*Weight.y);
  vec3 p=(m*vec4(Position,1.)).xyz; vN=normalize(mat3(m)*Normal.xyz); vT=vec4(normalize(mat3(m)*Tangent.xyz),sign(Tangent.w));
  if(uSway>0.){ float k=max(p.y-.44,0.); float a=atan(Position.z,Position.x); p.xz+=vec2(sin(uTime*1.3+a*7.),cos(uTime*1.1+a*5.))*k*k*uSway; }
  vP=p; vUV=UV0; vec3 w=uPivot+uS*(p-vec3(0.,.72,0.)); vW=w; vLo=uLoM*vec4(p+vN*.012,1.); gl_Position=uVP*vec4(w,1.);
}
