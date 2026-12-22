import os, json, math, random
import numpy as np
from PIL import Image, ImageDraw
M='aeroengines'; R='src/main/resources'; A=f'{R}/assets/{M}'; D=f'{R}/data/{M}'
def W(p,c):
    os.makedirs(os.path.dirname(p),exist_ok=True)
    open(p,'w').write(c if isinstance(c,str) else json.dumps(c,indent=2))

# ---------- textures ----------
COL={'case':(148,154,158),'cyl':(72,76,82),'fin':(105,110,116),'brass':(190,150,70),'pipe':(128,82,58),
     'dark':(42,44,48),'paint':(150,46,40),'orange':(224,128,36),'cyan':(40,170,185),'hose':(30,30,32)}
random.seed(4)
os.makedirs(f'{A}/textures/block',exist_ok=True)
for n,c in COL.items():
    im=Image.new('RGBA',(16,16))
    for x in range(16):
        for y in range(16):
            d=random.randint(-7,7)+(12 if y<2 else -12 if y>13 else 0)
            if n=='hose' and x%4==0: d+=18
            im.putpixel((x,y),tuple(max(0,min(255,v+d)) for v in c)+(255,))
    im.save(f'{A}/textures/block/{n}.png')

# ---------- mesh primitives (units: 1/16 block, centre = 8,8,8, front = -Z) ----------
def V(*a): return np.array(a,float)
def norm(v): return v/np.linalg.norm(v)
def tube(m,p0,p1,r0,mat,r1=None,n=10,caps=True):
    p0,p1=V(*p0),V(*p1); r1=r0 if r1 is None else r1
    d=norm(p1-p0); u=norm(np.cross(d,V(0,0,1) if abs(d[2])<.9 else V(1,0,0))); v=np.cross(d,u)
    ring=lambda p,r:[p+r*(math.cos(2*math.pi*i/n)*u+math.sin(2*math.pi*i/n)*v) for i in range(n)]
    a,b=ring(p0,r0),ring(p1,r1)
    for i in range(n):
        j=(i+1)%n; m.append((mat,[a[i],a[j],b[j],b[i]]))
        if caps:
            m.append((mat,[p0,a[j],a[i]])); m.append((mat,[p1,b[i],b[j]]))
def box(m,c,s,mat,rz=0):
    c=V(*c); a=math.radians(rz)
    X=V(math.cos(a),math.sin(a),0)*s[0]/2; Y=V(-math.sin(a),math.cos(a),0)*s[1]/2; Z=V(0,0,s[2]/2)
    for n,u,v in ((X,Y,Z),(-X,Z,Y),(Y,Z,X),(-Y,X,Z),(Z,X,Y),(-Z,Y,X)):
        m.append((mat,[c+n-u-v,c+n+u-v,c+n+u+v,c+n-u+v]))
def polyline(m,pts,r,mat,n=6):
    for a,b in zip(pts,pts[1:]): tube(m,a,b,r,mat,n=n)
def pol(ang,r,z=8):  # angle from +Y, around the crank (Z) axis
    a=math.radians(ang); return (8-math.sin(a)*r, 8+math.cos(a)*r, z)

def finned(m,ang,z,r0,r1,rad,fins=4,n=10,head=True):
    """air-cooled barrel pointing outwards from the crank axis"""
    tube(m,pol(ang,r0,z),pol(ang,r1,z),rad*.62,'cyl',n=n)
    for i in range(fins):
        t=r0+(r1-r0)*(i+.6)/(fins+.4)
        tube(m,pol(ang,t,z),pol(ang,t+.45,z),rad,'fin',n=n)
    if head:
        tube(m,pol(ang,r1,z),pol(ang,r1+1.3,z),rad*.95,'case',rad*.7,n=n)
        box(m,pol(ang,r1+1.7,z),(rad*1.1,.9,rad*1.3),'dark',ang)

def bank(m,ang,zs,r0,r1,rad,side):
    for z in zs: finned(m,ang,z,r0,r1,rad,fins=4,head=False)
    mid=(zs[0]+zs[-1])/2; ln=zs[-1]-zs[0]+rad*2
    box(m,pol(ang,r1+.9,mid),(rad*2.1,1.8,ln),'paint',ang)
    a=math.radians(ang); side_off=V(-math.cos(a),-math.sin(a),0)*side*(rad+.3)
    for z in zs:
        p=V(*pol(ang,r1-1,z))+side_off; q=p+side_off*.9+V(0,0,2)
        polyline(m,[tuple(p),tuple(q)],.65,'pipe')

def crankshaft_ends(m):
    tube(m,(8,8,0),(8,8,2),1.6,'fin'); tube(m,(8,8,14),(8,8,16),1.6,'fin')

def inline():
    m=[]; box(m,(8,6,8),(7,6,15),'case'); box(m,(8,2.3,8),(5,1.6,13),'dark'); crankshaft_ends(m)
    zs=[2.7,6.2,9.8,13.3]
    for z in zs:
        finned(m,0,z,1,6.5,1.8,head=False)
        polyline(m,[(6.5,12.5,z),(3.6,11.5,z+.5),(3.2,9,z+1.6)],.65,'pipe')
        tube(m,(9.3,13,z),(11.2,13,z),.45,'brass')
    box(m,(8,15.4,8),(3.6,1.9,14.6),'paint'); tube(m,(11.2,13,2),(11.2,13,14),.6,'brass')
    return m
def boxer():
    m=[]; box(m,(8,8,8),(6.5,6,14),'case'); box(m,(8,4.4,8),(4,1.4,10),'dark'); crankshaft_ends(m)
    for ang,z,s in ((90,5,1),(-90,11,-1)):
        finned(m,ang,z,3,9.2,3,fins=5)
        x=pol(ang,8,z)[0]
        polyline(m,[(x,5.4,z),(x,3,z+1),(8+(x-8)*.45,2.6,z+4)],.75,'pipe')
    tube(m,(8,11,3),(8,11,13),1,'brass'); 
    for x,z in ((3,5),(13,11)): polyline(m,[(8,11,z),(x,10.6,z)],.45,'brass')
    return m
def v_bank():
    m=[]; box(m,(8,5,8),(8,5.5,15.5),'case'); box(m,(8,1.6,8),(5,1.8,13),'dark'); crankshaft_ends(m)
    for ang in (33,-33): bank(m,ang,[3.2,8,12.8],1,7.6,1.9,1 if ang>0 else -1)
    tube(m,(8,11,2),(8,11,14),1.1,'brass'); box(m,(8,9.2,8),(1.2,3,11),'dark')
    return m
def a_bank():   # inverted V: crankcase on top, barrels hang in an A shape
    m=[]; box(m,(8,11,8),(8,5.5,15.5),'case'); box(m,(8,14.6,8),(4.5,1.8,11),'dark'); crankshaft_ends(m)
    for ang in (147,-147): bank(m,ang,[3.2,8,12.8],1,7.4,1.9,-1 if ang>0 else 1)
    tube(m,(8,5,2),(8,5,14),1.1,'brass'); box(m,(8,6.8,8),(1.2,3,11),'dark')
    return m

def mount(m,r):
    tube(m,(8,8,13.5),(8,8,16),r,'dark',n=8)
    for a in range(45,360,90): tube(m,pol(a,r*.7,12),pol(a,r+1.5,15.8),.55,'fin',n=6)
def radial_case():
    m=[]; tube(m,(8,8,4),(8,8,11),4,'case',n=14); tube(m,(8,8,1.5),(8,8,4),2.4,'case',4,n=14)
    mount(m,4.5); tube(m,(8,8,11),(8,8,13.5),2.5,'cyl'); return m
def large_case():
    m=[]; tube(m,(8,8,1),(8,8,14),4.2,'case',n=14); tube(m,(8,8,-.5),(8,8,1),3,'paint',4.2,n=14)
    for z in (1,4.6,8,11.4,14): tube(m,(8,8,z-.3),(8,8,z+.3),4.6,'brass',n=14)
    mount(m,5.2); return m
def radial_cyl():
    m=[]; finned(m,0,7.5,3.6,9.4,2.1,fins=5,n=8)
    for dx in (-.9,.9): tube(m,(8+dx,11.4,5.2),(8+dx*1.6,18.2,6),.28,'brass',n=5)
    polyline(m,[(8,16.5,8.8),(8,16,11),(8,12,13)],.55,'pipe',n=5); return m
def large_cyl():
    m=[]; finned(m,0,0+8,4,9.8,1.75,fins=4,n=8)
    tube(m,(8.9,12,7),(9.3,18.6,7.4),.25,'brass',n=4); return m
def rotary_static():
    m=[]; mount(m,5); tube(m,(8,8,10),(8,8,16),1.8,'fin'); box(m,(8,3.5,14.8),(3,5,1.4),'dark'); return m
def rotary_core():
    m=[]; tube(m,(8,8,5),(8,8,10),3.6,'brass',n=12); tube(m,(8,8,3.5),(8,8,5),2,'brass',3.6,n=12)
    for a in range(0,360,40): tube(m,pol(a,2.7,4.6),pol(a,2.7,3.8),.4,'dark',n=6)
    return m
def rotary_cyl():
    m=[]; finned(m,0,7.5,3.2,9.2,1.9,fins=7,n=10)
    tube(m,(8,11,5),(8,17.6,5.6),.3,'fin',n=5); polyline(m,[(8,11,10),(8,14,10.4),(8,16,8.8)],.6,'brass'); return m
def turboprop():
    m=[]
    for z0,z1,r0,r1,mat in ((1,3,3.2,4.4,'case'),(3,5,4.4,4.4,'paint'),(5,6,2.6,2.6,'dark'),(6,10,4,4.8,'case'),(10,13,3,3,'dark'),(13,15,4,3.4,'fin'),(15,17,3.2,2.6,'pipe')):
        tube(m,(8,8,z0),(8,8,z1),r0,mat,r1,n=14)
    for z in (6.6,7.8,9): tube(m,(8,8,z),(8,8,z+.35),5.1,'fin',n=14)
    for a in range(0,360,45):
        tube(m,pol(a,4.1,10),pol(a,3.9,13.2),1.15,'brass',n=8)
        tube(m,pol(a+22,4.6,3),pol(a+22,4.9,10),.25,'pipe',n=4)
    box(m,(8,2.6,4),(4,2.4,5),'dark'); box(m,(8,13.6,8),(2,1.6,4),'dark')
    return m
def flange():
    m=[]; tube(m,(8,8,-1),(8,8,.6),3,'case',n=12)
    for a in range(0,360,60): tube(m,pol(a,2.1,-1.7),pol(a,2.1,-1),.45,'dark',n=6)
    tube(m,(8,8,-2.6),(8,8,-1),1.2,'fin'); return m
def spinner():
    m=[]; tube(m,(8,8,1),(8,8,-1),3.2,'paint',2.5,n=14); tube(m,(8,8,-1),(8,8,-4),2.5,'paint',.3,n=14)
    for a in range(0,360,30): box(m,pol(a,3.5,1.2),(.45,2.4,.7),'fin',a+20)
    return m
def connector(col):   # built on the DOWN face, nozzle points up (+Y)
    m=[]; tube(m,(8,0,8),(8,1.5,8),4,'dark',n=8); tube(m,(8,1.5,8),(8,4,8),2.4,'brass',n=8)
    tube(m,(8,4,8),(8,5.6,8),3,col,n=8); tube(m,(8,5.6,8),(8,8,8),1.7,'case',n=10)
    for x,z in ((5.6,5.6),(10.4,5.6),(5.6,10.4),(10.4,10.4)): tube(m,(x,1.4,z),(x,2.2,z),.5,'fin',n=6)
    return m
def hook():
    m=[]; tube(m,(8,0,8),(8,1,8),3,'dark',n=8); tube(m,(8,1,8),(8,5.6,8),.8,'fin',n=8)
    pts=[(8+2.4*math.cos(a),8+2.4*math.sin(a),8) for a in np.linspace(0,2*math.pi,13)]
    polyline(m,pts,.6,'brass'); return m

# ---------- OBJ writing ----------
W(f'{A}/models/obj/parts.mtl',''.join(f'newmtl {n}\nmap_Kd {M}:block/{n}\n\n' for n in COL))
def obj(name,mesh):
    out=['mtllib parts.mtl']; uv=[]; k=1; t=1; last=None
    for mat,pts in mesh:
        if mat!=last: out.append(f'usemtl {mat}'); last=mat
        w=min(1,np.linalg.norm(pts[1]-pts[0])/16); h=min(1,np.linalg.norm(pts[-1]-pts[0])/16)
        uvs=[(0,0),(w,0),(w,h),(0,h)] if len(pts)==4 else [(0,0),(w,0),(0,h)]
        for p,(a,b) in zip(pts,uvs):
            out.append('v %.4f %.4f %.4f'%tuple(p/16)); out.append('vt %.4f %.4f'%(a,b))
        nm=norm(np.cross(pts[1]-pts[0],pts[2]-pts[0])); out.append('vn %.4f %.4f %.4f'%tuple(nm))
        nn=(k-1)  
        out.append('f '+' '.join(f'{k+i}/{k+i}/{t}' for i in range(len(pts)))); k+=len(pts); t+=1
    W(f'{A}/models/obj/{name}.obj','\n'.join(out)+'\n')
def model(path,name,parent=None):
    j={'loader':'neoforge:obj','model':f'{M}:models/obj/{name}.obj','flip_v':True,'automatic_culling':False,
       'textures':{'particle':f'{M}:block/case'}}
    if parent: j['parent']=parent
    W(f'{A}/models/{path}.json',j)

def rot(mesh,ang,dz=0):
    a=math.radians(ang); Rm=np.array([[math.cos(a),-math.sin(a),0],[math.sin(a),math.cos(a),0],[0,0,1]]); c=V(8,8,8)
    return [(mt,[Rm@(p-c)+c+V(0,0,dz) for p in pts]) for mt,pts in mesh]

static={'inline':inline(),'boxer':boxer(),'v_bank':v_bank(),'a_bank':a_bank(),'radial':radial_case(),
        'large_radial':large_case(),'rotary':rotary_static(),'turboprop':turboprop()}
parts={'flange':flange(),'spinner':spinner(),'radial_cyl':radial_cyl(),'large_cyl':large_cyl(),
       'rotary_cyl':rotary_cyl(),'rotary_core':rotary_core()}
full={}
for n in ('inline','boxer','v_bank','a_bank'): full[n]=static[n]+parts['flange']
full['radial']=static['radial']+parts['flange']+[f for i in range(9) for f in rot(parts['radial_cyl'],i*40)]
full['large_radial']=static['large_radial']+parts['flange']+[f for row in range(4) for i in range(7)
     for f in rot(parts['large_cyl'],i*360/7+row*360/28,-5.4+row*3.6)]
full['rotary']=static['rotary']+parts['rotary_core']+parts['flange']+[f for i in range(9) for f in rot(parts['rotary_cyl'],i*40)]
full['turboprop']=static['turboprop']+parts['spinner']

NAMES={'inline':'Inline Aircraft Engine','boxer':'Boxer Aircraft Engine','v_bank':'V-Bank Aircraft Engine',
 'a_bank':'A-Bank Aircraft Engine','radial':'Radial Aircraft Engine','large_radial':'Large Radial Aircraft Engine',
 'rotary':'Rotary Aircraft Engine','turboprop':'Turboprop Engine'}
ROT={'north':{},'south':{'y':180},'east':{'y':90},'west':{'y':270},'up':{'x':270},'down':{'x':90}}
for n in NAMES:
    obj(n,static[n]); model(f'block/{n}_engine',n)
    obj(n+'_item',full[n]); model(f'item/{n}_engine',n+'_item','minecraft:block/block')
    W(f'{A}/blockstates/{n}_engine.json',{'variants':{f'facing={f}':{'model':f'{M}:block/{n}_engine',**r} for f,r in ROT.items()}})
for n,mesh in parts.items(): obj(n,mesh); model(f'part/{n}',n)
UPROT={'up':{},'down':{'x':180},'north':{'x':90},'south':{'x':90,'y':180},'east':{'x':90,'y':90},'west':{'x':90,'y':270}}
con={'false':connector('cyan'),'true':connector('orange')}
obj('connector_in',con['false']); obj('connector_out',con['true']); obj('hook',hook())
model('block/hose_connector_in','connector_in'); model('block/hose_connector_out','connector_out'); model('block/hose_hook','hook')
model('item/hose_connector','connector_in','minecraft:block/block'); model('item/hose_hook','hook','minecraft:block/block')
W(f'{A}/blockstates/hose_connector.json',{'variants':{f'facing={f},output={o}':{'model':f'{M}:block/hose_connector_{"out" if o=="true" else "in"}',**r} for f,r in UPROT.items() for o in con}})
W(f'{A}/blockstates/hose_hook.json',{'variants':{f'facing={f}':{'model':f'{M}:block/hose_hook',**r} for f,r in UPROT.items()}})

# item sprites
def sprite(n,draw):
    im=Image.new('RGBA',(16,16)); draw(ImageDraw.Draw(im)); os.makedirs(f'{A}/textures/item',exist_ok=True)
    im.save(f'{A}/textures/item/{n}.png'); W(f'{A}/models/item/{n}.json',{'parent':'minecraft:item/generated','textures':{'layer0':f'{M}:item/{n}'}})
def hose(d):
    for r,c in ((6,COL['hose']),(3,COL['hose'])): d.ellipse([8-r,8-r,8+r,8+r],outline=c,width=2)
    d.rectangle([11,1,14,4],fill=COL['orange']); d.rectangle([1,11,4,14],fill=COL['cyan'])
def piston(d):
    d.rectangle([4,2,11,8],fill=COL['case'],outline=COL['dark']); d.line([4,4,11,4],fill=COL['dark']); d.line([4,6,11,6],fill=COL['dark'])
    d.line([8,9,8,13],fill=COL['brass'],width=2); d.ellipse([6,11,10,15],outline=COL['brass'],width=2)
sprite('fuel_hose',hose); sprite('engine_piston',piston)

# lang, tags, loot, recipes
lang={f'block.{M}.{n}_engine':v for n,v in NAMES.items()}
lang.update({f'block.{M}.hose_connector':'Fluid Hose Connector',f'block.{M}.hose_hook':'Hose Hook',
 f'item.{M}.fuel_hose':'Fluid Hose',f'item.{M}.engine_piston':'Engine Piston',f'itemGroup.{M}':'Aero Engines',
 f'message.{M}.first':'First end selected. Click hooks, then the other connector.',f'message.{M}.connected':'Hose connected.',
 f'message.{M}.busy':'That connector already has a hose.',f'message.{M}.too_long':'Hose segments can span at most %s blocks.',
 f'message.{M}.same_kind':'Connect an orange (output) end to a cyan (input) end.',f'message.{M}.cancelled':'Hose placement cancelled.',
 f'message.{M}.gone':'The first end is gone. Selection cleared.',f'message.{M}.hooks':'Too many hooks.',
 f'message.{M}.output':'Output: pulls from this block into the hose',f'message.{M}.input':'Input: pushes from the hose into this block'})
W(f'{A}/lang/en_us.json',lang)
W(f'{D}/tags/fluid/not_engine_fuel.json',{'values':['minecraft:water','minecraft:flowing_water']})
blocks=[f'{n}_engine' for n in NAMES]+['hose_connector','hose_hook']
W(f'{R}/data/minecraft/tags/block/mineable/pickaxe.json',{'values':[f'{M}:{b}' for b in blocks]})
for b in blocks:
    W(f'{D}/loot_table/blocks/{b}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':f'{M}:{b}'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
KEY={'I':'minecraft:iron_ingot','C':'minecraft:copper_ingot','A':'create:andesite_alloy','S':'create:shaft','P':f'{M}:engine_piston',
     'K':'minecraft:dried_kelp','B':'create:brass_ingot','N':'minecraft:iron_nugget','F':'minecraft:blaze_powder'}
def rec(out,rows,count=1):
    used={ch for r in rows for ch in r if ch!=' '}
    W(f'{D}/recipe/{out}.json',{'type':'minecraft:crafting_shaped','pattern':rows,'key':{k:{'item':KEY[k]} for k in used},'result':{'id':f'{M}:{out}','count':count}})
rec('engine_piston',[' I ',' C ',' A '],2); rec('fuel_hose',['KKK','K K','KKK'],4); rec('hose_connector',[' C ','ANA'],4); rec('hose_hook',['NN ',' N ',' A '],4)
rec('inline_engine',['PPP','ISI','AAA']); rec('boxer_engine',['   ','PSP','AIA']); rec('v_bank_engine',['P P','PSP','BIB'])
rec('a_bank_engine',['BIB','PSP','P P']); rec('radial_engine',[' P ','PSP',' B ']); rec('large_radial_engine',['PBP','BSB','PBP'])
rec('rotary_engine',[' P ','PBP',' S ']); rec('turboprop_engine',['BFB','ISI','BFB'])

# ---------- preview renderer ----------
def render(mesh,S=420,yaw=35,pitch=25,scale=15.5):
    y,p=math.radians(yaw),math.radians(pitch)
    Ry=np.array([[math.cos(y),0,math.sin(y)],[0,1,0],[-math.sin(y),0,math.cos(y)]])
    Rx=np.array([[1,0,0],[0,math.cos(p),-math.sin(p)],[0,math.sin(p),math.cos(p)]])
    flip=np.diag([-1,1,-1]); T=Rx@Ry@flip
    img=np.zeros((S,S,3))+np.array((226,228,232)); zb=np.full((S,S),-1e9); L=norm(V(.4,.8,.6))
    for mat,pts in mesh:
        q=[T@(pt-V(8,8,8)) for pt in pts]
        nm=np.cross(q[1]-q[0],q[2]-q[0]); ln=np.linalg.norm(nm)
        if ln<1e-9: continue
        col=np.array(COL[mat])*(.55+.6*abs(np.dot(nm/ln,L)))
        s=[np.array((S/2+v[0]*scale,S/2-v[1]*scale,v[2])) for v in q]
        for i in range(1,len(s)-1):
            a,b,c=s[0],s[i],s[i+1]
            x0,x1=int(max(0,min(a[0],b[0],c[0]))),int(min(S-1,max(a[0],b[0],c[0])+1))
            y0,y1=int(max(0,min(a[1],b[1],c[1]))),int(min(S-1,max(a[1],b[1],c[1])+1))
            den=(b[1]-c[1])*(a[0]-c[0])+(c[0]-b[0])*(a[1]-c[1])
            if abs(den)<1e-9 or x1<x0 or y1<y0: continue
            X,Y=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
            w0=((b[1]-c[1])*(X-c[0])+(c[0]-b[0])*(Y-c[1]))/den; w1=((c[1]-a[1])*(X-c[0])+(a[0]-c[0])*(Y-c[1]))/den; w2=1-w0-w1
            z=w0*a[2]+w1*b[2]+w2*c[2]
            sub=zb[y0:y1+1,x0:x1+1]; hit=(w0>=-1e-6)&(w1>=-1e-6)&(w2>=-1e-6)&(z>sub)
            sub[hit]=z[hit]; img[y0:y1+1,x0:x1+1][hit]=np.clip(col,0,255)
    return Image.fromarray(img.astype(np.uint8))
shots=[(NAMES[n],full[n]) for n in NAMES]+[('Connector: input / output',[(m,[p-V(4.5,-4,0) for p in q]) for m,q in con['false']]+[(m,[p+V(4.5,4,0) for p in q]) for m,q in con['true']]),('Hose Hook',[(m,[p+V(0,4,0) for p in q]) for m,q in hook()])]
sheet=Image.new('RGB',(2100,900),(226,228,232)); d=ImageDraw.Draw(sheet)
from PIL import ImageFont
F=ImageFont.load_default(size=22)
for i,(t,me) in enumerate(shots):
    x,yy=(i%5)*420,(i//5)*450
    sheet.paste(render(me),(x,yy)); d.text((x+210,yy+430),t,fill=(30,30,30),anchor='mm',font=F)
sheet.save('model_preview.png')
