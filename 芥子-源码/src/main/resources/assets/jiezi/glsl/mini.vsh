#version 150
in vec3 Position; in vec4 Color; in vec2 UV0; in ivec2 UV2; in vec3 Normal;
uniform mat4 uVP, uShM, uLoM; uniform vec3 uTile, uPivot; uniform float uS, uBirth, uRad;
//#common
out vec3 vP, vN, vW; centroid out vec4 vC; centroid out vec2 vUV, vL; out vec4 vSh, vLo; out float vGlow;
void main(){
  vec3 p=Position+uTile, q=p; vGlow=0.;
  if(uBirth<.999){
    vec3 cell=floor(p+vec3(.5,0.,.5)-Normal*.02); vec3 c=cell+vec3(0.,.5,0.); float r=length(c.xz)/uRad, h=h13(cell);
    float t=clamp((uBirth*1.75-r-h*.22)/.42,0.,1.); float e=1.-pow(1.-t,3.); e+=sin(t*3.1416)*.10*(1.-t);
    float a=(1.-e)*(1.6+h); mat2 rot=mat2(cos(a),sin(a),-sin(a),cos(a)); vec3 cc=c; cc.xz=rot*cc.xz*mix(.25,1.,e); cc.y=mix(-34.+h*10.,c.y,e)+sin(e*3.1416)*(10.+26.*h);
    q=cc+(p-c)*e; vGlow=(1.-t)*step(.001,t);
  }
  vP=p; vN=Normal; vC=Color; vUV=UV0; vL=clamp(vec2(UV2)/240.,0.,1.);
  vec3 w=uPivot+uS*(q-vec3(0.,.72,0.)); vW=w; vSh=uShM*vec4(p+Normal*.35,1.); vLo=uLoM*vec4(uS*(q-vec3(0.,.72,0.))+vec3(0.,.72,0.)+Normal*.006,1.); gl_Position=uVP*vec4(w,1.);
}
