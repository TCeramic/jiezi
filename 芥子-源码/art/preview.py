import bpy,math,sys,os
from mathutils import Vector,Matrix,Quaternion
H=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,H); import geo
args=sys.argv[sys.argv.index('--')+1:]; pose=args[0]; out=args[1]; cam=[float(x) for x in args[2].split(',')]
sc=bpy.context.scene; D=bpy.data
def pb_(m):
    m.use_nodes=True; t=m.node_tree; t.nodes.clear(); b=t.nodes.new('ShaderNodeBsdfPrincipled'); o=t.nodes.new('ShaderNodeOutputMaterial'); t.links.new(b.outputs[0],o.inputs[0]); return t,b
def mat(n,sss=0,emis=0):
    m=D.materials.new(n); t,b=pb_(m)
    uv=t.nodes.new('ShaderNodeUVMap'); mp=t.nodes.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value=(1,-1,1); t.links.new(uv.outputs[0],mp.inputs[0])
    def img(s,nc): 
        i=t.nodes.new('ShaderNodeTexImage'); i.image=D.images.load(f'{H}/tex/{n}_{s}.png'); i.image.alpha_mode='CHANNEL_PACKED'; i.image.colorspace_settings.name='Non-Color' if nc else 'sRGB'; t.links.new(mp.outputs[0],i.inputs[0]); return i
    a=img('albedo',0);nr=img('normal',1);o=img('orm',1); sp=t.nodes.new('ShaderNodeSeparateColor'); t.links.new(o.outputs[0],sp.inputs[0])
    mx=t.nodes.new('ShaderNodeMix'); mx.data_type='RGBA'; mx.blend_type='MULTIPLY'; mx.inputs[0].default_value=1; t.links.new(a.outputs[0],mx.inputs[6]); t.links.new(sp.outputs[0],mx.inputs[7]); t.links.new(mx.outputs[2],b.inputs['Base Color'])
    t.links.new(sp.outputs[1],b.inputs['Roughness']); t.links.new(sp.outputs[2],b.inputs['Metallic'])
    nm=t.nodes.new('ShaderNodeNormalMap'); t.links.new(nr.outputs[0],nm.inputs['Color']); t.links.new(nm.outputs[0],b.inputs['Normal'])
    if sss: b.inputs['Subsurface Weight'].default_value=sss; b.inputs['Subsurface Radius'].default_value=(.05,.03,.02)
    return m
for n in ('seat','hoop','stamen'): D.objects[n].data.materials.append(mat(n))
pet=D.objects['petal']; pet.data.materials.append(mat('petal',0.35)); rig=D.objects['petal_rig']; rig.animation_data_clear()
pm=mat('seed'); D.objects['seed'].data.materials.append(pm); D.objects['seed'].location=(0,0,geo.PIVOT) if pose=='seed' else (0,0,-9); D.objects['bead'].location=(0,0,-9)
for k in range(geo.NPET):
    r=rig if k==0 else rig.copy(); p=pet if k==0 else pet.copy()
    if k: sc.collection.objects.link(r); sc.collection.objects.link(p); p.parent=r; p.modifiers['rig'].object=r
    a=2*math.pi*(k+.5)/geo.NPET; r.location=(math.cos(a)*geo.R_RIM,math.sin(a)*geo.R_RIM,geo.Z_RIM); r.rotation_euler=(0,0,a)
    pp=pose if not(pose=='open' and k==7) else 'bow'
    if pose=='seed': pp='open'
    prev=0
    for b in range(geo.NB):
        pb=r.pose.bones[f'b{b}']; pb.rotation_mode='QUATERNION'; ang=geo.POSES[pp][b]; d=math.radians(ang-prev);prev=ang
        pb.rotation_quaternion=Quaternion(pb.bone.matrix_local.to_3x3().inverted()@Vector((0,-1,0)),d)
bpy.ops.mesh.primitive_plane_add(size=40); g=D.materials.new('g'); pb_(g)[1].inputs['Base Color'].default_value=(.12,.2,.06,1); bpy.context.object.data.materials.append(g)
w=D.worlds.new('w'); sc.world=w; w.use_nodes=True; wt=w.node_tree; wt.nodes.clear(); wb=wt.nodes.new('ShaderNodeBackground'); wo=wt.nodes.new('ShaderNodeOutputWorld'); wt.links.new(wb.outputs[0],wo.inputs[0]); wb.inputs[0].default_value=(.45,.62,.9,1); wb.inputs[1].default_value=.9
s=D.objects.new('sun',D.lights.new('sun','SUN')); s.data.energy=3; s.data.angle=.03; s.rotation_euler=(.7,.3,.6); sc.collection.objects.link(s)
c=D.objects.new('cam',D.cameras.new('cam')); sc.collection.objects.link(c); sc.camera=c; c.location=cam[:3]; tg=Vector(cam[3:6]); c.rotation_euler=(tg-Vector(cam[:3])).to_track_quat('-Z','Y').to_euler(); c.data.lens=cam[6]
sc.render.engine='CYCLES'; sc.cycles.samples=48; sc.cycles.use_denoising=True
try:
    pr=bpy.context.preferences.addons['cycles'].preferences; pr.compute_device_type='OPTIX'; pr.get_devices(); [setattr(d,'use',True) for d in pr.devices]; sc.cycles.device='GPU'
except Exception as e: print(e)
sc.render.resolution_x=960; sc.render.resolution_y=600; sc.render.filepath=f'{H}/prev/{out}.png'; sc.view_settings.view_transform='Standard'; bpy.ops.render.render(write_still=True)
