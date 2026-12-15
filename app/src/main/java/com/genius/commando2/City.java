package com.genius.commando2;

import java.util.ArrayList;
import static java.lang.Math.*;
import com.genius.commando2.Battle.Actor;

/** Mission 2 scenery and movement events. */
final class City {
    final Battle b;
    private final boolean[] seen=new boolean[57];
    private final ArrayList<Wave> waves=new ArrayList<>();
    private final ArrayList<House> houses=new ArrayList<>();
    boolean rockReady;
    private Actor horse,barrel,sniper;
    private boolean riding,finished,jeepsDone,exitOpen;
    private float speed;
    private double drift;
    private boolean boarded,following;
    private int barrelTime=-1;

    City(Battle battle){
        b=battle;
        for(Actor a:b.actors)if(a.source==null){
            if(a.id==4335)building(a,13,null);
            if(a.id==4266||a.id==4273)car(a);
        }
        activate();
    }

    private Actor add(int id,float x,float y,int face,String action){
        b.spawn(id,x,y,face,action,"");
        return b.actors.get(b.actors.size()-1);
    }

    private Actor spawn(Levels.Spawn p,float x,float y){
        Actor a=add(p.id,x,y,p.dir,p.label);
        a.drop=p.drop;a.source=p;
        return a;
    }

    // The exported placement table includes the bodies of the callbacks.
    // Detach these records on activation, retaining the original event order.
    private void activate(){
        for(int k=0;k<b.map.tiles.size();k++){
            Levels.Tile t=b.map.tiles.get(k);
            int f=t.frame;
            if(!t.active||seen[f])continue;
            seen[f]=true;
            Wave wave=null;
            if(f==17||f==19||f==36||f==40||f==49){
                wave=new Wave(t);waves.add(wave);
            }
            House house=null;
            int horseman=0;
            for(int i=0;i<b.actors.size();){
                Actor a=b.actors.get(i);
                Levels.Spawn p=a.source;
                if(p==null||!t.actors.contains(p)){i++;continue;}
                if(wave!=null&&(f!=36||a.id==4252)){
                    wave.pattern.add(p);
                    b.actors.remove(i);continue;
                }
                if(a.id==4335)house=building(a,style(f,p.x-t.x),t);
                if(house!=null){
                    if((a.id==2741||a.id==1827)&&p.y-t.y<220){
                        house.inside.add(p);b.actors.remove(i);continue;
                    }
                    if(a.id==4339||a.id==4346)house.windows.add(a);
                }
                if(a.id==4266||a.id==4273)car(a);
                if(f==4&&a.id==3792)a.limit=1160;
                if(f==6&&a.id==3792)a.limit=2355;
                if(f==7&&a.id==4266)a.limit=2945;
                if(f==8&&a.id==4232)a.limit=3535;
                if(f==47){
                    if(a.id==3463||a.id==1887)a.limit=570;
                    if(a.id==3463){
                        horseman++;
                        a.drop=horseman==1?"weapon":horseman==3?"food":"";
                    }
                    if(a.id==3794){horse=a;a.enemy=false;a.block=false;}
                }
                if(f==55&&(a.id==4232||a.id==3463))a.limit=5310;
                i++;
            }
            if(f==2){add(4210,t.x+145,305,-1,"stand");add(4144,t.x+205,305,1,"stand");}
            if(f==6){add(4106,t.x+115,307,-1,"stand");add(4030,t.x+160,307,1,"stand");}
            if(wave!=null)wave.advance();
        }
    }

    private final class Wave {
        final Levels.Tile tile;
        final ArrayList<Levels.Spawn> pattern=new ArrayList<>();
        final ArrayList<Actor> guards=new ArrayList<>();
        int phase;
        boolean done;
        Wave(Levels.Tile tile){this.tile=tile;}

        void release(int first,int end,int lock){
            for(int i=first;i<end;i++){
                Levels.Spawn p=pattern.get(i);
                float x=p.x,y=p.y;
                if(tile.frame==49)x+=b.camX-tile.x;
                if(p.yRange!=0)y+=150*Levels.Spawn.draw(b.random,p.yRange);
                Actor a=spawn(p,x,y);
                if(a.id==4581)a.opponent=new Opponents(b,a);
                if(a.id==4252){a.width=15;a.height=30;a.enemy=true;}
                if(lock!=Integer.MIN_VALUE){
                    if(tile.frame!=49)a.limit=lock;
                    guards.add(a);
                }
            }
        }

        void advance(){
            if(done||tile.frame==49&&(!riding||b.camX<=tile.x-640))return;
            for(int i=0;i<guards.size();i++){
                Actor a=guards.get(i);
                if(a.dead==0&&b.actors.contains(a))return;
            }
            guards.clear();
            int n=phase++;
            switch(tile.frame){
                case 17:case 19:
                    int gate=tile.frame==17?-570:-1770;
                    if(n==5){release(10,25,Integer.MIN_VALUE);done=true;return;}
                    if(n!=1)release(0,5,n==3?Integer.MIN_VALUE:gate);
                    if(n==1||n>=3)release(5,10,n==4?Integer.MIN_VALUE:gate);
                    break;
                case 36:
                    if(n==3)done=true;
                    else release(n*5,n==2?18:n*5+5,2355);
                    break;
                case 40:
                    if(n==3){done=true;barrelTime=0;}
                    else release(n*4,n*4+4,4715);
                    break;
                case 49:
                    if(n==6){done=jeepsDone=true;return;}
                    int first=n<4?n:4+(n-4)*2;
                    release(first,first+(n<4?1:2),0);
                    break;
            }
        }
    }

    private static void car(Actor a){
        a.width=a.id==4266?73:74;
        a.height=a.id==4266?54:46;
        a.enemy=false;
    }

    private void arrival(Actor a){
        if(a.stance.equals("come")){
            if(a.time==1)b.audio.play(82);
            if(a.time==36)b.audio.play(83);
            a.x-=a.face*(13-.25f*(a.time-1));
            if(a.time>=52){a.frame=8;a.stance="open";a.time=0;}
        }else if(a.stance.equals("open")){
            if(a.time==3){
                b.audio.play(69);
                Actor passenger=add(3093,a.x,a.y,1,"");
                Levels.Spawn p=passenger.source=new Levels.Spawn();
                p.id=3093;p.come=2;p.dir=1;p.x=(int)a.x;p.y=(int)a.y;
                p.label=p.drop="";
            }
            if(a.time>=9){a.frame=1;a.stance="stand";a.time=0;}
        }
    }

    private static final int[] HEALTH={0,20,10,10,10,10,5,30,15,5,30,25,20,30,30,30};
    private static final int[] WIDTH={0,91,36,60,30,31,17,130,25,15,60,62,58,85,85,85};
    private static final int[] HEIGHT={0,50,102,55,95,98,28,20,105,32,244,15,3,1,34,51};
    private int style(int f,int x){
        if(f<=4)return x==59?14:x==272?15:x==460?13:9;
        if(f==6)return x==135?12:x==140?7:15;
        if(f==7)return 8;
        if(f==27)return 11;
        switch(x){
            case 319:case 435:case 352:case 404:return 6;
            case 570:case 390:return 4;
            case 496:return 5;
            case 325:return 1;
            case 77:return 10;
            case 248:case 510:return 3;
            default:return 2;
        }
    }
    private House building(Actor a,int frame,Levels.Tile t){
        a.frame=frame;
        a.hp=a.max=(t==null?40:HEALTH[frame])*(1+b.game.difficulty);
        a.width=WIDTH[frame];a.height=HEIGHT[frame];
        if(frame<13)return null;
        House h=new House(a,t);houses.add(h);
        // The three facades use an upper-left registration point. Draw their
        // original part separately, leaving a bottom-centered collision body.
        a.x+=85;a.y+=frame==13?115:155;
        a.height=frame==13?114:frame==14?121:104;
        return h;
    }
    private final class House {
        final Actor wall;
        final float x,y;
        final Levels.Tile tile;
        final ArrayList<Levels.Spawn> inside=new ArrayList<>();
        final ArrayList<Actor> windows=new ArrayList<>();
        boolean opened;
        House(Actor a,Levels.Tile t){wall=a;tile=t;x=a.x;y=a.y;}
        void open(){
            opened=true;
            for(Actor a:windows)if(a.dead==0)a.dead=29;
            if(tile==null){
                for(int i=0;i<3;i++){
                    Actor a=add(2741,i==0?527:i==1?578:579,i==0?191:i==1?192:306,i==0?-1:1,"stand");
                    Levels.Spawn p=a.source=new Levels.Spawn();
                    p.id=2741;p.dir=a.face;p.x=(int)a.x;p.y=(int)a.y;
                    p.inAir=i<2;p.moves=i<2?0:-2;p.attacks=99;p.label="stand";p.drop="";
                }
                add(1827,537,306,1,"");
            }else for(Levels.Spawn p:inside)spawn(p,x+p.x-tile.x,y+p.y-tile.y);
        }
    }

    void killed(Actor a){
        if(a.id==4266||a.id==4273){
            a.frame=a.id==4266?15:11;
            b.audio.play(56);b.effect(973,0,a.x,a.y-25,10);
        }
        if(a.id==4335){
            int f=a.source==null?13:1;
            for(Levels.Tile t:b.map.tiles)if(t.actors.contains(a.source))f=style(t.frame,a.source.x-t.x);
            a.frame=f+17;
            if(f==11)exitOpen=true;
        }
        if(a.id==4273||a.id==4335){
            for(Actor npc:b.actors)if(civilian(npc.id)&&abs(npc.x-a.x)<210&&npc.stance.equals("stand")){
                npc.stance="scare";npc.time=0;npc.frame=b.art.label(npc.id,"scare");
            }
        }
    }

    private static boolean civilian(int id){return id==4144||id==4210||id==4106||id==4030;}

    boolean tick(Actor a){
        if(a.id==4266){arrival(a);return true;}
        if(civilian(a.id)){
            int duration=a.id==4144?25:a.id==4210?26:a.id==4106?41:21;
            if(a.stance.equals("scare")&&a.time>=duration){
                a.time=0;a.stance="run";a.frame=b.art.label(a.id,"run");
            }
            if(a.stance.equals("run")){
                a.x-=7*a.face;
                if(a.x<b.camX-50||a.x>b.camX+650)a.dead=29;
            }
            return true;
        }
        if(a==barrel){floatStep();return true;}
        if(a==horse||a.id==4273||a.id==4335)return true;
        if(a.id==4581||a.id==4252||a.id==3463){
            if(a.stun>0)a.stun--;else Opponents.tick(b,a);
            return true;
        }
        if(a.limit==4715&&a.y<700){
            float floor=b.levels.floor(2,b.map,a.x,a.y);
            if(floor>a.y){a.y=min(floor,a.y+min(15,a.time));return true;}
        }
        if(a.limit!=Integer.MIN_VALUE&&a.enemy&&a.id!=1887){
            float dx=a.x-b.camX-295;
            if(abs(dx)>460){
                a.x-=signum(dx)*4;return true;
            }
        }
        return false;
    }

    void step(){
        activate();
        for(int i=0;i<houses.size();i++){
            House h=houses.get(i);
            if(!h.opened&&h.wall.dead!=0)h.open();
        }
        for(int i=0;i<waves.size();i++)waves.get(i).advance();
        if(b.section==5){b.x=max(30,b.x);b.y=max(1,b.y);}
        if(barrelTime>=0)river();
        if(horse!=null)ride();
        if(b.section==7)b.x=min(6950,b.x);
    }

    private void river(){
        if(barrelTime==0&&b.camX<=5000)return;
        Wave w=waves.get(waves.size()-1);
        if(barrelTime<41&&++barrelTime==41)
            sniper=spawn(w.pattern.get(12),5660,712);
        if(sniper!=null&&sniper.dead!=0){
            sniper=null;
            barrel=spawn(w.pattern.get(13),5660,750);
            barrel.enemy=false;
        }
        if(barrel==null)return;
        if(!boarded&&onBarrel())boarded=following=true;
        // A landing on the far bank must also release the camera if the last
        // splash died out just short of the float's travel limit.
        if(following&&b.grounded&&b.x>barrel.x+30)following=false;
    }

    boolean followingBarrel(){return following;}
    float focus(){return following?barrel.x:b.x;}

    private boolean onBarrel(){
        return b.grounded&&abs(b.x-barrel.x)<30&&abs(b.y-712)<1;
    }

    // Splash 985 spans (-28,-31) to (35,8) around the impact. The float's
    // contact rectangle spans (-30,-38) to (30,7) around its waterline.
    void splash(float x,float y){
        if(barrel==null||x<barrel.x-65||x>barrel.x+58||y<704||y>788)return;
        drift=3*signum(barrel.x-x);
    }

    private void floatStep(){
        if(drift==0)return;
        double screen=barrel.x-b.camX+drift;
        if(screen<=30||screen>=560){drift=0;return;}
        double next=round(barrel.x*20)/20.0+drift;
        if(next>5500&&next<6300){
            boolean carry=onBarrel()&&b.x-b.camX+drift>10&&b.x-b.camX+drift<580;
            // Store each move at twip precision, including the asymmetric
            // rounding of a leftward impulse in positive world coordinates.
            barrel.x=(int)(next*20)/20f;
            if(carry)b.x=(int)((round(b.x*20)/20.0+drift)*20)/20f;
        }else if(next>=6300)following=false;
        drift*=.95;
        if(abs(drift)<.25)drift=0;
    }

    // Frame 51 requests frame 50 again while the jeep encounter is active.
    int scenery(int frame){
        if(riding&&!jeepsDone&&frame>=52)return 50+(frame&1);
        return frame;
    }

    private void ride(){
        if(finished){
            if(horse.frame==14){
                speed=max(0,speed-.5f);horse.x+=speed;
                if(horse.time>=24){horse.frame=1;horse.time=60;}
            }
            return;
        }
        if(!riding){
            b.x=min(horse.x,b.x);
            if(!b.grounded||abs(b.y-285)>1||abs(b.x-horse.x)>35)return;
            riding=true;b.audio.play(87);horse.frame=8;horse.time=0;
        }
        speed=min(18,speed+1);
        if(jeepsDone&&horse.x+speed>=5195){
            riding=false;finished=true;horse.frame=14;horse.time=0;b.audio.play(83);
            return;
        }
        // At the map trigger, rebase the two repeating 590-pixel panels together.
        int wrap=!jeepsDone&&horse.x+speed-295>3490?1180:0;
        float dx=speed-wrap;
        horse.x+=dx;
        b.x=max(horse.x-15,min(horse.x+15,b.x+dx));
        b.camX=horse.x-295;
        for(int i=0;i<b.actors.size();i++){
            Actor a=b.actors.get(i);
            if(a.id==4581)a.x+=dx;
        }
        // Sprite 4581 passes the vehicle's motion to its passenger and shots.
        for(int i=0;i<b.shots.size();i++)b.shots.get(i).x+=dx;
        for(int i=0;i<b.effects.size();i++){
            Battle.Effect e=b.effects.get(i);
            e.x+=e.id==1228?dx:-wrap;
        }
    }

    float floor(float x,float y){
        if(horse!=null&&abs(x-horse.x)<=35&&y<=285)return 285;
        if(barrel!=null&&abs(x-barrel.x)<30&&y<=712)return 712;
        return 9999;
    }

    void draw(){
        for(int i=0;i<houses.size();i++){
            House h=houses.get(i);
            if(abs(h.x-b.camX-295)<720)
                b.art.draw(4335,h.wall.frame,h.wall.time,h.x-b.camX,h.y-b.camY);
        }
        if(b.section==2){
            b.art.draw(4338,1,b.time,494-b.camX,-b.camY);
            b.art.draw(4363,1,b.time,3169-b.camX,68-b.camY);
        }
        if(b.section==4)for(int i=1;i<=4;i++){
            float x=i*590+113-b.camX;
            if(abs(x-295)<600)b.art.draw(4363,1,b.time,x,65-b.camY);
        }
        if(exitOpen)b.art.draw(1899,1,b.time,530-b.camX,270-b.camY,1,1,90);
        if(barrel!=null&&!boarded&&barrel.time<60)
            b.art.draw(1899,1+barrel.time,barrel.time,barrel.x-1-b.camX,661-b.camY,1,1,90);
        if(barrelTime>0&&barrel==null)b.art.draw(3626,barrelTime,b.time,5660-b.camX,750-b.camY);
    }
}
