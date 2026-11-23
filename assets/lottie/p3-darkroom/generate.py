"""TASK-B2-05: vector darkroom evidence compositions, no external imagery/fonts."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent
APP = ROOT.parents[2] / 'app/src/main/assets/lottie'
GLYPHS = {
    'B': [[(0,1),(0,0),(.7,0),(1,.2),(.7,.5),(0,.5)],[(.7,.5),(1,.7),(.8,1),(0,1)]],
    'O': [[(.2,0),(.8,0),(1,.2),(1,.8),(.8,1),(.2,1),(0,.8),(0,.2),(.2,0)]],
    'D': [[(0,0),(.6,0),(1,.3),(1,.7),(.6,1),(0,1),(0,0)]],
    'Y': [[(0,0),(.5,.5),(1,0)],[(.5,.5),(.5,1)]],
    '4': [[(.8,1),(.8,0),(0,.65),(1,.65)]],
    'V': [[(0,0),(.5,1),(1,0)]],
    'E': [[(1,0),(0,0),(0,1),(1,1)],[(0,.5),(.8,.5)]],
    'R': [[(0,1),(0,0),(.8,0),(1,.15),(1,.35),(.8,.5),(0,.5)],[(.5,.5),(1,1)]],
    'I': [[(0,0),(1,0)],[(.5,0),(.5,1)],[(0,1),(1,1)]],
    'T': [[(0,0),(1,0)],[(.5,0),(.5,1)]],
    'A': [[(0,1),(.5,0),(1,1)],[(.23,.55),(.77,.55)]],
    'S': [[(1,0),(.15,0),(0,.15),(0,.4),(.15,.5),(.85,.5),(1,.6),(1,.85),(.85,1),(0,1)]],
    'L': [[(0,0),(0,1),(1,1)]],
    'U': [[(0,0),(0,.8),(.2,1),(.8,1),(1,.8),(1,0)]],
    'X': [[(0,0),(1,1)],[(1,0),(0,1)]],
    'M': [[(0,1),(0,0),(.5,.55),(1,0),(1,1)]],
}
GLYPHS.update({
    '0': [[(.2, 0), (.8, 0), (1, .2), (1, .8), (.8, 1), (.2, 1), (0, .8), (0, .2), (.2, 0)]],
    '1': [[(.2, .2), (.5, 0), (.5, 1)], [(.15, 1), (.85, 1)]],
    '2': [[(0, .15), (.2, 0), (.8, 0), (1, .2), (1, .4), (0, 1), (1, 1)]],
    '3': [[(0, 0), (1, 0), (.55, .45), (1, .55), (1, .85), (.8, 1), (0, 1)]],
})


def color(hex_value):
    return [int(hex_value[i:i+2], 16)/255 for i in (0, 2, 4)] + [1]


CYAN = color('00E5FF')
INK = color('EAEAEF')
MUTED = color('8A8A93')
EDGE = color('2A2A31')
def fixed(value):
    return {'a':0,'k':value}


def anim(pairs):
    return {'a':1,'k':[dict(t=t,s=v,**({'e':pairs[i+1][1],'o':{'x':[.33],'y':[0]},'i':{'x':[.67],'y':[1]}} if i<len(pairs)-1 else {})) for i,(t,v) in enumerate(pairs)]}


def transform():
    return {'ty':'tr','p':fixed([0,0]),'a':fixed([0,0]),'s':fixed([100,100]),'r':fixed(0),'o':fixed(100)}


def line(points, tint, width=1, opacity=100):
    return {'ty':'gr','it':[
        {'ty':'sh','ks':fixed({'v':points,'i':[[0,0]]*len(points),'o':[[0,0]]*len(points),'c':False})},
        {'ty':'st','c':fixed(tint),'o':fixed(opacity),'w':fixed(width),'lc':2,'lj':2},transform()]}


def polygon(points, tint, opacity=100):
    return {'ty': 'gr', 'it': [
        {'ty': 'sh', 'ks': fixed({'v': points, 'i': [[0, 0]]*len(points), 'o': [[0, 0]]*len(points), 'c': True})},
        {'ty': 'fl', 'c': fixed(tint), 'o': fixed(opacity), 'r': 1}, transform()]}


def rect(x, y, w, h, tint, opacity=100):
    return polygon([[x,y],[x+w,y],[x+w,y+h],[x,y+h]], tint, opacity)


def text(word, x, y, size, tint=INK):
    out=[]
    for index, char in enumerate(word):
        if char == ' ':
            continue
        for stroke in GLYPHS[char]:
            points=[[x+index*size*1.5+a*size,y+b*size*1.4] for a,b in stroke]
            out.append(line(points,tint,max(1.4,size*.075)))
    return out


def layer(name, shapes, opacity=None, pos=None, rotate=0):
    return {'ddd':0,'ty':4,'nm':name,'sr':1,'ip':0,'op':121,'st':0,
        'ks':{'o':opacity or fixed(100),'r':fixed(rotate),'p':fixed(pos or [0,0,0]),'a':fixed([0,0,0]),'s':fixed([100,100,100])},'shapes':shapes}


def corridor():
    s=[rect(-215,-112,430,206,color('131A20'))]
    s += [polygon([[-215,-112],[-62,-50],[-62,40],[-215,94]],color('303B42')),
          polygon([[215,-112],[62,-50],[62,40],[215,94]],color('263139')),
          polygon([[-215,-112],[215,-112],[62,-50],[-62,-50]],color('485358')),
          polygon([[-215,94],[215,94],[62,40],[-62,40]],color('465254')),
          rect(-62,-50,124,90,color('172127')),rect(-32,-42,64,82,color('050B10'))]
    for a in [.15,.38,.66]:
        left=-215+153*a; right=215-153*a; top=-112+62*a; bottom=94-54*a
        s += [line([[left,top],[left,bottom]],color('657679'),2),line([[right,top],[right,bottom]],color('657679'),2),line([[left,bottom],[right,bottom]],color('202D32'),1)]
    s += [polygon([[-50,-105],[50,-105],[21,-80],[-21,-80]],color('94AAA9'),65),line([[-30,-42],[30,-42]],color('769592'),2)]
    return s


def stairs():
    s=[rect(-215,-112,430,206,color('131A21')),
       polygon([[-215,-112],[-80,-65],[-80,94],[-215,94]],color('364046')),
       polygon([[215,-112],[75,-65],[75,94],[215,94]],color('202B35'))]
    for i in range(8):
        y=-60+i*19; half=65+i*15
        s += [polygon([[-half,y],[half,y],[half+15,y+10],[-half-15,y+10]],color('526264')),
              rect(-half-15,y+10,(half+15)*2,8,color('202C33'))]
    s += [line([[-197,76],[-86,-73]],color('9BA7A2'),3),line([[197,76],[86,-73]],color('849492'),3)]
    for i in range(4):
        x=95+i*28;y=-57+i*36
        s += [line([[-x,y],[-x,y+34]],color('697D7D'),2),line([[x,y],[x,y+34]],color('697D7D'),2)]
    return s


def observation():
    s=[rect(-215,-112,430,206,color('26343A')),
       rect(-181,-91,362,142,color('728482'))]
    for x in [-165,-77,11,99]:
        s += [rect(x,-75,70,105,color('4A6266')),polygon([[x,-75],[x+70,-75],[x,-5]],color('A5B4AB'),20)]
    s += [rect(-184,-94,368,8,color('16232B')),rect(-184,48,368,8,color('16232B')),
          rect(-181,-31,362,7,color('16232B')),rect(-184,-91,8,142,color('16232B')),rect(176,-91,8,142,color('16232B'))]
    for x in [-86,2,90]:
        s.append(rect(x,-91,8,142,color('16232B')))
    s += [polygon([[-215,94],[215,94],[164,56],[-164,56]],color('141F27')),
          rect(-77,54,154,7,color('7C9392')),rect(-66,61,5,30,color('425B60')),rect(61,61,5,30,color('425B60'))]
    return s


def bench():
    s=[rect(-215,-112,430,206,color('26383C'))]
    for x in [-180,155]:
        s += [rect(x,-112,12,206,color('17262C')),polygon([[x-45,-60],[x+5,-112],[x+55,-60]],color('4B6866'))]
    for y in [-30,-12,6]:
        s.append(rect(-130,y,260,12,color('9B9E87')))
    s += [rect(-140,29,280,13,color('BDC0A1')),rect(-117,42,9,45,color('17262C')),rect(108,42,9,45,color('17262C')),
          polygon([[48,26],[58,-2],[99,-2],[109,26]],color('886F62'))]
    return s


def cups():
    s=[rect(-215,-112,430,206,color('243139')),rect(-190,-90,380,100,color('526C70')),
       rect(-5,-90,8,100,color('17262C')),polygon([[-215,94],[215,94],[160,0],[-160,0]],color('8C8877'))]
    for x in [-93,53]:
        s += [rect(x-10,56,76,5,color('C3B99E')),polygon([[x,6],[x+46,6],[x+40,54],[x+6,54]],color('CDD0BC')),
              line([[x+46,14],[x+61,14],[x+61,37],[x+44,37]],color('CDD0BC'),5),line([[x+13,-5],[x+9,-20],[x+18,-35]],color('D6DDCA'),2,45)]
    return s


def window_seat():
    s=observation()
    s += [polygon([[-65,52],[-10,39],[32,52],[32,78],[-10,65],[-65,78]],color('C9BEA2')),
          line([[-10,40],[-10,64]],color('806F62'),2),rect(84,37,24,23,color('A6B29B'))]
    return s


def shared_path():
    s=[rect(-215,-112,430,206,color('536A6A')),polygon([[-145,94],[145,94],[18,-60],[-18,-60]],color('A6AA95'))]
    for x in [-180,-110,100,170]:
        s += [rect(x,-112,10,170,color('243A3B')),polygon([[x-55,-30],[x+5,-112],[x+65,-30]],color('354F4B'))]
    for y in [0,28,63]:
        for x in [-20,25]:
            s.append(polygon([[x,y],[x+9,y-4],[x+13,y+7],[x+4,y+12]],color('54615A'),65))
    return s


LAYOUTS={
    2:[([360,240,0],-4,1.27),([360,655,0],4,1.27)],
    3:[([278,174,0],-6,1),([435,454,0],5,1),([286,735,0],-4,1)],
    4:[([185,230,0],-4,.73),([535,260,0],4,.73),([185,615,0],3,.73),([535,645,0],-4,.73)],
}
SCENES=[bench,cups,window_seat,shared_path]
STAGES=[('remember',['RE','MEM','BE','R']),('our',['O','UR']),('days',['D','A','YS'])]
CENTERS={2:[30,90],3:[20,60,100],4:[15,45,75,105]}


def exposure_curve(index,count):
    center=CENTERS[count][index]
    keys=[(0,[0]),(center-14,[0]),(center-6,[100]),(center+6,[100]),(center+14,[0]),(120,[0])]
    return anim(sorted(dict(keys).items()))


def build(name, fragments=None, mode='exposure', count=None):
    layers=[]
    count=count or (len(fragments) if fragments else 4)
    for i,(pos,rotation,scale) in enumerate(LAYOUTS[count]):
        first_layer=len(layers)
        if fragments:
            word=fragments[i]; size=min(56,350/(len(word)*1.5-.5))
            x=-(len(word)*1.5-.5)*size/2;y=-40
            strokes=text(word,x,y,size,CYAN)
            glow=text(word,x,y,size,CYAN)
            for group in glow:
                group['it'][1]['w']=fixed(12)
                group['it'][1]['o']=fixed(8)
            opacity=exposure_curve(i,count) if mode=='exposure' else anim([(0,[0]),(15+i*10,[0]),(40+i*10,[100]),(120,[100])])
            layers.append(layer(f'Evidence 0{i+1} / latent {word}',strokes+glow,opacity,pos,rotation))
            # Fine etched underlines reveal with the evidence; no traveling scanner.
            trace_x=max(-180,x-10)
            etched=[line([[trace_x,54],[trace_x+100,54]],CYAN,1,65),line([[trace_x,58],[trace_x+46,58]],CYAN,1,30)]
            layers.append(layer(f'Evidence 0{i+1} / development traces',etched,opacity,pos,rotation))
        details=[]
        details+=text('0'+str(i+1),-209,111,12,INK)
        details+=[line([[-157,120],[30,120]],EDGE,2),line([[-157,126],[-51,126]],EDGE,1),rect(169,114,40,3,CYAN,60)]
        for tick in range(15):
            details.append(rect(72+tick*5,111,1 if tick%3 else 2,17,MUTED,45))
        for n in range(14):
            y=-108+n*14
            details.append(line([[-214,y],[214,y]],INK,.6,3))
        details += [line([[-208,-105],[-170,-105]],INK,1,45),line([[208,87],[171,87]],INK,1,45)]
        layers.append(layer(f'Evidence 0{i+1} / print and grain',details,pos=pos,rotate=rotation))
        layers.append(layer(f'Evidence 0{i+1} / reconstructed location',list(reversed(SCENES[i]())),pos=pos,rotate=rotation))
        frame=[rect(-225,-122,450,267,color('17191F')),rect(-226,-123,452,269,EDGE),rect(-221,-117,450,267,color('000000'),35)]
        layers.append(layer(f'Evidence 0{i+1} / charcoal photo stock',frame,pos=pos,rotate=rotation))
        for item in layers[first_layer:]:
            item['ks']['s']=fixed([scale*100,scale*100,100])
    # Small loose archive strip behind the photographs, not a device housing.
    layers.append(layer('Archive sleeve / backing',[
        line([[96,43],[594,43]],EDGE,1),line([[96,855],[594,855]],EDGE,1),
        rect(86,34,18,20,EDGE),rect(585,846,18,20,EDGE)]))
    for i,l in enumerate(layers):
        l['ind']=i+1
    markers=([{'tm':c,'cm':f'photo_{i+1:02d}_exposure','dr':0} for i,c in enumerate(CENTERS[count])] if mode=='exposure' else [{'tm':0,'cm':'confirmed_success' if fragments else 'idle','dr':120}])
    return {'v':'5.12.2','fr':30,'ip':0,'op':121,'w':720,'h':900,'nm':name,'ddd':0,'assets':[],'layers':layers,'markers':markers}


def main():
    assets=[build('p3_darkroom_idle',mode='idle')]
    assets += [build(f'p3_darkroom_{word}_idle',mode='idle',count=len(parts)) for word,parts in STAGES]
    assets += [build(f'p3_darkroom_{word}_exposure',parts) for word,parts in STAGES]
    assets += [build('p3_darkroom_success',['REMEMBER','OUR','DAYS'],mode='success')]
    for a in assets:
        data=json.dumps(a,separators=(',',':'),allow_nan=False)+'\n'
        for directory in [ROOT,APP]:
            (directory/(a['nm']+'.json')).write_text(data,encoding='utf-8')
    print(f'Generated {len(assets)} vector assets and identical app copies.')


if __name__=='__main__':
    main()
