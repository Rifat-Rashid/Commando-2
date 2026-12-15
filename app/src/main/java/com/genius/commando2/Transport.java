package com.genius.commando2;

import static java.lang.Math.*;

/** Transport over the two trucks in the second mission. */
final class Transport extends Battle.Actor {
    private float vy=3;
    private boolean hovering;
    private int bob=10,direction=1;

    void damage(float amount){
        if(hp<=0)return;
        hp=max(0,hp-amount);
        if(hp==0){
            width=height=0;
            frame=9;time=0;
        }
    }

    boolean step(Battle b){
        time++;
        // The independent vertical motion continues through the crash.
        if(bob*direction>10)direction=-direction;
        bob+=direction;
        y=(round(y*20)+bob)/20f;
        if(dead!=0){
            if(frame<74)frame++;
            if(time==5)Hazards.blast(b,x-114,x+147,y-223,y+27,10);
        }else if(hp==0){
            fall(b);
        }else if(hp<300){
            vy-=.5f;
            y+=vy;
            return y-b.camY< -50;
        }else if(!hovering&&x-b.camX<590){
            boolean slow=y-b.camY>20;
            y+=vy;
            if(slow){
                vy-=.5f;
                if(vy<0){vy=0;hovering=true;}
            }
        }
        return false;
    }

    private void fall(Battle b){
        float ground=b.levels.floor(b.mission,b.map,x,y-5);
        // The stationary trucks have a raised cab and a lower cargo bed.
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor truck=b.actors.get(i);
            if(truck.id!=1806||truck.dead!=0||!truck.block||y>truck.y+2)continue;
            float dx=(x-truck.x)*truck.face;
            if(dx>=-83&&dx<=76){
                float roof=dx< -62?34:dx< -26?62+(dx+62)/36:36;
                ground=min(ground,truck.y-roof);
            }
        }
        boolean landed=vy>=0&&ground<=y+10;
        if(b.levels.material(b.mission,b.map,x-2*face,y-15)==0)x-=(landed?2:1)*face;
        if(!landed){
            rotation+=2*face;
            if(frame<39)frame++;
            vy=min(15,vy+.85f);
            y=round((y+vy)*20)/20f;
            return;
        }
        y+=max(-5,min(5,ground-y));
        dead=1;rotation=0;time=0;frame=41;
        b.shakeTicks=8;b.audio.play(56);
        b.unlock(this);b.rewards.drop(this);
    }
}
