package com.genius.commando2;

import static java.lang.Math.*;

/** Independent mounts and their operators on the rising rocket. */
final class RocketCrew {
    final Art.Part[] mounts=new Art.Part[4];
    final float[] hp=new float[4];
    final int[] frame={1,1,1,1}, age=new int[4], flash={-1,-1,-1,-1};
    int left=4, reaction;

    RocketCrew(Art art,int id,float health){
        for(Art.Part p:art.clips[id].frames[0]){
            if(p.name.length()==2&&p.name.charAt(0)=='g'){
                int i=p.name.charAt(1)-'1';
                mounts[i]=p;
                hp[i]=health*(id==6580?(i==0?.7f:.1f):(i==0?.4f:.2f));
            }
        }
    }

    int hits(Battle b,Battle.Actor a,float l,float t,float r,float d){
        int mask=0;
        for(int i=0;i<4;i++){
            if(hp[i]<=0)continue;
            float x=a.x+mounts[i].m.m02,y=a.y+mounts[i].m.m12;
            if(a.id==6629){
                if(i==0){
                    if(l<=x+34&&r>=x-100&&t<=y+28&&d>=y-60)mask|=1;
                }else{
                    // The mounting plate changes shape on the recoil frames.
                    boolean recoil=frame[i]==44||frame[i]==46||frame[i]==57||frame[i]==59||frame[i]==70||frame[i]==72;
                    if(l<=x+(recoil?31.9f:29)&&r>=x-(recoil?86:83)
                            &&t<=y+(recoil?34.8f:32)&&d>=y-(recoil?38.7f:30))mask|=1<<i;
                }
            }else if(i==0){
                // Follow the moving launcher, including the slide out and back.
                for(Art.Part p:b.art.clips[6578].frames[b.fortress.launchFrame-1]){
                    if(!p.name.equals("canon"))continue;
                    x+=p.m.m02;y+=p.m.m12;
                    if(l<=x+38&&r>=x&&t<=y+173&&d>=y)mask|=1;
                    break;
                }
            }else if(l<=x+17&&r>=x-15&&t<=y+4&&d>=y-56)mask|=1<<i;
        }
        return mask;
    }

    void damage(Battle b,Battle.Actor a,int mask,float amount,int points){
        for(int i=0;i<4;i++){
            if((mask&(1<<i))==0||hp[i]<=0)continue;
            if(!a.noScore)b.score+=points;
            hp[i]-=amount;
            if(hp[i]>0||a.id==6580&&i!=0)flash[i]=b.time;
            if(hp[i]>0)continue;
            age[i]=0;
            if(a.id==6629){
                b.audio.play(56);
                if(i==0){b.audio.play(63);reaction=0;}
                frame[i]=1;
            }else if(i==0){
                b.audio.play(56);
                frame[i]=9;
            }else{
                b.audio.play(60+b.random.nextInt(3));
                frame[i]=b.art.label(2741,"die"+(1+b.random.nextInt(3)));
            }
            if(--left==0){
                if(a.id==6580)a.hp=a.max*.5f;
                else b.damage(a,a.hp);
            }
        }
    }

    // The operator triggers the beam at the end of his nested 31-frame action.
    boolean battery(Battle b,Battle.Actor a,boolean idle){
        int d=b.game.difficulty;
        boolean fire=false;
        if(hp[0]<=0)age[0]++;
        else{
            if(reaction>0&&++reaction>20)reaction=0;
            if(frame[0]>1){
                if(++frame[0]==20){reaction=1;b.audio.play(89);}
                if(frame[0]==31){frame[0]=1;fire=true;}
            }else if(idle&&b.random.nextInt(80-d*15)==0){
                frame[0]=2;b.audio.play(49);
            }
        }
        for(int i=1;i<4;i++){
            if(hp[i]<=0){age[i]++;continue;}
            if(frame[i]==1&&b.random.nextInt(100-d*20)!=0)continue;
            if(++frame[i]>120)frame[i]=1;
            int f=frame[i];
            if(f<44||f>72||(f-44)%13>2)continue;
            float x=a.x+mounts[i].m.m02-79;
            float y=a.y+mounts[i].m.m12+((f-44)%13==1?8:-8);
            Hazards.shell(b,x,y);
        }
        return fire;
    }

    void tick(Battle b,Battle.Actor a,float speed){
        int difficulty=b.game.difficulty;
        if(hp[0]<=0)age[0]++;
        if(b.fortress.launchFrame>1||(hp[0]>0||left==0)&&b.random.nextInt(80-difficulty*20)==0)
            b.fortress.advanceLauncher(a);
        for(int i=1;i<4;i++){
            age[i]++;
            if(hp[i]<=0)continue;
            if(frame[i]==1){
                if(b.random.nextInt(40-difficulty*10)==0){
                    frame[i]=b.random.nextBoolean()?54:45;
                    age[i]=0;
                }
                continue;
            }
            float x=a.x+mounts[i].m.m02,y=a.y+mounts[i].m.m12;
            int f=age[i]+1;
            if(frame[i]==54&&f==15){
                b.shot(2728,1,x-47,y-32,-5,speed,5,0,0,true);
                b.audio.play(25);
            }else if(frame[i]==45&&f==21){
                float limit=8+2*difficulty;
                float vx=(b.x-x)/45*(.9f+b.random.nextFloat()*.1f);
                b.shot(2735,1,x-14,y-49,max(-limit,min(limit,vx)),speed-7,5,.4f,0,true);
            }
            if(f>=(frame[i]==54?30:32)){frame[i]=1;age[i]=0;}
        }
    }
}
