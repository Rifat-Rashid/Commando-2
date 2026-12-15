package com.genius.commando2;

import com.badlogic.gdx.math.Affine2;
import static java.lang.Math.*;

/** Player-only timelines. Coordinates are stage pixels and one update is one source frame. */
final class Projectiles {
    private final Battle b;
    private int lastTick=-1,lastWeapon,ordinal,bonus;
    private float pairSpeed;

    Projectiles(Battle battle){b=battle;}

    // Local shape bounds in twips for 679, 702, 1482, 1501 and 3.
    private static final int[][] CONTACT={
        {-220,-300,740,120},{-500,-240,820,240},{-80,-280,900,260},
        {-440,-800,860,200},{-240,-519,1660,981}
    };
    private final Affine2 marker=new Affine2();
    // The marker and its shape each have a separately rounded world pivot.
    static void place(Affine2 m,Affine2 child){
        float x=m.m02,y=m.m12;
        m.m02=m.m12=0;
        m.mul(child);
        m.m02=x+(float)rint(m.m02*20)*.05f;
        m.m12=y+(float)rint(m.m12*20)*.05f;
    }
    void melee(int w,Art.Part clip){
        Affine2 m=b.hand;
        if(w==59){
            // Resolve the nested marker in arm space before rotating it.
            Art.Part killer=b.art.part(clip.id,3,"killer");
            place(m,marker.setToProduct(clip.m,killer.m));
            m=marker.set(m);
            place(m,b.art.clips[killer.id].frames[0][0].m);
        }else place(m,clip.m);
        int[] rect=CONTACT[w==59?4:b.game.sex*2+w-1];
        float x1=m.m00*rect[0],x2=m.m00*rect[2],y1=m.m01*rect[1],y2=m.m01*rect[3];
        float left=m.m02+(float)rint(min(x1,x2)+min(y1,y2))*.05f;
        float right=m.m02+(float)rint(max(x1,x2)+max(y1,y2))*.05f;
        x1=m.m10*rect[0];x2=m.m10*rect[2];y1=m.m11*rect[1];y2=m.m11*rect[3];
        float top=m.m12+(float)rint(min(x1,x2)+min(y1,y2))*.05f;
        float bottom=m.m12+(float)rint(max(x1,x2)+max(y1,y2))*.05f;
        float remaining=b.weapons.totalPower[w],power=b.weapons.power[w];
        for(int i=b.actors.size()-1;i>=0&&remaining>0;i--){
            Battle.Actor a=b.actors.get(i);
            if(!active(a)||a.id==1809)continue;
            int count=hit(a,left,top,right,bottom,power,500);
            if(count==0)continue;
            remaining-=count*power;
            if(a.airborneShot()||a.id==3388||a.id==3472||a.id==5664)continue;
            boolean soft=Defeat.applies(a.id)||a.id==3463||a.id==4339||a.id==4581||a.id==5620;
            b.effect(soft?1205:1393,0,b.hand.m02,b.hand.m12,soft?10:4).impact=true;
            b.audio.play((soft?99:101)+b.random.nextInt(2));
        }
    }

    void launched(Battle.Shot s,int w,float speed,double degrees) {
        s.weapon=w;
        s.remaining=b.weapons.totalPower[w];
        if(w==3||w==4){
            Battle.Round r=(Battle.Round)s;
            // Preserve the script's angle conversion and the clip's twip precision.
            double theta=(b.face==1?b.angle:-(180+b.angle))*.01745;
            r.horizontal=b.weapons.speed[w]*cos(theta);
            r.vertical=b.weapons.speed[w]*sin(theta);
            r.vx=(float)r.horizontal;r.vy=(float)r.vertical;
            r.x=(int)(r.x*20)/20f;r.y=(int)(r.y*20)/20f;
            r.bounce=w==4?2:0;
            return;
        }
        s.speed=speed;
        if(lastTick!=b.time||lastWeapon!=w)ordinal=0;
        lastTick=b.time;lastWeapon=w;
        int i=ordinal++%max(1,b.weapons.count[w]);
        double aim=toRadians(b.angle);
        float dx=b.face*(float)cos(aim),dy=(float)sin(aim);
        float side=0;
        if(w==30||w==31) {
            int offset=w==30?45:49;
            s.x+=offset*dx;s.y+=offset*dy;
            // One arrow each side of an unperturbed middle trajectory.
            double direction=aim+toRadians((1-i)*(90+b.angle)*b.random.nextFloat()*.1);
            s.vx=b.face*s.speed*(float)cos(direction);
            s.vy=s.speed*(float)sin(direction);
            degrees=toDegrees(direction);
        }
        if(w==38) {
            if(i==0)pairSpeed=s.speed;
            s.speed=pairSpeed+2*i;
            s.vx=s.speed*dx;s.vy=s.speed*dy;
        }
        if(w==45) {
            s.speed=5+2*i;
            s.vx=dx*s.speed;s.vy=dy*s.speed;
        }
        if(w==47)side=b.random.nextInt(8)*(b.random.nextBoolean()?1:-1);
        if(w==54)side=21-14*i;
        if(w==60){
            side=3+i*6;
            if(i==1&&++bonus==6) {
                bonus=0;b.audio.play(41);
                Battle.Flight extra=(Battle.Flight)b.shot(1335,1,s.x-6*dy*b.face,s.y+6*dx*b.face,30*dx,30*dy,15,0,.05f,false);
                extra.weapon=44;extra.remaining=30;extra.speed=30;
                extra.aim(b.angle);smoke(extra);
            }
        }
        s.x+=side*dy*b.face;s.y-=side*dx*b.face;
        if(s instanceof Battle.Flight)((Battle.Flight)s).aim(degrees);
        if(w>=37&&w<=45||w==52||w==54||w==58)smoke(s);
        if(w==35||w==36)s.frame=1;
        if(w==53)s.frame=1+b.random.nextInt(4);
    }

    private void smoke(Battle.Shot s){
        Battle.Effect e=b.effect(1228,0,s.x,s.y,22);
        orient(s,e);
    }

    private void orient(Battle.Shot s,Battle.Effect e){
        e.impact=true;e.angle=s.rotation();e.submerged=s.submerged;
        if(s instanceof Battle.Flight&&((Battle.Flight)s).mirror){e.face=-1;e.angle+=180;}
    }

    private boolean active(Battle.Actor a) {
        return a.dead==0&&(a.enemy||a.block)&&a.width>0&&a.height>0;
    }
    boolean intersects(Battle.Actor a,float left,float top,float right,float bottom) {
        if(a.width<=0||a.height<=0)return false;
        if(a instanceof Boulder&&a.frame==1){
            if(left==right&&top==bottom)return Landing.contains(4570,left-a.x+85,top-a.y+170);
            return left<=a.x+85&&right>=a.x-85&&top<=a.y&&bottom>=a.y-170;
        }
        if(a instanceof Truck){
            if(left==right&&top==bottom)return Landing.contains(1737,(left-a.x)*a.face+83,top-a.y+63);
            return left<=a.x+76&&right>=a.x-83&&top<=a.y+2.15f&&bottom>=a.y-63;
        }
        if(a.armored()&&a.frame<43||a.id==6474&&!a.enemy)return false;
        if(a.id==3359){
            if(left==right&&top==bottom)return Landing.contains(3312,(left-a.x)*a.face+70,top-a.y+64);
            return left<=a.x+(a.face>0?71:70)&&right>=a.x-(a.face>0?70:71)&&top<=a.y+9&&bottom>=a.y-64;
        }
        if(a.id==3372)return rotated(a,-4,-32.5f,left,top,right,bottom);
        if(a.id==3269){
            // Clip 3097 is the cart's stepped silhouette. Flash uses its whole
            // bounding box for area attacks and shape 3096 for point tests.
            float x=left-a.x+152,y=top-a.y+208;
            if(x>263||right<a.x-152||y>224||bottom<a.y-208)return false;
            if(left!=right||top!=bottom)return true;
            if(x<38)return y>=115.15f+x*13.65f/38;
            if(x<83.8f)return y>=107.75f;
            if(x<=226.05f)return true;
            return y>=(x<=246.05f?132:157);
        }
        if(a.id==6763){
            if(left==right&&top==bottom)return Fortress.crownHit(a,left,top);
            return left<=a.x+128&&right>=a.x-100&&top<=a.y+85&&bottom>=a.y-83;
        }
        if(a.airborneShot()){
            if(left>a.x+65||right<a.x-65||top>a.y+65||bottom<a.y-65)return false;
            Art.Part p=b.art.part(a.id,a.frame,"g");
            if(p==null)return false;
            double rad=toRadians(a.id==6121?180:a.rotation);
            return contact(a,p,cos(rad),sin(rad),1,left,top,right,bottom);
        }
        if(a.crew!=null&&a.crew.left>0)return a.crew.hits(b,a,left,top,right,bottom)!=0;
        Art.Part p=b.art.body(a);
        if(p!=null)return contact(a,p,1,0,a.face,left,top,right,bottom);
        if(needsBody(a.id))return false;
        if(a.id==1843)return left<=a.x+15&&right>=a.x-15&&top<=a.y+15&&bottom>=a.y-15;
        return left<=a.x+a.width&&right>=a.x-a.width&&top<=a.y+3&&bottom>=a.y-a.height;
    }
    // check_enemy_parts uses inclusive bounds for area contact. Point tests
    // also invert the placement, rounding the point and translation separately.
    private boolean contact(Battle.Actor a,Art.Part p,double c,double s,int face,
                            float left,float top,float right,float bottom){
        double sx=face*p.m.m00,sy=p.m.m11;
        int tx=face*round(p.m.m02*20),ty=round(p.m.m12*20);
        int lo=0,w=700,h=700;
        if(p.id==1851){w=420;h=1160;}
        else if(p.id==4954){
            Affine2 child=b.art.clips[p.id].frames[0][0].m;
            sx*=child.m00;sy*=child.m11;
        }else if(p.id==5773){
            lo=-220;w=h=440;
            if(((Incoming)a).rolling())ty=0;
        }
        double x=round((a.originX()-b.camX)*20)+rint(c*tx-s*ty);
        double y=round((a.originY()-b.camY)*20)+rint(s*tx+c*ty);
        double x0=lo*(c*sx-s*sy),y0=lo*(s*sx+c*sy);
        double u=c*sx*w,v=-s*sy*h;
        int l=round((left-b.camX)*20),t=round((top-b.camY)*20);
        if(l>x+rint(x0+max(0,u)+max(0,v))
                ||round((right-b.camX)*20)<x+rint(x0+min(0,u)+min(0,v)))return false;
        u=s*sx*w;v=c*sy*h;
        if(t>y+rint(y0+max(0,u)+max(0,v))
                ||round((bottom-b.camY)*20)<y+rint(y0+min(0,u)+min(0,v)))return false;
        if(left!=right||top!=bottom)return true;
        u=rint((l*c+t*s)/sx)-rint((x*c+y*s)/sx);
        v=rint((t*c-l*s)/sy)-rint((y*c-x*s)/sy);
        return u>lo&&u<=lo+w&&v>=lo&&v<lo+h;
    }
    // Point attacks test the local shape. Area attacks use its transformed bounds.
    static boolean rotated(Battle.Actor a,float dx,float dy,float left,float top,float right,float bottom){
        return rotated(a,dx,dy,a.width,a.height*.5f,left,top,right,bottom);
    }
    static boolean rotated(Battle.Actor a,float dx,float dy,float w,float h,float left,float top,float right,float bottom){
        double angle=toRadians(a.rotation);
        float c=(float)cos(angle),s=(float)sin(angle);
        float x=a.x+c*dx-s*dy,y=a.y+s*dx+c*dy;
        if(left==right&&top==bottom)
            return abs((left-x)*c+(top-y)*s)<=w&&abs((top-y)*c-(left-x)*s)<=h;
        float sx=w*abs(c)+h*abs(s),sy=h*abs(c)+w*abs(s);
        return left<=x+sx&&right>=x-sx&&top<=y+sy&&bottom>=y-sy;
    }
    // Return the number of targets charged against the attack's remaining power.
    int hit(Battle.Actor a,float l,float t,float r,float d,float power,int points) {
        return hit(a,l,t,r,d,power,points,Defeat.Cause.NORMAL);
    }
    int hit(Battle.Actor a,float l,float t,float r,float d,float power,int points,Defeat.Cause cause) {
        if(a.crew!=null&&a.crew.left>0){
            int mask=a.crew.hits(b,a,l,t,r,d);
            if(l==r&&t==d&&cause!=Defeat.Cause.ELECTRIC)mask=Integer.highestOneBit(mask);
            a.crew.damage(b,a,mask,power,points);
            return Integer.bitCount(mask);
        }
        if(!intersects(a,l,t,r,d))return 0;
        b.damage(a,power,points,cause);
        return 1;
    }

    // Several entrances and evasive poses have no live body.
    private static boolean needsBody(int id){
        switch(id){
            case 2741:case 5567:case 5080:case 5177:case 3984:case 5620:
            case 3093:case 3792:case 4339:case 4508:return true;
            default:return false;
        }
    }

    private void trace(Battle.Seeker s) {
        if(s.target!=null&&!b.actors.contains(s.target)){s.target=null;s.targetPart=-1;}
        if(s.target==null||!active(s.target)||s.targetPart>=0&&s.target.crew.hp[s.targetPart]<=0){
            for(int j=b.actors.size()-1;j>=0;j--){
                Battle.Actor a=b.actors.get(j);
                if(!active(a)||abs(a.x-b.camX-295)>=295||abs(a.y-b.camY-200)>=200)continue;
                // Scenery can absorb a hit without being a tracking target.
                if(a.block&&a.id!=1806||a.rifle!=null&&a.rifle.hidden())continue;
                if(needsBody(a.id)&&b.art.body(a)==null||a.armored()&&a.frame<43)continue;
                s.target=a;
                s.targetPart=-1;
                if(a.crew!=null&&a.crew.left>0){
                    for(int k=a.crew.limit-1;k>=a.crew.first;k--)if(a.crew.hp[k]>0){
                        s.targetPart=k;
                        if(b.random.nextBoolean())break;
                    }
                }else b.random.nextBoolean(); // The single-part loop also draws once.
                if(b.random.nextBoolean())break;
            }
            return;
        }
        if(--s.turns<=0)return;
        double tx=s.target.originX(),ty=s.target.originY();
        if(s.targetPart>=0){
            tx+=s.target.crew.x[s.targetPart];ty+=s.target.crew.y[s.targetPart];
        }
        // The script chooses the turn size before it chooses the direction
        // around zero. Crossing that seam can produce a full 15-degree step.
        double goal=atan2(round(ty*20)-700-round(s.y*20),round(tx*20)-round(s.x*20))/.01745;
        double diff=(goal>0?goal:goal+360)-(s.heading>0?s.heading:s.heading+360);
        double step=min(15,max(0,ceil(abs(diff))-1));
        s.heading+=copySign(step,diff)*(abs(diff)<180?1:-1);
        if(abs(s.heading)>180)s.heading-=copySign(360,s.heading);
    }

    private boolean onShape(Levels.Tile t,double x,double y){
        float u=(int)((x-t.x)*20)/20f,v=(int)((y-t.y)*20)/20f;
        return b.levels.ground.material(b.mission,t.frame,u,v,true)!=0;
    }

    // Symbol 1363 alternates two silhouettes every three frames. The
    // leading edge is half the displayed width, including rotation.
    private static double reach(Battle.Walker w){
        boolean wide=w.age%6<3;
        double a=toRadians(w.heading),c=cos(a),s=sin(a);
        // Rotate the extreme corners of each shape and round them separately in twips.
        double left=(wide?-380:-300)*c,right=(wide?300:240)*c;
        double top=(wide?340:320)*s,bottom=-40*s;
        long lo=round(min(left,right)+min(top,bottom));
        long hi=round(max(left,right)+max(top,bottom));
        return (hi-lo)/40.0;
    }

    private void follow(Battle.Walker w,double x,double y){
        double edge=reach(w),offset=w.reverse?180:0;
        int turn=w.reverse?-1:1;
        for(int i=b.map.tiles.size()-1;i>=0;i--){
            Levels.Tile t=b.map.tiles.get(i);
            if(x<t.x-edge-10||x>t.x+600+edge)continue;
            double a=(w.heading+offset)*.01745;
            double px=x+edge*cos(a),py=y+edge*sin(a)-(w.reverse?1:0);
            // Select a background panel before checking its ground outline.
            // The outline can extend beyond the painted edge.
            if((px<t.x||px>t.x+590||py<t.y||py>t.y+t.height)&&!onShape(t,px,py))continue;
            for(int n=0;n<31;n++){
                a=(w.heading+offset)*.01745;
                if(!onShape(t,x+edge*cos(a),y+edge*sin(a)-1))break;
                w.heading-=turn;
                if(abs(w.heading)>180)w.heading-=copySign(360,w.heading);
            }
            for(int n=0;n<31;n++){
                a=(w.heading+offset)*.01745;
                if(onShape(t,x+edge*cos(a),y+edge*sin(a)+1))break;
                w.heading+=turn;
                if(abs(w.heading)>180)w.heading-=copySign(360,w.heading);
            }
            break;
        }
        double a=(w.heading+offset)*.01745;
        w.horizontal=w.speed*cos(a);w.vertical=w.speed*sin(a);
        w.x=GuardMotion.advance(w.x,w.horizontal);
        w.y=GuardMotion.advance(w.y,w.vertical);
        w.speed+=w.accel;
    }

    private boolean walk(Battle.Walker w){
        if(w.age==1&&w.frame==1){
            w.mirror=false;
            double theta=w.heading*.01745;
            w.horizontal=w.speed*cos(theta)+1.5e-7;
            w.vertical=w.speed*sin(theta)+1.5e-7;
            w.reverse=w.horizontal<0;
        }
        double x=round(w.x*20)/20.0,y=round(w.y*20)/20.0;
        boolean grounded=false;
        for(int i=b.map.tiles.size()-1;i>=0;i--){
            Levels.Tile t=b.map.tiles.get(i);
            if(x<t.x-10||x>t.x+600||!onShape(t,x,y+10))continue;
            grounded=true;
            int dy=0;
            for(int n=0;n<5&&!onShape(t,x,y+dy+1);n++)dy++;
            for(int n=0;n<5&&onShape(t,x,y+dy-1);n++)dy--;
            w.y=(float)(y+dy);w.vertical=dy;
            if(w.frame==6)follow(w,x,y+dy);
            break;
        }
        if(!grounded){
            w.x=GuardMotion.advance(w.x,w.horizontal);
            w.y=GuardMotion.advance(w.y,w.vertical);
            w.vertical+=.85;
            w.heading-=copySign(min(30,abs(w.heading)),w.heading);
        }
        w.vx=(float)w.horizontal;w.vy=(float)w.vertical;
        // The last action of child 1362 selects the walking loop.
        if(w.frame==1&&w.age==28){w.frame=6;w.age=0;}
        return grounded;
    }

    // Flight uses the clip rotation from the previous update, including
    // the original degree conversion and twip truncation on every write.
    private void fly(Battle.Flight f){
        double theta=f.heading*.01745;
        double speed=f.speed+(f.age-1)*f.accel;
        double dx=speed*cos(theta),dy=speed*sin(theta)+f.gravity;
        f.x=GuardMotion.advance(f.x,dx);
        f.y=GuardMotion.advance(f.y,dy);
        f.vx=(float)dx;f.vy=(float)dy;
        if(f instanceof Battle.Seeker)return;
        f.heading=atan2(dy,dx)/.01745;
        if(f.heading>180)f.heading-=360;
        if(f.heading< -180)f.heading+=360;
    }

    private void adjust(Battle.Shot s){
        // Back out in five-pixel steps until the pivot clears the solid mask.
        double theta=s.rotation()*.01745;
        double dx=-5*cos(theta),dy=-5*sin(theta);
        do{
            s.x=GuardMotion.advance(s.x,dx);
            s.y=GuardMotion.advance(s.y,dy);
            if(s.x<b.camX||s.x>b.camX+590||s.y<b.camY||s.y>b.camY+400)break;
        }while(b.playerMaterial(s.x,s.y)==1);
    }

    private boolean toss(Battle.Round r){
        r.x=GuardMotion.advance(r.x,r.horizontal);
        r.y=GuardMotion.advance(r.y,r.vertical);
        r.angle=r.age*15;
        r.vertical+=.85;
        int material=b.playerMaterial(r.x,r.y);
        if(material==1){
            if(r.bounce>=2||b.playerMaterial(r.x,r.y-45)!=0)return detonate(r);
            r.bounce++;
            r.horizontal*=.6;r.vertical*=-.35;
        }
        r.vx=(float)r.horizontal;r.vy=(float)r.vertical;
        if(material==-1)b.crossWater(r);
        else if(material==-2){
            b.splash(r.x,r.y);b.audio.play(90);
            return true;
        }else if(material<0)b.audio.play(85);
        // The first bounce can still touch an enemy on this frame.
        if(r.bounce<2)for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor a=b.actors.get(i);
            if(active(a)&&intersects(a,r.x,r.y,r.x,r.y))return detonate(r);
        }
        return false;
    }

    private boolean detonate(Battle.Round r){
        r.angle=0;
        r.vx=r.vy=0;r.age=0;
        b.audio.play(90);
        if(r.weapon==3){
            r.frame=5;r.bounce=-27;
            pulse(r,-72.5f,-278,74.5f,22);
        }else{
            r.frame=6;r.bounce=-35;
            // The parent and flame child both call exploding on impact.
            pulse(r,-49,-87,71,22);
            pulse(r,-49,-87,71,22);
            b.audio.play(90);
        }
        return false;
    }

    boolean update(Battle.Shot s) {
        if(s.bounce<0) {
            int n=++s.age+1;
            if(s.id==1332&&n==5)pulse(s,-119,-87,141,22);
            if(s.id==1332&&n==10)pulse(s,-179,-87,201,22);
            if(s.id==1337&&n==5){
                pulse(s,-133,-87,155,22);
                b.audio.play(90);
            }
            return n>=-s.bounce;
        }
        // The launch frame is visible before the first movement callback.
        if(s.born==b.time)return false;
        int w=s.weapon;
        if(w==35||w==36||w==53){
            if(++s.frame>=(w==53?6:23))return true;
            // A hit removes the movement callback while the remaining frames play.
            if(s.bounce!=0){s.age++;return false;}
        }
        if(s instanceof Battle.Seeker)trace((Battle.Seeker)s);
        if(abs(s.x-b.camX+b.shift-295)>=295+b.art.side||++s.age>300)return true;
        if(w==38?abs(s.y-b.camY-200)>=200:abs(s.y-b.camY-175)>=275)return true;
        if(w==3||w==4)return toss((Battle.Round)s);
        boolean checkGround=true;
        if(s instanceof Battle.Walker)checkGround=walk((Battle.Walker)s);
        else fly((Battle.Flight)s);
        if(w==35||w==36||w==53)return sweep((Battle.Flight)s);
        int material=checkGround?b.playerMaterial(s.x,s.y):0;
        if(material==-2){
            b.splash(s.x,s.y);
            if(b.city!=null)b.city.splash(s.x,s.y);
            return true;
        }
        if(material==-1)b.crossWater(s);
        else if(material<0)b.audio.play(85);
        if(material==1&&w!=45){
            adjust(s);
            finish(s,false);
            return s.bounce>=0;
        }
        for(int j=b.actors.size()-1;j>=0;j--){
            Battle.Actor a=b.actors.get(j);
            if(!active(a))continue;
            if((w==44||w==58)&&a.hp<s.power&&intersects(a,s.x,s.y,s.x,s.y)&&b.random.nextInt(8)!=0){
                hit(a,s.x,s.y,s.x,s.y,s.power,100,Defeat.Cause.FLY);
                b.audio.play(55);
                return false;
            }
            if(hit(a,s.x,s.y,s.x,s.y,s.power,w==38?10:100,Defeat.cause(w))==0)continue;
            finish(s,true);
            return s.bounce>=0;
        }
        return false;
    }

    private boolean sweep(Battle.Flight s) {
        boolean electric=s.weapon==53;
        float left=0,top=0,right=0,bottom=0;
        double x0=0,y0=0,dx=0,dy=0;
        if(electric){
            x0=round((s.x-b.camX)*20)/20.0;
            y0=round((s.y-b.camY)*20)/20.0;
            dx=cos(s.heading*.01745)*30;
            dy=sin(s.heading*.01745)*30;
        }else{
            // Clip 1046 uses the rotated bounds of its 180 x 44 marker for both sizes.
            // Round the marker placement before transforming its corners.
            // Its registration point is off center, including after mirroring.
            Affine2 marker=b.art.part(s.id,s.frame,"g").m;
            double angle=toRadians(s.rotation()),c=cos(angle),v=sin(angle);
            double sx=s.scale(),sy=s.mirror?-sx:sx;
            long x=round(s.x*20)+round(20*(marker.m02*sx*c-marker.m12*sy*v));
            long y=round(s.y*20)+round(20*(marker.m02*sx*v+marker.m12*sy*c));
            double w=700*marker.m00*sx,h=700*marker.m11*sy;
            left=(x+round(min(0,w*c)+min(0,-h*v)))/20f;
            right=(x+round(max(0,w*c)+max(0,-h*v)))/20f;
            top=(y+round(min(0,w*v)+min(0,h*c)))/20f;
            bottom=(y+round(max(0,w*v)+max(0,h*c)))/20f;
        }
        boolean struck=false;
        for(int j=b.actors.size()-1;j>=0;j--){
            Battle.Actor a=b.actors.get(j);
            if(!active(a))continue;
            int count=0;
            if(!electric){
                count=hit(a,left,top,right,bottom,s.power,50,Defeat.Cause.FLY);
            }else{
                // The scan is per enemy. After contact later enemies only test the origin.
                for(int i=0;i<24;i++){
                    double x=x0+dx*i,y=y0+dy*i;
                    if(x<=0||x>=590||y<=0||y>=400){
                        s.remaining=0;
                        break;
                    }
                    // Shape hit tests truncate stage points to integral twips.
                    float px=b.camX+(int)(x*20)/20f,py=b.camY+(int)(y*20)/20f;
                    count=hit(a,px,py,px,py,s.power,50,Defeat.Cause.ELECTRIC);
                    if(struck||count>0)break;
                }
            }
            struck|=count>0;
            s.remaining-=count*s.power;
            if(s.remaining<=0)break;
        }
        if(struck){
            if(electric)b.audio.play(44);
            s.bounce=1;
        }
        return false;
    }

    private void finish(Battle.Shot s,boolean hit) {
        int id=s.id==954?986:s.id==1005?1017:s.id==1340?1341:s.id;
        int w=s.weapon;
        if(id==1332){} // Sound belongs to the child event.
        else if(id==1341)b.audio.play(90);
        else if(id==986||id==1017)b.audio.play(w==10||w==11||w==17||w==18||w==25||w==26||w==46||w==47?34:33);
        else b.audio.play(w==58?56:59);
        switch(id*4+(hit?1:0)) {
            // Generated impact entries
            case 3944: impact(s,986,8,10,-31.0f,-9.0f,1.0f,9.0f,false); break;
            case 3945: impact(s,986,14,11,-10.0f,-11.0f,13.0f,12.0f,false); break;
            case 4068: impact(s,1017,8,6,-22.0f,-7.0f,0.0f,7.0f,false); break;
            case 4069: impact(s,1017,14,11,-10.0f,-11.0f,13.0f,12.0f,false); break;
            case 5364: impact(s,1341,6,31,-35.7f,-37.05f,35.7f,35.75f,true); break;
            case 5365: impact(s,1341,12,31,-35.7f,-37.05f,35.7f,35.75f,true); break;
            case 5376: impact(s,1344,6,31,-35.7f,-36.05f,35.7f,36.75f,true); break;
            case 5377: impact(s,1344,12,31,-51.0f,-51.65f,51.0f,52.35f,true); break;
            case 5180: impact(s,1295,6,31,-51.0f,-51.65f,51.0f,52.35f,true); break;
            case 5181: impact(s,1295,12,31,-51.0f,-51.65f,51.0f,52.35f,true); break;
            case 5192: impact(s,1298,6,27,-72.5f,-278.0f,74.5f,22.0f,true); break;
            case 5193: impact(s,1298,12,27,-72.5f,-278.0f,74.5f,22.0f,true); break;
            case 5388: impact(s,1347,6,27,-75.0f,-266.0f,72.0f,34.0f,true); break;
            case 5389: impact(s,1347,13,27,-75.0f,-266.0f,72.0f,34.0f,true); break;
            case 5340: impact(s,1335,6,27,-75.0f,-266.0f,72.0f,34.0f,true); break;
            case 5341: impact(s,1335,13,27,-75.0f,-266.0f,72.0f,34.0f,true); break;
            case 5456: impact(s,1364,12,27,-75.0f,-266.0f,72.0f,34.0f,true); break;
            case 5457: impact(s,1364,19,27,-75.0f,-266.0f,72.0f,34.0f,true); break;
            case 5328: impact(s,1332,6,39,-49.0f,-87.0f,71.0f,22.0f,true); break;
            case 5329: impact(s,1332,12,39,-49.0f,-87.0f,71.0f,22.0f,true); break;
            case 5536: impact(s,1384,6,31,-49.0f,-86.0f,71.0f,23.0f,true); break;
            case 5537: impact(s,1384,12,31,-49.0f,-86.0f,71.0f,23.0f,true); break;
            case 5708: impact(s,1427,6,31,-94.0f,-115.0f,94.0f,63.0f,true); break;
            case 5709: impact(s,1427,13,31,-94.0f,-115.0f,94.0f,63.0f,true); break;
            // End impact entries
        }
    }

    private void impact(Battle.Shot s,int id,int frame,int life,float l,float t,float r,float bottom,boolean explode) {
        // Keep the original shot alive for nested frame actions in 1331.
        if(id==1332){
            s.bounce=-life;s.frame=frame;s.vx=s.vy=0;s.age=0;
        }else{
            Battle.Effect e=b.effect(id,frame,s.x,s.y,life);
            e.submerged=s.submerged;
            if(s instanceof Battle.Flight){
                e.impact=true;e.life--; // The last child frame removes the parent.
                if(!explode)orient(s,e);
            }
        }
        if(explode)pulse(s,l,t,r,bottom);
    }

    private void pulse(Battle.Shot s,float l,float t,float r,float bottom) {
        b.explosion(s.weapon);
        if(s.id==1332)b.audio.play(90);
        // The script checks remaining power after each eligible actor,
        // even if a previous frame already spent the last point.
        for(int i=b.actors.size()-1;i>=0;i--) {
            Battle.Actor a=b.actors.get(i);
            if(!active(a))continue;
            int points=s.weapon==3||s.weapon==4||s.weapon==38?100:50;
            s.remaining-=s.power*hit(a,s.x+l,s.y+t,s.x+r,s.y+bottom,s.power,points,Defeat.Cause.BLAST);
            if(s.remaining<=0)break;
        }
    }
}
