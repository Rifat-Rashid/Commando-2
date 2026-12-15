package com.genius.commando2;

import static java.lang.Math.*;

/** The city boulders move once per impact until the large one breaks loose. */
final class Boulder extends Battle.Actor {
    float angle;
    private float speed,vy;
    private boolean rolling;

    void place(Levels.Spawn spawn){
        hp=max=spawn.typ;
        width=frame==1?85:40;
        height=frame==1?170:65;
    }

    void push(Battle b,float amount){
        if(rolling)return;
        float dx=copySign(2*amount,x-b.x+.005f);
        if(frame==1)angle+=dx;
        hp-=amount;
        if(hp>0)move(b,dx);
        else{
            rolling=true;
            speed=dx%5;
            if(frame==1)b.city.rockReady=true;
        }
    }

    void tick(Battle b){
        if(!rolling){
            if(abs(x-b.camX-295)<345)move(b,0);
            return;
        }
        speed+=.15f;
        move(b,speed);
        if(frame==1){
            angle+=speed;
            b.shakeTicks=8;
        }
        if(x-b.camX< -300||x-b.camX>690)dead=28;
    }

    private void move(Battle b,float dx){
        float old=x;
        boolean grounded=vy>=0&&b.levels.material(b.mission,b.map,x,y+10)!=0;
        if(grounded){
            for(int i=0;i<5&&b.levels.material(b.mission,b.map,x,y+1)==0;i++)y++;
            for(int i=0;i<5&&b.levels.material(b.mission,b.map,x,y-1)!=0;i++)y--;
            vy=0;
        }
        if(b.levels.material(b.mission,b.map,x+dx,y-15)==0)travel(grounded?dx:dx/2,false);
        if(!grounded){
            vy=min(15,vy+.85f);
            y=round((y+vy)*20)/20f;
        }
        float carry=(x-old)*(frame==1?2:.5f);
        if(carry==0||b.x+carry-b.camX<=10||b.x+carry-b.camX>=580)return;
        Art.Part p=Landing.mask(b.art,this);
        if((Landing.inside(this,p,b.x-2*carry,b.y)||Landing.inside(this,p,b.x,b.y+5))
                &&b.levels.material(b.mission,b.map,b.x+carry,b.y-15)==0)b.x+=carry;
    }
}
