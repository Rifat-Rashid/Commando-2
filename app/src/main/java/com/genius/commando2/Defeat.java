package com.genius.commando2;

import static java.lang.Math.*;

/** A defeated enemy can keep moving while the nested animation plays. */
final class Defeat {
    enum Cause { NORMAL, BLAST, ELECTRIC, FLY }
    static boolean applies(int id){
        switch(id){
            case 2741:case 2869:case 3093:case 3193:case 3792:case 3984:
            case 4508:case 4565:case 4985:case 5080:case 5177:case 5567:
            case 5644:case 6245:case 6314:case 6415:
                return true;
            default:return false;
        }
    }
    static Cause cause(int weapon){
        switch(weapon){
            case 35:case 36:return Cause.FLY;
            case 53:return Cause.ELECTRIC;
            case 3:case 4:case 30:case 31:case 37:case 38:case 39:
            case 43:case 44:case 45:case 52:case 54:case 58:return Cause.BLAST;
            default:return Cause.NORMAL;
        }
    }

    private static final String[] VARIANTS={"die1","die2","die3"};
    private final Cause how;
    private final int born;
    private int child,length;
    private float vy;
    private boolean landed;

    Defeat(Battle b,Battle.Actor a,Cause cause){
        how=cause;born=b.time;
        vy=how==Cause.FLY?-10:how==Cause.BLAST?-12:how==Cause.ELECTRIC?-6:0;
        pose(b,a,launched());
        b.audio.play(sound(b,a.id,how));
        if(a.id==5567&&a.patrol!=null&&a.patrol.descending())
            Patrol.releaseChute(b,a);
        int drop=gear(a);
        if(drop<=2){
            Battle.Effect e=b.effect(5312,drop,a.x,a.y-40,15);
            e.face=a.face;
        }
    }

    static int gear(Battle.Actor a){
        if(a.id==5080||a.id==5177)return 2;
        if(a.id==5567&&a.source!=null&&(a.source.typ==2||a.source.typ==3))return 4-a.source.typ;
        return 4;
    }

    private boolean launched(){return how==Cause.BLAST||how==Cause.ELECTRIC;}

    static int sound(Battle b,int id,Cause how){
        if(id==4985)return 64;
        if(id==5644)return 96;
        if(id==6245||id==6314)return 106;
        if(id==6415)return 103;
        if(how==Cause.FLY)return 61;
        if(id==3984||id==4508)return 60+b.random.nextInt(2);
        return how==Cause.NORMAL?60+b.random.nextInt(3):61+2*b.random.nextInt(2);
    }

    private void pose(Battle b,Battle.Actor a,boolean blast){
        int frame=blast?b.art.label(a.id,"blast"):1;
        if(frame==1){
            String label=a.id==2741||a.id==5567?VARIANTS[b.random.nextInt(3)]:"die";
            frame=b.art.label(a.id,label);
        }
        a.frame=frame;a.time=0;
        // Each of these labels places one child. Its last action removes the parent
        // except for the two stop poses and the airborne loops.
        child=b.art.clips[a.id].frames[frame-1][0].id;
        length=b.art.clips[child].frames.length;
    }

    boolean step(Battle b,Battle.Actor a){
        int age=b.time-born;
        if(age==0){a.time=0;return false;}
        if(how==Cause.ELECTRIC&&age>0&&age<=32&&age%5<3){
            a.flashTick=b.time;a.flash=Battle.WHITE;
        }
        if(!landed){
            float dx=how==Cause.FLY?20*signum(a.x-b.x):launched()?3*a.face:0;
            float floor=b.floor(a.x,a.y-10);
            landed=vy>=0&&floor<=a.y+10;
            if(b.levels.material(b.mission,b.map,a.x+dx,a.y-15)!=1)a.x+=landed?dx:dx*.5f;
            if(landed){
                a.y=floor;
                if(launched())pose(b,a,false);
            }else{
                if(vy<0&&b.levels.material(b.mission,b.map,a.x,a.y-a.height)==1)vy=-vy;
                vy=min(15,vy+.85f);
                a.y+=vy;
                if(!a.boss&&abs(b.map.dir)!=2&&a.y-a.height-b.camY>450)return true;
            }
        }
        if(child==3069&&a.time==56||child==3970&&a.time==108)b.audio.play(99+b.random.nextInt(2));
        if(child==2720&&a.time==21)a.time=6;
        if(child==4984){a.time=min(a.time,74);return false;}
        if(child==3970){a.time=min(a.time,142);return false;}
        if((child==3788||child==5079||child==5176||child==5563)&&!landed)return false;
        return a.time>=length-1;
    }
}
