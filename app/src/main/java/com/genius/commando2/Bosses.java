package com.genius.commando2;

import static java.lang.Math.*;

/** Stage boss controllers. All timers count source frames at 35 Hz. */
final class Bosses {
    int manFrame=8, manTime, stoneTime;
    boolean red;
    int wheelTime;
    private int mode, anger, sword, manWait, stoneWait, moveCount, repeats;
    private boolean laughed;
    private float targetX, targetY;
    private int kickSpeed;
    private boolean entered;
    private double flightX,flightY;
    private static final String[] MOVES={"stand1","attack1","run","jump","attack2","attack4_1",
            "attack3","attack4_2","laugh","come","run"};
    // Frame and direction. The original point placements supply the offsets.
    private static final int[] BURSTS={
        61,90,63,110,65,135,67,155,76,135,78,110,80,90,82,65,84,45,86,25,
        95,45,97,65,99,90,101,110,103,135,105,155,114,135,116,110,118,90
    };
    static void victory(Battle b,Battle.Actor a){
        if(a.id==3269&&a.time<80){
            a.time++;
            switch(a.time+1){
                case 3:case 6:case 11:case 17:case 38:case 43:case 48:case 54:b.audio.play(56);
            }
        }else if(a.id==5257&&a.frame<243){
            a.time++;a.frame++;
            if(a.frame>=210&&a.frame<=222&&a.frame%3==0)b.audio.play(56);
        }
    }

    static void tick(Battle b,Battle.Actor a){
        if(a.bossState==null){
            Bosses m=a.bossState=new Bosses();
            a.time=0;
            if(a.id==3984){
                m.pose(b,a,a.boss?9:10);
                if(!a.boss)a.time=1;
            }
            else if(a.id==5257)m.flight(b,a,1);
            else a.frame=1;
        }
        if(a.stun>0)a.stun--;
        Bosses state=a.bossState;
        if(a.id==3269)state.cart(b,a);
        else if(a.id==3984)state.fighter(b,a);
        else state.aircraft(b,a);
    }

    // enemy_move_things tests two points on the moved silhouette.
    private void rollCart(Battle b,Battle.Actor a,int speed){
        a.x+=speed;
        if(b.wallAhead)return;
        Art.Part body=b.art.part(a.id,1,"g");
        float screen=b.x+speed-b.camX;
        if(screen>10&&screen<580&&(Landing.inside(a,body,b.x-2*speed,b.y)
                ||Landing.inside(a,body,b.x,b.y+5))){
            b.cartSpeed=speed;
            b.x+=speed;
        }else b.cartSpeed=0;
    }

    // enemysAction20. Nested clips advance and fire before the cart moves.
    private void cart(Battle b,Battle.Actor a){
        manTime++;
        if(mode<2){
            if(mode==0){
                if(hypot(a.x-b.x,a.y-b.y)<520)mode=1;
            }else{
                rollCart(b,a,-5);
                b.walkRight=a.x-85;
                if(a.x-b.camX<475)mode=2;
            }
            wheelTime=mode==2?0:wheelTime+1;
            return;
        }
        int delay=40-b.game.difficulty*10;
        if(manFrame==28){
            if(manTime>=4&&manTime<=22&&(manTime-4)%6==0){
                b.audio.play(25);
                b.aimedShot(2728,a.x-126,a.y-137,180,10,5);
            }
        }else if(manFrame==35&&manTime==12){
            Art.Part man=b.art.part(a.id,1,"man"),mc=b.art.part(man.id,manFrame,"mc");
            b.strike(b.art.part(mc.id,13,"killer"),a.x+man.m.m02+mc.m.m02,
                    a.y+man.m.m12+mc.m.m12,1,10,Battle.Hit.CUT,false);
        }
        if(manFrame==28&&manTime==27||manFrame==35&&manTime==34){
            manFrame=8;manTime=0;
        }
        // play() leaves clip 3206 on frame 1 until the following tick.
        if(stoneWait==delay){
            if(++stoneTime==37){
                float speed=-2-4*b.random.nextFloat();
                for(int i=0;i<(b.game.difficulty>0?5:3);i++){
                    if(i>0&&!b.random.nextBoolean())continue;
                    float dx=i==1?speed:speed+(1-i)*b.random.nextFloat();
                    b.audio.play(32);
                    Incoming.stone(b,a.x-77,a.y-210,dx,-3+b.random.nextInt(3));
                }
            }else if(stoneTime==99)stoneTime=stoneWait=0;
        }
        if(a.hp<a.max/2){
            if(++anger>250)anger=0;
            wheelTime=anger>0&&anger<100?anger-1:anger>=150&&anger<200?anger-150:0;
            if(anger>50&&anger<100)rollCart(b,a,-5);
            if(anger>150&&anger<200)rollCart(b,a,5);
        }
        b.walkRight=a.x-85;
        if(++sword>=delay/2){
            sword=0;
            if(b.strike(b.art.part(a.id,1,"sword"),a.x,a.y,1,12,Battle.Hit.CUT,false))b.shakeTicks=8;
        }
        // Returning to idle counts as the first frame of the next wait.
        if(manFrame==8&&++manWait==delay){
            manFrame=abs(a.x-b.x)<120?35:28;
            manTime=manWait=0;
        }
        if(stoneTime==0)stoneWait++;
    }

    // enemysAction32. The later rematches skip the 201-frame entrance.
    private void pose(Battle b,Battle.Actor a,int next){
        mode=next;a.frame=b.art.label(a.id,MOVES[next]);a.time=0;
        if(next==3)a.fallSpeed=-13;
        if(next==4)b.audio.play(71);
        if(next==5){
            b.audio.play(74);
            boolean angry=a.hp<a.max/2;
            kickSpeed=(8+b.game.difficulty)*(angry?2:1);
            a.fallSpeed=angry?-10-b.random.nextInt(5):0;
        }
        if(next==5||next==6)b.shakeTicks=8;
        if(next==6){b.audio.play(73);a.fallSpeed=0;rising(b,a);}
        if(next==7)b.audio.play(49);
        if(next==8)red=true;
    }
    private boolean shift(Battle b,Battle.Actor a,float speed){
        boolean landed=GuardMotion.step(b,a,-speed*a.face,false,false,false);
        if(a.blocked)pose(b,a,0);
        return landed;
    }
    private void blow(Battle b,Battle.Actor a){
        if(b.strike(a,a.time+1,15,Battle.Hit.SHOT))b.shakeTicks=8;
    }
    private void wave(Battle b,Battle.Actor a,int degrees){
        Art.Part mc=b.art.part(a.id,a.frame,"mc");
        Art.Part point=b.art.part(mc.id,a.time+1,"point");
        b.audio.play(49);
        Incoming.aimed(b,3983,a.x+(mc.m.m02+point.m.m02)*a.face,a.y+mc.m.m12+point.m.m12,
                a.face==1?180-degrees:degrees);
    }
    private void rising(Battle b,Battle.Actor a){
        if(a.hp<a.max/2)wave(b,a,0);
        blow(b,a);
    }
    private void fighter(Battle b,Battle.Actor a){
        boolean angry=a.hp<a.max/2;
        float dx=a.x-b.x;
        int frame=a.time+1,speed=8+b.game.difficulty;
        if((mode==0||mode==2||mode==3)&&abs(dx)>5)a.face=dx>0?1:-1;
        // Nested attack actions see the previous position, before the parent checks its footing.
        if(mode==1&&frame==16)blow(b,a);
        if(mode==4&&frame==10){
            if(angry)wave(b,a,15);
            wave(b,a,0);
            if(angry)wave(b,a,-15);
        }
        if((mode==0||mode==1||mode==4||mode==8||mode==9)&&abs(a.x-b.camX-295)<345){
            shift(b,a,0);
            if(a.blocked)return;
        }
        switch(mode){
            case 9:
                if(!entered){
                    a.time=0;
                    entered=a.x-b.camX<=460;
                    return;
                }
                if(frame==73)b.audio.play(72);
                if(frame==152)b.audio.play(49);
                if(frame==168)b.shakeTicks=8;
                if(frame>=167&&frame<=176&&(frame-167)%3==0)b.audio.play(55);
                if(frame>=168&&frame<=177&&(frame-168)%3==0)b.audio.play(frame<174?61:62);
                if(frame>=201)pose(b,a,0);
                break;
            case 10:
                if(shift(b,a,speed)&&(a.hitArea||abs(a.x-b.camX-295)<265)){
                    if(a.hitArea){pose(b,a,0);break;}
                    dx=a.x-b.x;
                    if(b.random.nextInt(15)==0||abs(dx)<40)pose(b,a,0);
                    if(abs(dx)>5)a.face=dx>0?1:-1;
                }
                break;
            case 0:
                if(frame%28==0&&b.death==0){
                    if(angry&&!laughed)pose(b,a,8);
                    else if(hypot(dx,a.y-b.y)<=40)pose(b,a,b.random.nextInt(3)!=0?1:5);
                    else pose(b,a,2+b.random.nextInt(5));
                }
                break;
            case 8:
                if(frame==21)b.audio.play(72);
                if(frame>=70){laughed=true;pose(b,a,0);}
                break;
            case 1:
                if(frame==10)b.audio.play(49);
                if(frame>=31)pose(b,a,0);
                break;
            case 2:
            case 3:
                boolean landed=shift(b,a,mode==2?speed:speed*1.5f);
                if(landed&&(mode==3||frame%24==0))pose(b,a,0);
                else if(mode==2&&landed&&b.random.nextInt(30)==0)pose(b,a,3);
                else if((mode==3||landed)&&b.random.nextInt(30)==0)pose(b,a,5);
                else if((mode==3||landed)&&b.random.nextInt(30)==0)pose(b,a,6);
                break;
            case 4:
                if(frame>=38)pose(b,a,0);
                break;
            case 5:
            case 7:
                if(mode==7){
                    if(frame%4==1)b.audio.play(49);
                    if(frame%4==3)blow(b,a);
                }
                shift(b,a,kickSpeed);
                if(mode==5&&frame>=7)pose(b,a,7);
                else if(mode==7&&frame>=48)pose(b,a,0);
                break;
            case 6:
                if(frame<=25&&frame%3==1)rising(b,a);
                if(frame==8)a.fallSpeed=-15;
                if(frame>7&&shift(b,a,2*speed))pose(b,a,0);
                break;
        }
    }

    // enemysAction40. Screen-relative tracking while the level scrolls.
    private void target(Battle b,Battle.Actor a){
        switch(mode){
            case 1: case 2:
                targetX=210+b.random.nextInt(160);
                targetY=(mode==2?-10:a.hp<a.max*.375f?160:65)+b.random.nextInt(20);
                break;
            case 3:
                targetX=245+b.random.nextInt(90);
                targetY=180+b.random.nextInt(20);
                break;
            default:
                targetX=b.x-b.camX+(mode==4?100:-75);
                targetY=140+b.random.nextInt(20);
        }
    }
    private void flight(Battle b,Battle.Actor a,int next){
        mode=next;
        repeats=0;
        a.frame=next==2?32:next==4?126:next==5?166:1;
        a.time=0;
        target(b,a);
    }
    private void aircraft(Battle b,Battle.Actor a){
        boolean angry=a.hp<a.max*.375f;
        // The attached clip has displayed frame 1 before its first callback.
        int f=++a.frame;
        if(f==30&&mode==1){
            int side=a.x>b.x?4:5;
            flight(b,a,a.hp>a.max*.375f?(b.random.nextBoolean()?2:side):
                    b.random.nextInt(3)!=0?1:b.random.nextInt(3)!=0?3:side);
            return;
        }
        if(f==124||f==164||f==204||f==30&&++repeats==3){flight(b,a,1);return;}
        float dx=targetX-(a.x-b.camX),dy=targetY-(a.y-b.camY);
        int speed=angry?6:3;
        flightX=abs(dx)<30?round(flightX*95)/1000.0:copySign(speed,dx);
        flightY=abs(dy)<30?round(flightY*975)/1000.0:copySign(speed,dy);
        // The clip truncates position to twips but keeps speed in thousandths.
        a.x=(int)((round(a.x*20)/20.0+flightX)*20)/20f;
        a.y=(int)((round(a.y*20)/20.0+flightY)*20)/20f;
        if(++moveCount==50){moveCount=0;target(b,a);}
        if(f==30)a.frame=1;
        if(f==13||f==28||f==44||f==56||f==71||f==83||f==95||f==110||f==138||f==153||f==178||f==196)b.audio.play(69);
        if(angry&&(f==7||f==9||f==11||f==13)){
            int sign=f%4==3?-1:1;
            b.audio.play(39);
            Art.Part point=b.art.part(a.id,f,"point");
            Incoming ball=Incoming.ball(b,a.x+point.m.m02,a.y+point.m.m12,sign*(1+b.random.nextInt(4)));
            Battle.Effect smoke=b.effect(1228,0,ball.x,ball.y,22);
            smoke.impact=true;smoke.face=sign;
        }
        if(angry&&f==28){
            b.audio.play(92);
            Art.Part point=b.art.part(a.id,f,"point");
            float x=a.x+point.m.m02,y=a.y+point.m.m12;
            for(int d=70;d<=110;d+=20)b.aimedShot(3358,x,y,d,4,8+b.random.nextInt(5));
            Battle.Effect smoke=b.effect(1228,0,x,y,22);
            smoke.impact=true;smoke.angle=90;
        }
        if(f>=61&&f<=118){
            for(int i=0;i<BURSTS.length;i+=2)if(BURSTS[i]==f){
                b.audio.play(25);
                Art.Part point=b.art.part(a.id,f,"point");
                for(int j=-1;j<=1;j++)b.aimedShot(2728,a.x+point.m.m02,a.y+point.m.m12,
                        BURSTS[i+1]+4*j,j==0?6:5,5);
            }
        }
        if(f==149||f==189){
            b.strike(b.art.part(a.id,f,"killer"),a.x,a.y,1,15,Battle.Hit.SHOT,true);
            b.audio.play(50);b.shakeTicks=8;
        }
    }
}
