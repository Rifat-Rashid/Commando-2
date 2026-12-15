package com.genius.commando2;

import com.badlogic.gdx.math.MathUtils;
import static java.lang.Math.*;

/** Section-specific scripts and moving floors from stage4_bg, sprite 6785. */
final class Fortress {
    private final Battle b;
    private final int section;
    private final Levels.Tile[] tiles;
    private final boolean[] initialized = new boolean[147];
    private Battle.Actor vehicle,boss;
    private Robot robot;
    private boolean repeating,wrapped;
    private boolean forkShown,stairsOpen;
    private int bridge=1, door=1, launch=1, lift, beam;
    private boolean arrived, riding, landing, aboard, released;
    private int collapse,liftStart;
    private float dropSpeed;
    int cannon=1;
    private float speed, rocketSpeed, scroll;
    private double bob;
    private int bobDirection,skyOffset,drift;
    float liftX=761,liftY=322;
    private final int[] vines={1,1,1,1,1,1};
    private final int[] gas={-1,-1,-1};
    int next,launchFrame=1;

    Fortress(Battle battle) {
        b=battle;
        section=b.section;
        next=section+1;
        tiles=b.levels.tiles[4];
        if(section==11||section==13||section==14)b.map.maxX=210;
        if(section==4)next=6;
        initializeTiles();
    }

    void dispose(){ b.audio.stop(109);if(section==23)b.audio.stop(93); }

    private void initializeTiles() {
        for(int i=0;i<b.map.tiles.size();i++){
            Levels.Tile t=b.map.tiles.get(i);
            int frame=t.frame;
            if(!t.active||initialized[frame])continue;
            initialized[frame]=true;
            if(frame==43||frame==45||frame==47)gas[(frame-43)/2]=0;
            for(int j=0;j<b.actors.size();j++){
                Battle.Actor a=b.actors.get(j);
                if(a.source==null||!t.actors.contains(a.source))continue;
                if(frame==53||frame==58&&a.id==5567||frame==72&&a.id==5567&&a.source.moves==0||
                    frame==81&&a.id==5567||frame==86&&a.id==5567||frame==111&&a.id==2741){
                    a.strong=true;
                    a.max*=20;
                    a.hp=a.max;
                }
                // The bridge guard team holds the scroll until its last member falls.
                if(frame==30&&(a.id==3193||a.id==4232))a.limit=b.game.difficulty==0?1700:1230;
                if(a.id==6518||a.id==489)vehicle=a;
                if(a.id==6560||a.id==6568||a.id==6510||a.id==6534)a.block=true;
            }
        }
    }

    // Membership uses original tile placements so a moving guard still holds the same gate.
    private boolean live(int frame,int id) {
        if(!initialized[frame])return false;
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor a=b.actors.get(i);
            if(a.dead!=0||a.source==null||!tiles[frame].actors.contains(a.source))continue;
            if(id==0?a.enemy:a.id==id)return true;
        }
        return false;
    }

    // Only one side varies with screen height. The opposite side stays in
    // force until the last member of the team releases both restrictions.
    void restrictWalk(){
        if(stairsOpen)return;
        boolean upper=b.y-b.camY<=59;
        if(section==16)b.walkLeft=upper?315:Float.NEGATIVE_INFINITY;
        if(section==7||section==18)b.walkRight=upper?(section==7?185:283):Float.POSITIVE_INFINITY;
    }
    private boolean stairsLocked(boolean guarded){
        if(guarded){b.camY=0;b.y=max(0,b.y);return true;}
        if(!stairsOpen){stairsOpen=true;b.clearWalkBounds();}
        return false;
    }
    private void limit(float left,float right){b.x=MathUtils.clamp(b.x,left,right);}
    private void hold(float x){b.camX=min(b.camX,x);b.x=min(b.x,x+575);}
    private boolean exit(int frame,String name,int target){
        Levels.Tile tile=tiles[frame];
        Art.Part marker=b.art.part(Levels.BG[4],frame,name);
        int left=round((tile.x-b.camX+marker.m.m02)*20);
        int top=round((tile.y-b.camY+marker.m.m12)*20);
        if(!Landing.rectangle(marker,left,top,round((b.x-b.camX)*20),round((b.y-b.camY)*20),false))return false;
        next=target;
        return true;
    }

    boolean step(){
        initializeTiles();
        switch(section){
        case 1:return exit(18,"changer",2);
        case 3:return bridge();
        case 4:
            if(live(41,6415)){hold(2650);return false;}
            return exit(41,"changer",6);
        case 6:
            truck();
            if(!initialized[52]||live(52,4339)||live(52,4508))return false;
            if(door==1){b.audio.play(108);b.guide(2,304,213);}
            door=min(14,door+1);
            break;
        case 7:
            if(stairsLocked(live(53,0)))return false;
            return exit(54,"changer",8);
        case 8:
            helicopter();
            return exit(64,"changer",9);
        case 10:
            if(live(72,5567)){
                for(int i=0;i<b.actors.size();i++){
                    Battle.Actor a=b.actors.get(i);
                    if(a.dead==0&&a.strong&&a.id==5567){
                        hold(1100);return false;
                    }
                }
            }
            return exit(72,"changer1",11)||exit(72,"changer2",13);
        case 11:
            if(live(76,3193)){hold(0);return false;}
            break;
        case 12:return exit(81,"changer1",17)||exit(81,"changer2",15);
        case 13:
            if(live(86,5567)||live(86,6435))return false;
            b.walkRight=Float.POSITIVE_INFINITY;
            break;
        case 14:return exit(91,"changer1",17)||exit(91,"changer2",15);
        case 16:
            if(stairsLocked(live(101,2869)||live(101,3193)))return false;
            return exit(103,"changer",17);
        case 18:
            if(stairsLocked(live(111,2741)))return false;
            return exit(113,"changer",19);
        case 20:return exit(123,"changer",21);
        case 22:
            if(live(131,3093)||live(131,4508)){hold(0);return false;}
            break;
        case 23:
            if(live(140,6474))return false;
            break;
        case 24:ascent();return false;
        }
        Levels.Section map=b.map;
        return b.camX>=map.maxX&&map.atExit(b.x-b.camX,b.y-b.camY);
    }

    // Shape 6477 inside the bridge. The g instance scales y by 65486/65536.
    private static final short[] DECK={0,0,2146,595,5000,586,8270,639,9980,48};
    private static final short[] UNDERSIDE={0,886,5066,1756,9980,886};
    private static float spanEdge(short[] path,int u){
        double h=curve(path,u);
        // At the shared apex vertex the first covered twip is just below the path.
        int local=path==DECK&&u==DECK[4]?DECK[5]+1:(int)ceil(h);
        // The inverse transform rounds the translated origin to whole twips.
        return round((local+round(6680*65536.0/65486))*65486.0/65536)/20f;
    }
    float landingSurface(float x,float probe){
        if(section==24&&boss!=null&&boss.id==6763&&crownHit(boss,x,probe))return crown(x);
        if(section!=3)return 9999;
        int u=round((x-2385)*20);
        if(bridge>=40||u<=0||u>9980)return 9999;
        float top=spanEdge(DECK,u);
        return probe>=top&&probe<spanEdge(UNDERSIDE,u)?top:9999;
    }

    // Samples in local stage pixels from the upper fill edges of the vines.
    private static final float[][] CURVES={
        {15.9f,30.1f,41.9f,51.9f,60.1f,66.9f,72.4f,76.6f,79.4f,80.8f,80.7f,79.3f,76.9f,73.5f,69,63.1f,55.7f,46.9f,35.3f,20.7f,3},
        {89.6f,105.3f,119,130.9f,140.8f,148.9f,155,159.3f,161.9f,162.9f,162.4f,160.3f,156.4f,150.5f,141.6f,129.5f,113.2f,92.5f,68.2f,42.1f,11.2f,0}
    };
    private static final int[] VINE_Y={840,966,1222,1246,1602,1619};
    private float surface(int shape,float x,float y){
        float u=(x-(shape==1?2394:2384))/25;
        if(u<0||u>=(shape==2?20.32f:19.96f))return 9999;
        int i=(int)u;
        return y+MathUtils.lerp(CURVES[shape-1][i],CURVES[shape-1][i+1],u-i);
    }

    float floor(float x,float y){
        float top=9999;
        switch(section){
        case 3:
            int u=round((x-2385)*20);
            if(bridge<40&&u>0&&u<=9980)top=spanEdge(DECK,u);
            if(top<y)top=9999;
            for(int i=0;i<6;i++)if(vines[i]==1){
                float h=surface(1+i%2,x,VINE_Y[i]);
                if(h>=y)top=min(top,h);
            }
            break;
        case 6:
            if(vehicle!=null&&!released&&abs(x-vehicle.x)<=195)
                top=vehicle.y-(x-vehicle.x<88?38.1f:108);
            break;
        case 8:
            if(vehicle!=null&&abs(x-vehicle.x)<=40)top=vehicle.y-49;
            break;
        case 11:case 13:case 14:
            if(x>=590&&x<800)top=b.levels.ground.floor(4,b.map.tiles.get(0).frame,x,y);
            break;
        case 24:
            if(lift>=19&&collapse<118&&!aboard&&abs(x-liftX)<=50)top=liftY+25;
            if(boss!=null&&boss.id==6763){
                float h=crown(x);
                if(h>=y)top=min(top,h);
            }
            break;
        }
        return top>=y?top:9999;
    }

    private boolean bridge(){
        if(b.camX<2360)return false;
        if(bridge==1){
            b.walkLeft=2410;b.walkRight=2870;
            for(int i=0;i<b.actors.size();i++){
                Battle.Actor a=b.actors.get(i);
                if(a.dead!=0||a.source==null||!tiles[31].actors.contains(a.source))continue;
                // Parachutes start above the normal actor activation window.
                if(a.id==5567&&a.y<b.camY-180)a.y+=2;
            }
            if(live(31,0))return false;
        }
        if(bridge<79){
            bridge++;
            if(bridge==34)b.audio.play(51);
            if(bridge==40)b.audio.play(100);
        }
        for(int i=0;i<6;i++){
            if(vines[i]==1&&b.grounded&&abs(b.y-surface(1+i%2,b.x,VINE_Y[i]))<1){
                b.audio.play(94);vines[i]++;
            }else if(vines[i]>1&&vines[i]<13)vines[i]++;
        }
        if(!initialized[35]||live(35,0))return false;
        b.clearWalkBounds();
        if(!forkShown){forkShown=true;b.guide(0,544,200);}
        return exit(35,"changer1",4)||exit(35,"changer2",5);
    }

    private void helicopter(){
        if(vehicle==null)return;
        if(!riding){
            if(!b.grounded||abs(b.y-vehicle.y+49)>1||abs(b.x-vehicle.x)>40)return;
            b.walkLeft=vehicle.x-35;b.walkRight=vehicle.x+35;
            b.audio.loop(109);riding=true;
        }
        vehicle.y-=3;b.y-=3;
    }

    boolean roadOpen(){
        return robot!=null&&robot.dead!=0&&!repeating;
    }
    int roadFrame(int frame){
        if(frame==48&&wrapped)return 50;
        if(frame>=51&&!roadOpen())return frame-2;
        return frame;
    }
    private void truck(){
        if(vehicle==null)return;
        if(!riding){
            hold(0);
            if(!b.grounded||abs(b.y-floor(b.x,b.y-1))>1)return;
            riding=true;b.audio.play(82);
            b.spawn(6122,vehicle.x-225,vehicle.y-400,1,"move","none");
            robot=(Robot)b.actors.get(b.actors.size()-1);
            return;
        }
        speed=min(10,speed+1);
        vehicle.time++;
        if(!released&&vehicle.x+speed>=2730){
            released=true;vehicle.width=0;b.audio.play(83);
            return;
        }
        vehicle.x+=speed;
        if(released){
            if(vehicle.x-b.camX>800){
                b.audio.play(56);b.shakeTicks=8;b.actors.remove(vehicle);vehicle=null;
            }
            return;
        }
        b.x+=speed;limit(vehicle.x-185,vehicle.x+185);
        b.camX=vehicle.x-370;
        if(robot.carried)robot.x+=speed;
        if(b.camX>1130&&robot.dead==0)repeating=true;
        // Reuse the two road panels until the guard falls. Shift the whole
        // scene together so the next pair has the same screen coordinates.
        int shift=0;
        if(repeating&&b.camX>=1770){
            repeating=false;wrapped=true;
            shift=-1180;b.x+=shift;b.camX+=shift;
            b.rewards.carry(shift);
        }
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor a=b.actors.get(i);
            a.x+=shift;
            if(a instanceof Incoming)a.x+=speed;
        }
        for(int i=0;i<b.shots.size();i++)b.shots.get(i).x+=shift+speed;
        if(shift!=0)for(int i=0;i<b.effects.size();i++)b.effects.get(i).x+=shift;
    }


    // Shape 6676. Each contour starts with a vertex followed by six
    // quadratic control/end pairs in twips. The two sides close with lines.
    private static final short[] TOP={0,1358,235,1073,486,806,805,464,1213,226,1618,-8,2095,0,
            2589,9,3005,278,3383,520,3711,816,4044,1117,4353,1435};
    private static final short[] BASE={8,3061,239,2781,486,2518,805,2176,1213,1938,1618,1704,2095,1713,
            2589,1721,3005,1990,3383,2232,3711,2529,4044,2829,4353,3148};
    private static int edge(short[] path,int x){
        if(x>=4353)return path[25]+(int)ceil((x-4353)*(path==TOP?213:212)/207.0);
        if(path==BASE&&x<=8)return 1358+(int)ceil(1703*x/8.0);
        double height=curve(path,x);
        // At exact vertices, fill includes the right edge and excludes the left.
        return x>=2095?(int)Math.floor(height)+1:(int)ceil(height);
    }
    private static double curve(short[] path,int x){
        int i=0;
        while(x>path[i+4])i+=4;
        // Invert the monotone x component without subtracting near-equal roots.
        int dx=x-path[i],u=path[i+2]-path[i],v=path[i+4]-path[i]-2*u;
        double t=dx/(u+sqrt(u*u+v*dx));
        int y=path[i+1],dy=path[i+3]-y;
        return y+t*(2*dy+t*(path[i+5]-y-2*dy));
    }
    static boolean crownHit(Battle.Actor boss,float px,float py){
        int x=round((px-boss.x+100)*20),y=round((py-boss.y+83)*20);
        return x>0&&x<=4560&&y>=0&&y<3360&&y>=edge(TOP,x)&&y<edge(BASE,x);
    }
    private float crown(float x){return crown(boss,x);}
    static float crown(Battle.Actor boss,float x){
        int u=round((x-boss.x+100)*20);
        return u>0&&u<=4560?boss.y-83+edge(TOP,u)/20f:9999;
    }

    void beforeInput(){
        if(section==24&&riding)advanceLift(landing);
        if(section==5&&b.time>1)advanceClouds();
    }

    // Foreground clips start moving on the tick after panel attachment.
    private void advanceClouds(){
        for(int i=gas.length-1;i>=0;i--){
            if(gas[i]<0||++gas[i]%55!=0)continue;
            float x=tiles[43+2*i].x+325-gas[i];
            int radius=i==1?340:318;
            // Shapes 6541 and 6543 use inclusive clip bounds against player.g.
            if(abs(b.x-x)<=radius+12&&b.y>=(i==1?105:125)
                    &&b.y-b.bodyHeight()<=(i==1?389:384)&&b.enemyHit(3,Battle.Hit.CUT))
                b.audio.play(110);
            if(x+radius<b.camX)gas[i]=-1;
        }
    }

    void drawClouds(){
        for(int i=0;i<gas.length;i++)if(gas[i]>=0)
            show(6544,i==1?2:1,tiles[43+2*i].x+325-gas[i],i==1?105:125);
    }

    private static float shifted(float value,double delta){
        return (int)((round(value*20)/20.0+delta)*20)/20f;
    }

    // The lift's frame event runs before gameControl, using the previous speed.
    // On transfer the original limits stay fixed until the last approach step.
    void advanceLift(boolean transfer){
        if(!transfer){
            double dx=round(b.vx*100)/100.0;
            if(liftX+dx>650&&liftX+dx<885)liftX=shifted(liftX,dx/2);
            b.walkLeft=liftX-45;b.walkRight=liftX+45;
            speed=max(-10,speed-1);
        }else if(!released){
            double dx=(360-round((liftX-b.camX)*20)/20.0)/20;
            double dy=(150-round((liftY-b.camY)*20)/20.0)/20;
            liftX=shifted(liftX,dx);liftY=shifted(liftY,dy);
            b.x=shifted(b.x,dx);b.y=shifted(b.y,dy);
            if(abs(dx)<5){released=true;b.clearWalkBounds();}
        }else if(aboard){
            liftY+=dropSpeed;
            dropSpeed+=.5f;
        }
        liftY+=speed;
        b.y+=speed;
    }

    private float skyMove(float y,double dy){
        int origin=round(y*20),step=(int)round(dy*20);
        // Repeated truncation can eventually carry the boss below the screen.
        // Once the error reaches half the 12.1 px stroke, use whole twip steps.
        if(drift>=121)return (origin+step)/20f;
        int offset=skyOffset*20;
        double world=(origin-offset)/20.0;
        int next=(int)((world+dy)*20)+offset;
        drift+=next-origin-step;
        return next/20f;
    }

    // Frame 142 launches the rocket. The first boss only exists once the player boards.
    private void ascent(){
        if(!riding){
            if(b.camX<=490)return;
            b.camX=590;
            if(launch<357){
                if(launch==1)b.audio.play(78);
                launch++;
                if(launch==150)b.audio.play(72);
                if(launch==192)b.audio.play(74);
                if(launch==280)b.audio.loop(109);
                if(launch==357){b.audio.stop(109);lift=1;liftStart=b.time;}
                return;
            }
            if(lift<19){
                lift++;
                if(lift>1&&lift%4==1)b.audio.play(69);
                return;
            }
            if(!b.grounded||abs(b.y-liftY-25)>1||abs(b.x-liftX)>50)return;
            b.walkRight=Float.POSITIVE_INFINITY;
            riding=true;
            b.spawn(6580,1050,-400,1,"stand","");
        }
        scroll+=speed;
        for(int i=0;i<b.shots.size();i++)b.shots.get(i).y+=speed;
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor a=b.actors.get(i);
            if(a.airborneShot())a.y+=speed;
        }
        // The original repeats sky tile 145 during the ascent. Rebase by its exact height.
        if(scroll<=-1200){
            scroll+=400;skyOffset+=400;b.y+=400;liftY+=400;
            for(int i=0;i<b.actors.size();i++)if(b.actors.get(i).boss||b.actors.get(i).airborneShot())b.actors.get(i).y+=400;
            for(int i=0;i<b.shots.size();i++)b.shots.get(i).y+=400;
            for(int i=0;i<b.effects.size();i++)b.effects.get(i).y+=400;
        }
        b.camY=scroll;
        b.camX=590;
        if(collapse>0&&collapse<175){
            switch(++collapse){
                case 30:landing=true;b.audio.play(48);break;
                case 65:case 103:b.audio.play(48);break;
                case 118:case 131:case 141:b.audio.play(56);break;
                case 175:lift=0;break;
            }
        }
        for(int i=0;i<b.actors.size();i++){
            Battle.Actor a=b.actors.get(i);
            if(!a.boss||a.dead!=0)continue;
            if(a!=boss){
                boss=a;rocketSpeed=-6;arrived=false;beam=0;bob=.5;bobDirection=1;drift=0;
                a.width=100;a.height=a.id==6763?83:269;
                a.enemy=false;
            }
            if(a.stun>0)a.stun--;
            // The shake driver also finds its parent in the enemies layer.
            // Each move truncates separately in the original sky coordinates.
            if(bob*bobDirection>.5)bobDirection=-bobDirection;
            bob+=.05*bobDirection;
            a.y=skyMove(skyMove(a.y,bob),bob);
            // The child checks contact before its parent ascends. play() leaves
            // the empty first frame in place until the following tick.
            if(beam>0){
                if(++beam>53)beam=0;
                else{
                    if(beam==15&&a.id==6763){collapse=1;lift=b.art.label(6776,"die");b.audio.play(56);}
                    laser(a);
                }
            }
            boolean approach=!arrived;
            if(approach&&a.y-scroll>(a.id==6763?185:290)){
                a.enemy=true;arrived=true;a.flash=Battle.YELLOW;a.flashTick=b.time;
                if(a.id==6763){beam=1;b.shakeTicks=8;b.audio.play(79);}
            }
            if(!approach)rocketSpeed=max(-10,rocketSpeed-.5f);
            a.y=skyMove(a.y,rocketSpeed);
            if(arrived)attacks(a);
            if(released&&b.grounded&&abs(b.y-crown(b.x))<1)aboard=true;
            return;
        }
    }

    int beamFrame(Battle.Actor actor){return actor==boss?beam:0;}
    private boolean roll(int interval){
        return b.random.nextInt(max(1,interval))==0;
    }

    // The script calls hitTest(targeter.g) on sprite 6623. These are its frame bounds.
    private static final int[][] BEAM={
        {-35,5,-26,25},{-47,5,-26,24},{-50,5,-27,26},{-100,5,-29,29},
        {-168,5,-32,32},{-564,5,-42,40},{-562,11,-41,38},{-561,13,-34,34},
        {-561,15,-34,34},{-561,1,-23,22},{-561,1,-12,11},{-561,1,-7,6},{-561,1,-2,3}
    };
    private void laser(Battle.Actor a){
        int n=beam/2;
        int[] bounds=BEAM[n<=6?n-1:n<22?6+(n-7)%3:n<=23?9:n-14];
        float x=round((b.x-a.x)*20)/20f+(a.id==6629?134:53);
        float y=round((b.y-a.y)*20)/20f+(a.id==6629?147:-57);
        if(x+12>=bounds[0]&&x-12<=bounds[1]&&y>=bounds[2]&&y-b.bodyHeight()<=bounds[3]
                &&b.enemyHit(a.id==6629?15:12)){
            b.contactEffect(true,b.y-30);
            b.shakeTicks=8;
        }
    }

    // enemysAction45 through 48. All stage-relative shots inherit the ascent speed.
    private void attacks(Battle.Actor a){
        int d=b.game.difficulty;
        switch(a.id){
        case 6580:
            a.crew.tick(b,a);
            break;
        case 6629:
            if(a.crew.battery(b,a,beam==0)){beam=1;b.audio.play(79);}
            break;
        case 6674:
            a.crew.core(b,a);
            break;
        case 6763:
            if(cannon>1||roll(40-d*10))advanceCannon(a);
            break;
        }
    }

    void advanceCannon(Battle.Actor a){
        if(++cannon>65)cannon=1;
        if(cannon!=39)return;
        b.shakeTicks=8;
        int start=b.random.nextInt(360);
        for(int i=1;i<=12;i++)b.aimedShot(3358,a.x-50,a.y+60,start+30*i,6,12);
        b.audio.play(92);
    }

    void victory(int tick){
        if(boss==null||boss.id!=6763||boss.dead==0)return;
        b.time++;boss.time=tick;
        if(tick==1||tick==17||tick==33)b.audio.play(56);
        if(tick==39)b.audio.play(72);
        b.shakeX=tick<122?(tick%2==0?-1:1):0;
        b.shakeY=tick<122?(tick%4<2?-1:1):0;
    }

    void advanceLauncher(Battle.Actor a){
        Art.Part[][] timeline=b.art.clips[6578].frames;
        if(++launchFrame>timeline.length)launchFrame=1;
        if(launchFrame==14||launchFrame==115)b.audio.play(68);
        if(launchFrame<84||launchFrame>105||launchFrame%3!=0)return;
        for(Art.Part p:timeline[launchFrame-1]){
            if(!p.name.equals("point"))continue;
            Hazards.launch(b,a.x-86+p.m.m02,a.y-262+p.m.m12);
            break;
        }
    }

    private void show(int id,int frame,float x,float y){
        if(abs(x-b.camX-295)<900&&abs(y-b.camY-200)<600)
            b.art.draw(id,frame,b.time,x-b.camX,y-b.camY);
    }

    void draw(){
        switch(section){
        case 3:
            if(bridge<79)show(6491,bridge,2383,321);
            for(int i=0;i<6;i++)if(vines[i]<=12)show(i%2==0?6500:6509,vines[i],2382,VINE_Y[i]);
            break;
        case 4:
            show(6539,b.art.label(6539,"n1"),852,106);
            show(6539,b.art.label(6539,"n2"),2032,106);
            break;
        case 6:
            show(5931,door,2605,258);
            break;
        case 24:
            if(!riding)show(6069,launch,887,.5f);
            if(collapse>0&&lift>0)b.art.draw(6776,lift,collapse-1,liftX-b.camX,liftY-b.camY);
            else if(lift>0)show(6776,lift,liftX,liftY);
            // Each boarding cue starts on frame one and removes itself on frame 61.
            int age=b.time-liftStart;
            if(lift>0&&age<60)b.art.draw(1899,age+1,age,170,300,1,1,90);
            if(collapse>=30&&collapse<90)b.art.draw(1899,collapse-29,collapse-30,450,65,1,1,90);
            break;
        }
    }
}
