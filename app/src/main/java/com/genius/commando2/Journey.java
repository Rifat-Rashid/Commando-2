package com.genius.commando2;
import static java.lang.Math.*;
import com.badlogic.gdx.math.MathUtils;
import java.util.ArrayList;

/** Camera key points and scripted scenery for the first three missions. */
final class Journey {
    final Battle b;
    final boolean tower,stepped;
    boolean climbing;
    private boolean summit;
    final ArrayList<int[]> steps=new ArrayList<>();
    final ArrayList<int[]> camera=new ArrayList<>();
    private static final int[] HOMES={450,455,465,470,475,477,482,488};
    private static final int[] HEIGHTS={298,299,298,297,298,299,298,299};
    final Wildlife.Animal[] chicks=new Wildlife.Animal[8];
    float rooster=435,roostY=295,target;
    int face=-1,roostTime,roostPose=1,standing,pig1,pig2;
    boolean boarded,bridgeDown,shaftClear,doorOpen,spikes;
    final ArrayList<Device> devices=new ArrayList<>();
    static final class Device {
        Battle.Actor actor;
        int type,offset,flash;
        float power;
        boolean open,active;
        Device(Battle.Actor a){
            actor=a;type=a.source.typ;
            a.frame=1+9*(type-1);
            if(type==3||type==4){
                a.enemy=true;a.width=15;a.height=30;
                a.x+=type==3?6:5;a.y+=type==3?33:40;
            }
            if(type==7){a.enemy=true;a.width=45;a.height=200;a.x+=60;a.y+=16;}
        }
    }
    Battle.Actor train;
    private int railOffset,boardTick=-1;

    // Shape 4835 is a four-step outline at (-322,-176) inside the train.
    static float roof(Battle.Actor car,float x){
        int u=round((x-car.x)*20);
        if(u<=-6440||u>3780)return 9999;
        return car.y-176+(u<=-3540?47.95f:u<=-1540?28.95f:u<=540?0:25.95f);
    }
    boolean onTrain(){return train!=null&&boarded;}
    // get_ground_hit requires both the vector hit and a solid pixel at (1,1)
    // in the tiny sample. The latter clips the right and bottom edges.
    boolean trainSolid(float x,float y){
        int u=round((x-train.x)*20),v=round((y-train.y)*20);
        if(u<=-6440||u>=3755||v>=115)return false;
        if(u>=515&&u<=540)return v>=-3036;
        return v>=round((roof(train,x)-train.y)*20);
    }
    float trainLimit(float x){
        if(x<=b.camX+10||x>=b.camX+580)return b.x;
        float ahead=b.x+2*(x-b.x),feet=b.y-15;
        return trainSolid(ahead,feet)&&!trainSolid(b.x,feet)?b.x:x;
    }
    boolean trainContact(float before,float probe){
        if(b.vy<0){
            if(trainSolid(b.x,b.y-54)&&!trainSolid(b.x,before)){b.vy=3;return true;}
            return false;
        }
        if(trainSolid(b.x,b.grounded?b.y+10:probe)&&!trainSolid(b.x,b.y-54)){
            if(!boarded){
                boarded=true;boardTick=b.time;target=1200;b.audio.play(76);
            }
            if(!b.grounded)b.vx=0;
            b.vy=Battle.footAdjustment(b.y,roof(train,b.x));
            b.y+=b.vy;b.grounded=true;
            return true;
        }
        if(!b.grounded)return false;
        // The fall clip starts the jumper at +5 for the next update.
        b.grounded=false;b.vy=5;
        return true;
    }
    boolean ready(Levels.Tile t){
        // The allowed panel count changes on landing or clearing the encounter.
        if(b.section==7)return t.frame<=39||boarded;
        if(b.section==8)return t.frame<=52||climbing&&(t.frame<=56||shaftClear);
        if(b.section==9)return t.frame<=63||climbing&&(t.frame<=67||shaftClear);
        if(tower)return t.frame<=96||climbing&&(t.frame<=100||shaftClear);
        if(t.frame>=107&&!bridgeDown)return false;
        if(t.frame==109)return bridgeDown&&b.camY>750;
        if(t.frame>=110)return boarded&&b.time!=boardTick&&b.camX>t.x-640;
        return true;
    }
    float ascent=-4;
    int burst,gunSide,gunTick,headTick;
    Journey(Battle battle){
        b=battle;
        tower=b.mission==3&&b.section==15;
        stepped=tower||b.mission==3&&(b.section==8||b.section==9);
        if(b.mission==3){
            if(b.section==7)b.map.dir=2;
            devices();
        }
        for(int[] c:Cues.CAMERA)if(c[0]==b.mission&&c[1]==b.section)camera.add(c);
        for(int[] s:Cues.STEPS){
            Levels.Tile t=b.levels.tiles[b.mission][s[1]];
            if(s[0]==b.mission&&b.map.tiles.contains(t))steps.add(new int[]{s[2],s[3]+t.x,s[4]+t.y,s[5],t.frame});
        }
        if(b.mission==1&&b.section==1){
            pig1=max(0,b.random.nextInt(61)-1);
            pig2=max(0,b.random.nextInt(61)-1);
            for(int i=0;i<chicks.length;i++){
                chicks[i]=new Wildlife.Animal(2251,HOMES[i],HEIGHTS[i],i%2==0?1:-1);
                chicks[i].speed=b.random.nextFloat();
            }
        }
        if(b.mission==2&&b.section==1){
            b.spawn(4281,118,188,1,"","");
            b.spawn(1827,80,200,1,"","");
            b.spawn(4144,410,302,1,"","");
            b.spawn(4335,460,88,1,"","");
            b.spawn(4273,485,362,1,"stand","");
            b.spawn(4266,179,358,-1,"stand","");
        }
    }
    static final int[] WIDTH={0,146,108,88,66,36,23,146,118,80};
    // The deck rises at both ends. Shape 3289 is placed at (-174,-39).
    private static float deck(float x){
        if(x<70.95f)return x*18.7f/70.95f;
        if(x<270.8f)return 18.7f-(x-70.95f)/199.85f;
        return 17.7f-(x-270.8f)*16.2f/71.2f;
    }
    float boatFloor(float x,float y){
        for(int i=0;i<steps.size();i++){
            int[] p=steps.get(i);
            if(p[0]!=3291)continue;
            float dx=x-p[1]+174;
            if(dx>0&&dx<=342){
                float top=p[2]-39+deck(dx);
                if(y<=top)return top;
            }
        }
        return 9999;
    }
    float floor(float x,float y){
        float f=boatFloor(x,y);
        for(int i=0;i<steps.size();i++){
            int[] p=steps.get(i);
            if(p[0]==3291)continue;
            float top=p[2]+13,left=p[1];
            if(p[0]==5683)left+=p[3]==7?4:p[3]==8?8:p[3]==9?3:0;
            // The foot can overlap the landing strip at the apex of a jump.
            if(x>=left&&x<=left+WIDTH[p[3]]&&y<=top+(p[0]==5683?11:0))f=min(f,top);
        }
        if(b.mission==3){
            for(int i=0;i<b.actors.size();i++){
                Battle.Actor a=b.actors.get(i);
                if(a.id==5806&&a.source.typ==1){
                    float left=a.x+10;
                    if(x>=left&&x<=left+230&&y<=a.y+22)f=min(f,a.y+11);
                }
                if(a.id==5723&&!bridgeDown&&x>=a.x+16&&x<=a.x+372&&y<=a.y+17)f=min(f,a.y+17);
                if(a.id==4838){
                    float top=roof(a,x);
                    if(y<=top)f=min(f,top);
                }
            }
        }
        return f;
    }
    // Only the named ledges switch scroll direction, even if several share a pose.
    private void startStep(int[] step){
        int frame=step[4];
        if(frame==52&&step[1]==1540||frame==63||frame==96)climbing=true;
        if(frame==56&&step[3]==4)shaftClear=true;
        if(frame!=100||step[3]!=9||summit)return;
        summit=true;
        for(Levels.Spawn p:b.levels.tiles[3][100].actors){
            if(p.mode!=min(1,b.game.difficulty))continue;
            b.spawn(p.id,p.x,p.y,p.dir,p.label,p.drop);
            b.actors.get(b.actors.size()-1).source=p;
        }
    }
    private boolean onSurface(Art.Part g,float left,float top,float x,float y){
        return Landing.rectangle(g,round((left-b.camX+g.m.m02)*20),round((top-b.camY+g.m.m12)*20),
                round((x-b.camX)*20),round((y-b.camY)*20),true);
    }
    boolean onStep(int[] step,float x,float y){
        return onSurface(b.art.part(step[0],step[3],"g"),step[1],step[2],x,y);
    }
    boolean stepLanding(float probe){
        float top=9999;
        for(int i=devices.size()-1;i>=0;i--){
            Device d=devices.get(i);
            if(d.type!=1)continue;
            Battle.Actor a=d.actor;
            Art.Part g=b.art.part(5806,1,"g");
            if(onSurface(g,a.x,a.y,b.x,probe)){
                top=a.y+g.m.m12;
                break;
            }
        }
        if(top==9999)for(int i=steps.size()-1;i>=0;i--){
            int[] step=steps.get(i);
            if(!b.levels.tiles[3][step[4]].active||!onStep(step,b.x,probe))continue;
            if(!b.grounded)startStep(step);
            top=step[2]+13;
            break;
        }
        if(top==9999)return false;
        if(!b.grounded)b.vx=0;
        b.vy=Battle.footAdjustment(b.y,top);
        b.y+=b.vy;b.grounded=true;
        return true;
    }
    private static float pan(float origin,float target){
        double y=round(origin*20)/20.0,d=target-y;
        return abs(d)<=2?target:(int)((y+signum(d)*max(1,abs(d)/30))*20)/20f;
    }
    void climb(){
        if(b.section==9){
            b.camY=min(1600,Battle.scroll(b.camY,b.y-b.camY-180,b.vy,1));
            return;
        }
        if(summit){
            b.camX=pan(b.camX,590);
            b.camY=pan(b.camY,-1600);
        }
        b.camY=max(-1600,Battle.scroll(b.camY,b.y-b.camY-220,b.vy,-1));
    }
    // The bridge camera samples the jumper before gravity and landing.
    void descend(){
        b.camY=min(1200,Battle.scroll(b.camY,b.y-b.camY-180,b.vy,1));
    }
    boolean track(){
        if(tower){
            if(!shaftClear)b.camX=min(590,b.camX);
            else b.camY=pan(b.camY,-1600);
            return true;
        }
        if(stepped){
            if(!shaftClear)b.camX=min(b.section==8?1180:1770,b.camX);
            else if(b.section==9)b.camY=pan(b.camY,1600);
            return true;
        }
        if(b.mission==3&&b.section==16&&!boarded){
            b.camX=min(2360,b.camX);
            if(!bridgeDown)b.camY=0;
            return true;
        }
        if(camera.isEmpty())return false;
        if(b.mission==3&&b.section==7&&!boarded)return false;
        for(int i=0;i<camera.size();i++){
            int[] p=camera.get(i);if(b.camX>p[2])target=p[3];
        }
        // Scripted pans write the display position back in whole twips each tick.
        b.camY=pan(b.camY,target);
        // Advance in whole train steps after the pan and before attaching panels.
        if(onTrain()&&b.time!=boardTick&&train.x-b.camX>=295)b.camX=min(7670,b.camX+10);
        return true;
    }
    void killed(Battle.Actor a){
        if(a.id==3298){
            b.spawn(1887,a.x,a.y-400,1,"","weapon");
            b.actors.get(b.actors.size()-1).limit=5780;
            b.arrow=0;
        }
        if(a.id==3386){
            // These placements are relative to the destroyed hut, not the map tile.
            Levels.Tile tile=b.levels.tiles[1][a.limit==6230?27:33];
            for(Levels.Spawn p:tile.actors){
                if(p.mode!=a.source.mode||p.id==3386||p.id==3372)continue;
                b.spawn(p.id,a.x+p.x-tile.x,a.y+p.y-tile.y,p.dir,p.label,p.drop);
                Battle.Actor next=b.actors.get(b.actors.size()-1);
                next.limit=a.limit;next.source=p;
            }
            b.arrow=0;
        }
        if(tower&&a.armored())shaftClear=true;
        if(b.mission==3&&b.section==9&&a.id==1806&&b.levels.tiles[3][67].actors.contains(a.source)){
            shaftClear=true;
        }
        if(a.id==5720){
            b.walkRight=Float.POSITIVE_INFINITY;
            bridgeDown=true;a.frame=9;
            for(int i=0;i<b.actors.size();i++)if(b.actors.get(i).id==5723)b.actors.get(i).dead=1;
        }
        // Only the first crocodile placed on frame 39 releases the vertical camera.
        if(b.mission==3&&b.section==7&&!boarded&&a.id==4985&&a.source!=null&&a.source.x==450){
            boarded=true;target=800;b.map.dir=1;
        }
    }
    private void pose(int frame){roostPose=frame;roostTime=0;}
    void farm(){
        for(Wildlife.Animal chick:chicks){
            if(chick.atEdge(50))chick.face=-chick.face;
            else chick.x=GuardMotion.advance(chick.x,-chick.face*chick.speed);
        }
        roostTime++;
        if(roostPose==1){
            if(++standing>50+b.random.nextInt(50)){standing=0;pose(9);}
            else if(b.alert)pose(18);
            return;
        }
        boolean room=face>0?rooster>310:rooster<560;
        if(roostPose==9){
            if(room)rooster-=face;
            else face=-face;
            if(b.alert)pose(18);
            else if(b.random.nextInt(50)==0)pose(1);
        }else{
            if(room)rooster-=2*face;
            roostY+=-5+(roostTime-1)*.25f;
            if(roostTime==41)pose(9);
        }
    }
    void step(){
        if(b.mission!=3)return;
        devices();
        if(b.section==16){
            for(int i=0;i<b.actors.size();i++){
                Battle.Actor a=b.actors.get(i);
                if(a.id==5720)bomber(a);
                if(a.id==5723&&a.dead>0)a.y+=5+a.dead;
                if(a.id==4838&&train==null){train=a;b.audio.loop(77);}
            }
            if(train!=null)rideTrain();
        }
    }

    void rideTrain(){
        if(!boarded||b.time==boardTick){train.x+=10;return;}
        // At the repeat point keep local coordinates bounded and scroll the trestle.
        float dx=min(10,7970-train.x);
        railOffset=(railOffset+10-(int)dx)%590;
        if(dx==0)return;
        train.x+=dx;b.x+=dx;
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor a=b.actors.get(i);
            if(a instanceof Incoming||a.id==5257||a.id==5567&&a.source!=null&&a.source.moves==-3)a.x+=dx;
        }
        for(int i=0;i<b.shots.size();i++)b.shots.get(i).x+=dx;
        for(int i=0;i<b.effects.size();i++)b.effects.get(i).x+=dx;
        b.rewards.carry(dx);
    }
    // Stage 3 frame 105 and enemysAction04. Gun sprite 5713 fires
    // on frames 13,17,...,37. The second placement mirrors the first.
    void bomber(Battle.Actor a){
        if(a.dead>0){a.y+=1+a.dead;return;}
        a.width=99;a.height=151;
        if(b.camX<2360)return;
        if(ascent<0){
            a.y+=ascent;
            if(a.y<200)ascent+=.25f;
            return;
        }
        if(++burst>=80-b.game.difficulty*20){
            burst=0;gunTick=1;
            gunSide=a.hp<=a.max*.5f?0:b.random.nextBoolean()?1:-1;
            if(a.hp>a.max*.5f&&a.hp<=a.max*.75f){
                Incoming.homing(b,5566,a.x-70*gunSide,a.y,90,4,12);
            }
        }
        if(gunTick>0&&++gunTick<=37&&gunTick>=13&&gunTick%4==1){
            float angle=30+(gunTick-13)*5;
            for(int side=-1;side<=1;side+=2)if(gunSide==0||side==gunSide)
                b.aimedShot(2728,a.x+side*98,a.y-42,side<0?angle:180-angle,5,5);
        }
        if(a.hp<=a.max*.5f&&++headTick==80){
            headTick=0;
            float x=b.x-b.camX,angle=x<50?180:x<245?135:x<345?90:x<540?45:0;
            Incoming.aimed(b,5719,a.x,a.y-166,angle);
        }
    }
    Device find(Battle.Actor a){
        for(int j=0;j<devices.size();j++)if(devices.get(j).actor==a)return devices.get(j);
        return null;
    }
    // Only these placements are inside the shutter's overAction callback.
    static boolean afterShutter(Levels.Tile t,Levels.Spawn p){
        return (t.frame==69||t.frame==75)&&p.x<t.x;
    }
    private void openDoor(){
        doorOpen=true;
        b.guide(2,b.section==9?407:b.section==11?143:282,108);
        if(b.section==13)return;
        Levels.Tile tile=b.levels.tiles[3][b.section==9?69:75];
        for(Levels.Spawn p:tile.actors){
            if(p.mode!=min(1,b.game.difficulty)||!afterShutter(tile,p))continue;
            b.spawn(p.id,p.x,p.y,p.dir,p.label,p.drop);
            b.actors.get(b.actors.size()-1).source=p;
        }
    }
    // enemy_move_things probes the moved shape at two points near the feet.
    private void carry(Battle.Actor a,float dx){
        if(b.x-b.camX+dx<=10||b.x-b.camX+dx>=580)return;
        float x=b.x-2*dx,y=b.y+5;
        if(b.projectiles.intersects(a,x,b.y,x,b.y)||b.projectiles.intersects(a,b.x,y,b.x,y))
            b.x=GuardMotion.advance(b.x,dx);
    }
    private void moveSpikes(Battle.Actor a,float dx){
        float old=a.x;
        a.x=GuardMotion.advance(old,dx);
        carry(a,a.x-old);
    }
    // enemysAction37 checks the previous position before each powered step.
    void devices(){
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor a=b.actors.get(i);
            if(a.id==5806&&find(a)==null)devices.add(new Device(a));
        }
        for(int i=0;i<devices.size();i++){
            Device d=devices.get(i);Battle.Actor a=d.actor;
            if(d.flash>0)d.flash--;
            if(d.type==7&&spikes){
                if(d.power>0)d.power--;
                else if(a.originX()-b.camX<375)moveSpikes(a,(1+b.game.difficulty)*.5f);
                if(b.strike(b.art.part(5806,55,"g"),a.originX(),a.originY(),1,25,Battle.Hit.CUT,false))
                    b.shakeTicks=8;
            }
            if(!d.active||d.open)continue;
            boolean step=d.type==1;
            if(d.power>0){
                if(d.offset>(step?-200:-70))d.offset-=step?2:1;
                else{
                    d.open=true;b.shakeTicks=8;
                    if(!step)openDoor();
                }
            }else if(d.power< -15){
                if(d.offset<0)d.offset+=step?2:1+b.game.difficulty;
                else d.offset=0;
            }
            if(step&&(d.power>0||d.power< -15)){
                a.x=a.source.x+d.offset;
                carry(a,d.power>0?-2:2);
            }
            if(d.power>=-15)d.power--;
        }
    }
    boolean damage(Battle.Actor a,float damage){
        if(a.id==5720)return ascent<0;
        if(a.id!=5806)return false;
        Device sw=find(a);
        if(sw==null)return true;
        if(sw.type==7){
            if(spikes){sw.power=20;moveSpikes(a,-damage);}
            return true;
        }
        if(sw.flash==0)sw.flash=3;
        for(int i=0;i<devices.size();i++){
            Device d=devices.get(i);
            if(sw.type==3&&d.type==7&&!spikes){spikes=true;b.shakeTicks=8;}
            if(sw.type==3&&d.type==2||sw.type==4&&d.type==1&&d.actor.y+50==a.source.y){
                d.active=true;d.power=damage;
            }
        }
        return true;
    }
    boolean holdExit(){
        return b.mission==3&&((b.section==9||b.section==11||b.section==13)&&!doorOpen||
               (b.section==8||b.section==15)&&!shaftClear);
    }
    boolean drawActor(Battle.Actor a){
        if(a.id==5723&&bridgeDown){
            if(a.dead<16)b.art.draw(a.id,1,0,a.x-b.camX,a.y-b.camY,1,1,-2*a.dead);
            return true;
        }
        if(a.id!=5806)return false;
        Device d=find(a);if(d==null)return false;
        float x=a.source.x-b.camX,y=a.source.y-b.camY;
        if(d.type==1){
            b.art.draw(5777,0,0,x,y);b.art.draw(5778,0,0,x,y);
            b.art.draw(5781,0,0,x+d.offset,y);
        }else if(d.type==2)b.art.draw(5783,0,0,x+d.offset,y);
        else if(d.type==7)b.art.draw(5806,55,b.time,a.x-60-b.camX,a.y-16-b.camY);
        else b.art.draw(5806,a.frame,d.flash==0?0:3-d.flash,x,y);
        return true;
    }
    void draw(){
        if(onTrain()){
            // Frames 117 and 118 use the same 590 x 670 background.
            for(float x=7080-b.camX-railOffset;x<590+b.art.side;x+=590)
                if(x+590> -b.art.side)b.art.draw(4797,1,0,x,930-b.camY);
        }
        for(int i=0;i<steps.size();i++){
            int[] p=steps.get(i);
            if(stepped&&!b.levels.tiles[3][p[4]].active)continue;
            if(abs(p[1]-b.camX-295)<650&&abs(p[2]-b.camY-200)<330)
                b.art.draw(p[0],p[3],b.time,p[1]-b.camX,p[2]-b.camY);
        }
        if(b.mission==1&&b.section==1&&b.camX<750){
            b.art.draw(2233,0,b.time+pig1,135-b.camX,300);
            b.art.draw(2233,0,b.time+pig2,55-b.camX,290,-1,1,0);
            b.art.draw(2334,roostPose,roostTime,rooster-b.camX,roostY,face,1,0);
            for(Wildlife.Animal chick:chicks)
                b.art.draw(chick.id,0,b.time,chick.x-b.camX,chick.y,chick.face,1,0);
        }
    }
}
