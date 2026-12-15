package com.genius.commando2;

import com.badlogic.gdx.math.Affine2;

/** Mission 3 bridge encounter. The three child clips play independently. */
final class Airship extends Battle.Actor {
    int left=1,right=1,center=1;
    private int interval,tracking,hoverSpeed=10,hoverDir=1;
    private boolean rising,opened;
    private float speed=-4;

    private void hover(){
        // The driver also runs while the wreck falls. One unit is a twip.
        if(hoverSpeed*hoverDir>10)hoverDir=-hoverDir;
        hoverSpeed+=hoverDir;
        y=(Math.round(y*20)+hoverSpeed)/20f;
    }

    private void sweep(Battle b,int pose,boolean mirror){
        if(pose<13||pose>37||pose%4!=1)return;
        Affine2 mount=b.art.part(id,1,mirror?"gun2":"gun1").m;
        Affine2 point=b.art.part(5713,pose,"point").m;
        int angle=30+(pose-13)*5;
        b.aimedShot(2728,x+mount.m02+mount.m00*point.m02,y+mount.m12+point.m12,
                mirror?-180-angle:angle,5,5);
        b.audio.play(25);
    }

    private void track(Battle b){
        if(center==1)return;
        if(center<21){
            if(++center==9)b.audio.play(69);
            return;
        }
        if(!opened){opened=true;return;}
        float u=b.x-b.camX;
        center=u<50?27:u<245?24:u<345?21:u<540?30:33;
        if(++tracking<80)return;
        tracking=0;
        int angle=center==27?135:center==24?110:center==21?90:center==30?70:45;
        Affine2 mount=b.art.part(id,1,"canon").m,point=b.art.part(5692,center,"point").m;
        float px=x+mount.m02+point.m02,py=y+mount.m12+point.m12;
        Incoming.aimed(b,5719,px,py,angle);
        b.effect(1228,0,px,py,23).angle=angle;
        b.audio.play(90);
    }

    void fall(){
        dead=1;time=0;frame=9;speed=1;left=right=1;
    }

    boolean step(Battle b){
        time++;
        if(dead>0){
            if(++frame>=70)return true;
            y=GuardMotion.advance(y,++speed);
            hover();
            if(frame==40)b.audio.play(56);
            return false;
        }
        if(!rising){rising=b.camX==2360;return false;}
        if(speed<0){
            y+=speed;
            if(y<200)speed+=.25f;
            if(speed==0){enemy=true;hover();}
            return false;
        }
        // Read the current frame markers before advancing these clips.
        sweep(b,right,true);
        sweep(b,left,false);
        track(b);
        boolean playLeft=left!=1,playRight=right!=1;
        if(++interval==80-b.game.difficulty*20){
            interval=0;
            if(hp<=max*.5f){
                if(center==1)center=2;
                playLeft=playRight=true;
            }else{
                boolean first=b.random.nextBoolean();
                if(first)playLeft=true;else playRight=true;
                if(hp<=max*.75f){
                    Affine2 point=b.art.part(id,1,first?"point2":"point1").m;
                    Incoming.homing(b,5566,x+point.m02,y+point.m12,90,4,12);
                }
            }
        }
        if(playLeft)left=left%52+1;
        if(playRight)right=right%52+1;
        hover();
        return false;
    }
}
