package com.genius.commando2;

import static java.lang.Math.*;

/** Per-instance stage hazards. Timing is in source frames. */
final class Hazards {
    boolean visible;
    private int state, count, wait, speed;
    private float vx,vy,homeX,homeY;
    private boolean water;

    private Hazards(Battle b,Battle.Actor a){
        homeX=a.x;homeY=a.y;
        if(a.stance.isEmpty())a.frame=1;
        switch(a.id){
            case 1887:a.width=79;a.height=22;break;
            case 6128:
                a.width=73;a.height=18;
                wait=590+b.random.nextInt(50);vy=2;break;
            case 4249:a.width=21;a.height=14;break;
            case 4985:
                water="water".equals(a.stance);
                a.width=60;a.height=35;
                a.frame=water?54:b.random.nextBoolean()?1:12;
                if(!water&&a.source!=null&&a.source.moves<0)state=1;
                break;
            case 5620:a.width=20;a.height=30;break;
            case 5644:a.width=20;a.height=70;speed=4+b.random.nextInt(3);break;
            case 5664:
                if(a.source!=null&&a.source.typ==2){a.frame=18;a.enemy=false;}
                else{a.frame=1;a.hp=a.max=15*(1+b.game.difficulty);}
                break;
        }
    }
    static boolean tick(Battle b,Battle.Actor a){
        switch(a.id){
            case 6121:a.hazard.track(b,a);return true;
            case 6628:a.hazard.shellStep(b,a);return true;
            case 6669:case 6670:missileStep(b,a);return true;
            case 1887:case 6128:case 4249:case 4985:case 5620:case 5644:
            case 5664:break;
            case 5747:case 5761:
                if(a.stun>0)a.stun--;
                laser(b,a);
                return true;
            default:return false;
        }
        if(a.hazard==null){a.hazard=new Hazards(b,a);a.time=a.id==5644?1:0;}
        if(a.stun>0)a.stun--;
        if(a.aircraft()&&a.hp==0){a.hazard.crash(b,a);return true;}
        float sx=a.x-b.camX,sy=a.y-b.camY;
        if(a.id!=1887&&a.id!=6128&&a.id!=4985&&(abs(sx-295)>580||abs(sy-200)>490))return true;
        Hazards h=a.hazard;
        switch(a.id){
            case 1887:
                h.bomber(b,a);
                break;
            case 6128:h.plane(b,a);break;
            case 4249:
                h.visible=hypot(a.x-b.x,a.y-b.y)<(b.duck?130:70);
                // The painted 41 x 18 layer starts at (-21,-14).
                float dx=(b.x-a.x)*a.face;
                if(b.hasBody()&&dx>=-33&&dx<=32&&b.y>=a.y-14&&b.y-b.bodyHeight()<=a.y+4)mine(b,a);
                break;
            case 4985:h.crocodile(b,a);break;
            case 5620:h.plant(b,a);break;
            case 5644:h.insect(b,a);break;
            case 5664:
                if(a.frame==18){
                    boolean live=false;
                    for(int i=0;i<b.actors.size();i++){
                        Battle.Actor other=b.actors.get(i);
                        if(other.id==5664&&other!=a&&other.dead==0){live=true;break;}
                    }
                    if(!live){a.dead=1;a.frame=27;b.audio.play(44);}
                    else if(a.time%6==2&&b.x>=a.x-8&&b.x<=a.x+96&&b.y>=a.y-6&&b.y-b.bodyHeight()<=a.y+74)
                        b.electrocute(20+3*b.game.difficulty);
                }
                break;
        }
        return true;
    }

    static boolean damage(Battle b,Battle.Actor a,float amount){
        if(a.airborneShot()){
            a.hp-=amount;
            if(a.hp<=0)intercept(b,a);
            return true;
        }
        if(a.id==5620){
            Battle.Effect e=b.effect(1205,0,a.x,a.y-10,10);
            e.impact=true;e.face=a.face;
            a.hp-=amount;
            if(a.hp>0)return true;
        }else if(a.hp>amount)return false;
        if(a.id==4249){mine(b,a);b.rewards.drop(a);return true;}
        int frame,sound;
        switch(a.id){
            case 1887:case 6128:
                if(a.hazard==null)a.hazard=new Hazards(b,a);
                a.hp=0;a.width=a.height=0;a.time=a.stun=0;
                a.frame=a.id==1887?32:27;
                a.hazard.vy=0;
                return true;
            case 5620:if(b.captor==a)b.captor=null;frame=23;sound=98;break;
            case 5664:frame=10;sound=52;break;
            case 5747:frame=52;sound=56;break;
            case 5761:frame=62;sound=56;break;
            default:return false;
        }
        a.dead=1;a.time=0;a.frame=frame;a.hp=0;
        b.audio.play(sound);
        b.rewards.drop(a);
        if(b.journey!=null)b.journey.killed(a);
        return true;
    }
    private static void mine(Battle b,Battle.Actor a){
        a.dead=28;a.hp=0;
        b.effect(4249,9,a.x,a.y,36);
        b.audio.play(56);
        b.shakeTicks=8;
        // Frame 9 has a separate 45 x 18 hit area, also anchored at (-21,-14).
        float dx=(b.x-a.x)*a.face;
        if(dx>=-33&&dx<=36&&b.y>=a.y-14&&b.y-b.bodyHeight()<=a.y+4&&b.enemyHit(15))
            b.effect(1205,0,b.x,b.y-30,11);
    }
    static void blast(Battle b,Battle.Effect e){
        blast(b,e.x-12,e.x+13,e.y-18,e.y+4);
    }
    private static void blast(Battle b,float left,float right,float top,float bottom){
        blast(b,left,right,top,bottom,10);
    }
    static void blast(Battle b,float left,float right,float top,float bottom,int power){
        b.wildlife.enemyBlast();
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor a=b.actors.get(i);
            if(a.dead!=0||a.x<=b.camX||a.x>=b.camX+590)continue;
            if(!a.enemy&&a.id!=1806&&!(a instanceof Breakable)&&!(a instanceof Rolling))continue;
            b.projectiles.hit(a,left,top,right,bottom,power,0,Defeat.Cause.BLAST);
        }
    }
    private void crash(Battle b,Battle.Actor a){
        boolean bomber=a.id==1887;
        a.x-=2*a.face;
        fall(b,a);
        if(++a.frame<(bomber?64:51)&&vy!=0)return;
        a.frame=bomber?66:53;
        a.dead=1;a.time=0;
        b.audio.play(56);b.shakeTicks=8;
        b.unlock(a);
        b.rewards.drop(a);
    }
    static boolean wreck(Battle b,Battle.Actor a){
        if(a.frame==0)return true;
        boolean bomber=a.id==1887;
        if(a.time==5){
            if(bomber)blast(b,a.x-119,a.x+137,a.y-203,a.y+47);
            else blast(b,a.x-113,a.x+137,a.y-197,a.y+53);
        }
        if(a.frame<(bomber?99:94))a.frame++;
        return abs(a.x-b.camX-295)>1000||abs(a.y-b.camY-200)>1000;
    }
    private static void laser(Battle b,Battle.Actor a){
        int f=a.frame=1+a.time%49;
        if(f<29||b.hit>0||b.death>0)return;
        // Resolve collision from the same placed points that define the visible
        // sweep. The last twelve attack frames hold the far endpoint.
        Art.Part start=null,end=null;
        float x=(b.x-a.originX())*a.face,y=b.y-a.originY();
        for(Art.Part p:b.art.clips[a.id].frames[f-1]){
            if(p.name.equals("killer")){
                // The vertical beam uses a scaled 21 x 58 rectangle.
                float dx=x-p.m.m02,dy=y-p.m.m12;
                if(dx>=-12&&dx<=21*p.m.m00+12&&dy>=0&&dy<=58*p.m.m11+b.bodyHeight()){
                    b.electrocute(15+3*b.game.difficulty);
                    b.effect(1205,0,b.x,b.y-30,11);
                }
                return;
            }
            if(p.name.equals("point1"))start=p;
            if(p.name.equals("point2"))end=p;
        }
        if(start==null||end==null)return;
        // The 24-wide area is anchored at the feet and shrinks when crouching.
        for(int i=0;i<=5;i++){
            float px=start.m.m02+(end.m.m02-start.m.m02)*i/5;
            float py=start.m.m12+(end.m.m12-start.m.m12)*i/5;
            if(b.containsPoint(a.originX()+px*a.face,a.originY()+py)){b.electrocute(15);return;}
        }
    }
    private void bomber(Battle b,Battle.Actor a){
        float dx=b.x-a.x,dy=b.y-250-a.y;
        if(abs(dx)>10)a.x+=dx/20;
        if(abs(dy)>20)a.y+=dy/20;
        if(a.frame==1){
            if(++wait>=30-b.game.difficulty*10){wait=0;a.frame=10;}
        }else if(++a.frame==25){
            b.audio.play(75);
            b.shot(1856,1,a.x-1,a.y+32,0,3,12,.4f,0,true).age=-1;
        }else if(a.frame>=30){
            if(++count>=4+b.game.difficulty){count=0;a.frame=1;}
            else a.frame=10;
        }
    }
    private static boolean outside(Battle b,float x,float y){
        return abs(x-b.camX-295)>=295||abs(y-b.camY-150)>=250;
    }
    static boolean dropStep(Battle b,Battle.Shot s){
        if(++s.age==0)return false;
        if(outside(b,s.x,s.y))return true;
        s.vy+=s.gravity;
        s.y+=s.vy;
        int material=b.levels.material(b.mission,b.map,s.x,s.y);
        if(material==-1)b.crossWater(s);
        if(material!=1){
            if(!b.containsPoint(s.x,s.y))return false;
            b.enemyHit(s.power);
        }
        b.effect(1856,9,s.x,s.y,27).submerged=s.submerged;b.audio.play(90);
        return true;
    }
    // A separate moving clip with its own health and no score.
    static void launch(Battle b,float x,float y){
        Battle.Actor a=new Battle.Actor();
        a.id=6121;a.face=a.frame=1;a.enemy=a.noScore=true;a.stance=a.drop="";
        a.hp=a.max=5*(b.game.difficulty+1);
        // The 180-degree placement maps its center to (-9.5,0.5) from the pivot.
        a.x=x-9.5f;a.y=y+13;a.width=27.5f;a.height=25;
        a.hazard=new Hazards(b,a);
        a.hazard.vx=-3;a.hazard.vy=3;
        b.actors.add(a);b.audio.play(40);
    }
    static void shell(Battle b,float x,float y){
        Battle.Actor a=new Battle.Actor();
        a.id=6628;a.face=a.frame=1;a.enemy=a.noScore=true;a.stance=a.drop="";
        a.hp=a.max=3*(b.game.difficulty+1);
        a.x=x;a.y=y;a.width=15;a.height=30;
        a.hazard=new Hazards(b,a);
        a.hazard.wait=33+b.random.nextInt(2);
        a.hazard.vx=-5-b.random.nextInt(5);
        a.hazard.vy=-5-b.random.nextInt(5);
        b.actors.add(a);b.audio.play(43);
    }
    private void shellStep(Battle b,Battle.Actor a){
        if(outside(b,a.x,a.y)){a.dead=28;return;}
        a.rotation=(a.rotation+40)%360;
        a.x+=vx;vy+=.4f;a.y+=vy;
        double angle=toRadians(a.rotation);
        float span=15*(float)(abs(cos(angle))+abs(sin(angle)));
        if(b.hasBody()&&abs(b.x-a.x)<=12+span&&a.y+span>=b.y-b.bodyHeight()&&a.y-span<=b.y){
            b.enemyHit(5);
            intercept(b,a);
        }
    }
    static void missile(Battle b,int id,float x,float y){
        Battle.Actor a=new Battle.Actor();
        a.id=id;a.x=x;a.y=y;a.face=a.frame=1;a.stance=a.drop="";
        a.enemy=a.noScore=true;
        a.rotation=id==6669?-90:90;
        a.hp=a.max=(id==6669?1:3)*(b.game.difficulty+1);
        a.width=id==6669?22.5f:25;a.height=25;
        b.actors.add(a);
        if(id==6669)b.audio.play(40);
    }
    private static void missileStep(Battle b,Battle.Actor a){
        boolean tracking=a.id==6669;
        if(tracking?abs(a.x-b.camX-295)>=395||abs(a.y-b.camY-250)>=250:outside(b,a.x,a.y)){
            a.dead=28;return;
        }
        float speed=2+b.game.difficulty;
        if(tracking){
            // The script tests the previous point and turns at most two degrees.
            boolean hit=b.containsPoint(a.x,a.y);
            if(a.time<150)Incoming.steer(b,a,2);
            a.x+=speed*cos(a.rotation*.01745);
            a.y+=speed*sin(a.rotation*.01745);
            if(!hit)return;
        }else{
            a.y+=speed;
            if(!b.hasBody()||a.x+13<b.x-12||a.x-12>b.x+12||a.y+22<b.y-b.bodyHeight()||a.y-28>b.y)return;
        }
        b.enemyHit(12);
        intercept(b,a);
    }
    private static void intercept(Battle b,Battle.Actor a){
        a.dead=28;
        if(a.id==6628){
            b.effect(6628,7,a.x,a.y,11);
            b.audio.play(a.hazard.wait);
            return;
        }
        b.effect(a.id,9,a.originX(),a.originY(),31);
        b.audio.play(a.id==6670?90:59);
    }
    private void track(Battle b,Battle.Actor a){
        if(outside(b,a.originX(),a.originY())){a.dead=28;return;}
        vx*=1.05f;
        float dy=b.y-20-a.originY();
        if(dy>15&&vy<dy/30||dy< -15&&vy>dy/30)vy=dy/30;
        a.x+=vx;a.y+=vy;
        if(b.levels.material(b.mission,b.map,a.originX(),a.originY())==1){
            intercept(b,a);
        }else if(b.hasBody()&&abs(b.x-a.x)<=12+a.width&&a.y>=b.y-b.bodyHeight()&&a.y-a.height<=b.y){
            b.enemyHit(12);
            intercept(b,a);
        }
    }
    private void plane(Battle b,Battle.Actor a){
        if(abs(a.y-b.camY-200)>410)return;
        a.x-=8;
        if(state==0?vy>2:vy< -2)state=1-state;
        vy+=state==0?.2f:-.2f;a.y+=vy;
        if(count==0&&abs(a.x-b.camX-wait)<20){count=1;a.frame=9;}
        else if(a.frame>=9){
            if(++a.frame==17){
                launch(b,a.x-14.05f,a.y+29);
            }
            if(a.frame>=25)a.frame=1;
        }
        if(a.x-b.camX< -100){a.frame=0;a.dead=28;}
    }
    private void plant(Battle b,Battle.Actor a){
        if(state==0){
            a.time=0;
            if(abs(a.x-b.camX-295)<275&&drain(b,a,"hit")){
                b.captor=a;b.vy=b.vx=0;state=1;
            }
        }else if(state==3){
            if(a.time>=29){state=0;a.frame=1;a.time=0;}
        }else{
            if(state==1){
                // Each pull truncates the new display position to a twip.
                b.x=(4*round(b.x*20)+round(a.x*20))/5/20f;
                if(a.time<15)return;
                if(b.game.difficulty>0){state=2;a.frame=8;a.time=0;return;}
            }else{
                // The six-frame attack clip continues across the 75-tick pulses.
                if(a.time%75!=0)return;
                drain(b,a,"g");
                a.flash=Battle.RED;a.flashTick=b.time+1;
                if(a.time<75*b.game.difficulty)return;
            }
            if(b.captor==a)b.captor=null;
            state=3;a.frame=16;a.time=0;
        }
    }
    private boolean drain(Battle b,Battle.Actor a,String part){
        if(!b.overlaps(b.art.part(a.id,a.frame,part),a.x,a.y,a.face)||!b.enemyHit(3,Battle.Hit.CUT))return false;
        b.audio.play(97);
        b.effect(1205,0,b.x,b.y-30,10).impact=true;
        return true;
    }
    // The attack child's frame 10 script runs before onEnterFrame
    // advances the jumper or reads the next set of movement keys.
    static void bites(Battle b){
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor a=b.actors.get(i);
            if(a.id==5644&&a.dead==0&&a.frame==9&&a.time==8)b.strike(a,10,5,Battle.Hit.CUT);
        }
    }
    private void insect(Battle b,Battle.Actor a){
        if(state!=2&&abs(a.x-b.x)>5)a.face=a.x>b.x?1:-1;
        if(state==0){
            // Waiting and chasing share the same 32-frame move clip.
            // Entering a chase does not restart the wing animation.
            if(b.death==0&&b.random.nextInt(20-b.game.difficulty*5)==0&&!a.hitArea){
                state=1;
                if(b.random.nextInt(3)==0)b.audio.play(95);
            }
        }else if(state==1){
            a.travel(-speed*a.face,false);
            if(a.time%32==31)state=0;
            else if(hypot(a.x-b.x,a.y-b.y)<50){state=2;a.time=0;a.frame=9;b.audio.play(95);}
        }else{
            if(a.time>=27){a.time=0;state=0;a.frame=1;}
        }
    }
    private void fall(Battle b,Battle.Actor a){
        float floor=b.floor(a.x,a.y-8);
        vy=min(15,vy+.85f);
        if(a.y+vy>=floor){a.y=floor;vy=0;}else a.y+=vy;
    }
    void wake(Battle b,Battle.Actor a){
        if(abs(a.x-b.x)>1)a.face=a.x>b.x?1:-1;
        if(state!=2)state=1;
    }
    private void crocodile(Battle b,Battle.Actor a){
        boolean locked=a.limit!=Integer.MIN_VALUE&&b.camX+1>=a.limit;
        // A player against the camera stop must not push the crocodile's
        // preferred 95 px bite distance past the edge of the playable area.
        if(locked&&(a.x>b.camX+545||a.x<b.camX+45)){
            boolean right=a.x>b.camX+545;
            a.face=right?1:-1;
            a.x+=right?-6:6;
            a.frame=water?54:23;
            if(!water)fall(b,a);
            state=1;
            return;
        }
        float dx=a.x-b.x,dy=a.y-b.y;
        double distance=hypot(dx,dy);
        if(locked&&abs(dx)>1)a.face=dx>0?1:-1;
        if(state==2){
            if(a.time==12)b.strike(a,13,12,Battle.Hit.CUT);
            if(a.time>=(water?27:28)){
                state=water&&b.random.nextBoolean()?1:0;
                a.frame=water?54:b.random.nextBoolean()?1:12;a.time=0;
            }
            return;
        }
        if(state==0){
            if(locked)state=1;
            if(water){
                float next=a.x-(3+b.random.nextInt(3))*a.face;
                if(withinWaterX(b,a,next))a.x=next;else a.face=-a.face;
                dx=a.x-b.x;distance=hypot(dx,dy);
            }
            if(distance<(water?150:250)&&a.face*dx>=0)state=1;
            else if(a.x<b.camX){a.face=dx>0?1:-1;state=1;}
            return;
        }
        if(dx*a.face<0){a.face=-a.face;state=0;return;}
        if(distance>70&&distance<=120&&(!water||abs(dy)<30)){
            a.frame=water?63:45;a.time=0;state=2;
            if(water)wait=b.random.nextInt(35);
        }else if(!water){
            a.frame=distance<=70?34:23;
            a.x+=(distance<=70?1:-1)*(7+b.game.difficulty)*a.face;
            fall(b,a);
        }else{
            if(--wait<0){
                float aim=95*a.face-dx;
                if(abs(aim)>12)vx=copySign(6f,aim);
                if(abs(dy)>8)vy=copySign(4f,-dy);
            }
            if(withinWaterX(b,a,a.x+vx))a.x+=vx;
            float next=a.y+vy;
            if(b.mission==1?next>460&&next<520:next>980&&next<1130)a.y=next;
            vx=round(vx*95)/100f;vy=round(vy*95)/100f;
        }
    }
    // World limits from stage 1 frames 8 and 10 and stage 3 frames 39, 42 and 43.
    private boolean withinWaterX(Battle b,Battle.Actor a,float x){
        if(a.source!=null)return x>a.source.minX&&x<a.source.maxX;
        if(b.mission==1)return x>(homeX>=5310?4810:3630)&&x<5410;
        if(homeX<590)return x>0&&x<540;
        if(homeX<2360)return x>1180&&x<2360;
        return x>1770&&x<2500;
    }
}
