package com.genius.commando2;

import static java.lang.Math.*;

/** Rifleman postures and bamboo entrance.
 * Positive scale faces left. Sprite 2741 stays on a label while its child mc plays. */
final class Rifleman {
    private static final int STAND=1, CROUCH=98, PRONE=138;
    private static final int[] IDLE_LENGTH={69,12,10,20,42,60,62};
    private int pose, attacks=99, moves=1;
    private float vy, speed;
    private boolean fixed, inAir, concealed;

    boolean hidden(){return concealed;}

    static void tick(Battle b, Battle.Actor a) {
        if(a.rifle==null) {
            a.rifle=new Rifleman();
            a.rifle.init(b,a);
        }
        a.rifle.step(b,a);
    }

    private void init(Battle b,Battle.Actor a) {
        if(a.source!=null) {
            attacks=a.source.attacks;
            moves=a.source.moves;
            fixed=a.source.fixed;
            inAir=a.source.inAir;
        }
        pose=a.stance.equals("crouch")?CROUCH:a.stance.equals("grovel")?PRONE:STAND;
        if(attacks==-9999) {
            concealed=true;
            a.max=a.hp=3*(b.game.difficulty+1);
            a.width=a.height=0;
            a.frame=193;
        } else stand(b,a);
    }

    private static void turn(Battle b,Battle.Actor a) {
        if(a.x<b.x-5)a.face=-1;
        else if(a.x>b.x+5)a.face=1;
    }

    private static void show(Battle.Actor a,int frame) {
        a.time=0;
        a.frame=frame;
        boolean low=frame>=138&&frame<=165;
        boolean crouched=frame>=98&&frame<=125||frame==213||frame==241||frame==248||frame==281;
        a.width=low?30:16;
        a.height=low?25:crouched?41:frame==193?52:frame==305?50:56;
    }

    private void stand(Battle b,Battle.Actor a) {
        if(moves<0)walk(b,a);
        else if(moves>=51&&moves<=57) {
            show(a,206+7*(moves-51));
            a.time=b.random.nextInt(IDLE_LENGTH[moves-51]+1);
        } else show(a,pose);
    }

    private void walk(Battle b,Battle.Actor a) {
        if(moves==0)return;
        if(abs(moves)==2){speed=-2.5f;show(a,16);return;}
        if(moves<0){speed=-5;show(a,8);return;}
        // Re-enter movement after every posture change, preserving random call order.
        while(true) {
            if(pose==STAND) {
                if(b.random.nextInt(4)==0&&a.y-b.y<100&&!fixed){pose=CROUCH;continue;}
                speed=-5;show(a,8);
            } else if(pose==CROUCH) {
                if(b.random.nextInt(4)==0&&!fixed){pose=STAND;continue;}
                if(b.random.nextInt(4)==0){pose=PRONE;continue;}
                speed=-5f/3;show(a,106);
            } else {
                if(b.random.nextInt(6)==0){pose=CROUCH;continue;}
                speed=-1;show(a,146);
            }
            return;
        }
    }

    private boolean move(Battle b,Battle.Actor a,float dx) {
        float floor=inAir?a.y:b.floor(a.x,a.y-10);
        boolean grounded=vy>=0&&floor<=a.y+10;
        if(grounded){a.y=floor;vy=0;}
        float side=b.levels.floor(b.mission,b.map,a.x+dx,a.y-15);
        if(side==a.y-15) {
            if(grounded&&dx!=0){
                if(pose==STAND)show(a,305);else stand(b,a);
            }
        } else a.x+=grounded?dx:dx*.5f;
        if(!grounded){
            vy=min(15,vy+.85f);
            a.y+=vy;
            // A shaft can have another floor below the camera. Only retire a
            // falling guard past the last tile, before offscreen updates stop.
            float bottom=abs(b.map.dir)==2?b.map.maxY:b.camY;
            if(a.y-a.height>bottom+450)a.dead=29;
        }
        return grounded;
    }

    private void act(Battle b,Battle.Actor a,boolean close) {
        if(!close&&(abs(a.x-b.camX-295)>=295||abs(a.y-b.camY-200)>=200))return;
        if(attacks<=0) {
            if(moves!=0){a.face=a.x<b.x?1:-1;show(a,281);}
            return;
        }
        if(attacks<99)attacks--;
        if(close){pose=STAND;show(a,38);return;}
        double angle=atan2(a.y-b.y,a.x-b.x)/.01745;
        boolean below=angle<0;
        if(angle>90)angle=180-angle;
        if(pose==STAND)show(a,below?45:angle<15?54:angle<45?64:angle<75?74:84);
        else {
            boolean direct=!below&&b.random.nextInt(5)!=0;
            show(a,pose==CROUCH?(direct?115:125):(direct?155:165));
        }
    }

    private void step(Battle b,Battle.Actor a) {
        double distance=hypot(b.x-a.x,b.y-a.y);
        float screen=a.x-b.camX;
        if(concealed) {
            turn(b,a);
            if(distance<200) {concealed=false;vy=-8;show(a,193);}
            return;
        }
        switch(a.frame) {
            case 193:
                turn(b,a);
                if(a.time==9) {
                    int jitter=b.random.nextInt(25)*(b.random.nextInt(2)*2-1);
                    b.audio.play(12);
                    projectile(b,a,2740,61,27,a.face==1?125-jitter:55+jitter,15);
                }
                if(move(b,a,0)) {
                    a.max=a.hp=1.5f*(b.game.difficulty+1);
                    attacks=99;moves=1;stand(b,a);
                } else a.time=min(22,a.time);
                return;
            case 305:
                if(b.random.nextInt(50)==0)stand(b,a);
                return;
            case 281:
                move(b,a,-5*a.face);
                if(abs(a.x-b.camX-295)>295||abs(a.y-b.camY-200)>200)a.dead=29;
                return;
            case 27:
                if(move(b,a,2.5f*a.face)&&(screen>570||screen<20||b.random.nextInt(25)==0))stand(b,a);
                return;
            case 8:case 16:case 106:case 146:
                if(moves>0)turn(b,a);
                if(!move(b,a,speed*a.face)||a.frame==305)return;
                screen=a.x-b.camX;
                if(moves<0) {
                    if(abs(screen-295)<265) {
                        if(b.random.nextInt(15)==0||abs(a.x-b.x)<65){moves=-moves;stand(b,a);}
                        turn(b,a);
                    }
                } else if(b.random.nextInt(40)==0||a.face<0&&screen>570||a.face>0&&screen<20||abs(a.x-b.x)<65)stand(b,a);
                return;
        }
        if(!inAir&&abs(screen-295)<345)move(b,a,0);
        if(a.frame>=206&&a.frame<=248) {
            int w=b.game.loadout[b.weapon];
            if(moves>=53&&distance<200&&(a.x-b.x)*a.face>=0&&abs(a.y-b.y)<100
                    ||b.cycle>0&&w>=15&&screen<590) {
                b.audio.play(89);
                pose=STAND;moves=1+b.random.nextInt(2);show(a,260);
            }
        } else if(a.frame==260) {
            if(a.time>=17)walk(b,a);
        } else if(a.frame==pose) {
            turn(b,a);
            if(distance>=590)walk(b,a);
            else if(distance>65) {
                if(b.random.nextInt(30-10*b.game.difficulty)==0)act(b,a,false);
                else if(b.random.nextInt(30)==0)walk(b,a);
            } else if(b.random.nextBoolean()&&!fixed)act(b,a,true);
            else if(b.random.nextBoolean())walk(b,a);
            else if(moves!=0)show(a,27);
        } else animate(b,a);
    }

    private void projectile(Battle b,Battle.Actor a,int id,float x,float y,float degrees,float speed) {
        double rotation=degrees*.01745;
        speed+=b.game.difficulty;
        b.shot(id,1,a.x-a.face*x,a.y-y,(float)cos(rotation)*speed,
                (float)sin(rotation)*speed,5,0,0,true);
    }

    // These are mc action frames and transformed point coordinates in sprite 2741.
    private void animate(Battle b,Battle.Actor a) {
        int frame=a.time+1, length=30, event=14, dx=0, dy=0, angle=180;
        boolean thrown=false;
        switch(a.frame) {
            case 38:
                if(frame==15) {
                    float reach=(a.x-b.x)*a.face;
                    if(reach>=-3&&reach<=83&&a.y-28<=b.y&&a.y-18>=b.y-b.bodyHeight()&&b.hit==0) {
                        b.enemyHit(5);
                        b.audio.play(99+b.random.nextInt(2));
                    }
                }
                if(frame>=41)stand(b,a);
                return;
            case 45: length=32;event=21;dx=14;dy=49;thrown=true;break;
            case 54: event=15;dx=47;dy=32;break;
            case 64: dx=45;dy=49;angle=-163;break;
            case 74: dx=22;dy=75;angle=-124;break;
            case 84: dy=91;angle=-90;break;
            case 115: dx=48;dy=21;break;
            case 125: length=29;event=24;dx=10;dy=37;thrown=true;break;
            case 155: length=50;event=26;dx=63;dy=9;break;
            case 165: length=60;event=21;dx=17;dy=22;thrown=true;break;
            default: return;
        }
        if(frame==event) {
            if(thrown) {
                float limit=8+2*b.game.difficulty;
                float vx=(b.x-a.x)/45*(.9f+b.random.nextFloat()/10);
                b.shot(2735,1,a.x-a.face*dx,a.y-dy,max(-limit,min(limit,vx)),-7,5,.4f,0,true);
            } else {
                b.audio.play(25);
                projectile(b,a,2728,dx,dy,a.face==1?angle:-(angle+180),5);
            }
        }
        if(frame>=length)stand(b,a);
    }
}
