"""Paints the background of the tab with goals: lozenges with gold studs, as in old manuscripts. It repeats every 16 pixels."""
from grim import *
N=16
LEATHER=[c('2a0b0b'),c('340e0d'),c('3d1110')]; LINE,GROOVE=c('561a16'),c('1e0707')
def blotches(seed,cells=4):
    """Noise that goes on without a seam."""
    r=np.random.default_rng(seed).random((cells,cells)); out=np.zeros((N,N)); smooth=lambda t:t*t*(3-2*t)
    for y in range(N):
        for x in range(N):
            i,j=x*cells//N,y*cells//N; u,v=smooth(x*cells/N-i),smooth(y*cells/N-j); at=lambda k,l:r[(j+l)%cells,(i+k)%cells]
            out[y,x]=(at(0,0)*(1-u)+at(1,0)*u)*(1-v)+(at(0,1)*(1-u)+at(1,1)*u)*v
    return out
def tile():
    a=Art(N,N); n=blotches(4)
    dot=lambda x,y,col:a.px(x%N,y%N,c(col))
    for y in range(N):
        for x in range(N): a.px(x,y,LEATHER[int(np.clip(n[y,x]*3.4-.2,0,2))])
    for y in range(N):
        for x in range(N):
            if (x+y)%N==0 or (x-y)%N==0: a.px(x,y,LINE)
            if (x+y)%N==1 or (y-x)%N==1: a.px(x,y,GROOVE)
    for x,y in ((1,0),(-1,0),(0,1),(0,-1)): dot(x,y,'8a6a2c')
    dot(0,0,'c79a45')
    for x,y in ((1,0),(-1,0),(0,1),(0,-1),(2,0),(-2,0),(0,2),(0,-2)): dot(8+x,8+y,'6e231c')
    dot(8,8,'a0402f')
    return a
def export(root): tile().image().convert('RGB').save(root+'textures/gui/goals.png')
