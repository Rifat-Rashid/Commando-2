package com.genius.commando2;

import static java.lang.Math.*;

/** Enemy families with distinct movement and child timeline events. */
final class Opponents {
    private final Battle b;
    private final Battle.Actor a;
    private final Levels.Spawn src;
    private final int d;
    private int moves, f, released, burst;
    private float vy, speed, acceleration;
    private boolean inAir, fixed, prone, first=true;
    private float screen;
    private double distance;
    private Battle.Actor[] reinforcements;
    private Battle.Effect reticle;
    private int interval;
    private boolean fleeing;
    Rolling load;

    static boolean tick(Battle b,Battle.Actor a) {
        switch(a.id) {
            case 3472:case 3792:case 4252:case 4565:
            case 6245:case 6314:case 6415:case 6474:case 5775:
            case 2869:case 3093:case 3193:case 3359:case 4232:case 5589:case 6435:
            case 3388:case 3463:case 4339:case 4508:case 4581:
                if(a.opponent==null)a.opponent=new Opponents(b,a);
                a.opponent.step();
                return true;
            default:return false;
        }
    }

    Opponents(Battle battle,Battle.Actor actor) {
        b=battle;a=actor;d=b.game.difficulty;
        src=a.source==null?new Levels.Spawn():a.source;
        moves=src.moves;fixed=src.fixed;inAir=src.inAir;prone="grovel".equals(a.stance);
        switch(a.id) {
            case 3472: a.width=19;a.height=38;show(1);break;
            case 3792: show(src.come==1?34:1);break;
            case 4252: interval=60+b.random.nextInt(20)-20*d;show(1);break;
            case 4565: a.width=prone?30:16;a.height=prone?25:41;show(prone?45:1);break;
            case 6245:case 6314:
                a.height=41;show(moves<0?(a.id==6245?9:8):1);
                break;
            case 6415: reinforcements=new Battle.Actor[3+d];show(1);break;
            case 6474: show(1);break;
            case 5775: show(1);break;
            case 2869:case 3193:
                if(moves<0)advance();else rest();
                break;
            case 3093: show(src.come==1?1:9);break;
            case 3359:case 4232:case 5589:case 6435:
                if(src.child>0)reinforcements=new Battle.Actor[3];
                show(moves==-1?1:43);break;
            case 3388: show(src.typ==2?31:1);break;
            case 3463: a.height=86;show(1);break;
            case 4339: a.height=41;show(b.random.nextBoolean()?8:1);break;
            case 4508: show(src.come==-1?17:1);break;
            case 4581:
                speed=src.speed;a.height=87;
                b.audio.play(82);show(1);break;
        }
    }

    private void step() {
        screen=a.x-b.camX;distance=hypot(a.x-b.x,a.y-b.y);f=a.time+1;
        switch(a.id) {
            case 3472: barrel();break;
            case 3792: runner();break;
            case 4252: airborne();break;
            case 4565: scope();break;
            case 6245:case 6314: forest();break;
            case 6415: elder();break;
            case 6474: heavy();break;
            case 5775: launcher();break;
            case 2869:case 3193: infantry();break;
            case 3093: officer();break;
            case 3463: rider();break;
            case 4508: guard();break;
            case 3359:case 4232:case 5589:case 6435: tank();break;
            case 4581: jeep();break;
            case 3388: bunker();break;
            case 4339: window();break;
        }
    }

    private void show(int frame) {
        a.frame=frame;a.time=0;
        if(a.id==2869){
            boolean low=frame==30||frame==37||frame==45;
            a.width=low?25:16;a.height=low?25:50;
        }
        if(a.id==4508) {
            if(frame==23)b.audio.play(49);
            if(frame==32)b.audio.play(51);
        }
    }

    private void turn() {
        if(a.x<b.x-5)a.face=-1;
        else if(a.x>b.x+5)a.face=1;
    }
    private boolean chance(int denominator){return b.random.nextInt(denominator)==0;}
    private boolean visible(){return abs(screen-295)<295&&abs(a.y-b.camY-200)<200;}

    private boolean trackLoaded(float x){
        for(int i=0;i<b.map.tiles.size();i++){
            Levels.Tile tile=b.map.tiles.get(i);
            if(tile.active&&x>=tile.x&&x<=tile.x+590)return true;
        }
        return false;
    }
    private boolean move(float dx) {
        // A rider can cross the edge of the last loaded panel during a charge.
        boolean rider=a.id==3463;
        float ground=inAir?a.y:rider&&!trackLoaded(a.x)?9999:b.floor(a.x,a.y-10);
        boolean landed=inAir||vy>=0&&ground<=a.y+10;
        if(landed){a.y=ground;vy=0;}
        if(dx!=0&&(!rider||trackLoaded(a.x+dx))&&b.levels.floor(b.mission,b.map,a.x+dx,a.y-15)==a.y-15) {
            if(landed&&a.id!=4581){rest();return false;}
        } else a.travel(landed?dx:dx/2,false);
        if(!landed) {
            vy=min(15,vy+.85f);
            a.y+=vy;
            if(abs(b.map.dir)!=2&&a.y-a.height-b.camY>450){
                a.dead=29;
                b.unlock(a);
            }
        }
        return landed;
    }

    private void rest() {
        switch(a.id) {
            case 3093:show(27);break;
            case 3792:first=false;show(b.random.nextBoolean()?19:27);break;
            case 6245:case 6314:fleeing=false;if(chance(10))b.audio.play(107);show(1);break;
            case 3359:case 4232:case 5589:case 6435:show(43);break;
            case 4508:show(9);break;
            default:show(prone?30:1);
        }
    }

    private void fire(int id,int x,float y,int angle,int velocity,int power,int audio) {
        b.audio.play(audio);
        double radians=(a.face==1?angle:-(angle+180))*.01745;
        b.shot(id,1,a.x-a.face*x,a.y-y,(float)cos(radians)*(velocity+d),
                (float)sin(radians)*(velocity+d),power,0,0,true);
    }

    // enemysAction14 and 26 share approach logic but use different mc cycles.
    private void advance() {
        if(moves==0)return;
        if(a.id==3193) {
            speed=5+d;
            if(moves<0||b.random.nextBoolean())show(14);
            else {vy=-8;show(21);}
            return;
        }
        if(moves<0){speed=moves==-2?2.5f:5;show(moves==-2?37:8);return;}
        while(chance(prone?3:5)&&!fixed)prone=!prone;
        speed=prone?1:5;
        if(prone)show(37);
        else if(b.random.nextBoolean()&&!fixed){vy=-12;show(59);}
        else show(8);
    }

    private void infantry() {
        boolean light=a.id==2869;
        int near=light?40:65;
        switch(a.frame) {
            case 1:case 30:
                move(0);
                if(light&&moves==0) {
                    if(screen<590){
                        moves=1;
                        if(load!=null&&load.dead==0)show(67);
                        else if(visible())show(prone?45:16);
                    }
                    return;
                }
                turn();
                if(distance>=590)advance();
                else if(distance>near) {
                    if(chance(light?20-5*d:30-10*d)) {
                        if(visible())show(light?(prone?45:16):28);
                    } else if(chance(30))advance();
                } else if(light) {
                    if(!fixed){prone=false;show(67);}
                } else if(b.random.nextBoolean())show(35);
                else advance();
                return;
            case 8:case 14:case 21:case 37:case 59:
                if(moves>0)turn();
                if(move(-a.face*speed)) {
                    screen=a.x-b.camX;
                    if(moves<0) {
                        if(a.hitArea){moves=-moves;rest();}
                        else if(abs(screen-295)<265) {
                            if(chance(15)||abs(a.x-b.x)<near){moves=-moves;rest();}
                            turn();
                        }
                    } else if(a.frame==59||a.frame==21||chance(40)||a.hitArea||a.face<0&&screen>570||
                            a.face>0&&screen<20||abs(a.x-b.x)<near)rest();
                } else if(a.frame==59)a.time=min(15,a.time);
                return;
            case 16:case 45:
                move(0);
                if(f==10||f==22||f==34)fire(2728,prone?40:35,prone?11:34,180,6,5,25);
                if(f>=51)rest();
                return;
            case 28:
                move(0);
                if(f==5||f==11||f==17||f==23)fire(2728,76,35,180,10,5,25);
                if(f>=28)rest();
                return;
            case 67:
                move(0);
                if(f==9){
                    b.strike(a,f,12,Battle.Hit.SHOT);
                    if(load!=null&&load.dead==0){b.audio.play(55);load.kick();}
                    load=null;
                }
                if(f>=26)rest();
                return;
            case 35:
                move(0);if(f==13)b.strike(a,f,10,Battle.Hit.CUT);
                if(f>=35)rest();
        }
    }

    // enemysAction18
    private void officer() {
        switch(a.frame) {
            case 1:case 9:
                move(0);
                if(f%(a.frame==1?250:10)==0&&screen<590)rest();
                break;
            case 27:
                turn();move(0);
                if(f>=20) {
                    int choice=b.random.nextInt(3);
                    if(choice==2)vy=-10;
                    show(choice==0?34:choice==1?42:57);
                }
                break;
            case 34:
                move(0);
                if(f==11||f==23)b.strike(a,f,10,Battle.Hit.CUT);
                if(f==13||f==25)fire(3092,49,24,180,10,5,84);
                if(f>=43)rest();
                break;
            case 42:
                turn();
                if(move(-a.face*(8+d))) {
                    if(f%32==0)rest();
                    else if(chance(50)){vy=-10;show(57);}
                    else if(distance<45)show(48);
                }
                break;
            case 48:
                move(0);if(f==3)b.strike(a,f,10,Battle.Hit.CUT);
                if(f>=20)rest();
                break;
            case 57:case 64:
                if(a.frame==57)turn();
                if(move(-a.face*(8+d)*1.25f)){rest();return;}
                if(a.frame==57){if(distance<200)show(64);return;}
                if(f==9||f==11||f==13)fire(3092,42,35,f==9?-145:f==11?180:145,10,5,84);
                if(f==15)b.strike(a,f,10,Battle.Hit.CUT);
        }
    }

    // enemysAction23
    private void rider() {
        switch(a.frame) {
            case 1:
                turn();
                if(f>=15) {
                    if(first||b.random.nextBoolean()){show(19);b.audio.play(86);}
                    else show(9);
                    first=false;
                }
                return;
            case 9:case 25:
                if(f==9)fire(2728,38,54,180,7,5,25);
                if(move(a.frame==9?0:-a.face*(7+d))&&f%22==0) {
                    if(a.frame==9)rest();else brake();
                }
                return;
            case 19:
                if(f%4==3)b.strike(a,1+(f-1)%24,12,Battle.Hit.SHOT);
                if(move(-a.face*(7+d))) {
                    if(f%24==0)brake();
                    else if(chance(30))show(25);
                }
                return;
            case 35:
                if(f==4||f==14||f==17)b.strike(a,f,12,Battle.Hit.SHOT);
                if(move(-a.face*(7+d)*.5f)&&f%25==0)rest();
        }
    }
    private void brake(){show(35);b.audio.stop(86);b.audio.play(83);}

    // enemysAction27
    private void guard() {
        switch(a.frame) {
            case 1:
                move(0);
                if(screen>=550&&first)a.time=0;
                else {
                    first=false;
                    if(f>=66){inAir=false;rest();}
                }
                break;
            case 9:
                turn();move(0);
                if(f>=12) {
                    if(distance<=40)show(23);
                    else if(distance<80)show(32);
                    else if(b.random.nextBoolean())show(17);
                    else {vy=-10;show(50);}
                }
                break;
            case 17:
                if(first) {
                    if(move(-a.face*(7+d))&&(a.hitArea||abs(screen-295)<265)){
                        if(a.hitArea){first=false;rest();break;}
                        if(chance(15)||abs(a.x-b.x)<40){first=false;rest();}
                        turn();
                    }
                } else {
                    turn();
                    if(move(-a.face*(7+d)*1.5f)) {
                        if(f%12==0)rest();
                        else if(chance(50)){vy=-10;show(50);}
                        else if(distance<100){vy=-7;show(41);}
                    }
                }
                break;
            case 23:case 32:
                move(0);
                if(f==15)b.audio.play(a.frame==23?49:51);
                if(a.frame==23&&(f==7||f==22))b.strike(a,f,12,Battle.Hit.SHOT);
                if(a.frame==32&&(f==5||f==18))b.strike(a,f,8,Battle.Hit.CUT);
                if(f>=35)rest();
                break;
            case 41:case 50:
                if(move(-a.face*(7+d)*1.5f)){rest();return;}
                if(a.frame==41) {
                    if(f==5)b.audio.play(49);
                    if(f==7||f==10||f==13)b.strike(a,f,12,Battle.Hit.SHOT);
                } else {
                    if(f==10)b.audio.play(49);
                    if(f==13||f==16||f==19)b.strike(a,f,8,Battle.Hit.CUT);
                }
        }
    }
    // enemysAction03. The parent itself advances from 62 through the frame 92 callback.
    private void tank() {
        if(a.frame==1) {
            float floor=b.floor(a.x,a.y-10);
            if(floor<=a.y+10){a.y+=max(-5,min(5,floor-a.y));show(10);}
            else a.y+=2;
        } else if(a.frame>=10&&a.frame<37) {
            if(++a.frame==37)rest();
        } else if(a.frame==43) {
            if(moves!=0){show(53);b.audio.play(93);return;}
            if(a.face>0?screen<670:screen>-80) {
                if(chance(50-d*15)) {
                    show(a.id==3359?62:a.id==5589&&b.random.nextBoolean()?89:61);
                    tankEvent();
                }
                if(reinforcements!=null&&chance(50)&&released<10) {
                    for(int i=0;i<reinforcements.length;i++) {
                        if(reinforcements[i]!=null&&reinforcements[i].dead==0)continue;
                        Levels.Spawn child=new Levels.Spawn();
                        child.attacks=5;
                        if(src.child==2)child.typ=1+b.random.nextInt(3);
                        child.moves=-1-b.random.nextInt(2);
                        String pose=src.child==1?"stand":b.random.nextBoolean()?"1":"2";
                        b.spawn(src.child==1?2741:5567,b.camX,a.y,-1,pose,"none");
                        reinforcements[i]=b.actors.get(b.actors.size()-1);
                        reinforcements[i].source=child;
                        released++;break;
                    }
                }
            }
        } else if(a.frame==53) {
            move(-2*a.face);
            if((a.x-b.camX-src.target)*a.face<0){moves=0;rest();}
        } else {
            int last=a.id==3359?92:a.frame>=89?134:87;
            if(++a.frame>=last)rest();
            else tankEvent();
        }
    }

    // The explosion hits once, then holds the last wreck pose on the stage.
    static void wreck(Battle b,Battle.Actor a){
        a.time=b.time-a.flashTick;
        int stop=a.id==5589?204:a.id==3359?174:b.art.clips[a.id].frames.length;
        if(a.time>0&&a.frame<stop)a.frame++;
        if(a.time!=5)return;
        int left=a.id==6435?137:a.id==4232?131:114;
        int right=a.id==6435?113:a.id==4232?128:149;
        float top=a.y-(a.id==6435?216:a.id==4232?211:219);
        Hazards.blast(b,a.x-(a.face>0?left:right),a.x+(a.face>0?right:left),top,top+250,10);
    }

    // Sprite 4581 keeps the car facing forward. Its passenger turns independently.
    int manFrame=1,manAge,manFace=1,wheel;

    private void jeep() {
        wheel=(wheel+60)%360;
        a.x+=speed;
        screen=a.x-b.camX;
        if(a.x<b.x-5)manFace=1;
        if(a.x>b.x+5)manFace=-1;
        manAge++;
        if(acceleration==0) {
            if(speed>0&&screen>src.target||speed<0&&screen<src.target)acceleration=1;
        } else {
            if(speed>=abs(src.speed)){
                acceleration=-.25f;manFrame=28;manAge=0;
            }else if(speed<=-abs(src.speed))acceleration=.25f;
            speed+=acceleration;
            if(screen< -100){a.dead=1;manFrame=0;return;}
        }
        if(manFrame==28){
            // Four point markers on frames 5, 11, 17 and 23 of the 28-frame clip.
            if(manAge==4||manAge==10||manAge==16||manAge==22){
                b.audio.play(25);
                b.shot(2728,1,a.x+manFace*76,a.y-69,manFace*(10+d),0,5,0,0,true);
            }
            if(manAge>=27){manFrame=8;manAge=0;}
        }
    }

    void jeepHit(float damage,Defeat.Cause cause){
        if(b.time-a.contactTick>=11){a.contactTick=b.time;a.contactHeight=130;}
        a.hp-=damage;
        if(a.hp>0)return;
        a.dead=1;
        boolean blast=cause==Defeat.Cause.BLAST||cause==Defeat.Cause.ELECTRIC;
        manAge=0;manFrame=blast?47:41;
        b.audio.play(Defeat.sound(b,3193,cause));
    }

    boolean coast(){
        if(speed> -10)speed-=.5f;
        a.x+=speed;
        if(++manAge>=(manFrame==47?74:58))manFrame=0;
        return a.x-b.camX< -50;
    }

    private void bunker() {
        if(a.frame==1||a.frame==31) {
            if(distance<290&&chance(20-d*5)&&visible())show(src.typ==2?40:10);
        } else if(a.frame==10) {
            if(f==15)fire(2728,47,32,180,5,5,25);
            if(f>=30)show(1);
        } else {
            if(f==10||f==22||f==34)fire(2728,35,34,180,5,5,25);
            if(f>=51)show(31);
        }
    }

    private void window() {
        if(a.frame==1) {
            if(distance<290)first=false;
            if(first)a.time=0;
            else if(f>=13)show(8);
        } else if(a.frame==8) {
            turn();
            if(chance(35-10*d)){if(visible())show(17);}
            else if(chance(15))show(26);
        } else if(a.frame==26) {
            if(f>=24)show(8);
        } else {
            if(f==21) {
                float limit=8+2*d;
                float vx=(b.x-a.x)/45*(.9f+b.random.nextFloat()/10);
                b.shot(2735,1,a.x-a.face*13,a.y-34,max(-limit,min(limit,vx)),-7,5,.4f,0,true);
            }
            if(f>=32)show(8);
        }
    }
    // Action 03 advances the actor itself. Each event uses the point on that frame.
    private void tankEvent() {
        int n=a.frame;
        if(a.id==3359&&n==62)fire(3358,60,54,180,6,12,92);
        if(a.id==4232&&n>=61&&n<=69&&n%2==1)fire(2728,n%4==1?54:52,57,180,10,5,25);
        if(a.id==6435&&n==61){
            fire(3358,88,57,180,6,12,92);
            fire(3358,88,57,170,6,12,92);
            fire(3358,88,57,190,6,12,92);
        }
        if(a.id==5589) {
            if(n==66||n==68)fire(2728,n==66?73:47,n==66?47:45,180,10,5,25);
            if(n==70)fire(3358,64,52,180,6,12,92);
            if(n==115) {
                float vx=(b.x-a.x)/45*(.9f+b.random.nextFloat()/10);
                b.shot(2735,1,a.x-21*a.face,a.y-92,max(-6,min(6,vx)),-7,5,.4f,0,true);
            }
        }
    }

    // Action 25
    private void barrel() {
        if(a.frame==1) {
            if(first&&(a.hp<a.max||distance<200&&chance(300-100*d)))show(8);
        } else {
            if(f==17)b.audio.play(88);
            if(f==25) {
                b.spawn(2869,a.x+3,a.y-59,a.x-b.x+.015>=0?1:-1,"stand","");
                Battle.Actor child=b.actors.get(b.actors.size()-1);
                child.source=new Levels.Spawn();child.source.moves=-1;
                first=false;show(1);
            }
        }
    }

    // Action 30
    private void runner() {
        if(first&&(a.frame==1||a.frame==34)) {
            if(move(-a.face*(a.frame==1?5:7+d))&&(a.face>0?screen<src.target:screen>src.target)){
                first=false;
                if(a.frame==1){show(10);b.audio.play(88);}else rest();
            }
            return;
        }
        switch(a.frame) {
            case 10:if(f>=47)rest();break;
            case 19:case 27:
                turn();
                if(move(a.frame==19?0:-a.face*(7+d)*.5f)&&f%(a.frame==19?24:36)==0) {
                    int choice=b.random.nextInt(3);
                    if(choice==1)vy=-15;
                    show(choice==0?42:choice==1?51:34);
                }
                break;
            case 34:
                turn();
                if(move(-a.face*(7+d))) {
                    if(f%32==0)rest();
                    else if(chance(60)){vy=-15;show(51);}
                    else if(distance<45)show(60);
                }
                break;
            case 42:
                move(0);
                if(f==23)fire(2728,41,37,180,6,5,25);
                if(f>=42)rest();
                break;
            case 51:
                turn();
                if(move(0)){rest();return;}
                if(f>=19&&f<=27&&f%2==1) {
                    b.audio.play(32);
                    b.shot(3791,1,a.x-23*a.face,a.y-26,-a.face*(2+(f-19)*3/2),4,5,.4f,0,true);
                }
                break;
            case 60:
                move(0);
                if(f==5)b.strike(a,f,8,Battle.Hit.CUT);
                if(f>=23)rest();
        }
    }

    private void airborne() {
        if(a.face==1?screen>0:screen<590)a.x-=3*a.face;
        else a.face=-a.face;
        if(++burst>=interval){burst=0;fire(2728,14,-7,150,5,5,25);}
    }

    // Action 31's sight follows each axis independently and triggers the child cycle.
    private void scope() {
        turn();move(0);
        double direction=atan2(b.y-a.y,b.x-a.x)/.01745;
        if(direction>90)direction=180-direction;
        a.frame=prone?45:direction<15?1:direction<45?12:direction<75?23:34;
        if(burst>0){
            if(++burst==6){b.audio.play(26);b.impact(5);}
            if(burst>=16)burst=0;
        }
        a.time=max(0,burst-1);
        if(reticle==null) {
            b.effect(4564,1,a.x,a.y,3);
            reticle=b.effects.get(b.effects.size()-1);
        }
        reticle.life=reticle.age+3;
        float dx=b.x-reticle.x,dy=b.y-reticle.y;
        if(abs(dx)>5)reticle.x+=dx/(30-5*d);
        if(abs(dy)>5)reticle.y+=dy/(30-5*d);
        if(abs(dx)<=5&&abs(dy)<=5) {
            reticle.frame=5;reticle.age=0;reticle.life=6;reticle=null;burst=1;a.time=0;
        }
    }

    // Actions 42 and 43
    private void forest() {
        boolean small=a.id==6245;
        int near=small?100:40, walk=small?9:8;
        if(a.frame==1) {
            move(0);turn();
            if(distance>=590){if(moves!=0)show(walk);}
            else if(distance>near) {
                if(chance((small?20:25)-5*d)) {
                    if(visible())show(small?17:21);
                } else if(chance(small?80:30)&&moves!=0)show(walk);
            } else if(small) {
                fleeing=true;a.face=a.x<b.x?1:-1;show(walk);
            } else {show(15);b.audio.play(105);}
        } else if(a.frame==walk) {
            if(!fleeing&&moves>0)turn();
            boolean floor=move(-a.face*(6+d));
            screen=a.x-b.camX;
            boolean edge=a.face<0?screen>570:screen<20;
            if(fleeing) {if(chance(25)||edge)rest();}
            else if(floor&&moves<0) {
                if(abs(screen-295)<265) {
                    if(chance(15)||abs(a.x-b.x)<near){moves=-moves;rest();}
                    turn();
                }
            } else if(floor&&(chance(40)||edge||abs(a.x-b.x)<near))rest();
        } else {
            move(0);
            if(a.frame==15&&f==11)b.strike(a,f,8,Battle.Hit.CUT);
            if(a.frame==17&&f==10)fire(6244,39,32,180,7,5,104);
            if(a.frame==21&&f==15) {
                b.audio.play(32);
                b.shot(6313,1,a.x-47*a.face,a.y-44,-12*a.face,-4,5,.4f,0,true);
            }
            if(f>=(a.frame==15?35:a.frame==17?29:27))rest();
        }
    }

    private void elder() {
        if(a.frame==1) {
            move(0);turn();
            if(f>=18) {
                int choice=b.random.nextInt(3);
                if(choice==2)vy=-15;
                show(choice==0?23:choice==1?16:8);
            }
        } else if(a.frame==8) {
            turn();if(move(-a.face*(6+d)*1.25f))rest();
        } else {
            move(0);
            if(a.frame==16&&f==19)fire(6414,46,32,180,10,15,50);
            if(a.frame==23&&(f==7||f==16||f==26)) {
                b.strike(a,f,8,Battle.Hit.SHOT);
                if(released<15+d*10)for(int k=0;k<reinforcements.length;k++) {
                    if(reinforcements[k]!=null&&reinforcements[k].dead==0)continue;
                    int pick=b.random.nextInt(4),side=pick%2;
                    b.spawn(pick<2?6314:6245,b.camX+590*side,a.y,side==0?1:-1,"stand","");
                    Battle.Actor child=b.actors.get(b.actors.size()-1);
                    child.source=new Levels.Spawn();child.source.moves=1;
                    child.noScore=true;
                    reinforcements[k]=child;released++;break;
                }
            }
            if(f>=(a.frame==16?40:39))rest();
        }
    }

    // Action 09
    private void heavy() {
        if(!a.enemy){
            if(first){
                first=false;b.audio.loop(93);show(10);return;
            }
            move(-3);
            if(a.x-b.camX<=460){
                b.audio.stop(93);show(1);a.enemy=true;
                a.flash=Battle.YELLOW;a.flashTick=b.time;
            }
            return;
        }
        if(a.frame==1) {
            if(++burst>=50-15*d){burst=0;show(18);}
            return;
        }
        int n=++a.frame;
        if(n==28){
            fire(3358,133,76.05f,-170,6,15,92);
            fire(3358,133,76.05f,180,6,15,92);
            fire(3358,133,76.05f,170,6,15,92);
        }
        if(n==50)show(52);
        if(n>=60&&n<=72&&n%2==0) {
            float vx=(b.x<a.x?-1:1)*(3+b.random.nextInt(3))-1.5f+(n-60)*.375f;
            b.audio.play(92);
            b.shot(6473,1,a.x-83,a.y-120,vx,-8,15,.4f,0,true);
        }
        if(n==82)show(a.hp>400*(d+1)?1:84);
        if(n==118)Incoming.homing(b,6465,a.x+46.85f,a.y-182.1f,-103,7,45);
        if(n==142)show(a.hp>200*(d+1)?1:b.random.nextBoolean()?18:b.random.nextBoolean()?52:84);
    }

    private void launcher() {
        if(first) {
            a.time=0;
            if(b.cycle>0&&b.game.loadout[b.weapon]>=15)first=false;
        } else if(++burst>=50-d*10) {
            burst=0;a.time=0;
            b.audio.play(39);
            Incoming.roller(b,a.x-37.5f*a.face,a.y-15,a.face);
        } else a.time=min(29,a.time);
    }
}
