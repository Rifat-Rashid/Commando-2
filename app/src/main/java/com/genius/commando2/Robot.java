package com.genius.commando2;

import static java.lang.Math.*;

/** Flying convoy guard. Hover continues independently through each attack. */
final class Robot extends Battle.Actor {
    private int wait,passes;
    private double fall=3,bob;
    private int direction=1;
    private boolean hovering,aligned;
    boolean carried;

    private void rise(double delta){
        // Each write to a movie clip position truncates to a whole twip.
        y=(int)((round(y*20)/20.0+delta)*20)/20f;
    }
    private void pose(int next){
        frame=next;time=0;
    }
    private void hover(){
        hovering=true;
        pose(1);
    }
    void hit(Battle b,float amount){
        hp-=amount;
        if(hp>0)return;
        dead=1;flash=0;pose(63);
        b.shakeTicks=8;b.audio.play(56);
    }
    boolean step(Battle b){
        carried=dead==0;
        if(hovering){
            if(bob*direction>2)direction=-direction;
            bob+=direction*.2;
            rise(bob);
        }
        if(dead!=0){
            time=b.time-flashTick;
            frame=63+time;
            if(frame==94)b.audio.play(56);
            return frame>=125;
        }
        int d=b.game.difficulty;
        time++;
        if(fall>0){
            rise(fall);
            if(y-b.camY>95&&(fall-=.25)<=0){
                if(!hovering)bob=2;
                hover();
            }
        }else if(frame==1){
            if(++wait==20-5*d){
                wait=0;
                if(hp<250*(d+1))Incoming.homing(b,5566,x+36.95f,y+63.45f,45,4,12);
                if(b.x-b.camX>457)pose(9);
                else{pose(52);passes=1+b.random.nextInt(5);aligned=false;}
                b.audio.play(68);
            }
        }else if(frame<52){
            if(++frame==50)hover();
            else if(frame>=15&&frame<=39&&frame%2==1){
                double angle=(15+(b.random.nextBoolean()?1:-1)*b.random.nextInt(15))*.01745;
                b.audio.play(25);
                b.shot(2728,1,x+150,y+30,(float)cos(angle)*(8+d),(float)sin(angle)*(8+d),5,0,0,true);
            }
        }else{
            if(frame<61&&++frame==60)pose(61);
            float screen=x-b.camX;
            if(face>0?screen<900:screen> -300){
                if(!aligned){
                    if(y-b.camY<205)rise(3);
                    else{aligned=true;carried=false;}
                }else x+=face*(10+2*d);
                b.strike(b.art.part(id,frame,"killer"),x,y,face,12,Battle.Hit.SHOT,true);
            }else{
                carried=false;
                if(passes>0){passes--;face=-face;}
                else{
                    face=1;x=b.camX+145;y=b.camY-135;
                    fall=3;pose(1);
                }
            }
        }
        return false;
    }
}
