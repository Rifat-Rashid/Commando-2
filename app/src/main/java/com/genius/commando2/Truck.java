package com.genius.commando2;

import static java.lang.Math.*;

/** Parked and moving cargo trucks share a stepped cab and bed silhouette. */
final class Truck extends Battle.Actor {
    boolean cargo;
    private boolean idle, struck;
    private float vy;

    void place(int mission,int tile){
        cargo=mission==1&&tile>=18&&tile<=20;
        idle=cargo||mission==1&&(tile==3||tile==13);
        block=source.moves!=1;
        enemy=!block;
    }
    int bodyFrame(){return idle||!block?time%4+1:1;}

    float roof(float px){
        float dx=(px-x)*face;
        if(dx<=-83||dx>76)return 9999;
        if(dx<=-62)return y-34;
        if(dx<=-26.25f)return y-63+(-26.25f-dx)/35.75f;
        return y-36;
    }

    boolean step(Battle b){
        if(dead!=0){
            time=b.time-flashTick;
            frame=min(60,11+time);
            if(time==5)Hazards.blast(b,x-115,x+135,y-222,y+29.85f,10);
            return false;
        }
        time++;
        if(block||x-b.camX>765)return false;
        if(!struck)struck=b.strike(b.art.part(id,1,"hit"),x,y,face,12,Battle.Hit.SHOT,true);
        int dx=-6-b.game.difficulty;
        float ground=b.floor(x,y-10);
        boolean landed=ground<=y+10;
        if(b.levels.material(b.mission,b.map,x+dx,y-15)==0)x+=landed?dx:dx*.5f;
        if(landed){y+=max(-5,min(5,ground-y));vy=0;}
        else{vy=min(15,vy+.85f);y=round((y+vy)*20)/20f;}
        if(x-b.camX>620&&x-b.camX<630)b.audio.play(82);
        return x-b.camX< -50||y-b.camY>510;
    }
}
