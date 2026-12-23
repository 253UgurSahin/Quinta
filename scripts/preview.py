"""Draws block models outside the game, so shapes and textures can be tuned quickly."""
import numpy as np, math
from PIL import Image
SHADE={'up':1.0,'down':.5,'north':.8,'south':.8,'east':.6,'west':.6}
def corners(d,a,b):
    """Three corners of a face: where the texture's top left, top right and bottom left go."""
    x0,y0,z0=a; x1,y1,z1=b
    return {'north':((x1,y1,z0),(x0,y1,z0),(x1,y0,z0)),'south':((x0,y1,z1),(x1,y1,z1),(x0,y0,z1)),
            'west':((x0,y1,z0),(x0,y1,z1),(x0,y0,z0)),'east':((x1,y1,z1),(x1,y1,z0),(x1,y0,z1)),
            'up':((x0,y1,z0),(x1,y1,z0),(x0,y1,z1)),'down':((x0,y0,z1),(x1,y0,z1),(x0,y0,z0))}[d]
def spin(p,r):
    if not r: return p
    o=np.array(r['origin'],float); v=p-o; t=math.radians(r['angle']); c,s=math.cos(t),math.sin(t); x,y,z=v
    v={'x':(x,y*c-z*s,y*s+z*c),'y':(x*c+z*s,y,-x*s+z*c),'z':(x*c-y*s,x*s+y*c,z)}[r['axis']]
    if r.get('rescale'): v=np.array(v)*np.where(np.arange(3)=='xyz'.index(r['axis']),1,1/c)
    return np.array(v)+o
def render(elements,textures,yaw=30,pitch=28,scale=12,size=(330,330),night=False,at=(8,8,8)):
    w,h=size; img=np.zeros((h,w,4)); depth=np.full((h,w),-1e9); cy,sy=math.cos(math.radians(yaw)),math.sin(math.radians(yaw)); cp,sp=math.cos(math.radians(pitch)),math.sin(math.radians(pitch))
    def project(p):
        x,y,z=p-np.array(at,float); X=x*cy-z*sy; Z=x*sy+z*cy       # the viewer looks from the south, turned by yaw
        return np.array([w/2+X*scale,h/2-(y*cp-Z*sp)*scale,y*sp+Z*cp])
    for e in elements:
        a,b=e['from'],e['to']
        for d,f in e['faces'].items():
            tl,tr,bl=[np.array(q,float) for q in corners(d,a,b)]
            u0,v0,u1,v1=f['uv']; rot=f.get('rotation',0)
            br=tr+bl-tl
            for _ in range(rot//90): tl,tr,br,bl=tr,br,bl,tl     # turn the picture clockwise
            P=[project(spin(q,e.get('rotation'))) for q in(tl,tr,bl)]
            U,V=P[1]-P[0],P[2]-P[0]; det=U[0]*V[1]-U[1]*V[0]
            if abs(det)<1e-6: continue
            flat=e['from'][{'north':2,'south':2,'east':0,'west':0,'up':1,'down':1}[d]]==e['to'][{'north':2,'south':2,'east':0,'west':0,'up':1,'down':1}[d]]
            if det<0: continue                                    # faces away from the viewer
            T=textures[f['texture']]; th,tw=T.shape[:2]
            Q=[P[0],P[1],P[2],P[1]+P[2]-P[0]]; x0=max(0,int(min(q[0] for q in Q))); x1=min(w,int(max(q[0] for q in Q))+2); y0=max(0,int(min(q[1] for q in Q))); y1=min(h,int(max(q[1] for q in Q))+2)
            if x0>=x1 or y0>=y1: continue
            X,Y=np.meshgrid(np.arange(x0,x1)+.5-P[0][0],np.arange(y0,y1)+.5-P[0][1])
            s=(X*V[1]-Y*V[0])/det; t=(Y*U[0]-X*U[1])/det; ok=(s>=0)&(s<1)&(t>=0)&(t<1)
            z=P[0][2]+s*U[2]+t*V[2]
            tx=np.clip(((u0+(u1-u0)*s)*tw/16).astype(int),0,tw-1); ty=np.clip(((v0+(v1-v0)*t)*tw/16).astype(int),0,th-1)
            c=T[ty,tx]; ok&=c[...,3]>25; region=depth[y0:y1,x0:x1]; ok&=z>region
            glow=f.get('forge_data',e.get('forge_data',{})).get('block_light',0)>0 or e.get('shade') is False
            k=1 if glow else SHADE[d]*(.28 if night else 1)
            region[ok]=z[ok]; out=img[y0:y1,x0:x1]; out[ok]=np.concatenate([c[...,:3]*k,np.full(c.shape[:2]+(1,),255.)],-1)[ok]
    return Image.fromarray(np.clip(img,0,255).astype('uint8'),'RGBA')
