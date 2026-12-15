package com.genius.commando2;

import java.util.ArrayList;
import java.util.Random;
import static java.lang.Math.*;

/** Reward clips in world coordinates. Their appearance, collection and fade run at 35 Hz. */
final class Rewards {
    private static final int[] FRAMES={1,10,16,22,28,34,40,46,52,58,64,73,78,86,92,98,104,110,116,122,127,132};
    private static final int[] VALUES={0,5,10,15,20,25,30,35,40,45,50,5,10,100,150,200,250,300,500,750,1000,1500};
    // Left, right, top and bottom relative to each reward's pivot.
    private static final float[] BOUNDS={
        -22,23,-48,7, -8,8,-19,3, -9,10,-11,3, -17,17,-14,3, -14,17,-19,3,
        -19,22,-27,5, -16,21,-24,3, -16,23,-27,3, -25,23,-25,3, -36,28,-28,4,
        -34,34,-21,5, -8,11,-21,3, -16,19,-26,5, -16,16,-8.8f,3.2f, -11,9,-37,4,
        -16,17,-11,4, -9,8,-16,4, -23,28,-16,2, -12,12,-14,4, -23,27,-18,3,
        -25,25,-39,4, -10,11,-17,4
    };
    private static final int PRIZE=13, READY=13;
    private final Battle battle;
    final Random random=new Random();
    private final ArrayList<Item> items=new ArrayList<>();
    private int scores;

    private static class Item {
        int kind,age,animation;
        float x,y,vy;
        boolean submerged,full;
    }
    Rewards(Battle battle){this.battle=battle;}
    void clear(){items.clear();scores=0;}

    private int choose(Battle.Actor a){
        switch(a.drop){
            case "none":return -1;
            case "weapon":return 0;
            case "food":return 1+random.nextInt(6);
            case "food3":return 1+random.nextInt(3);
            case "foodA":return 11;
            case "foodB":return 12;
        }
        if(a.limit!=Integer.MIN_VALUE||a.boss)return -1;
        switch(a.id){
            case 1809:case 3386:case 3388:case 5664:case 5720:case 5806:
            case 6122:case 6474:case 6510:return -1;
        }
        int d=battle.game.difficulty;
        if(random.nextInt(60-15*d)==0)return random.nextBoolean()?1+d+random.nextInt(4+2*d):0;
        int kind=PRIZE+random.nextInt(5+2*d);
        boolean definite=a.block&&a.id!=1806&&a.id!=3372;
        return definite||random.nextInt(2+d)>0?kind:-1;
    }

    void drop(Battle.Actor a){
        int kind=choose(a);
        if(kind<0)return;
        Item item=new Item();
        item.x=round(a.x);item.y=round(a.y);item.kind=kind;
        item.submerged=a.submerged||a.id==4804||battle.levels.material(battle.mission,battle.map,item.x,item.y)==-1;
        items.add(item);
    }

    private void collect(Item item){
        int offset=item.kind*4;
        float x=battle.x-item.x,y=battle.y-item.y;
        if(x<BOUNDS[offset]-12||x>BOUNDS[offset+1]+12||y<BOUNDS[offset+2]||y>BOUNDS[offset+3]+battle.bodyHeight()){
            item.full=false;
            return;
        }
        if(item.kind==0){
            if(!battle.refill()){
                if(!item.full)battle.audio.play(91);
                item.full=true;
                return;
            }
            battle.audio.play(53);
        }else if(item.kind<PRIZE){
            battle.heal(VALUES[item.kind]);
            battle.audio.play(80);
        }else{
            battle.score+=VALUES[item.kind];
            item.y-=18*scores++;
            battle.audio.play(81);
        }
        item.full=false;
        item.animation=1;
    }
    void carry(float dx){
        for(int i=0;i<items.size();i++)items.get(i).x+=dx;
    }
    void step(){
        for(int i=items.size()-1;i>=0;i--){
            Item item=items.get(i);
            boolean points=item.kind>=PRIZE;
            if(item.animation>0){
                if(++item.animation>=(points?66:7)){
                    if(points)scores--;
                    items.remove(i);
                }
                continue;
            }
            if(++item.age>READY+(points?200:250)+36){items.remove(i);continue;}
            float floor=battle.floor(item.x,item.y-10);
            item.vy=min(item.submerged?3:15,item.vy+.85f);
            if(floor<=item.y+max(10,item.vy)){item.y=floor;item.vy=0;}
            else item.y+=item.vy;
            if(item.age>READY&&battle.death==0)collect(item);
        }
    }
    void draw(){
        for(int i=0;i<items.size();i++){
            Item item=items.get(i);
            float x=item.x-battle.camX,y=item.y-battle.camY;
            if(x< -battle.art.side-90||x>680+battle.art.side||y< -50||y>520)continue;
            boolean points=item.kind>=PRIZE;
            int frame=item.animation>0?(points?27:16+item.animation):min(13,item.age+1);
            int fade=item.age-READY-(points?200:250)-1;
            float alpha=item.animation==0&&fade>0&&fade%2==0?.4f:1;
            int clock=item.animation>0?item.animation-1:item.age;
            battle.art.reward(frame,clock,x,y,FRAMES[item.kind],VALUES[item.kind],item.submerged,alpha);
            if(item.full)battle.art.draw(1194,36,0,x,y);
        }
    }
}
