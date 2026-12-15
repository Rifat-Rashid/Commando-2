package com.genius.commando2;

import static java.lang.Math.*;

/** Crates, cargo containers, oil barrels, flowerpots and spike pit covers. */
final class Breakable extends Battle.Actor {
    private float vy,left;
    private boolean twoStages, onTerrain;
    private int still;

    static boolean accepts(int id){
        switch(id){
            case 1827:case 1835:case 1839:case 1847:case 4346:case 4353:case 4360:return true;
            default:return false;
        }
    }
    void init(Art art){
        block=true;
        still=id==1827?30:id==1839?5:id>=4346?15:10;
        twoStages=id==1835||id>=4346;
        if(twoStages)hp=max/2;
        bounds(art);
    }
    private void bounds(Art art){
        Art.Part p=art.body(this);
        left=p.m.m02;
        width=round(p.m.m00*35)*.5f;
        height=-p.m.m12;
    }
    boolean spans(float px){
        return px>=x+left&&px<=x+left+2*width;
    }
    void damage(Battle b,float amount){
        hp-=amount;
        if(hp>0)return;
        time=0;
        if(twoStages&&frame==1&&-hp<max/2){
            frame=b.art.label(id,"n2");
            hp=max/2;
            bounds(b.art);
            return;
        }
        frame=b.art.label(id,"die");dead=1;
        if(id==1835){b.enemyBlast();b.shakeTicks=8;}
        b.audio.play(id==1835?56:id==1847?90:88);
        b.rewards.drop(this);
        b.unlock(this);
    }
    private void settle(Battle b){
        if(onTerrain||(source!=null&&source.inAir)||abs(x-b.camX-295)>=345)return;
        float feet=y+10;
        // Stacked items settle independently when their support moves or breaks.
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor a=b.actors.get(i);
            if(a==this||!a.block||a.dead!=0||feet<a.y-a.height||feet>a.y+10)continue;
            boolean inside=a instanceof Breakable?((Breakable)a).spans(x):abs(a.x-x)<=a.width;
            if(!inside)continue;
            y+=max(-5,min(5,a.y-a.height-y));vy=0;return;
        }
        if(b.levels.material(b.mission,b.map,x,feet)!=0){
            for(int i=0;i<5&&b.levels.material(b.mission,b.map,x,y+1)==0;i++)y++;
            for(int i=0;i<5&&b.levels.material(b.mission,b.map,x,y-1)!=0;i++)y--;
            vy=0;
            onTerrain=b.levels.material(b.mission,b.map,x,y+1)!=0&&b.levels.material(b.mission,b.map,x,y-1)==0;
        }else{
            vy=min(15,vy+.85f);y=round((y+vy)*20)*.05f;
        }
    }
    boolean step(Battle b){
        if(dead>1)return true;
        settle(b);
        if(y-height-b.camY>450&&vy>0&&abs(b.map.dir)!=2)return true;
        if(dead==0){time++;return false;}
        time=b.time-flashTick;
        if(id==1835&&time==5)Hazards.blast(b,x-44,x+58,y-92,y+12,5);
        if(id==1827)return time>=14;
        if(id==1835||id==1847)return time>=30;
        return time>=still+36;
    }
    float opacity(){
        return dead!=0&&time>still&&(time-still)%2==0?102/256f:1;
    }
}
