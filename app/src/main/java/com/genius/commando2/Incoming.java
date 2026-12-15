package com.genius.commando2;

import static java.lang.Math.*;

/** Enemy shots with their own hit areas in the enemy display list. */
final class Incoming extends Battle.Actor {
    private double vx,vy;
    private int speed,sound;
    private int turn,power;
    private boolean rolling;

    private Incoming(Battle b,int symbol,float px,float py,int health,int damage){
        id=symbol;x=px;y=py;face=frame=1;enemy=noScore=true;stance=drop="";
        int d=b.game.difficulty;
        hp=max=health*(1+d);
        power=damage+3*d;
        switch(id){
            case 3268:case 3983:case 6628:width=15;height=30;break;
            case 5566:width=17.5f;height=20;break;
            case 5719:width=12.5f;height=25;break;
            case 5774:width=11;height=22;break;
            case 6669:width=22.5f;height=25;break;
            case 6670:width=25;height=25;break;
            case 6465:width=37.5f;height=20;break;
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
        a.rolling=true;a.vx=-2*face;a.power=12;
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

    static void shell(Battle b,float x,float y){
        Incoming a=new Incoming(b,6628,x,y,3,5);
        a.sound=33+b.random.nextInt(2);
        a.vx=-5-b.random.nextInt(5);
        a.vy=-5-b.random.nextInt(5);
        b.audio.play(43);
    }
    static void missile(Battle b,int id,float x,float y){
        boolean tracking=id==6669;
        Incoming a=new Incoming(b,id,x,y,tracking?1:3,12);
        a.speed=2+b.game.difficulty;
        a.rotation=tracking?-90:90;
        if(tracking){a.turn=2;b.audio.play(40);}
    }

    void damage(Battle b,float amount){
        hp-=amount;
        if(hp<=0)blocked(b);
        else if(turn!=0){flash=Battle.WHITE;flashTick=b.time;}
    }
    private void blocked(Battle b){
        if(id==3268){
            y-=10;vy*=-.6;power=round(power*.75f);
            if(abs(vx)+abs(vy)>2)b.audio.play(55);
            return;
        }
        dead=28;
        int impact=id==6669||id==6670?9:id==5774?8:7;
        int life=id==3983?7:id==6628?11:id==5719||id==6465?27:31;
        Battle.Effect e=b.effect(id,impact,x,rolling?y+11:y,life);
        e.impact=true;
        if(id==3983)e.angle=rotation;
        if(rolling||turn!=0||abs(vx)+abs(vy)>2)b.audio.play(turn!=0?59:id==5719?56:id==6628?sound:90);
    }
    private void roll(Battle b){
        float feet=y+11;
        if(abs(x-b.camX-295)>=295||abs(feet-b.camY-200)>=200){dead=28;return;}
        float ground=b.floor(x,feet-10);
        boolean landed=ground<=feet+10;
        if(landed){y=ground-11;vy=0;}
        if(b.levels.material(b.mission,b.map,x+(float)vx,feet-15)==1){
            if(landed)vx=-vx;
        }else x+=landed?vx:vx*.5f;
        if(!landed){vy=min(15,vy+.85f);y+=vy;}
        rotation=(rotation+(float)vx*5)%360;
        if(b.hasBody()&&b.projectiles.intersects(this,b.x-12,b.y-b.bodyHeight(),b.x+12,b.y)){b.impact(power);blocked(b);}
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
            if(tracking&&time<150)steer(b);
            vx=speed*cos(rotation*.01745);vy=speed*sin(rotation*.01745);
        }else if(id==5566){
            double dy=round(b.y*20)/20.0-20-round(y*20)/20.0;
            if(dy>15&&vy<dy/30||dy< -15&&vy>dy/30)vy=dy/30;
        }else{
            vy+=.4;
            if(id==3268||id==6628)rotation=(rotation+(id==3268?15:40))%360;
        }
        x=GuardMotion.advance(x,vx);
        y=GuardMotion.advance(y,vy);
        if(b.shotMaterial(x,y,tracking)==1)blocked(b);
        if(hit||!tracking&&dead==0&&b.hasBody()&&b.projectiles.intersects(this,b.x-12,b.y-b.bodyHeight(),b.x+12,b.y)){
            b.impact(power);
            if(dead==0)blocked(b);
        }
    }

    // The script compares angles in (0,360] before choosing which way to turn.
    private void steer(Battle b){
        double goal=atan2(round(b.y*20)-700-round(y*20),round(b.x*20)-round(x*20))/.01745;
        double delta=(goal>0?goal:goal+360)-(rotation>0?rotation:rotation+360);
        int step=min(turn,max(0,(int)ceil(abs(delta))-1));
        rotation+=(delta>0)==(abs(delta)<180)?step:-step;
        if(rotation>180)rotation-=360;
        if(rotation< -180)rotation+=360;
    }
}
