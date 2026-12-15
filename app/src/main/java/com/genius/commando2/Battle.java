package com.genius.commando2;
import com.badlogic.gdx.math.MathUtils;
import java.util.ArrayList;
import java.util.Random;
import static java.lang.Math.*;

final class Battle {
    static final int[] INTRO={0,3498,4585,5807,6780}, X={0,85,185,82,205}, Y={0,146,360,324,265};
    static final int[] LAST={0,3,7,16,24};
    final CommandoGame game;
    final GameAudio audio;
    final Art art;
    final Weapons weapons;
    final Levels levels;
    final Rewards rewards=new Rewards(this);
    static final int CAPACITY=99_999_999;
    final int[] ammo=new int[6];
    int ammoFlash,slotFlash;
    private float pointerX,pointerY;
    private int recoilX,recoilY;
    private boolean trigger,shooting,settling;
    // Guards and animals read one flag. Delayed callbacks can clear it
    // during a held shot, and swapping slots does not fire a new press.
    boolean alert;
    private int alertOn,alertOff;
    void explosion(int weapon){
        // The tracer replaces its first callback with the clear action.
        if(weapon==38)alertOff|=1<<5;
        else{alertOn|=1<<5;alertOff|=1<<10;}
    }
    void enemyBlast(){
        alertOn|=1<<5;alertOff|=1<<6;
    }
    private void advanceAlerts(){
        alertOn>>>=1;alertOff>>>=1;
        if((alertOn&1)!=0)alert=true;
        if((alertOff&1)!=0)alert=false;
    }
    final com.badlogic.gdx.math.Affine2 hand=new com.badlogic.gdx.math.Affine2();
    final Projectiles projectiles=new Projectiles(this);
    final Random random=new Random();
    Levels.Section map;
    Fortress fortress;
    Journey journey;
    City city;
    int mission,section,time,score,hp,lives,weapon,cycle,hit,death,passed,intro,face;
    int legs=1,legTime,legFace=1;
    float vx;
    boolean duck,grounded,standHitHead;
    private boolean fallen;
    float x,y,camX,camY,angle,shift;
    double vy;
    final com.badlogic.gdx.math.Matrix4 world=new com.badlogic.gdx.math.Matrix4();
    int warning,arrow,meterPixels,meterFlash;
    int guideFrame,guideDirection,guideX,guideY;
    private int[] endGuide;
    private Actor meter;
    private int meterGoal;
    static final int START_HP=99_999_999, START_LIVES=999_999;
    static final int PROTECTION=51, INJURY=64;
    int electric,damageFlash;
    // Parent pose and the stop action in its nested clip, for both characters.
    enum Hit {
        SHOT(14,31), CUT(21,33), ACID(28,26), FALL(14,31);
        final int pose,stop;
        Hit(int pose,int stop){this.pose=pose;this.stop=stop;}
    }
    Hit defeat;
    Actor captor;
    int restartFlash;
    private int lossDelay;
    // Bar coordinates are stored relative to the empty position at -161.
    // The player saturates display positions at the signed twip limit.
    private static final int BAR_LIMIT=Integer.MAX_VALUE/20+161;
    private int frontBar,backBar,recoverTo,recoverTicks;
    private boolean healing;
    private final Random recovery=new Random(0);
    float shakeX,shakeY;
    int shakeTicks;
    private final Random shake=new Random(0);
    final Random flashes=new Random();
    boolean water;
    private int splashUp,splashDown;
    static class Actor {
        int id,face,cooldown,frame,time,dead,stun;
        float x,y,hp,max,width,height,contactHeight,rotation;
        RocketCrew crew;
        String drop,stance;
        Rifleman rifle;
        Bosses bossState;
        Opponents opponent;
        Hazards hazard;
        Defeat defeat;
        int limit=Integer.MIN_VALUE;
        Patrol patrol;
        Levels.Spawn source;
        boolean enemy,boss,block,noScore,strong,submerged;
        // Last visible flash tick. Plant drains stay red for two ticks.
        int flash,flashTick=-1,contactTick=-11;
        double fallSpeed;
        boolean hitArea,blocked;
        // Check only the edge in the direction of travel. An entrance may start
        // outside the interval. Contact cancels the step, including exact ties.
        boolean canTravel(float dx,boolean fleeing){
            float next=x+dx;
            hitArea=!fleeing&&source!=null&&
                    (dx<0&&next<=source.minX||dx>0&&next>=source.maxX);
            return !hitArea;
        }
        void travel(float dx,boolean fleeing){
            if(canTravel(dx,fleeing))x+=dx;
        }
        boolean airborneShot(){return this instanceof Incoming||id==6121;}
        boolean armored(){return id==3359||id==4232||id==5589||id==6435;}
        boolean aircraft(){return id==1887||id==6128;}
        boolean emitter(){return id==5747||id==5761;}
        float originX(){
            if(id==5806&&source!=null)return frame==55?x-60:frame==1?x:source.x;
            return id==6121?x+9.5f:emitter()?x-face*width:x;
        }
        float originY(){
            if(id==5806&&source!=null)return source.y;
            return id==6121?y-13:emitter()?y-height:y;
        }
    }
    static class Shot {
        float x,y,vx,vy,power,gravity,accel;
        int id,frame,age,weapon,bounce;
        float remaining,speed;
        boolean enemy,submerged;
        int nextSplash,born;
        float scale(){return weapon==36?.75f:1;}
        float rotation(){
            if(enemy&&id==1856)return 0;
            return vx==0&&vy==0?0:MathUtils.atan2Deg(vy,vx);
        }
    }
    static class Flight extends Shot {
        double heading;
        boolean mirror;
        void aim(double degrees){
            heading=mirror?-(180+degrees):degrees;
            if(heading< -180)heading+=360;
            x=(int)(x*20)/20f;y=(int)(y*20)/20f;
        }
        @Override float rotation(){return bounce<0?0:(float)heading;}
    }
    static final class Seeker extends Flight {
        Actor target;
        int targetPart=-1,turns=100;
    }
    static final class Walker extends Flight {
        double horizontal,vertical;
        boolean reverse;
    }
    // Moving clips retain double precision between writes to the twip grid.
    static final class Round extends Shot {
        double horizontal,vertical;
        float angle;
        @Override float rotation(){
            if(id==2735)return age*15;
            if(id==3791)return age*60;
            if(id==6313)return vx<0?180-age:age;
            return angle;
        }
    }
    // The SWF accumulates fall speed as a Number between twip writes.
    static final class Drop extends Shot {
        double fallSpeed;
        Drop(float speed){fallSpeed=speed;}
    }
    // Sprite 6473 duplicates its previous pose on each update. Five copies
    // fade independently, including those left behind after impact.
    static final class Lob extends Shot {
        final float[] trail=new float[10];
        int fade;
        private double vertical,position;
        float opacity(int i){return (192-39*(i+max(0,fade-1)))/256f;}
        int copies(){return min(age,5-max(0,fade-1));}
        boolean step(Battle b){
            if(fade!=0)return ++fade>5;
            if(b.time==born)return false;
            if(abs(x-b.camX-295)>=295||abs(y-b.camY-150)>=250){fade=2;return false;}
            if(age==0){position=y;vertical=vy;}
            System.arraycopy(trail,0,trail,2,8);
            trail[0]=x;trail[1]=y;
            age++;x+=vx;
            vertical+=.4;
            position=(int)((position+vertical)*20)/20.0;
            y=(float)position;vy=(float)vertical;
            boolean hit=b.touches(this);
            if(hit)b.enemyHit(power);
            if(hit||b.levels.material(b.mission,b.map,x,y)==1){
                b.shotImpact(this);fade=1;
            }
            return false;
        }
    }
    static class Effect {
        int id,age,life,frame,born,face=1;
        float x,y,angle;
        boolean impact,submerged;
    }
    private Actor gate,grid,bunker;
    float walkLeft,walkRight;
    int cartSpeed;
    boolean wallAhead;
    void clearWalkBounds(){
        walkLeft=Float.NEGATIVE_INFINITY;
        walkRight=Float.POSITIVE_INFINITY;
    }
    boolean canWalk(float speed){
        // The script compares the proposed move before rounding the new position to twips.
        float next=x+speed;
        if(speed<0)return next>camX+10&&next>walkLeft;
        if(speed>0)return next<camX+580&&next<walkRight;
        return true;
    }
    private float foregroundX;
    Elephant elephant;
    final Wildlife wildlife=new Wildlife();
    final ArrayList<Actor> actors=new ArrayList<>();
    final ArrayList<Shot> shots=new ArrayList<>();
    final ArrayList<Effect> effects=new ArrayList<>();
    Battle(CommandoGame g){game=g;art=g.art;audio=g.audio;weapons=g.weapons;levels=new Levels(art);}
    void start(){
        art.sex=game.sex;art.mission=game.mission;
        mission=game.mission;score=0;hp=START_HP;lives=START_LIVES;weapon=0;
        java.util.Arrays.fill(ammo,CAPACITY);
        audio.music(mission,1);enter(1);intro=openingTicks();
    }
    private int openingTicks(){
        // The final action starts play and removes the clip, except on
        // the cliff where the next frame leaves the boat at the shore.
        return art.clips[INTRO[mission]].frames.length-(mission==4?2:1);
    }
    void enter(int n){enter(n,false);}
    private void enter(int n,boolean keepMeter){
        if(fortress!=null)fortress.dispose();
        fortress=null;journey=null;city=null;audio.stop(77);
        alert=false;alertOn=alertOff=0;
        wildlife.reset();gate=grid=bunker=null;foregroundX=0;elephant=null;meter=null;
        // A room change repositions the same player. Only a fresh
        // start or a checkpoint recovery clears the injury timers.
        if(!keepMeter||n==section)hit=electric=damageFlash=0;
        section=n;map=levels.maps[mission][n];
        clearWalkBounds();
        if(cliff())walkLeft=130;
        guideFrame=0;endGuide=null;
        int last=map.tiles.get(map.tiles.size()-1).frame;
        for(int[] cue:Cues.EXITS)if(cue[0]==mission&&cue[1]==last)endGuide=cue;
        if(mission==3&&n==7)guide(2,435,200);
        actors.clear();shots.clear();effects.clear();rewards.clear();slotFlash=ammoFlash=recoilX=recoilY=0;
        for(Levels.Tile t:map.tiles)t.active=false;
        x=n==1?X[mission]:map.sx;y=n==1?Y[mission]:map.sy;
        vy=camX=camY=angle=0;face=map.dir==-1?-1:1;
        if(!keepMeter){
            // level_start calls adjust_life(0) with both bars placed at x=39.
            frontBar=backBar=min(200,2*hp);
            healing=false;heal(0);
        }
        shakeTicks=0;shakeX=shakeY=vx=0;legs=1;legTime=0;legFace=face;
        defeat=null;captor=null;restartFlash=splashUp=splashDown=0;
        trigger=shooting=settling=false;
        cartSpeed=0;wallAhead=false;
        time=cycle=death=passed=intro=warning=arrow=0;water=false;grounded=true;duck=fallen=standHitHead=false;
        audio.stageFrame(mission,map.tiles.get(0).frame);
        activate();
        if(mission==4)fortress=new Fortress(this);else journey=new Journey(this);
        if(mission==2)city=new City(this);
    }
    private boolean cliff(){return mission==4&&section==1;}
    void activate(){
        for(int i=0;i<map.tiles.size();i++){
            Levels.Tile t=map.tiles.get(i);
            if(t.active)continue;
            if(cliff()){
                // Only the cell at the viewport origin and its three neighbors spawn actors.
                int left=(int)camX/590*590,top=map.minY+(int)(camY-map.minY)/400*400;
                if(t.x<left||t.x>left+590||t.y<top||t.y>top+400)continue;
            }else if(t.x<camX-750||t.x>camX+750||t.y>camY+520||t.y+t.height<camY-120)continue;
            // Adjacent panels are attached when the previous panel comes
            // within 50 px of the leading edge, in the direction of travel.
            if(i>0&&!cliff()){
                Levels.Tile previous=map.tiles.get(i-1);
                if(t.x>previous.x&&previous.x-camX>=50||t.x<previous.x&&previous.x-camX<=-50)continue;
                if(t.x==previous.x&&(t.y>previous.y&&previous.y-camY>=50||t.y<previous.y&&previous.y-camY<=-50))continue;
            }
            // The bridge team appears together when the camera reaches the span.
            if(mission==4&&t.frame==31&&camX<t.x)continue;
            // The previous panel must be within 50 px of the left edge.
            if(mission==4&&section==6&&t.frame>=51&&(fortress==null||!fortress.roadOpen()))continue;
            if(mission==3&&(journey==null?section==15&&t.frame>=97:!journey.ready(t)))continue;
            t.active=true;
            for(int[] rule:Cues.WALK)if(rule[0]==mission&&rule[1]==t.frame){
                if(rule[2]<0)walkLeft=t.x+rule[3];
                else walkRight=t.x+rule[3];
            }
            wildlife.activate(mission,t);
            Art.Part[] decor=art.clips[Levels.BG[mission]].frames[t.frame-1];
            for(Art.Part p:decor){
                if(p.id==2051)spawn(1843,t.x+p.m.m02,t.y+p.m.m12,1,"","");
                if(p.id==2105){
                    spawn(2741,t.x+p.m.m02,t.y+p.m.m12,p.m.m00<0?-1:1,"stand","");
                    Levels.Spawn src=new Levels.Spawn();src.moves=1-random.nextInt(4);src.attacks=99;
                    actors.get(actors.size()-1).source=src;
                }
            }
            Rolling waiting=null;
            for(Levels.Spawn p:t.actors){
                if(mission==3&&(Journey.afterShutter(t,p)||t.frame==100))continue;
                if(p.id==6122)continue; // Created by boarding the carrier.
                if(mission==1&&(t.frame==11&&p.id==1887||t.frame==27&&p.id!=3386||t.frame==33&&p.id==3093))continue;
                if(p.mode!=min(1,game.difficulty)||p.id==6580||p.id==6629||p.id==6674||p.id==6763)continue;
                if(p.id==4573&&t.frame==34){
                    if(city==null||!city.rockReady)continue;
                    city.rockReady=false;
                }
                int spawnX=p.x+Levels.Spawn.draw(random,p.xRange);
                // City waves choose a floor only when the group is released.
                int spawnY=mission==2?p.y:p.y+Levels.Spawn.draw(random,p.yRange);
                spawn(p.id,spawnX,spawnY,p.dir,p.label,p.drop);
                Actor actor=actors.get(actors.size()-1);
                actor.source=p;
                if(mission==1&&t.frame==15&&p.id==3359)bunker=actor;
                if(p.id==5664&&p.typ==2){
                    grid=actor;actor.frame=18;actor.enemy=false;arrow=0;
                }
                if(p.id==5761){
                    actor.frame=p.typ<0?1+random.nextInt(-p.typ):p.typ;
                    actor.time=actor.frame-1;
                }
                if(actor instanceof Boulder)((Boulder)actor).place(p);
                if(p.id==3386)actor.drop="none";
                if(actor.armored()&&p.moves==-1)actor.frame=1;
                if(actor instanceof Truck)((Truck)actor).place(mission,t.frame);
                if(actor instanceof Rolling){
                    Rolling r=(Rolling)actor;
                    if(r.place(t))waiting=r;
                }else if(p.id==2869&&waiting!=null&&p.moves==0){
                    actor.opponent=new Opponents(this,actor);
                    actor.opponent.load=waiting;waiting=null;
                }
                if(p.id==5806&&(p.typ==5||p.typ==6)){
                    gate=actor;gate.frame=p.typ==5?37:46;
                }
                if(mission==3&&section==7&&p.id==5567&&t.frame>=45)actor.drop="none";
                if(mission==1&&(t.frame==7||t.frame==9)&&p.id==1827)actor.submerged=true;
                for(int[] lock:Cues.LOCKS)
                    if(lock[0]==mission&&lock[1]==t.frame&&lock[2]==p.mode&&lock[3]==p.id&&lock[4]+t.x==p.x&&lock[5]+t.y==p.y)actor.limit=lock[6];
            }
        }
    }
    void spawn(int id,float px,float py,int dir,String label,String drop){
        Actor a;
        if(id==4909)a=elephant=new Elephant();
        else if(id==4573)a=new Boulder();
        else if(id==4565)a=new Lookout();
        else if(id==5720)a=new Airship();
        else if(id==6122)a=new Robot();
        else if(id==1806)a=new Truck();
        else if(id==4237)a=new Transport();
        else if(Breakable.accepts(id))a=new Breakable();
        else a=id==3372||id==3382?new Rolling():new Actor();
        a.id=id;a.x=px;a.y=py;a.face=dir;a.stance=label;a.drop=drop;
        a.boss=section==LAST[mission]&&(id==3269||id==3984||id==5257||id==6580||id==6629||id==6674||id==6763);
        a.enemy=a.boss||Actors.hostile(id);
        a.noScore=Actors.noScore(id);
        a.block=id==3386||id==4266||id==4273||id==4335||id==1843||id==1806||id==1809||id==3298;
        a.hp=a.max=max(1,Actors.hp(id,game.difficulty));
        if(id==6580||id==6629||id==6674)a.crew=new RocketCrew(art,id,a.max);
        a.frame=art.label(id,label);a.cooldown=18+random.nextInt(35);
        a.width=id==3386?120:id==4266||id==4273?66:id==1843?11:a.boss?75:id==1806?74:a.block?19:16;
        a.height=id==3386?190:id==4266||id==4273?48:id==1843?14:a.boss?116:id==1806?58:a.block?36:label.equals("grovel")?20:label.equals("crouch")?37:56;
        if(a instanceof Robot){a.width=66;a.height=72;}
        if(a.armored()){a.frame=43;a.width=70;a.height=64;}
        if(id==3298){a.width=46;a.height=170;a.drop="none";}
        if(id==1843){a.hp=a.max=5;a.width=15;a.height=15;}
        a.submerged=id==4985&&label.equals("water");
        if(id==4804){a.block=true;a.width=27.5f;a.height=232;}
        if(id==6510){a.frame="foodB".equals(drop)?9:1;a.width=15;a.height=26;}
        if(a instanceof Transport){a.width=80;a.height=38;a.frame=1;}
        if(a instanceof Breakable)((Breakable)a).init(art);
        // Emitter artwork starts at the corner. Projectiles use a bottom-center anchor.
        if(a.emitter()){a.width=17.5f;a.height=35;a.x+=a.face*a.width;a.y+=a.height;}
        if(id==4565){a.frame=1;a.width=label.equals("grovel")?30:16;a.height=label.equals("grovel")?25:41;}
        if(id==5720){a.enemy=false;a.width=90;a.height=80;}
        if(id==6474){a.enemy=false;a.width=104;a.height=120;a.limit=1770;}
        if(id==6474||a.boss&&(mission!=4||id==6763)){
            meter=a;meterFlash=0;meterPixels=meterGoal=200;
            warning=80;audio.play(47);
        }
        actors.add(a);
    }
    private boolean missionClear(){return passed==1&&section==LAST[mission];}
    void swap(int dx){
        if(intro>0||passed!=0||!hasBody())return;
        int slot=weapon;
        for(int i=0;i<6;i++){
            slot=(slot+6+dx)%6;
            if(game.loadout[slot]!=0)break;
        }
        // Input arrives before step decrements the two-tick highlight.
        selectSlot(slot);
        slotFlash++;
    }
    private void selectSlot(int slot){
        if(game.loadout[slot]!=game.loadout[weapon])cycle=0;
        weapon=slot;
        slotFlash=2;audio.play(91);
    }
    float floor(float px,float py){return floor(px,py,true);}
    private float floor(float px,float py,boolean includeProps){
        float f=levels.floor(mission,map,px,py);
        for(int i=0;i<actors.size();i++){
            Actor a=actors.get(i);
            if(a.dead!=0||a.id==1843||a.id==4804||a.id==3386||!a.block)continue;
            // Landing already tests these masks at the player's feet. A
            // geometric fallback here would fill the gap between barrels.
            if(!includeProps&&Landing.prop(a))continue;
            if(a.id==3372){
                if(px>=a.x-32&&px<=a.x+24&&py<=a.y-70)f=min(f,a.y-70);
                continue;
            }
            if(a instanceof Truck){
                float roof=((Truck)a).roof(px);
                if(py<=roof)f=min(f,roof);
                continue;
            }
            float h=a.y-a.height;
            if(py>h)continue;
            // The pots' grey target masks cannot support the player.
            if(a instanceof Breakable){
                if(a.id<4346&&((Breakable)a).spans(px))f=min(f,h);
            }else if(abs(px-a.x)<a.width)f=min(f,h);
        }
        if(city!=null)f=min(f,city.floor(px,py));
        if(fortress!=null)f=min(f,fortress.floor(px,py));
        if(journey!=null&&(includeProps||!journey.stepped))f=min(f,journey.floor(px,py));
        return f;
    }
    void step(int move,boolean jump,boolean down,boolean fire,float aimX,float aimY){
        time++;
        if(restartFlash>0)restartFlash--;
        advanceMeter();
        // The animation stops on frame 29 or 23. Sound starts on frame 3.
        if(gate!=null&&gate.time>0&&gate.time<(gate.frame==37?28:22)){
            gate.time++;
            if(gate.time==2)audio.play(108);
        }
        if(death>0){advanceDefeat();return;}
        advanceAlerts();
        if(mission==1&&section==1)journey.farm();
        if(intro>0){
            int frame=time+1;
            if(mission==1){
                if(frame==3)audio.play(66);if(frame==57)audio.play(69);
                if(frame==69||frame==77)audio.play(70);if(frame==118)audio.play(67);
            }else if(mission==2){
                if(frame==46)audio.play(82);if(frame==63)audio.play(89);
                if(frame==74)audio.play(55);if(frame==80)audio.play(83);if(frame==110)audio.play(69);
            }
            // The HUD begins updating on level_start. Input starts one tick later.
            if(--intro==0)advanceHealth();
            return;
        }
        if(missionClear()){
            shots.clear();
            for(int i=actors.size()-1;i>=0;i--)if(actors.get(i).airborneShot())actors.remove(i);
            if(mission==4)effects.clear();
            game.finish(true);return;
        }
        advanceHealth();
        if(ammoFlash>0)ammoFlash--;
        if(slotFlash>0)slotFlash--;
        advanceInjury();
        // Foreground and grid callbacks use the position before player input.
        foregroundX=x;
        // Child 5663 fires on frame 3 of 6, before advancing the actor clock.
        if(grid!=null&&grid.time%6==1&&hit==0&&overlaps(art.part(5664,18,"hit"),grid.x,grid.y,1)){
            electrocute(20+3*game.difficulty);
            effect(1393,0,x,y-30,4).impact=true;
            if(death>0)return;
        }
        // Only these rooms spawn crocodiles or swarms.
        if(mission==1&&section==1||mission==3&&section<=7&&section%2==1||mission==4&&section==5){
            Hazards.bites(this);
            if(death>0)return;
        }
        // The stage keeps moving beneath the wipe. Frame 13 switches
        // rooms under full cover, and frame 25 removes the overlay.
        boolean wiping=passed>0;
        if(wiping){
            if(++passed==13){
                enter(fortress!=null?fortress.next:section+1,true);
                passed=13;time=1;
                return;
            }
            move=cycle=0;vx=0;jump=down=fire=false;
        }
        if(fallen&&hit<=PROTECTION){
            // Control returns after the injury. Don't leave a survivor in
            // a repeated damage loop if the camera never caught up.
            fallen=false;
            if(y-camY>450){enter(section,true);return;}
            vy=5;
        }
        advanceShake();
        if(captor!=null){move=0;jump=down=false;}
        if(hit>PROTECTION){move=0;jump=down=false;}
        if(arrow>0)arrow--;
        advanceGuide();
        if(fortress!=null){
            fortress.beforeInput();
            if(death>0)return;
        }else if(journey.bridgeDown&&!journey.boarded)journey.descend();
        // Input reads the previous standing probe. The new crouch clip's mask
        // takes effect after this horizontal move, even if the speed changed.
        float oldHeight=bodyHeight();
        if(hit<=PROTECTION)duck=grounded&&(down||duck&&standHitHead);
        if(jump&&grounded&&!duck&&!standHitHead){grounded=false;vy=-15;audio.play(57);}
        if(move!=0){
            legFace=move;
            vx=move*(duck?1.5f:6)*(water?.5f:1);
        }else vx=grounded?0:round(vx*95)/100f;
        standHitHead=solidAt(x,y-54);
        // In-air coasting keeps hundredths of speed but the clip moves in twips.
        float nx=x+vx;
        if(!grounded&&move==0&&vx!=0)nx=(int)((round(x*20)/20.0+round(vx*100)/100.0)*20)/20f;
        nx=MathUtils.clamp(nx,map.minX+6,map.maxX+584);
        if(fortress!=null)fortress.restrictWalk();
        if(!canWalk(vx))nx=x;
        if(elephant!=null)nx=elephant.limit(x,nx);
        if(journey!=null&&journey.train!=null){
            // The side probe sees the approaching car before it moves.
            // The jumper checks the roof after it moves, even on a miss.
            nx=journey.trainLimit(nx);
            if(!journey.boarded)journey.train.x+=10;
        }
        if(vx!=0||mission==1&&section==LAST[1]){
            // The cart's last push affects the wall probe, not the player's input speed.
            float ahead=x+2*(vx+cartSpeed);
            wallAhead=solidAt(ahead,y-15)||solidAt(ahead,y-oldHeight)&&!leavingBunker(oldHeight);
            if(wallAhead||Landing.blocks(this,ahead))nx=x;
        }
        // moveX_action checks standing support before translating. The fall
        // clip then starts the jumper at +5 at the new horizontal position.
        boolean standing=grounded&&!fallen;
        if(standing)verticalMotion();
        x=nx;
        // Save the scroll speed before landing can zero it. Aim and collision
        // still use the view that was displayed when the input arrived.
        float travel=vx;
        if(cliff())camera(travel);
        boolean steppedOff=standing&&!grounded&&vy>0;
        if(!fallen&&(!standing||steppedOff))verticalMotion();
        // The waterfall clears immersion after the jumper finishes its step.
        if(water&&mission==3&&x>levels.tiles[3][43].x+300)water=false;
        if(death>0)return;
        // Pit contact can interrupt input during the vertical step.
        if(hit>PROTECTION)fire=false;
        int pose=grounded?(duck?15:1)+(move==0?0:7):vy>0?37:29;
        // Jump and fall share the same nested clip across the apex.
        if(pose==legs||pose>=29&&legs>=29)legTime++;
        else legTime=0;
        legs=pose;
        int w=game.loadout[weapon];
        advanceArm(w,move,fire,aimX,aimY,game.hoverAim&&!wiping&&hasBody());
        rewards.step();
        updateActors();updateShots();
        updateEffects();
        if(death>0)return;
        wildlife.step(this);
        if(!cliff())camera(travel);
        activate();
        if(fortress!=null){if(fortress.step()&&!wiping)passed=1;}
        else {journey.step();if(city!=null)city.step();if(!wiping)exit();}
        checkGuide();
        if(passed==25)passed=0;
    }
    // start_shoot installs a frame handler. After release, stop_shoot keeps
    // that handler until the offsets settle, while the arm clip finishes.
    private void advanceArm(int w,int move,boolean fire,float aimX,float aimY,boolean hover){
        if(fire||hover){pointerX=aimX;pointerY=aimY;}
        if(trigger!=fire){
            trigger=fire;
            if(!fire){
                shooting=alert=false;
                settling=hasBody();
            }else if(!settling){
                shooting=true;
                if(w>=15&&ammo[weapon]>0)alert=true;
                // A first touch supplies the cursor position a mouse already had.
                if(!hover)aimAtPointer();
            }
        }
        int duration=game.sex==0?weapons.delay[w]:weapons.altDelay[w];
        if(cycle>0&&++cycle>duration)cycle=0;
        if(shooting&&ammo[weapon]==0){
            // Let the last clip finish. The fallback always selects the
            // second inventory slot and cannot fire until the next tick.
            if(cycle==0&&random.nextBoolean()){
                audio.play(22);
                if(random.nextInt(10)==0)selectSlot(1);
            }
        }else if(shooting&&cycle==0){
            cycle=1;ammo[weapon]--;audio.weapon(w);
        }else if(shooting&&cycle==2){
            if(abs(90+angle)>30)recoilY=w<=4?-80:w==59?-10:-10*(duration-2);
            else recoilX=-50*face;
        }else if(recoilX!=0)recoilX-=10*Integer.signum(recoilX);
        else if(recoilY!=0)recoilY-=10*Integer.signum(recoilY);
        else settling=false;

        // Both the clip actions and the firing callback see the previous
        // arm rotation. gameControl02 then updates the pose for display.
        if(cycle==(game.sex==0?weapons.start[w]:weapons.altStart[w]))attack(w);
        if(fire||hover||cycle!=0||settling)aimAtPointer();
        else if(move!=0){face=move;angle=0;}
    }
    private void aimAtPointer(){
        float dx=pointerX+camX-x,dy=pointerY+camY-y+30;
        face=dx>0?1:-1;
        double arm=face*(90+Math.atan2(dy+recoilY,dx+recoilX)/.01745);
        if(arm< -180)arm+=360;
        if(arm>180)arm-=360;
        angle=(float)(arm-90);
    }
    int torsoPose(){
        return min(10,(int)(abs(90+angle)/20)+1)+(shooting?10:0);
    }
    // A jump into the tank can leave the player's head inside the roof.
    // Allow retreat toward the opening only while already wedged there.
    private boolean leavingBunker(float height){
        if(mission!=1||section!=1||!grounded||vx>=0||!standHitHead)return false;
        float localX=x-levels.tiles[1][15].x;
        return localX>=270&&localX<350&&y>=325&&y<345&&solidAt(x,y-height);
    }
    private enum Probe { WALL, PIT, ROUND, PLAYER, TRACKING }
    int playerMaterial(float px,float py){return terrainContact(px,py,Probe.PLAYER);}
    int shotMaterial(float px,float py,boolean tracking){
        return terrainContact(px,py,tracking?Probe.TRACKING:Probe.ROUND);
    }
    private boolean solidAt(float px,float py){return terrainContact(px,py,Probe.WALL)==1;}
    int pitContact(float probe){return terrainContact(x,probe,Probe.PIT);}
    // get_ground_hit checks the shape, then reads pixel (1,1) from a 2x2
    // draw of the same mask. Blending with a solid bank loses the pit color.
    private int terrainContact(float px,float py,Probe probe){
        Ground g=levels.ground;
        for(int i=0;i<map.tiles.size();i++){
            Levels.Tile t=map.tiles.get(i);
            // Some ground shapes extend past the 590-pixel panel.
            int margin=probe==Probe.ROUND||probe==Probe.PLAYER||probe==Probe.TRACKING?10:0;
            if(px<t.x-margin||px>t.x+590+margin||py<t.y||py>t.y+t.height)continue;
            float u=round((px-t.x)*20)/20f,v=round((py-t.y)*20)/20f;
            int shape=g.material(mission,t.frame,u,v,true);
            if(shape==0)continue;
            if(probe==Probe.TRACKING)return 1;
            int left=g.material(mission,t.frame,u+1.25f,v+1.25f);
            if(probe==Probe.WALL){
                if((shape==1||shape==-1)&&left==1)return 1;
                continue;
            }
            int right=g.material(mission,t.frame,u+1.75f,v+1.25f);
            // A solid pixel just inside a bank wins even if the shape
            // hit at the pivot came from the adjoining water.
            if(probe==Probe.PLAYER&&left==1&&right==1)return 1;
            if(probe==Probe.PIT){
                if(right<=-2&&(left==right||left==0))return right;
            }else if((probe==Probe.PLAYER||shape==1||shape==-1)&&(left==shape||right==shape)
                    &&(left==right||left==0||right==0))return shape;
        }
        return 0;
    }
    private boolean riverSection(){return mission==1&&section==1||mission==3&&section==7;}
    private boolean surface(float px,float py){
        return riverSection()&&terrainContact(px,py,Probe.ROUND)==-1;
    }
    // adjustY probes one pixel in either direction and corrects up to five.
    static float footAdjustment(float y,float floor){
        float hi=(float)ceil(floor-y);
        return MathUtils.clamp(MathUtils.clamp(0f,hi-1,hi),-5,5);
    }
    // The blue strip and the bank share a vertical edge. The shape gates
    // contact, but the color sampled just inside the bank decides support.
    private boolean landOnBank(Levels.Tile bank,float probe){
        Ground g=levels.ground;
        int frame=bank.frame;
        float u=x-bank.x,v=y-bank.y,foot=probe-bank.y;
        if(g.material(mission,frame,u,foot,true)==0||g.material(mission,frame,u+1.25f,foot+1.25f)<=0)return false;
        // adjustY follows the actual outline, including the water strip.
        int dy=0;
        while(dy<5&&g.material(mission,frame,u,v+dy+1,true)==0)dy++;
        while(dy>-5&&g.material(mission,frame,u,v+dy-1,true)!=0)dy--;
        if(!grounded)vx=0;
        y+=dy;vy=dy;grounded=true;
        return true;
    }
    // The blue fill is a 30 px surface strip. Water persists all the way
    // down to the floor. Only a rising jumper can leave through the strip.
    void verticalMotion(){
        float f=floor(x,y-(grounded?10:0),false);
        if(grounded)vy=0;
        else vy=water?MathUtils.clamp(vy,-9,9):min(15,vy+.85);
        float before=y;
        if(grounded&&elephant!=null&&elephant.land(this))return;
        if(grounded&&Landing.rebound(this))return;
        // AVM1 keeps speed as a Number but truncates the display position to twips.
        if(!grounded)y=(int)((round(y*20)/20.0+vy)*20)/20f;
        float probe=(float)(y+vy);
        if(!grounded&&elephant!=null&&elephant.land(this))return;
        if(!grounded&&vy>=0&&Landing.rebound(this))return;
        if(fortress!=null&&vy>=0){
            float deck=fortress.landingSurface(x,grounded?y+10:probe);
            if(deck!=9999){
                if(!grounded)vx=0;
                vy=footAdjustment(y,deck);
                y+=vy;grounded=true;return;
            }
        }
        if(journey!=null&&journey.stepped&&vy>=0&&journey.stepLanding(grounded?y+10:probe))return;
        if(journey!=null&&journey.train!=null){
            if(journey.trainContact(before,probe))return;
            // The geometric roof alone cannot catch a miss at the front lip.
            if(f==Journey.roof(journey.train,x))f=9999;
        }
        // The descending probe is one step beyond the new foot position.
        // A platform above a pit takes priority over the background below it.
        if(!grounded&&vy>=0&&death==0&&f>probe){
            int material=pitContact(probe);
            if(material==-2){
                hit=0;
                impact(999,Hit.ACID);
            }else if(material==-3&&impact(20,Hit.CUT))contactEffect(false,y);
            // A fall stops the jumper, even if the hit was survivable.
            if(y-camY>450&&death==0&&passed==0){
                hit=electric=0;
                fallen=impact(999,Hit.FALL)&&death==0;
                return;
            }
        }
        if(riverSection()&&vy>=0&&f<=(grounded?y+10:probe)){
            Levels.Tile bank=mission==3?levels.tiles[3][43]:levels.tiles[1][x<levels.tiles[1][10].x?6:10];
            if(x>=bank.x&&x<bank.x+590&&f==levels.floor(mission,map,x,grounded?y-10:before)){
                if(landOnBank(bank,grounded?y+10:probe))return;
                f=9999;
            }
        }
        // A thin ledge can end between the old position and the probe.
        // Require support at the probe except for decks and the spike base.
        if(vy>=0&&!grounded&&f<=probe&&(water||journey!=null&&f==journey.boatFloor(x,before)
                ||levels.material(mission,map,x,f-15)==-3||levels.material(mission,map,x,probe)>0)){
            vy=footAdjustment(y,f);
            y+=vy;vx=0;grounded=true;
        }else if(grounded&&f<=y+10&&levels.material(mission,map,x,y+10)>0){
            // The 2x2 material sample loses its last covered pixel before
            // the geometric edge. An overlapping object can still support us.
            if(levels.material(mission,map,x+1.25f,y+11.25f)<=0&&f==levels.floor(mission,map,x,y-10)){
                grounded=false;vy=5;return;
            }
            vy=footAdjustment(y,f);
            y+=vy;
        }else if(vy>=0&&f<=y+(grounded?10:0)
                &&(grounded||water||f<levels.floor(mission,map,x,before))){
            y=f;vy=0;grounded=true;
        }else{
            if(grounded)vy=5;
            grounded=false;
            if(vy<0){
                if(Landing.overhead(this)||solidAt(x,y-54)){vy=3;return;}
                if(water&&(surface(x,before-5)||surface(x,before)||surface(x,before+5))){
                    water=false;
                    if(time>=splashUp)splashUp=splash(x,probe);
                }
                // jump_Action tests the head in screen coordinates after moving.
                if(y-camY<54)vy=0;
            }else if(!water&&surface(x,probe)){
                water=true;
                if(time>=splashDown)splashDown=splash(x,probe);
            }
        }
    }
    int splash(float px,float py){
        effect(985,0,px,py,14).impact=true;
        audio.play(85);
        return time+14;
    }
    void crossWater(Shot s){
        if(!surface(s.x,s.y))return;
        if(time<s.nextSplash){audio.play(85);return;}
        s.nextSplash=splash(s.x,s.y);
        s.submerged=s.vy>0;
    }
    int defeatAge(){return min(death,defeat.stop)-1;}
    private void advanceDefeat(){
        death++;
        advanceShake();
        // The jumper keeps running until landing except for acid and falls.
        if(!grounded&&defeat!=Hit.ACID&&defeat!=Hit.FALL)verticalMotion();
        updateActors();updateShots();updateEffects();
        if(backBar>0){advanceHealth();return;}
        if(--lossDelay>0)return;
        if(--lives==0){lives=9_999_999;game.finish(false);return;}
        hp=START_HP;weapon=0;
        java.util.Arrays.fill(ammo,CAPACITY);
        audio.music(0);
        enter(section);
        audio.music(mission,1);
        if(section==1)intro=openingTicks();
        restartFlash=10;
    }
    private void advanceShake(){
        if(shakeTicks>0){
            if(--shakeTicks>0){
                int sign=shakeTicks%2==1?1:-1;
                shakeX=sign*shake.nextInt(3);shakeY=sign*shake.nextInt(3);
            }else shakeX=shakeY=0;
        }
    }
    void updateEffects(){
        for(int i=effects.size()-1;i>=0;i--){
            Effect e=effects.get(i);
            // A secondary blast can create another effect during this loop.
            e.age=e.id==5296||e.id==5312||e.id==4249||e.id==1856||e.id==6121||e.impact?time-e.born:e.age+1;
            if(e.age>=e.life)effects.remove(i);
            else if(!missionClear()&&e.id==4249&&e.age==5)Hazards.blast(this,e);
        }
    }
    // The mission-end clip is composited over the stage while the boss finishes.
    void victory(){
        time++;legTime++;advanceMeter();
        advanceInjury();
        if(damageFlash>0)damageFlash--;
        advanceShake();updateEffects();
        if(mission==3&&journey.train!=null)journey.rideTrain();
        if(!grounded){
            float h=floor(x,y-10);
            vy=min(15,vy+.85f);
            if(vy>=0&&h<=y+vy){y=h;grounded=true;vy=0;}
            else y+=vy;
        }
        for(int i=actors.size()-1;i>=0;i--){
            Actor a=actors.get(i);
            if(a.dead==0){a.time++;continue;}
            if(a.defeat!=null){
                a.time++;
                if(a.defeat.step(this,a)&&!a.boss)actors.remove(i);
            }else if(a.boss)Bosses.victory(this,a);
            else if(++a.dead>28)actors.remove(i);
        }
    }
    float bodyHeight(){return duck?40.5f:54;}
    // Y offsets from the nested leg clips, sampled every 6, 2 or 4 frames.
    private static final int[] IDLE={0,1,2,1}, RUN={1,0,-1,0}, CROUCH_RUN={11,10,9,10};
    int torsoOffset(){
        switch(legs){
            case 1:return IDLE[legTime/6%4];
            case 8:return RUN[legTime/2%4];
            case 15:return 10;
            case 22:return CROUCH_RUN[legTime/4%4];
            default:return 0;
        }
    }
    private static float follow(float origin,float offset,double speed){
        int twips=round(offset*20);
        if(twips==0||twips*speed<0)return origin;
        int correction=(abs(twips)+100)/200;
        return (int)(round(origin*20)+20*(speed+(twips>0?correction:-correction)))/20f;
    }
    // Ordinary stages scroll one way. Even a stationary player on the
    // threshold advances the view when both speed and correction are zero.
    static float scroll(float origin,float offset,double speed,int direction){
        int distance=round(offset*20)*direction;
        if(distance<0)return origin;
        double step=abs(speed)+(distance+100)/200;
        double next=round(origin*20)/20.0+direction*(step==0?8:step);
        return (int)(next*20)/20f;
    }
    void camera(float travel){
        if(journey!=null&&journey.stepped&&journey.climbing&&!journey.shaftClear){
            journey.climb();
            return;
        }
        if(cliff()){
            camX=Levels.clampX(map,follow(camX,x-camX-295,round(travel*100)/100.0));
            if(grounded)camY=MathUtils.clamp(follow(camY-map.minY,y-camY-200,vy)+map.minY,map.minY,0);
            return;
        }
        if(map.dir==-2){
            camY=max(map.minY,scroll(camY,y-camY-220,vy,-1));
            return;
        }
        if(map.dir==2){
            camY=min(800,scroll(camY,y-camY-180,vy,1));
            return;
        }
        float target;
        if(elephant!=null&&elephant.mounted)target=max(camX,elephant.x-295);
        else if(city!=null&&city.followingBarrel())target=max(camX,city.focus()-295);
        else target=scroll(camX,x-camX-295,round(travel*100)/100.0,map.dir);
        target=Levels.clampX(map,target);
        for(int i=0;i<actors.size();i++){
            Actor a=actors.get(i);
            if(a.dead!=0||a.limit==Integer.MIN_VALUE)continue;
            target=map.dir==-1?max(a.limit,target):min(a.limit,target);
        }
        if(journey==null||!journey.onTrain())camX=target;
        x=MathUtils.clamp(x,camX+5,camX+585);
        if(journey!=null&&journey.track())return;
        float low=9999,high=-9999;
        for(int i=0;i<map.tiles.size();i++){
            Levels.Tile t=map.tiles.get(i);
            if(t.x<camX-589||t.x>camX+589)continue;
            low=min(low,t.y);high=max(high,t.y+t.height-400);
        }
        float goal=MathUtils.clamp(y-276,low,high);
        camY+=MathUtils.clamp(goal-camY,-15,15);
    }
    void exit(){
        if((gate!=null&&gate.time==0)||(journey!=null&&journey.holdExit()))return;
        if(section==LAST[mission])return;
        float u=x-camX,v=y-camY;

        boolean end=map.dir==-1?camX==map.minX:camX==map.maxX;
        if(map.dir==-2)end=camY<=map.minY+1;
        if(!end)return;
        if(map.ex==999){
            if(map.dir==-2||u>500)passed=1;
        }else if(map.atExit(u,v))passed=1;
    }
    boolean refill(){
        if(ammo[weapon]>=999)return false;
        ammo[weapon]=CAPACITY;ammoFlash=2;
        return true;
    }
    void heal(int amount){
        recoverTo=(healing?recoverTo:hp)+amount;
        if(recoverTo>100)recoverTo=START_HP;
        healing=true;
        recoverTicks=0;
    }
    private void advanceHealth(){
        if(damageFlash>0)damageFlash--;
        int target=2*recoverTo;
        // The movie compares clip positions. Its initial goal exceeds the
        // coordinate range, so healing can continue past the starting HP.
        if(healing){
            backBar=min(BAR_LIMIT,min(target,backBar+1));
            if(frontBar<target&&++recoverTicks==10){
                recoverTicks=0;
                hp++;
                frontBar=min(BAR_LIMIT,frontBar+2);
            }
            return;
        }
        if(backBar>target)backBar--;
        else backBar=min(BAR_LIMIT,target);
        if(frontBar>2*hp)frontBar-=2;
        else if(frontBar<2*hp)frontBar=min(BAR_LIMIT,2*hp);
        else if(hp>0&&frontBar<backBar&&++recoverTicks==100){
            recoverTicks=0;
            hp++;
            frontBar=2*hp;
        }
    }
    void electrocute(int power){
        if(!impact(power))return;
        audio.play(44);
        if(death==0){electric=hit;shakeTicks=8;}
    }
    // The mc clips have translation-only placements. Their killer markers
    // scale the same 21 by 58 rectangle (1851) on each attack frame.
    boolean strike(Actor a,int frame,int power,Hit cause){
        Art.Part mc=art.part(a.id,a.frame,"mc");
        Art.Part marker=art.part(mc.id,frame,"killer");
        boolean metal=cause==Hit.SHOT||a.id==5080||a.id==5177;
        return strike(marker,a.x+a.face*mc.m.m02,a.y+mc.m.m12,a.face,power,cause,metal);
    }
    boolean strike(Art.Part p,float originX,float originY,int face,int power,Hit cause,boolean metal){
        if(!overlaps(p,originX,originY,face)||!enemyHit(power,cause))return false;
        contactEffect(metal,y-30);
        return true;
    }
    boolean overlaps(Art.Part p,float originX,float originY,int face){
        float dx=(x-originX)*face-p.m.m02,dy=y-originY-p.m.m12;
        // Symbol 1019 is 35 by 35. Round the scaled bounds to whole twips.
        float w=round((p.id==1019?700:420)*p.m.m00)*.05f;
        float h=round((p.id==1019?700:1160)*p.m.m11)*.05f;
        return dx>=-12&&dx<=w+12&&dy>=0&&dy<=h+bodyHeight();
    }
    void contactEffect(boolean metal,float atY){
        audio.play(metal?55:99+flashes.nextInt(2));
        effect(metal?1393:1205,0,x,atY,metal?4:10).impact=true;
    }
    boolean enemyHit(float base){return enemyHit(base,Hit.SHOT);}
    boolean enemyHit(float base,Hit cause){
        return impact(base+3*game.difficulty,cause);
    }
    boolean impact(float power){return impact(power,Hit.SHOT);}
    boolean impact(float power,Hit cause){
        if(hit>0||death>0||missionClear())return false;
        hurt(round(power*(game.difficulty+1)*.5f),cause);
        if(vy<0)vy=3;
        if(death==0&&power>10&&captor==null){
            hit+=INJURY;
            trigger=shooting=settling=alert=false;
            vx=0;cycle=recoilX=recoilY=0;
        }
        return true;
    }
    void hurt(int damage,Hit cause){
        if(hit>0||death>0)return;
        frontBar=min(frontBar,2*hp);
        backBar=min(backBar,2*hp);
        hp=max(0,hp-damage);
        healing=false;
        // AVM1 rounds a negative delta toward positive infinity at half steps.
        recoverTo=hp==0?0:hp-round(-damage*(.3f+recovery.nextInt(3)/10f));
        recoverTicks=0;
        if(hp==0){
            death=1;defeat=cause;lossDelay=100;vx=0;cycle=0;
            audio.play(111+game.sex);
            if(cause==Hit.ACID)audio.play(85);
        }else{hit=PROTECTION;damageFlash=2;}
    }
    void attack(int w){
        int sex=game.sex;
        Art.Part arm=art.part(sex==0?879:1680,1,"r_arm");
        Art.Part clip=art.part(arm.id,w,"mc");
        // Position after movement already includes this tick's displacement.
        double radians=toRadians(90+angle);
        float c=(float)cos(radians),s=(float)sin(radians);
        hand.m00=face*c;hand.m01=-face*s;hand.m10=s;hand.m11=c;
        hand.m02=x+face*arm.m.m02;
        hand.m12=y-24+torsoOffset()+arm.m.m12;
        if(weapons.symbol[w]==0){
            projectiles.melee(w,clip);
            return;
        }
        Projectiles.place(hand,clip.m);
        if(w==35||w==58)shakeTicks=8;
        float ox=hand.m02,oy=hand.m12;
        for(int i=0;i<weapons.count[w];i++){
            float direction=angle+(random.nextFloat()*2-1)*weapons.spread[w]*(90+angle)/90;
            float speed=weapons.speed[w]+random.nextInt(max(1,weapons.variation[w]));
            Shot clipShot=shot(weapons.symbol[w],weapons.frame[w],ox,oy,
                face*speed*MathUtils.cosDeg(direction),speed*MathUtils.sinDeg(direction),
                weapons.power[w],weapons.gravity[w],weapons.acceleration[w],false);
            projectiles.launched(clipShot,w,speed,direction);
        }
    }
    Round aimedShot(int id,float px,float py,double degrees,int speed,int power){
        degrees%=360;
        if(degrees>180)degrees-=360;
        if(degrees< -180)degrees+=360;
        double radians=degrees*.01745;
        speed+=game.difficulty;
        double dx=cos(radians)*speed,dy=sin(radians)*speed;
        Round r=(Round)shot(id,1,px,py,(float)dx,(float)dy,power,0,0,true);
        r.angle=(float)degrees;r.horizontal=dx;r.vertical=dy;
        return r;
    }
    Shot shot(int id,int frame,float px,float py,float vx,float vy,float power,float g,float accel,boolean enemy){
        Shot b;
        if(id==6473)b=new Lob();
        else if(id==1856)b=new Drop(vy);
        else if(enemy||id==1256||id==1337)b=new Round();
        else{
            Flight f=id==1364?new Walker():id==1295?new Seeker():new Flight();
            f.mirror=face<0;
            f.heading=toDegrees(atan2(vy,vx));
            if(f.heading==180)f.heading=-180;
            b=f;
        }
        if(b instanceof Round){Round r=(Round)b;r.horizontal=vx;r.vertical=vy;}
        b.born=time;b.id=id;b.frame=frame;b.x=px;b.y=py;b.vx=vx;b.vy=vy;b.power=power;b.gravity=g;b.accel=accel;b.enemy=enemy;b.submerged=!enemy&&water;shots.add(b);return b;
    }
    Effect effect(int id,int frame,float px,float py,int life){
        Effect e=new Effect();e.id=id;e.x=px;e.y=py;e.life=life;e.frame=frame;e.born=time;effects.add(e);return e;
    }
    // The fortress door belongs to its commander alone. In the five
    // single-room patrol encounters the entire original squad guards it.
    private boolean guard(Actor a){
        return a.source!=null&&(mission==4?a.id==3984:a.id==5567||a.id==5080||a.id==5177);
    }
    void damage(Actor a,float damage){damage(a,damage,0);}
    void damage(Actor a,float damage,int points){damage(a,damage,points,Defeat.Cause.NORMAL);}
    void damage(Actor a,float damage,int points,Defeat.Cause cause){
        if(a==grid||a.dead!=0||a.id==1809||a.aircraft()&&a.hp<=0||(a.id==6474||a.id==5720)&&!a.enemy)return;
        if(a.crew!=null&&a.crew.left>0)return;
        if(a instanceof Boulder){((Boulder)a).push(this,damage);return;}
        if(a instanceof Incoming){((Incoming)a).damage(this,damage);return;}
        if(!a.noScore)score+=points;
        if(journey!=null&&journey.damage(a,damage))return;
        if(a.id==5664){
            a.hp-=damage;
            if(a.hp>0){a.flashTick=time;a.flash=WHITE;return;}
            // The broken terminal stays in the background. The second
            // callback removes the field and both movement restrictions.
            a.dead=1;a.frame=10;a.time=a.flash=0;
            audio.play(52);
            if(unlock(a)&&grid!=null){
                grid.dead=1;grid.frame=27;grid=null;walkRight=Float.POSITIVE_INFINITY;audio.play(44);
            }
            return;
        }
        if(a.id==4985)Hazards.wake(this,a);
        if(a.id!=5620){
            a.flashTick=time;
            a.flash=hitColor(a,damage);
        }
        if(a instanceof Robot){((Robot)a).hit(this,damage);return;}
        if(a.id==4581){
            if(a.opponent==null)a.opponent=new Opponents(this,a);
            a.opponent.jeepHit(damage,cause);
            return;
        }
        if(a instanceof Truck||a.armored()){
            a.hp=max(0,a.hp-damage);
            if(a.hp>0){a.flash=WHITE;return;}
            a.flash=0;a.dead=1;a.frame=a.armored()?art.label(a.id,"explode"):11;a.time=0;
            enemyBlast();shakeTicks=8;audio.play(56);
            killed(a);
            return;
        }
        if(a instanceof Transport){((Transport)a).damage(damage);return;}
        if(a instanceof Breakable){((Breakable)a).damage(this,damage);return;}
        if(Hazards.damage(this,a,damage))return;
        if(a instanceof Rolling){
            a.hp-=damage;
            if(a.hp>0){a.flash=WHITE;return;}
            a.flash=0;a.dead=1;a.time=0;a.frame=8;
            enemyBlast();audio.play(56);shakeTicks=8;rewards.drop(a);
            return;
        }
        a.hp-=damage;
        if(a==meter&&warning==0)meterGoal=max(0,round(200*a.hp/a.max));
        if(a.id==6474){
            if(a.hp>0)return;
            a.dead=1;a.time=0;a.frame=144;
            shakeTicks=8;audio.play(56);killed(a);
            return;
        }
        if(a instanceof Airship){
            if(a.hp<=0){
                ((Airship)a).fall();shakeTicks=8;audio.play(56);killed(a);
            }
            return;
        }
        if(a instanceof Lookout){
            if(a.hp>0)return;
            ((Lookout)a).detach(this);
        }
        a.stun=3;
        if(a.hp>0){audio.play(34);return;}
        a.dead=1;a.time=0;
        if(Defeat.applies(a.id))
            a.defeat=new Defeat(this,a,cause);
        else a.frame=art.label(a.id,a.id==3269?"explode":"die");
        if(a.crew!=null){
            // The next section launches while the previous one falls behind the camera.
            a.flash=0;audio.play(56);audio.play(78);shakeTicks=8;
            int next=a.id==6580?6629:a.id==6629?6674:6763;
            spawn(next,a.x,a.y-(next==6763?464:284),1,"stand","");
            actors.get(actors.size()-1).enemy=false;
            return;
        }
        if(a.boss){
            passed=1;cycle=0;legs=1;legTime=0;duck=false;hit=electric=0;
            if(a.id==3269||a.id==5257)shakeTicks=8;
            return;
        }
        if(a.defeat==null)audio.play(a.block?88:60+random.nextInt(4));
        if(gate!=null&&gate.time==0&&guard(a)){
            boolean clear=true;
            for(int i=0;i<actors.size();i++){
                Actor other=actors.get(i);
                if(other.dead==0&&guard(other)){clear=false;break;}
            }
            if(clear){gate.time=1;walkRight=Float.POSITIVE_INFINITY;}
        }
        killed(a);
    }
    private void killed(Actor a){
        if(a==bunker){bunker=null;walkRight=Float.POSITIVE_INFINITY;guide(1,480,270);}
        rewards.drop(a);
        unlock(a);
        if(city!=null)city.killed(a);
        if(journey!=null)journey.killed(a);
    }
    // Flash duration follows the simulation clock, independent of AI and drawing.
    static final int PINK=1,WHITE=2,RED=3,YELLOW=4;
    private int hitColor(Actor a,float damage){
        if(Defeat.applies(a.id)){
            if(time-a.contactTick>=11){
                a.contactTick=time;
                Art.Part body=art.body(a);
                a.contactHeight=body==null?a.height:21*abs(body.m.m10)+58*abs(body.m.m11);
            }
            return PINK;
        }
        switch(a.id){
            case 3388:case 3463:case 4339:case 4581:return PINK;
            case 3269:case 5257:case 6474:
                if(a.hp<=damage||flashes.nextInt(3)!=0)return 0;
                if(a.id==6474&&a.hp-damage>=a.max/3&&a.hp-damage<=a.max*2/3)return PINK;
                // The aircraft changes phase after choosing the flash color.
                if(a.id==5257)return a.hp<a.max*.375f?RED:WHITE;
                return a.hp-damage<a.max*.5f?RED:WHITE;
            case 6122:return a.hp-damage<250*(game.difficulty+1)?RED:WHITE;
            case 5720:return a.hp>damage&&flashes.nextInt(3)==0?WHITE:0;
            case 6580:return flashes.nextBoolean()?RED:0;
            case 4281:case 4573:case 5806:case 6121:case 6628:case 6670:return 0;
            default:return a.block?RED:a.hp>damage?WHITE:0;
        }
    }
    boolean unlock(Actor a){
        if(a.limit==Integer.MIN_VALUE)return false;
        for(int i=0;i<actors.size();i++){
            Actor other=actors.get(i);
            if(other.dead==0&&other.limit==a.limit){arrow=0;return false;}
        }
        arrow=61;
        return true;
    }
    private void advanceInjury(){
        // On the last injury frame the newly attached unbreaker also runs.
        // A light hit starts it on the following tick instead.
        if(hit>0)hit-=hit==PROTECTION+1?2:1;
        if(electric>0)electric--;
    }
    float playerAlpha(){
        // AVM1 stores 60 percent as a fixed-point color multiplier.
        return hit>0&&hit<PROTECTION&&(PROTECTION-hit)%10<5?153f/256:1;
    }
    // The injured and defeated poses replace g entirely. A flashing player
    // can still intercept a shot while protected.
    boolean hasBody(){return death==0&&hit<=PROTECTION;}
    boolean containsPoint(float px,float py){
        // Shape 3 in symbol 623 includes the top and right edges for point
        // tests. MovieClip-to-MovieClip tests use inclusive bounds instead.
        return hasBody()&&px>x-12&&px<=x+12&&py>=y-bodyHeight()&&py<y;
    }
    private boolean touches(Shot s){return containsPoint(s.x,s.y);}
    private void shotImpact(Shot s){
        // The hit labels stop the parent while a nested clip runs to its removal action.
        int frame=7,life=31,sound=90;
        boolean angled=false;
        switch(s.id){
            case 2728:life=11;sound=33+flashes.nextInt(2);break;
            case 2735:frame=8;break;
            case 3092:frame=6;break;
            case 3358:case 6473:break;
            case 2740:frame=5;life=10;sound=102;angled=true;break;
            case 3791:case 6313:life=10;sound=102;angled=true;break;
            case 6244:life=5;sound=102;break;
            case 6414:sound=59;break;
            case 6673:frame=9;break;
            default:effect(973,0,s.x,s.y,10);return;
        }
        Effect e=effect(s.id,frame,s.x,s.y,life);
        e.impact=true;
        e.submerged=s.submerged;
        if(angled)e.angle=s.rotation();
        if(abs(s.vx)+abs(s.vy)>2)audio.play(sound);
    }
    void updateShots(){
        for(int i=shots.size()-1;i>=0;i--){
            Shot b=shots.get(i);
            if(!b.enemy){
                boolean remove=projectiles.update(b);
                if(missionClear())return;
                if(remove)shots.remove(i);
                continue;
            }
            if(b instanceof Lob){
                if(((Lob)b).step(this))shots.remove(i);
                continue;
            }
            if(b.id==1856){
                if(Hazards.dropStep(this,(Drop)b))shots.remove(i);
                continue;
            }
            // A newly attached clip starts moving on the next enterFrame.
            if(b.born==time)continue;
            if(abs(b.x-camX-295)>=295||abs(b.y-camY-150)>=250){
                shots.remove(i);
                continue;
            }
            Round r=(Round)b;
            if(r.gravity!=0){r.vertical+=.4;r.vy=(float)r.vertical;}
            if(r.id==2728)r.frame=2;
            r.age++;
            r.x=GuardMotion.advance(r.x,r.horizontal);
            r.y=GuardMotion.advance(r.y,r.vertical);
            // Ordinary enemy shots have no g clip. Test the moved point once.
            int material=terrainContact(r.x,r.y,Probe.ROUND);
            if(material==-1)crossWater(r);
            boolean hit=touches(b);
            if(hit)enemyHit(b.power);
            if(hit||material==1){
                shotImpact(b);
                shots.remove(i);
            }
        }
    }
    void updateActors(){
        for(int i=actors.size()-1;i>=0;i--){
            Actor a=actors.get(i);
            if(a==gate||a.dead>0&&a.boss&&passed>0)continue;
            if(a==elephant){elephant.step(this);continue;}
            if(a.id==6518||a.id==5806)continue;
            if(a.id==5664){
                if(a.frame==27)actors.remove(i);
                else a.time++;
                continue;
            }
            if(a instanceof Lookout&&a.dead==0){
                if(((Lookout)a).step(this))actors.remove(i);
                continue;
            }
            if(a instanceof Airship){
                if(((Airship)a).step(this))actors.remove(i);
                continue;
            }
            if(a.id==5723){
                if(a.dead>0){
                    int age=time-journey.collapseTick;
                    if(age>=51)actors.remove(i);
                    else{a.rotation=-2*age;a.y+=5+age;}
                }
                continue;
            }
            if(a instanceof Robot){
                if(((Robot)a).step(this))actors.remove(i);
                continue;
            }
            if(a instanceof Truck){
                if(((Truck)a).step(this))actors.remove(i);
                continue;
            }
            if(a instanceof Transport){
                if(((Transport)a).step(this))actors.remove(i);
                continue;
            }
            if(a instanceof Breakable){
                if(((Breakable)a).step(this))actors.remove(i);
                continue;
            }
            if(a instanceof Rolling){
                if(((Rolling)a).step(this))actors.remove(i);
                continue;
            }
            a.time++;
            if(a.dead>0){
                if(a.id==6474){
                    a.time=time-a.flashTick;
                    a.frame=min(182,144+a.time);
                    continue;
                }
                if(a.armored()){
                    Opponents.wreck(this,a);
                    continue;
                }
                if(a.defeat!=null){
                    if(a.defeat.step(this,a))actors.remove(i);
                    continue;
                }
                if(a.id==4581){
                    if(a.opponent.coast())actors.remove(i);
                    continue;
                }
                if(a.aircraft()){
                    if(Hazards.wreck(this,a))actors.remove(i);
                    continue;
                }
                if(++a.dead>(a.id==3298?66:a.id==5620?18:a.crew!=null?30:28)){
                    actors.remove(i);
                    if(a.boss&&a.crew==null)passed=1;
                }
                continue;
            }
            if(a.id==1809){
                // blocksAction settles sandbags at the same feet probe as guards.
                if((a.source==null||!a.source.inAir)&&abs(a.x-camX-295)<345)
                    GuardMotion.step(this,a,0,false,false,false);
                continue;
            }
            if(a instanceof Boulder){((Boulder)a).tick(this);continue;}
            if(a instanceof Incoming){((Incoming)a).step(this);continue;}
            if(a.id==6474){Opponents.tick(this,a);continue;}
            if(a.id==3269||a.id==3984||a.id==5257){Bosses.tick(this,a);continue;}
            if(a.boss&&mission==4||a.id==4838)continue;
            if(city!=null&&city.tick(a))continue;
            if(Hazards.tick(this,a))continue;
            if((!a.enemy&&a.id!=4252)||abs(a.x-camX-295)>(a.id==3463?1500:a.limit!=Integer.MIN_VALUE?700:a.id==4581?510:470)||!a.boss&&a.id!=3463&&abs(a.y-camY-200)>380)continue;
            if(a.stun>0){a.stun--;continue;}
            if(a.id==2741){Rifleman.tick(this,a);continue;}
            if(a.id==5567||a.id==5080||a.id==5177){Patrol.tick(this,a);continue;}
            if(Opponents.tick(this,a))continue;
            float dx=x-a.x,dy=y-a.y;
            a.face=dx<=0?1:-1;
            if(a.boss){
                if(a.id==3269&&a.x>camX+450)a.x-=2;
                if(a.id>=6580)a.y=min(camY+190,a.y+4);
            }
            int id=a.id;
            if(--a.cooldown==0){
                String action=id==2741?(a.stance.equals("grovel")?"g_shoot":a.stance.equals("crouch")?"c_shoot":"s_shoot1"):
                    id==5567?"shoot1_1":id==5080?"shoot_1":id==3984?"attack1":"shoot";
                a.frame=art.label(id,action);a.time=0;
                int projectile=Actors.projectile(id);
                if(projectile>0||a.boss){
                    float origin=a.y-a.height*.66f;
                    float theta=MathUtils.atan2(y-29-origin,dx);
                    for(int q=a.boss?-1:0;q<=(a.boss?1:0);q++){
                        float dir=theta+q*.23f;
                        aimedShot(projectile>0?projectile:2728,a.x,origin,dir/.01745,8,12);
                    }
                    audio.play(24);
                }
            }
            if(a.cooldown<=-20){a.frame=art.label(id,a.stance);a.cooldown=max(16,Actors.cooldown(id));a.time=0;}
            if(abs(dx)<a.width+10&&abs(dy)<46)enemyHit(8);
            else if(a.cooldown>0&&abs(dx)>170&&!a.boss&&Actors.speed(id)>0&&a.stance.indexOf("grovel")<0){
                float nx=a.x-a.face*Actors.speed(id),fy=levels.floor(mission,map,nx,a.y-5);
                if(abs(fy-a.y)<9){a.x=nx;a.y=fy;a.frame=art.label(id,id==5567?"run1":id==5080?"walk":"s_walk");}
            }
        }
    }
    // scene_end_arrow is a one-shot callback on the last background panel.
    void checkGuide(){
        if(endGuide==null)return;
        Levels.Tile panel=levels.tiles[mission][endGuide[1]];
        if(panel.active&&camX==panel.x){
            guide(endGuide[2],endGuide[3],endGuide[4]);
            endGuide=null;
        }
    }
    void guide(int direction,int px,int py){
        guideFrame=1;guideDirection=direction;guideX=px;guideY=py;
    }
    void advanceGuide(){
        if(guideFrame>0&&++guideFrame>61)guideFrame=0;
    }
    private void drawGuide(){
        // The fork displays both directions. Each icon follows the widescreen shift.
        if(guideDirection==0)art.draw(1899,guideFrame,guideFrame-1,47+shift,200,-1,1,0);
        int angle=abs(guideDirection)==2?guideDirection*45:0;
        art.draw(1899,guideFrame,guideFrame-1,guideX+shift,guideY,guideDirection==-1?-1:1,1,angle);
    }
    void advanceMeter(){
        if(meter==null)return;
        if(warning>0){
            if(meter.dead>0){meter=null;warning=0;return;}
            if(--warning==50||warning==20)audio.play(47);
            // Frame 80 replaces the warning with a white flash on the bar.
            if(warning==1){warning=0;meterFlash=5;}
        }else{
            if(meterFlash>0)meterFlash--;
            if(meterPixels>meterGoal)meterPixels--;
            else meterPixels=meterGoal;
        }
    }
    boolean bossInView(){
        if(meter!=null)return true;
        for(int i=0;i<actors.size();i++)if(actors.get(i).boss)return true;
        return false;
    }
    void draw(){
        float side=game.left/game.scale;
        // Widen the view without moving the logical 590 px camera or changing enemy triggers.
        shift=map.maxX-map.minX>=2*side?MathUtils.clamp(0,side+camX-map.maxX,camX-map.minX-side):0;
        // Center the ascent so the outer mounts stay clear of the right-hand controls.
        if(mission==4&&section==24)shift*=MathUtils.clamp(1+camY/400,0,1);
        game.batch.setTransformMatrix(world.setToTranslation(shift+shakeX,shakeY,0));
        // Reflect only exposed scenery. Flipped rooms have their bitmap
        // origin on the right, so the copies there must face forward.
        for(int i=0;i<map.tiles.size();i++){
            Levels.Tile t=map.tiles.get(i);
            if(t.backdrop==0||t.y>=camY+400||t.y+t.height<=camY)continue;
            float x=t.x-camX,y=t.y-camY;
            int w=art.clips[t.backdrop].w;
            if(x+shift>=590+side+w||x+shift+2*w<=-side)continue;
            float top=max(t.y,camY),bottom=min(t.y+t.height,camY+400);
            // The stairwell exit sign starts 96 px in. Extend only the
            // blank wall beside it so a second arrow never points back.
            float wall=t.backdrop==6005?max(1,side/90):1;
            if(x+shift> -side&&!map.covered(t.x-w,top,bottom))
                art.draw(t.backdrop,1,0,t.reversed?x-w:x,y,t.reversed?1:-wall,1,0);
            if(x+shift+w<590+side&&!map.covered(t.x+w,top,bottom))
                art.draw(t.backdrop,1,0,t.reversed?x+w:x+2*w,y,t.reversed?wall:-1,1,0);
        }
        for(int i=0;i<map.tiles.size();i++){
            Levels.Tile t=map.tiles.get(i);
            if(t.x+800+shift<camX-side||t.x+shift>camX+590+side||t.y>camY+400||t.y+t.height<camY)continue;
            if(mission==3&&section==16&&t.frame>=117)continue;
            int frame=city==null?t.frame:city.scenery(t.frame);
            if(mission==4&&section==6)frame=fortress.roadFrame(frame);
            art.draw(Levels.BG[mission],frame,time,t.x-camX,t.y-camY);
        }
        if(journey!=null)journey.draw();
        if(city!=null)city.draw();
        if(wildlife.behind)wildlife.draw(this);
        for(int i=0;i<actors.size();i++){
            Actor a=actors.get(i);
            // The arriving car belongs to the opening clip until level_start.
            if(intro>0&&a.id==4266&&a.source==null)continue;
            if(a.airborneShot()&&a.dead!=0||a.id==6128&&a.frame==0)continue;
            if(a.id==4335&&(a.frame>=13&&a.frame<=15||a.frame>=30&&a.frame<=32))continue;
            if(a.id==1843||a.id==4249&&(a.dead!=0||a.hazard==null||!a.hazard.visible))continue;
            if(a.dead==0&&a.rifle!=null&&a.rifle.hidden())continue;
            if(abs(a.x-camX-295)>580||abs(a.y-camY-200)>520)continue;
            if(a==elephant){elephant.draw(this);continue;}
            if(a==gate){art.draw(a.id,a.frame,gate.time,a.x-camX,a.y-camY);continue;}
            if(journey!=null&&journey.drawActor(a))continue;
            if(a.id==5774&&a instanceof Incoming&&((Incoming)a).rolling()){
                art.draw(5773,1,a.time,a.x-camX,a.y-camY,1,1,a.rotation);
                continue;
            }
            art.boss=a.dead==0?a.bossState:null;
            art.beamFrame=fortress==null?0:fortress.beamFrame(a);
            if(a.id==6580)art.launchFrame=fortress.launchFrame;
            if(a.id==6763)art.cannonFrame=fortress.cannon;
            float alpha=a.id==4249?.5f:a.id==3298&&a.dead>31&&a.dead%2==1?.4f:1;
            if(a.id==5723&&a.dead>0){
                int age=time-journey.collapseTick;
                if(age>15&&age%2==1)alpha=102/256f;
            }
            if(a instanceof Breakable)alpha=((Breakable)a).opacity();
            float tilt=a.id==6121?180:a.rotation;
            art.actor(a,time,a.originX()-camX,a.originY()-camY,tilt,alpha);
            art.boss=null;art.beamFrame=0;

        }
        if(fortress!=null)fortress.draw();
        if(!wildlife.behind)wildlife.draw(this);
        rewards.draw();
        if(intro>0){
            art.worldOffset=shift;
            art.draw(INTRO[mission],time+1,time,0,0);
            art.worldOffset=0;
            game.batch.setTransformMatrix(world.idt());return;}
        if(cliff()&&camY> -400&&camX<251+side)
            art.draw(6780,186,185,-camX,-camY);
        float px=x-camX,py=y-camY;
        int w=game.loadout[weapon];
        if(death>0)art.draw(game.sex==0?1428:1726,defeat.pose,defeatAge(),px,py,1,1,0,water);
        else if(hit>PROTECTION){
            int age=PROTECTION+INJURY-hit;
            art.player(game.sex==0?1428:1726,14,age,px,py,1,1,electric>0&&age>0&&age<=32&&age%5<3,water);
        }else{
            float alpha=playerAlpha();
            art.weapon=w;art.aim=90+angle;art.fire=cycle;
            art.player(game.sex==0?663:1468,legs,legTime,px-(game.sex==0?1:2),py-24,legFace,alpha,false,water);
            int pose=torsoPose();
            art.player(game.sex==0?879:1680,pose,time,px,py-24+torsoOffset(),face,alpha,false,water);
        }
        for(int i=0;i<shots.size();i++){
            Shot b=shots.get(i);
            if(b instanceof Lob)art.lob((Lob)b,camX,camY);
            else {
                float scale=b.scale();
                boolean flip=b instanceof Flight&&((Flight)b).mirror&&b.bounce>=0;
                // The first frame is a flash. The next frame selects the moving artwork.
                int flash=b.age==0&&!b.enemy?(b.id==954?986:b.id==1005?1017:0):0;
                art.draw(flash==0?b.id:flash,flash==0?b.frame:1,b.age,b.x-camX,b.y-camY,scale,flip?-scale:scale,b.rotation(),b.submerged);
            }
        }
        for(int i=0;i<effects.size();i++){
            Effect e=effects.get(i);
            int frame=e.id==4249?e.frame+e.age:e.frame;
            if(e.id==5312)art.dropped(e,e.x-camX,e.y-camY);
            else art.draw(e.id,frame,e.age,e.x-camX,e.y-camY,e.face,1,e.angle,e.submerged);
        }
        for(int[] row:Cues.FRONT){
            if(row[0]!=mission||mission==2)continue;
            Levels.Tile t=levels.tiles[mission][row[1]];
            if(t==null||!map.tiles.contains(t)||abs(t.x-camX)>950)continue;
            if(row[2]==5652&&row[5]==4&&foregroundX<t.x+row[3])continue;
            art.draw(row[2],row[5],time,t.x+row[3]-camX,t.y+row[4]-camY);
        }
        if(mission==4&&section==5)fortress.drawClouds();
        game.batch.setTransformMatrix(world.idt());
        if(warning>0)art.draw(1924,81-warning,80-warning,165,180);
        else if(meter!=null)art.bossHealth(meter.id==6763?5:mission,meterPixels,meterFlash>0);
        if(arrow>0)art.draw(1899,62-arrow,61-arrow,map.dir==-1?47:544,200,map.dir==-1?-1:1,1,0);
        if(guideFrame>0&&guideFrame<61)drawGuide();
        if(section>1&&time<=116&&warning==0&&!bossInView())art.draw(1902,time,time,5,374);
        art.health(lives,min(200,frontBar),min(200,backBar),damageFlash>0);
        game.digits(score,143,9,12,1977);
        art.equipment(w,ammo[weapon],CAPACITY,slotFlash>0,ammoFlash>0);
        if(journey!=null&&journey.collapseTick==time)game.rect(-side,0,590+2*side,400,1,1,1,1);
        if(passed>0&&!missionClear())art.draw(388,passed,passed-1,-side,0,1+side/295,1,0);
    }
}
