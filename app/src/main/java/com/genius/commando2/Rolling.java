package com.genius.commando2;

import static java.lang.Math.*;

/** Oil drums and pushcarts share a one-hit roll and a delayed blast. */
final class Rolling extends Battle.Actor {
    private boolean moving, struck;
    private float vy;

    boolean place(Levels.Tile tile){
        frame=1;face=1;
        if(id==3372){
            width=28;height=75;
            block=tile.frame>31||tile.frame==31&&x==tile.x+450;
            moving=!block;
        }else{
            width=18;height=37;
            moving=source.moves!=0;
            if(moving)face=source.moves;
        }
        enemy=!block;
        return !moving;
    }
    void kick(){
        moving=enemy=true;block=false;
        time=0;
    }
    private boolean terrain(Battle b,float px,float py){
        return b.levels.material(b.mission,b.map,px,py)>0;
    }
    private boolean wheel(Battle b,double radius,int offset){
        double angle=(rotation+180)*.01745;
        return terrain(b,x+(float)(radius*cos(angle)),y+(float)(radius*sin(angle))+offset);
    }
    private void tilt(Battle b){
        // The front wheel probes half the transformed clip width from the axle.
        double angle=toRadians(rotation);
        double radius=42*abs(cos(angle))+39.5*abs(sin(angle));
        for(int n=0;n<31&&wheel(b,radius,-1);n++)rotation++;
        for(int n=0;n<31&&!wheel(b,radius,1);n++)rotation--;
    }
    boolean step(Battle b){
        if(dead!=0){
            // Count from the lethal hit even if a chain reaction starts
            // before this cart is visited in the same actor update.
            time=b.time-flashTick;
            if(time==5)blast(b);
            return time>=(id==3372?38:30);
        }
        if(!moving){time=0;return false;}
        time++;
        boolean cart=id==3372;
        if(!struck){
            if(cart){
                if(Projectiles.rotated(this,-38.5f,-21.5f,7.5f,17.5f,b.x-12,b.y-b.bodyHeight(),b.x+12,b.y)
                        &&b.enemyHit(12)){
                    b.contactEffect(true,b.y-30);struck=true;
                }
            }else struck=b.strike(b.art.part(3382,1,"g"),x,y,face,12,Battle.Hit.SHOT,true);
        }
        float dx=cart?-5:-4*face;
        boolean grounded=terrain(b,x,y+10);
        if(grounded){
            for(int n=0;n<5&&!terrain(b,x,y+1);n++)y++;
            for(int n=0;n<5&&terrain(b,x,y-1);n++)y--;
            vy=0;
            if(cart)tilt(b);
        }
        if(!terrain(b,x+dx,y-15))x+=grounded?dx:dx/2;
        if(!grounded){
            vy=min(15,vy+.85f);
            y=round((y+vy)*20)*.05f;
        }
        return (face==1?x-b.camX< -50:x-b.camX>640)||y-height-b.camY>450;
    }

    private void blast(Battle b){
        // Bounds of the exploding clip at the fifth tick, including slope rotation.
        boolean cart=id==3372;
        float w=cart?125:51,h=cart?125:52;
        double angle=toRadians(rotation),c=cos(angle),s=sin(angle);
        float dx=cart?3:7*face,dy=cart?-96:-26;
        float cx=x+(float)(c*dx-s*dy),cy=y+(float)(s*dx+c*dy);
        float rx=(float)(abs(c)*w+abs(s)*h),ry=(float)(abs(s)*w+abs(c)*h);
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor target=b.actors.get(i);
            if(target.dead!=0||target.x<=b.camX||target.x>=b.camX+590||
                    !target.enemy&&!(target instanceof Rolling))continue;
            if(b.projectiles.intersects(target,cx-rx,cy-ry,cx+rx,cy+ry))
                b.damage(target,10,0,Defeat.Cause.BLAST);
        }
    }
}
