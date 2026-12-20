import bpy, bmesh, math, struct, sys, os, json
from mathutils import Vector, Matrix
HERE=os.path.dirname(os.path.abspath(__file__)) if '__file__' in globals() else sys.argv[-1]
sys.path.insert(0,HERE); import geo
OUT=os.path.join(HERE,'out')
bpy.ops.wm.read_factory_settings(use_empty=True)
sc=bpy.context.scene
# ---------- 网格：全部以 Y 向上坐标建立，放进 Blender 时转换 ----------
def to_bl(v): return Vector((v[0],-v[2],v[1]))
def mk(name,verts,uvs,faces,weights=None,smooth=True):
    me=bpy.data.meshes.new(name); me.from_pydata([to_bl(v) for v in verts],[],faces); 
    uv=me.uv_layers.new(name='UV')
    for l in me.loops: uv.data[l.index].uv=uvs[l.vertex_index]
    for p in me.polygons: p.use_smooth=smooth
    me.validate(); me.update()
    ob=bpy.data.objects.new(name,me); sc.collection.objects.link(ob)
    if weights:
        for b in range(geo.NB):
            g=ob.vertex_groups.new(name=f'b{b}')
            for i,w in enumerate(weights):
                if w[b]>0.001: g.add([i],w[b],'REPLACE')
    return ob
def seat():
    P=geo.seat_profile(); S=geo.cumlen(P); T=S[-1]; N=160
    V=[];U=[];F=[]
    for j in range(N+1):
        a=2*math.pi*j/N
        for i,(r,y) in enumerate(P):
            V.append((math.cos(a)*r,y,math.sin(a)*r)); U.append((j/N*geo.SEAT_REPEAT,S[i]/T))
    m=len(P)
    for j in range(N):
        for i in range(m-1):
            a=j*m+i; F.append((a,a+m,a+m+1,a+1)) if i<m-2 else F.append((a,a+m,a+1))
    return mk('seat',V,U,F)
def petal():
    # 静止姿态：沿 +X 平铺伸展（每节骨骼长 L/NB），杯形弯曲朝 +Y；Z 为宽度方向
    L=geo.PETAL_L; NL=44; NW=18; V=[];U=[];W=[];F=[]
    def surf(t,s):
        hw=geo.petal_half_width(t); z=s*hw
        cup=0.30*(abs(s)**2.0)*hw*(1-0.35*t)                  # 横向杯形
        rib=-0.020*math.exp(-(s*7)**2)*(1-t)                  # 中脊
        rip=0.018*math.sin(t*17+s*2.0)*abs(s)**3*(0.3+t)      # 边缘轻微波浪
        crease=0.010*math.cos(s*18.0)*(1-abs(s))*(0.4+0.6*t)  # 纵向细棱
        tipc=0.05*max(0,(t-0.86)/0.14)**2
        return (t*L, cup+rib+rip+crease*0.5+tipc, z)
    for side in (0,1):
        for i in range(NL+1):
            t=i/NL; t=1-(1-t)**1.12
            for j in range(NW+1):
                s=-1+2*j/NW; x,y,z=surf(t,s)
                th=(0.030*(1-t)**1.5+0.010)*(1-abs(s)**4)*(1-t**10)
                V.append((x,y+(th*0.5 if side==0 else -th*0.5),z))
                U.append((0.5+s*0.5*0.96 if side==0 else 0.5+s*0.48, t*0.985+0.0075))
                w=[0.0]*geo.NB; f=t*geo.NB-0.5; a=math.floor(f); k=f-a; k=k*k*(3-2*k)
                w[max(0,min(geo.NB-1,a))]+=1-k; w[max(0,min(geo.NB-1,a+1))]+=k; W.append(w)
        o=side*(NL+1)*(NW+1)
        for i in range(NL):
            for j in range(NW):
                a=o+i*(NW+1)+j; q=(a,a+1,a+NW+2,a+NW+1)
                F.append(q if side==0 else q[::-1])
    return mk('petal',V,U,F,W)
def hoop():
    R=1.80; hw=0.055; th=0.011; N=180; V=[];U=[];F=[]
    # 截面顺序：内面、侧、外面、侧；UV: 内面 v 0..0.375  外面 0.5..0.875 侧面 0.4375 / 0.9375
    sec=[((R-th,-hw),0.0),((R-th,hw),0.375),((R-th,hw),0.40),((R+th,hw),0.475),((R+th,hw),0.5),((R+th,-hw),0.875),((R+th,-hw),0.90),((R-th,-hw),0.975)]
    for j in range(N+1):
        a=2*math.pi*j/N
        for (r,z),v in sec: V.append((math.cos(a)*r,math.sin(a)*r,z)); U.append((j/N,v))
    m=len(sec)
    for j in range(N):
        for i in (0,2,4,6):
            a=j*m+i; F.append((a,a+1,a+m+1,a+m))
    return mk('hoop',V,U,F)
def stamens():
    V=[];U=[];F=[]; n=50; import random; rnd=random.Random(5)
    for k in range(n):
        a=2*math.pi*(k+rnd.uniform(-.25,.25))/n; r0=1.395+rnd.uniform(-.012,.012); h=0.17+rnd.uniform(0,.12); lean=rnd.uniform(.05,.30); tw=rnd.uniform(-.25,.25)
        seg=7; sides=5; base=len(V)
        def ring(p,rad,v):
            for s in range(sides+1):
                b=2*math.pi*s/sides; V.append((p[0]+math.cos(b)*rad,p[1],p[2]+math.sin(b)*rad)); U.append((s/sides,v))
        prof=[(i/seg,0.0055*(1-0.45*i/seg),0.02+0.6*i/seg) for i in range(seg+1)]
        prof+=[(1.00,0.011,0.72),(1.07,0.0175,0.80),(1.16,0.0165,0.90),(1.23,0.008,0.96),(1.25,0.0005,0.99)]
        for t,rad,v in prof:
            bend=lean*h*t*t*1.6; ra=r0+bend; aa=a+tw*t*t*0.10
            ring((math.cos(aa)*ra,0.44+h*t*(1-0.12*t),math.sin(aa)*ra),rad,v)
        for i in range(len(prof)-1):
            for s in range(sides):
                q=base+i*(sides+1)+s; F.append((q,q+sides+1,q+sides+2,q+1))
    return mk('stamen',V,U,F)
def sphere(name,r,nu=40,nv=24):
    V=[];U=[];F=[]
    for i in range(nv+1):
        th=math.pi*i/nv
        for j in range(nu+1):
            ph=2*math.pi*j/nu; V.append((r*math.sin(th)*math.cos(ph),r*math.cos(th),r*math.sin(th)*math.sin(ph))); U.append((j/nu,i/nv))
    for i in range(nv):
        for j in range(nu):
            a=i*(nu+1)+j
            if i==0: F.append((a,a+nu+2,a+nu+1))
            elif i==nv-1: F.append((a,a+1,a+nu+1))
            else: F.append((a,a+1,a+nu+2,a+nu+1))
    return mk(name,V,U,F)
seat(); pet=petal(); hoop(); stamens(); sphere('seed',0.5); sphere('bead',0.055,24,14)
# ---------- 骨架 ----------
def build_arm():
    ad=bpy.data.armatures.new('petal_rig'); ao=bpy.data.objects.new('petal_rig',ad); sc.collection.objects.link(ao)
    bpy.context.view_layer.objects.active=ao; bpy.ops.object.mode_set(mode='EDIT'); prev=None
    for b in range(geo.NB):
        eb=ad.edit_bones.new(f'b{b}'); s=geo.PETAL_L/geo.NB
        eb.head=to_bl((b*s,0,0)); eb.tail=to_bl(((b+1)*s,0,0)); eb.roll=0
        if prev: eb.parent=prev; eb.use_connect=True
        prev=eb
    bpy.ops.object.mode_set(mode='OBJECT'); return ao
rig=build_arm(); pet.parent=rig; md=pet.modifiers.new('rig','ARMATURE'); md.object=rig
def set_pose(ob,angles):
    prev=0
    for b in range(geo.NB):
        pb=ob.pose.bones[f'b{b}']; pb.rotation_mode='QUATERNION'
        # 绕 Blender 的 Y 轴（= 我方 -Z）旋转，使 +X 抬向 +Z(up)
        d=math.radians(angles[b]-prev); prev=angles[b]
        axis=pb.bone.matrix_local.to_3x3().inverted()@Vector((0,-1,0))
        pb.rotation_quaternion=__import__('mathutils').Quaternion(axis,d)
# 动作库：含苞→绽放→俯身
act=rig.animation_data_create(); rig.animation_data.action=bpy.data.actions.new('bloom')
for f,n in ((1,'bud'),(30,'closed'),(90,'open'),(130,'bow')):
    set_pose(rig,geo.POSES[n])
    for pb in rig.pose.bones: pb.keyframe_insert('rotation_quaternion',frame=f)
sc.frame_end=130
# ---------- 导出 ----------
def export(ob,path):
    me=ob.data; me.calc_loop_triangles()
    try: me.calc_tangents(uvmap='UV')
    except Exception as e: print('tangent',ob.name,e)
    seen={};vb=bytearray();ib=[];n=0
    grp={g.index:int(g.name[1:]) for g in ob.vertex_groups}
    def s8(x): return max(-127,min(127,int(round(x*127))))
    for t in me.loop_triangles:
        for li in t.loops:
            l=me.loops[li]; v=me.vertices[l.vertex_index]; uv=me.uv_layers[0].data[li].uv; nr=l.normal; tg=l.tangent
            key=(l.vertex_index,round(uv[0],5),round(uv[1],5),round(nr.x,2),round(nr.y,2),round(nr.z,2))
            if key not in seen:
                c=v.co; ws=sorted(((g.weight,grp[g.group]) for g in v.groups),reverse=True)[:2] if grp else []
                tot=sum(w for w,_ in ws) or 1; w0=int(round(255*(ws[0][0]/tot))) if ws else 255
                b0=ws[0][1] if ws else 0; b1=ws[1][1] if len(ws)>1 else b0
                vb+=struct.pack('<3f2f4b4b4B',c.x,c.z,-c.y,uv[0],uv[1],s8(nr.x),s8(nr.z),s8(-nr.y),0,s8(tg.x),s8(tg.z),s8(-tg.y),int(l.bitangent_sign),b0,b1,w0,255-w0)
                seen[key]=n; n+=1
            ib.append(seen[key])
    with open(path,'wb') as f: f.write(b'JZM1'+struct.pack('<ii',n,len(ib))+bytes(vb)+struct.pack(f'<{len(ib)}i',*ib))
    print('EXPORT',ob.name,'v',n,'tri',len(ib)//3)
mod=pet.modifiers['rig']; mod.show_viewport=False
for n in ('seat','petal','hoop','stamen','seed','bead'): export(bpy.data.objects[n],os.path.join(OUT,n+'.jzm'))
mod.show_viewport=True
json.dump({'poses':geo.POSES,'rim':[geo.R_RIM,geo.Z_RIM],'pivot':geo.PIVOT,'len':geo.PETAL_L,'bones':geo.NB,'count':geo.NPET},open(os.path.join(OUT,'lotus.json'),'w'))
bpy.ops.wm.save_as_mainfile(filepath=os.path.join(HERE,'jiezi.blend'))
