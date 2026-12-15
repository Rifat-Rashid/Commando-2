package com.genius.commando2;

import java.util.ArrayList;
import java.util.Random;

/** Non-combat actors activated with the scenery in the valley, cave and rivers. */
final class Wildlife {
    static final int FISH=1896, PANDA=2202, TURTLE=2246, BIRD=2271, CRANE=2296, BAT=3286;
    static final class Animal {
        final int id,home;
        float x,y,speed,vy;
        int face,age;
        boolean startled;
        Animal(int id,int x,int y,int face){
            this.id=id;this.x=home=x;this.y=y;this.face=face;
        }
        void react(boolean value){startled=value;age=0;}
        boolean atEdge(int range){return (home-x)*face>=range;}
        int frame(){
            if(id==FISH)return 0;
            if(!startled)return 1;
            return id==PANDA?10:9;
        }
    }
    final ArrayList<Animal> animals=new ArrayList<>();
    private final Random random=new Random();
    boolean behind;
    private int sounds;

    void reset(){
        animals.clear();behind=false;sounds=0;
    }
    private int face(){return random.nextBoolean()?1:-1;}
    private void add(int id,int x,int y,int dir){
        Animal a=new Animal(id,x,y,dir);
        animals.add(a);
        switch(id){
            case CRANE:
                a.speed=4+random.nextInt(3);a.vy=-9-random.nextInt(5);
                a.age=Math.max(0,random.nextInt(213)-1);break;
            case BIRD:a.speed=random.nextFloat();a.vy=-3-random.nextInt(3);break;
            case TURTLE:a.speed=random.nextFloat();break;
            case BAT:
                a.speed=7+random.nextInt(5);a.vy=1+random.nextFloat();
                a.age=Math.max(0,random.nextInt(136)-1);break;
            case FISH:a.speed=random.nextInt(2)+2*random.nextFloat();break;
        }
    }
    private void fish(int x,int y,int height){
        int dir=face();
        for(int i=0;i<15;i++)add(FISH,x+random.nextInt(100),y+random.nextInt(height),dir);
    }
    void activate(int mission,Levels.Tile tile){
        int f=tile.frame,x=tile.x,y=tile.y;
        if(mission==3&&f>=39&&f<=42)fish(x+250,y+(f==39?200:380),100);
        if(mission!=1)return;
        if(f==5){
            for(int i=0;i<8;i++)add(CRANE,x+200+random.nextInt(350),y+345+random.nextInt(55),face());
        }
        if(f==7||f==9)fish(x+150,y+450,80);
        if(f==7||f==8){
            int dir=face();
            for(int i=0;i<8;i++)add(BIRD,x+(f==7?450:550)+random.nextInt(150),y+300+random.nextInt(30),dir);
            if(f==7)behind=true;
            else{
                add(TURTLE,x+100,y+520,face());
                add(TURTLE,x+490,y+520,face());
            }
        }
        if(f==10)behind=false;
        if(f>=16&&f<=19){
            for(int i=1;i<=10;i++)add(BAT,x+200+random.nextInt(100)+(5+random.nextInt(10))*i,y+75+random.nextInt(5),face());
        }
        if(f==41)add(PANDA,x+465,y+555,1);
    }
    // Overlapping explosions keep their independent five-tick delays.
    void explosion(){sounds|=31<<5;}
    void enemyBlast(){sounds|=1;}
    void step(Battle b,boolean shooting){
        boolean loud=shooting||(sounds&1)!=0;
        sounds>>>=1;
        for(int i=animals.size()-1;i>=0;i--){
            Animal a=animals.get(i);
            a.age++;
            if(a.id==PANDA){
                if(a.startled){if(a.age>=45)a.react(false);}
                else if(loud)a.react(true);
                continue;
            }
            if(a.id==FISH&&a.startled){
                if(a.atEdge(150))a.startled=false;
                else a.x-=3*a.speed*a.face;
                continue;
            }
            if(a.startled&&a.id!=TURTLE){
                a.x-=a.face*(a.id==BIRD?8+random.nextInt(5):a.speed);
                a.y+=a.vy;
                if(a.id==CRANE?a.y-b.camY< -50:a.x-b.camX< -50||a.x-b.camX>650)animals.remove(i);
                continue;
            }
            if(!a.startled&&(a.id==BIRD||a.id==TURTLE||a.id==FISH)){
                if(a.atEdge(a.id==BIRD?125:150))a.face=-a.face;
                else a.x-=a.face*a.speed;
            }
            float dx=a.x-b.x,dy=a.y-b.y,d2=dx*dx+dy*dy;
            switch(a.id){
                case TURTLE:
                    if(a.startled){
                        a.age=Math.min(21,a.age);
                        if(a.age==21&&d2>100*100)a.react(false);
                    }else if(d2<50*50)a.react(true);
                    break;
                case FISH:a.startled=loud&&d2<295*295;break;
                case BAT:if(loud&&a.x-b.camX<580)a.react(true);break;
                default:
                    int range=loud?295:a.id==CRANE?150:100;
                    if(d2<range*range)a.react(true);
            }
        }
    }
    void draw(Battle b){
        for(int i=0;i<animals.size();i++){
            Animal a=animals.get(i);
            float x=a.x-b.camX,y=a.y-b.camY;
            if(x< -90-b.art.side||x>680+b.art.side||y< -90||y>490)continue;
            b.art.draw(a.id,a.frame(),a.age,x,y,a.face,1,0,a.id==TURTLE);
        }
    }
}
