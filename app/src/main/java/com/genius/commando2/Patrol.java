package com.genius.commando2;

import static java.lang.Math.*;

/** AVM1 enemysAction01 (5567) and enemysAction05 (5080 and captain 5177). */
final class Patrol {
    private static final int STAND=0, RUN=1, WALK=2, FALL=3, IDLE=4, ALERT=5,
            RETREAT=6, FLEE=7, STRIKE=8, FIRE=9;
    // These are one-based frame actions inside the mc child, not the parent frame.
    // Offsets are the sum of mc and point placements on the indicated firing frame.
    private static final String[] LABELS={"shoot1_1","shoot1_2","shoot2_1","shoot2_2",
        "shoot3_1","shoot3_2","shoot_1","shoot_2","shoot_1","shoot_2"};
    private static final int[] FIRST={20,13,10,3,6,7,10,6,10,10};
    private static final int[] LENGTH={31,41,25,15,23,25,42,40,28,28};
    private static final float[] X={-7,-35,-59,-53,-44.5f,-52.5f,-54.45f,-56,-49,-49};
    private static final float[] Y={-51,-36,-38,-28,-46,-18.5f,-38,-28,-36,-29.5f};
    private static final String[] STANDING={"stand1","stand2_1","stand2_2","stand3_1","stand3_2"};
    private static final String[] RUNNING={"run","run1","run2","run3"};

    private final boolean soldier;
    private final int type;
    private final float left,right;
    private int mode, moves, attacks, stance, animation;
    private float vy;

    private Patrol(Battle b,Battle.Actor a){
        Levels.Spawn s=a.source;
        boolean route=s!=null&&s.patrolRight>s.patrolLeft;
        left=route?s.patrolLeft:a.x-80;
        right=route?s.patrolRight:a.x+80;
        soldier=a.id==5567;
        type=soldier&&s!=null&&s.typ>=1&&s.typ<=3?s.typ:soldier?1:0;
        moves=s==null||s.moves==-9999?1:s.moves;
        if(moves==-2&&b.mission==3&&b.section==7&&a.x>=3540)moves=-1-b.random.nextInt(2);
        attacks=s==null||s.attacks==-9999?99:s.attacks;
        stance="2".equals(a.stance)?2:1;
        if("1 + random(2)".equals(a.stance))stance+=b.random.nextInt(2);
        stand(b,a);
    }
    static void tick(Battle b,Battle.Actor a){
        if(a.patrol==null)a.patrol=new Patrol(b,a);
        else a.patrol.update(b,a);
    }
    private void enter(Battle b,Battle.Actor a,int next,String label){
        mode=next;
        a.frame=b.art.label(a.id,label);
        a.time=0;
    }
    boolean descending(){return mode==FALL;}
    static void releaseChute(Battle b,Battle.Actor a){
        b.effect(5296,0,a.x,a.y-50,29).face=a.face;
    }
    private void stand(Battle b,Battle.Actor a){
        if(moves==-50)enter(b,a,WALK,"walk");
        else if(moves==-3)enter(b,a,FALL,"fall");
        else if(moves<0)run(b,a);
        else if(moves>=50)enter(b,a,IDLE,moves==50?"idle1":"idle2");
        else enter(b,a,STAND,!soldier?"stand":STANDING[type==1?0:2*type+stance-4]);
    }
    private void run(Battle b,Battle.Actor a){
        if(moves!=0)enter(b,a,RUN,abs(moves)==2?"s_creep1":RUNNING[type]);
    }
    private void turn(Battle b,Battle.Actor a){
        if(abs(a.x-b.x)>5)a.face=a.x<b.x?-1:1;
    }
    private static boolean visible(Battle b,Battle.Actor a){
        return abs(a.x-b.camX-295)<295&&abs(a.y-b.camY-200)<200;
    }
    private void attack(Battle b,Battle.Actor a,boolean melee){
        if(!melee&&!visible(b,a))return;
        if(attacks<=0){
            if(moves!=0){
                a.face=a.x<b.x?1:-1;
                enter(b,a,FLEE,RUNNING[type]);
            }
            return;
        }
        if(attacks<99)attacks--;
        if(melee){
            enter(b,a,STRIKE,"s_kill");
            if(soldier)stance=1+b.random.nextInt(2);
        }else{
            if(type<=1)animation=(soldier?0:a.id==5080?6:8)+(b.random.nextInt(2)==1?0:1);
            else animation=b.random.nextInt(4)==0?0:(type-1)*2+stance-1;
            enter(b,a,FIRE,LABELS[animation]);
        }
    }
    private void fire(Battle b,Battle.Actor a){
        int delta=a.time+1-FIRST[animation];
        if(delta!=0&&!(a.id==5080&&(delta==9||delta==18)))return;
        float x=a.x+a.face*X[animation],y=a.y+Y[animation];
        if(animation==0){
            float cap=8+b.game.difficulty*2;
            float speed=(b.x-a.x)/45*(.9f+b.random.nextFloat()*.1f);
            b.shot(2735,1,x,y,max(-cap,min(cap,speed)),-7,5,.4f,0,true);
        }else{
            b.audio.play(type==3?92:25);
            if(type==3)Incoming.rocket(b,x,y,a.face);
            else b.shot(2728,1,x,y,-5*a.face,0,5,0,0,true);
        }
    }
    private boolean move(Battle b,Battle.Actor a,float step){
        boolean floating=a.source!=null&&a.source.inAir;
        float ground=floating?a.y:b.floor(a.x,a.y-8);
        boolean onFloor=vy>=0&&ground<=a.y+10;
        a.travel(onFloor?step:step*.5f,mode==FLEE);
        if(floating)return true;
        if(onFloor&&mode==WALK){
            a.y+=Battle.footAdjustment(a.y,ground);
            vy=0;
            return true;
        }
        vy=mode==FALL?2:min(15,vy+.85f);
        if(a.y+vy>=ground){
            a.y=ground;vy=0;return true;
        }
        a.y+=vy;
        return false;
    }
    private void update(Battle b,Battle.Actor a){
        float sx=a.x-b.camX,dx=a.x-b.x,dy=a.y-b.y;
        double distance=hypot(dx,dy);
        if(mode==STAND||mode==STRIKE||mode==FIRE||mode==IDLE||mode==ALERT){
            if(abs(sx-295)<345)move(b,a,0);
        }
        switch(mode){
            case STAND:
                turn(b,a);
                if(distance>=590)run(b,a);
                else if(distance>40){
                    if(b.random.nextInt(30-b.game.difficulty*10)==0)attack(b,a,false);
                    else if(b.random.nextInt(30)==0)run(b,a);
                }else if(b.random.nextInt(2)==1&&(a.source==null||!a.source.fixed))attack(b,a,true);
                else if(!soldier||b.random.nextInt(2)==1)run(b,a);
                else if(moves!=0)enter(b,a,RETREAT,"s_creep2");
                break;
            case WALK:
            case IDLE:
                boolean near=distance<(mode==WALK&&b.duck?100:200)&&dx*a.face>=0&&abs(dy)<100;
                if((near&&(mode==IDLE||sx>20&&sx<570))||(b.cycle>0&&sx<590)){
                    if(soldier){
                        b.audio.play(89);
                        stance=1+b.random.nextInt(2);moves=1+b.random.nextInt(2);
                        enter(b,a,ALERT,"shocked");
                    }else{
                        turn(b,a);moves=1;attack(b,a,false);
                    }
                }else if(mode==WALK){
                    if(a.face<0&&a.x>right||a.face>0&&a.x<left)a.face=-a.face;
                    move(b,a,-2*a.face);
                }
                break;
            case RUN:
                if(moves>0)turn(b,a);
                if(move(b,a,(abs(moves)==2?-3:-6)*a.face)){
                    if(moves<0){
                        if(a.hitArea){moves=abs(moves);stand(b,a);}
                        else if(abs(sx-295)<265){
                            if(b.random.nextInt(15)==0||(soldier?abs(dx)<40:distance<100)){
                                moves=abs(moves);stand(b,a);
                            }
                            turn(b,a);
                        }
                    }else if(b.random.nextInt(40)==0||a.hitArea||a.face<0&&sx>570||a.face>0&&sx<20||abs(dx)<40)stand(b,a);
                }
                break;
            case FALL:
                if(move(b,a,0)){
                    releaseChute(b,a);
                    moves=3;stand(b,a);
                }else{
                    turn(b,a);
                    if(b.random.nextInt(200-b.game.difficulty*50)==0){
                        double angle=max(0,atan2(30-dy,abs(dx)));
                        angle=angle>=toRadians(77)?PI/2:toRadians(round(toDegrees(angle)/22)*22);
                        float degrees=(float)toDegrees(angle);
                        Incoming.homing(b,5566,a.x,a.y-30,a.face==1?180-degrees:degrees,5,5);
                    }
                }
                break;
            case ALERT:
                if(a.time+1>=18)run(b,a);
                break;
            case FLEE:
                move(b,a,-6*a.face);
                if(!visible(b,a))a.dead=28;
                break;
            case RETREAT:
                if(a.hitArea||move(b,a,3*a.face)&&(sx>570||sx<20||b.random.nextInt(25)==0))stand(b,a);
                break;
            case STRIKE:
                if(a.time+1==(soldier?16:a.id==5080?14:15))
                    b.strike(a,a.time+1,soldier?5:12,Battle.Hit.CUT);
                if(a.time+1>=(soldier?38:a.id==5080?35:31))stand(b,a);
                break;
            case FIRE:
                fire(b,a);
                if(a.time+1>=LENGTH[animation])stand(b,a);
                break;
        }
    }
}
