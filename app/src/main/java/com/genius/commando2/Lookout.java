package com.genius.commando2;

import static java.lang.Math.*;

/** Sprite 4565 tracks the player with a separate clip in the scene. */
final class Lookout extends Battle.Actor {
    private Battle.Effect marker;
    private boolean playing;
    private Levels.Tile nextPanel;

    void detach(Battle b){
        if(marker!=null)b.effects.remove(marker);
        marker=null;
    }

    private void attach(Battle b){
        marker=b.effect(4564,1,x,y,Integer.MAX_VALUE);
    }

    private int pose(Battle b){
        if(stance.equals("grovel"))return 45;
        double angle=atan2(b.y-y,b.x-x)/.01745;
        if(angle>90)angle=180-angle;
        return angle<15?1:angle<45?12:angle<75?23:34;
    }

    boolean step(Battle b){
        float screen=x-b.camX;
        if(marker==null){
            attach(b);
            // remove_thingsAction runs as the following panel passes the camera.
            // Only forward streets and upward climbs contain this actor.
            for(int i=0;i+1<b.map.tiles.size();i++){
                if(b.map.tiles.get(i).actors.contains(source)){
                    nextPanel=b.map.tiles.get(i+1);
                    break;
                }
            }
        }
        if(nextPanel!=null&&nextPanel.active&&
                (b.map.dir==1&&b.camX>nextPanel.x+50||b.map.dir==-2&&b.camY<nextPanel.y-50)){
            detach(b);return true;
        }
        // Child frame actions run before the parent's new pose is selected.
        if(playing){
            if(++time==5){
                b.audio.play(26);b.audio.play(33+b.flashes.nextInt(2));
                b.impact(5);
            }else if(time==16){
                time=0;playing=false;
            }
        }
        // Compare each axis before moving, then truncate each write to a twip.
        double dx=round(b.x*20)/20.0-round(marker.x*20)/20.0;
        double dy=round(b.y*20)/20.0-round(marker.y*20)/20.0;
        int divisor=30-5*b.game.difficulty;
        if(abs(dx)>5)marker.x=GuardMotion.advance(marker.x,dx/divisor);
        if(abs(dy)>5)marker.y=GuardMotion.advance(marker.y,dy/divisor);
        if((source==null||!source.inAir)&&screen> -50&&screen<640)
            GuardMotion.step(b,this,0,false,false,false);
        if(dead!=0){detach(b);return true;}
        if(x<b.x-5)face=-1;
        else if(x>b.x+5)face=1;
        int next=pose(b);
        boolean changed=frame!=next;
        if(changed){frame=next;time=0;playing=false;}
        if(abs(dx)<=5&&abs(dy)<=5){
            marker.frame=5;marker.life=10;marker.age=0;marker.born=b.time;marker.impact=true;
            attach(b);
            // A newly placed child still executes its frame-one stop.
            // Otherwise play continues from the current frame, even on another lock.
            if(!changed)playing=true;
        }
        return false;
    }
}
