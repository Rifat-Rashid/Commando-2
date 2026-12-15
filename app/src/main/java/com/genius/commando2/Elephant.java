package com.genius.commando2;

/** The temple ride is driven by the kneeling and walking movie clips. */
final class Elephant extends Battle.Actor {
    boolean mounted, finished;
    float speed;
    private int arrowAge, offset, kneelStart;
    private boolean rising;

    float back(){return y-137+offset;}

    float limit(float from,float to){
        if(finished||!mounted)return to;
        return Math.abs(to-x)<50?to:Math.max(x-50,Math.min(x+50,from));
    }

    // This is a one-way platform for the player only. Jumping while riding
    // leaves the player free to aim and move inside the 100-pixel band.
    boolean land(Battle b){
        if(frame==1||b.vy<0||Math.abs(b.x-x)>60)return false;
        float top=back();
        if(b.y>top+15||b.y+b.vy<top)return false;
        b.y=top;b.grounded=true;b.vy=0;
        if(!mounted&&!finished&&b.death==0){
            b.walkRight=Float.POSITIVE_INFINITY;
            mounted=true;rising=true;b.audio.play(58);
        }
        return true;
    }

    void step(Battle b){
        boolean seated=b.grounded&&Math.abs(b.y-back())<1&&Math.abs(b.x-x)<=60;
        if(frame==1){
            time++;
            if(b.x>x-150){frame=9;time=0;}
        }else if(frame==9){
            if(!mounted){
                if(time<20)time++;
                arrowAge++;
            }else if(rising)rising=false;
            else if(++time==43){frame=17;time=0;}
            offset=kneelStart+10*Math.min(time/4,(43-time)/4);
        }else{
            time=(time+1)%48;
            // During the eight stationary ticks the speed falls by 0.25
            // without moving the animal. The next stride starts at 1.5.
            if(time%24>=8){
                speed=Math.min(3,speed+.5f);
                move(b);
            }else if(speed>0){
                speed-=.25f;b.shakeTicks=8;
            }
            if(frame==17)offset=SWAY[time/4];
            trample(b);
        }
        if(seated)b.y=back();
    }
    private static final int[] SWAY={0,0,-1,-2,-3,-2,-1,0,-1,-2,-1,0};

    private void move(Battle b){
        for(int i=0;i<5&&b.levels.material(b.mission,b.map,x,y+1)==0;i++)y++;
        for(int i=0;i<5&&b.levels.material(b.mission,b.map,x,y-1)>0;i++)y--;
        if(x+speed>=source.x+3075){
            b.clearWalkBounds();
            mounted=false;finished=true;frame=9;time=0;kneelStart=offset;
            return;
        }
        x+=speed;b.x+=speed;
    }

    private void trample(Battle b){
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor other=b.actors.get(i);
            if(other.dead!=0||other.id!=5567||Math.abs(other.x-x)>160)continue;
            if(b.projectiles.intersects(other,x+16,y-79,x+80,y+5)){
                b.audio.play(55);
                b.damage(other,other.hp,0,Defeat.Cause.FLY);
                break;
            }
        }
    }

    void draw(Battle b){
        float px=x-b.camX,py=y-b.camY;
        Art.Part mc=b.art.part(id,frame,"mc");
        b.art.draw(mc.id,0,time,px+mc.m.m02,py+mc.m.m12,-1,1,0);
        if(frame==9&&!mounted&&!finished&&arrowAge<60)
            b.art.draw(1899,arrowAge+1,arrowAge,px+9,py-149,1,1,90);
    }
}
