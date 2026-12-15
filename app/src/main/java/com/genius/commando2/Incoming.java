package com.genius.commando2;

import static java.lang.Math.*;

/** Enemy shots with their own hit areas in the enemy display list. */
final class Incoming extends Battle.Actor {
    private float vx,vy,speed;
    private int turn,power;
    private float centerX,centerY;
    private boolean rolling;

    private Incoming(Battle b,int symbol,float px,float py,int health,int damage){
        id=symbol;x=px;y=py;face=frame=1;enemy=noScore=true;stance=drop="";
        int d=b.game.difficulty;
        hp=max=health*(1+d);
        power=damage+3*d;
        switch(id){
            case 3268:case 3983:width=15;height=30;break;
            case 5566:width=17.5f;height=20;centerX=.5f;centerY=-1;break;
            case 5719:width=12.5f;height=25;centerX=.5f;centerY=-.5f;break;
            case 5774:width=11;height=22;centerY=-11;break;
            case 6465:width=37.5f;height=20;centerX=-.5f;centerY=-1;break;
        }
        b.actors.add(this);
    }

    static Incoming stone(Battle b,float x,float y,float vx,float vy){
        Incoming a=new Incoming(b,3268,x,y,5+5*b.game.difficulty,12);
        a.frame=1+b.random.nextInt(5);
        a.vx=vx;a.vy=vy;
        return a;
    }
    static Incoming ball(Battle b,float x,float y,float vx){
        Incoming a=new Incoming(b,5774,x,y,3,15);
        a.vx=vx;a.vy=-3;
        return a;
    }
    static Incoming roller(Battle b,float x,float y,int face){
        // The launcher rotates the nested ball at its center, 11 px above the pivot.
        Incoming a=new Incoming(b,5774,x,y-11,5,12);
        a.rolling=true;a.centerY=0;a.vx=-2*face;a.power=12;
        return a;
    }
    static Incoming rocket(Battle b,float x,float y,int face){
        Incoming a=new Incoming(b,5566,x,y,3,5);
        a.rotation=face==1?180:0;a.vx=-5*face;
        return a;
    }
    static Incoming aimed(Battle b,int id,float x,float y,float angle){
        boolean wave=id==3983;
        Incoming a=new Incoming(b,id,x,y,wave?5:10,wave?12:15);
        a.speed=(wave?5:15)+b.game.difficulty;
        a.rotation=angle;
        return a;
    }
    static Incoming homing(Battle b,int id,float x,float y,float angle,int speed,int damage){
        Incoming a=new Incoming(b,id,x,y,1,damage);
        a.speed=speed+b.game.difficulty;
        a.turn=id==6465?5:3;
        a.rotation=angle;
        b.audio.play(b.mission==4&&b.section==6?38:40);
        if(id==5566)b.effect(1228,0,x,y,23).angle=angle;
        return a;
    }

    boolean intersects(float left,float top,float right,float bottom){
        return Projectiles.rotated(this,centerX,centerY,left,top,right,bottom);
    }
    void damage(Battle b,float amount){
        hp-=amount;
        if(hp<=0)blocked(b);
        else if(turn!=0){flash=Battle.WHITE;flashTick=b.time;}
    }
    private void blocked(Battle b){
        if(id==3268){
            y-=10;vy*=-.6f;power=round(power*.75f);
            if(abs(vx)+abs(vy)>2)b.audio.play(55);
            return;
        }
        dead=28;
        Battle.Effect e=b.effect(id,id==5774?8:7,x,rolling?y+11:y,id==3983?7:id==5719||id==6465?27:31);
        e.impact=true;
        if(id==3983)e.angle=rotation;
        if(rolling||turn!=0||abs(vx)+abs(vy)>2)b.audio.play(turn!=0?59:id==5719?56:90);
    }
    private void roll(Battle b){
        float feet=y+11;
        if(abs(x-b.camX-295)>=295||abs(feet-b.camY-200)>=200){dead=28;return;}
        float ground=b.floor(x,feet-10);
        boolean landed=ground<=feet+10;
        if(landed){y=ground-11;vy=0;}
        if(b.levels.material(b.mission,b.map,x+vx,feet-15)==1){
            if(landed)vx=-vx;
        }else x+=landed?vx:vx*.5f;
        if(!landed){vy=min(15,vy+.85f);y+=vy;}
        rotation=(rotation+vx*5)%360;
        if(b.hasBody()&&intersects(b.x-12,b.y-b.bodyHeight(),b.x+12,b.y)){b.impact(power);blocked(b);}
    }
    boolean rolling(){return rolling;}
    void step(Battle b){
        if(rolling){roll(b);return;}
        boolean tracking=turn!=0;
        if(tracking?abs(x-b.camX-295)>=395||abs(y-b.camY-250)>=250:
                abs(x-b.camX-295)>=295||abs(y-b.camY-150)>=250){
            dead=28;return;
        }
        // Homing contact uses the previous point. Ordinary shots use their moved bounds.
        boolean hit=tracking&&b.containsPoint(x,y);
        if(speed!=0){
            if(tracking&&time<150)steer(b,this,turn);
            vx=(float)(speed*cos(rotation*.01745));vy=(float)(speed*sin(rotation*.01745));
        }else if(id==5566){
            float dy=b.y-20-y;
            if(dy>15&&vy<dy/30||dy< -15&&vy>dy/30)vy=dy/30;
        }else{
            vy+=.4f;
            if(id==3268)rotation=(rotation+15)%360;
        }
        x+=vx;y+=vy;
        if(b.levels.material(b.mission,b.map,x,y)==1)blocked(b);
        if(hit||!tracking&&dead==0&&b.hasBody()&&intersects(b.x-12,b.y-b.bodyHeight(),b.x+12,b.y)){
            b.impact(power);
            if(dead==0)blocked(b);
        }
    }

    // The source tries decreasing whole degrees until the turn is less than the error.
    static void steer(Battle b,Battle.Actor a,int limit){
        double goal=atan2(b.y-35-a.y,b.x-a.x)/.01745;
        double diff=(goal-a.rotation+540)%360-180;
        a.rotation+=copySign((float)min(limit,max(0,ceil(abs(diff))-1)),(float)diff);
        if(a.rotation>180)a.rotation-=360;
        if(a.rotation< -180)a.rotation+=360;
    }
}
