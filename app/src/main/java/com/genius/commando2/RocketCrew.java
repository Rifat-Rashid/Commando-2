package com.genius.commando2;

import static java.lang.Math.*;

/** Independent mounts and their operators on the rising rocket. */
final class RocketCrew {
    final float[] hp=new float[10],x=new float[10],y=new float[10];
    final int[] frame=new int[10],age=new int[10],flash=new int[10];
    final int[] vx=new int[4],vy=new int[4];
    int first,limit,left,reaction,separation;

    RocketCrew(Art art,int id,float health){
        left=limit=id==6674?6:4;
        for(Art.Part p:art.clips[id].frames[0]){
            if(p.name.length()!=2)continue;
            int i=p.name.charAt(1)-'1';
            if(p.name.charAt(0)=='r')i+=6;
            else if(p.name.charAt(0)!='g')continue;
            x[i]=p.m.m02;y[i]=p.m.m12;
            frame[i]=1;flash[i]=-1;
            hp[i]=health*(id==6674?.1f:id==6580?(i==0?.7f:.1f):(i==0?.4f:.2f));
        }
    }

    int hits(Battle b,Battle.Actor a,float l,float t,float r,float d){
        int mask=0;
        for(int i=first;i<limit;i++){
            if(hp[i]<=0)continue;
            float x=a.x+this.x[i],y=a.y+this.y[i];
            if(a.id==6674){
                if(i>=6){
                    if(l<=x+18&&r>=x-18&&t<=y+18&&d>=y-18)mask|=1<<i;
                }else if(l<=x+(i<3?93:81)&&r>=x&&t<=y+(i<3?41:62)&&d>=y)mask|=1<<i;
            }else if(a.id==6629){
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
        for(int i=first;i<limit;i++){
            if((mask&(1<<i))==0||hp[i]<=0)continue;
            if(!a.noScore)b.score+=points;
            hp[i]-=amount;
            if(hp[i]>0||a.id==6580&&i!=0)flash[i]=b.time;
            if(hp[i]>0)continue;
            age[i]=0;
            if(a.id!=6580){
                b.audio.play(56);
                if(a.id==6629&&i==0){b.audio.play(63);reaction=0;}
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
                else if(a.id==6674&&first==0)detach(b);
                else b.damage(a,a.hp);
                return;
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
            float x=a.x+this.x[i]-79;
            float y=a.y+this.y[i]+((f-44)%13==1?8:-8);
            Hazards.shell(b,x,y);
        }
        return fire;
    }

    // Stage three starts with six launchers. The four cores are behind the panels.
    private void detach(Battle b){
        b.audio.play(56);
        first=6;limit=10;left=4;
        for(int i=0;i<4;i++){
            vx[i]=(1-2*b.random.nextInt(2))*(2+b.random.nextInt(2));
            vy[i]=(1-2*b.random.nextInt(2))*(2+b.random.nextInt(2));
        }
    }

    void core(Battle b,Battle.Actor a){
        int d=b.game.difficulty;
        for(int i=0;i<limit;i++)if(hp[i]<=0)age[i]++;
        if(first==6){
            if(separation<43)separation++;
            for(int i=6;i<10;i++){
                if(hp[i]<=0)continue;
                int j=i-6;
                x[i]+=vx[j];y[i]+=vy[j];
                if(abs(x[i]+vx[j])>80){
                    vx[j]*=-1;
                    bounce(b,a,i);
                }
                if(y[i]+vy[j]>-50||y[i]+vy[j]<-225){
                    vy[j]*=-1;
                    bounce(b,a,i);
                }
            }
            return;
        }
        for(int i=0;i<6;i++){
            if(hp[i]<=0)continue;
            if(frame[i]==1&&b.random.nextInt(i<3?150-d*25:200-d*30)!=0)continue;
            if(++frame[i]>(i<3?125:83))frame[i]=1;
            int f=frame[i];
            if(i<3){
                if(f>=47&&f<=77&&(f-47)%10==0){
                    float dx=f==47?5:f==57?21:f==67?40:56;
                    Hazards.missile(b,6669,a.x+x[i]+dx,a.y+y[i]-20);
                }
            }else if(f==79){
                for(Art.Part point:b.art.clips[6645].frames[78]){
                    if(!point.name.startsWith("p"))continue;
                    float dx=point.m.m02+(1-2*b.random.nextInt(2))*b.random.nextInt(30);
                    float dy=point.m.m12-240-b.random.nextInt(50);
                    Hazards.missile(b,6670,a.x+x[i]+dx,a.y+dy);
                }
            }else if(f==2||f==8||f==14||f==20||f==33||f==39||f==45||f==51)b.audio.play(38);
        }
    }

    private void bounce(Battle b,Battle.Actor a,int i){
        flash[i]=b.time;
        // The fourth core flashes and reflects but has no shootAction in the movie.
        if(i==9)return;
        float px=a.x+x[i],py=a.y+y[i];
        double angle=b.random.nextInt(3)==0?atan2(b.y-py,b.x-px):
                (-180+(1-2*b.random.nextInt(2))*b.random.nextInt(45))*.01745;
        int speed=8+b.game.difficulty;
        b.shot(6673,1,px-10,py-10,speed*(float)cos(angle),speed*(float)sin(angle),12,0,0,true);
        b.audio.play(50);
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
            float x=a.x+this.x[i],y=a.y+this.y[i];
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
