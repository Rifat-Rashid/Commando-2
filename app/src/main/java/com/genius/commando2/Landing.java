package com.genius.commando2;

/** Player contact with the solid portion of the current enemy pose. */
final class Landing {
    private Landing(){}

    // Only these actors enable the short forced jump. Parked trucks are floors.
    private static boolean spring(Battle.Actor a){
        switch(a.id){
            case 1806:return a.source!=null&&a.source.moves==1;
            case 3372:return !a.block;
            case 2741:case 2869:case 3093:case 3193:case 3269:case 3359:case 3382:
            case 3463:case 3792:case 3984:case 4232:case 4508:case 4565:case 4985:
            case 5080:case 5177:case 5567:case 5589:case 5775:case 6245:case 6314:
            case 6415:case 6435:case 6474:return true;
            default:return false;
        }
    }
    // Only blocksAction assigns blood_all. Positive values exempt the
    // object from jump_Action's head test, even when its sides are solid.
    private static boolean passFromBelow(Battle.Actor a){
        switch(a.id){
            case 3298:case 3386:case 3472:case 4804:case 6534:case 6560:return true;
            default:return a instanceof Breakable;
        }
    }
    static boolean blocks(Battle b,float ahead){
        return blocks(b,ahead,b.y-15,b.y-15,false);
    }
    static boolean overhead(Battle b){
        return blocks(b,b.x,b.y-54,(float)(b.y-b.vy),true);
    }
    // A probe already inside the same moving mask must allow escape.
    private static boolean blocks(Battle b,float ahead,float y,float previousY,boolean rising){
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor a=b.actors.get(i);
            if(a.dead!=0||Math.abs(a.x-ahead)>(a.id==6518?195:180)||Math.abs(a.y-y)>272)continue;
            if(rising&&passFromBelow(a))continue;
            if(a.rifle!=null&&a.rifle.hidden())continue;
            Art.Part p=mask(b.art,a);
            if(p!=null&&contact(b,a,p,ahead,y,true)&&!contact(b,a,p,b.x,previousY,true))return true;
        }
        return false;
    }
    static boolean prop(Battle.Actor a){
        return a.id==1809||a.id==1827||a.id==1835||a.id==1839||a.id==1847;
    }
    // Rectangular prop masks are transformed into local twips. The two
    // translations round separately, which matters at the edge of a crate.
    static boolean contact(Battle b,Battle.Actor a,Art.Part p,float x,float y,boolean pixel){
        if(!prop(a))return sample(a,p,x,y,pixel);
        int left=Math.round(((a.x-b.camX)*a.face+p.m.m02)*20),top=Math.round((a.y-b.camY+p.m.m12)*20);
        int gx=Math.round((x-b.camX)*20)*a.face,gy=Math.round((y-b.camY)*20);
        return rectangle(p,left,top,gx,gy,pixel);
    }
    // Props and scene changers share a 35 x 35 local rectangle.
    static boolean rectangle(Art.Part p,int left,int top,int gx,int gy,boolean pixel){
        float sx=p.m.m00,sy=p.m.m11;
        if(gx<left||gy<top||gx>left+Math.round(700*sx)||gy>top+Math.round(700*sy))return false;
        double u=Math.rint(gx/sx)-Math.rint(left/sx),v=Math.rint(gy/sy)-Math.rint(top/sy);
        // The 2x2 color probe loses the last 1.3 px of a 35 px mask.
        return u>0&&v>=0&&(pixel?u<=674&&v<=674:u<=700&&v<700);
    }
    static boolean rebound(Battle b){
        if(b.death!=0||b.captor!=null)return false;
        boolean injured=b.hit>Battle.PROTECTION;
        float feet=b.y+(b.grounded?10:(float)b.vy);
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor a=b.actors.get(i);
            if(a.dead!=0||Math.abs(a.x-b.x)>180||Math.abs(a.y-feet)>240)continue;
            boolean support=prop(a);
            if(!support&&!spring(a)&&!(a instanceof Boulder))continue;
            if(injured&&(b.grounded||a.id!=3269&&a.id!=6474))continue;
            if(a.rifle!=null&&a.rifle.hidden())continue;
            Art.Part p=mask(b.art,a);
            if(p==null||!contact(b,a,p,b.x,feet,true)||contact(b,a,p,b.x,b.y-54,true))continue;
            if(support||b.grounded||a instanceof Boulder){
                float before=b.y;
                for(int j=0;j<5&&!contact(b,a,p,b.x,b.y+1,false);j++)b.y++;
                for(int j=0;j<5&&contact(b,a,p,b.x,b.y-1,false);j++)b.y--;
                if(support||a instanceof Boulder){
                    if(support&&!b.grounded)b.vx=0;
                    b.grounded=true;b.vy=support?Math.round(b.y-before):0;
                    return true;
                }
            }else{
                if(a.rifle!=null)a.rifle.startle(b,a);
                if(a.id==4985)Hazards.wake(b,a);
            }
            b.grounded=false;
            b.vy=injured?-.85:-5;
            return true;
        }
        return false;
    }

    static Art.Part mask(Art art,Battle.Actor a){
        if(a.id==6518&&a.width==0)return null;
        Art.Part[][] frames=art.clips[a.id].frames;
        if(frames==null||a.frame<1||a.frame>frames.length)return null;
        return art.part(a.id,a.frame,"g");
    }
    static boolean inside(Battle.Actor a,Art.Part p,float x,float y){
        return sample(a,p,x,y,false);
    }
    static boolean solid(Battle.Actor a,Art.Part p,float x,float y){
        return sample(a,p,x,y,true);
    }
    private static boolean sample(Battle.Actor a,Art.Part p,float x,float y,boolean pixel){
        // Use the same artwork pivot and half-turn as Battle.draw.
        float dx=x-a.originX(),dy=y-a.originY();
        if(a.id==6121){dx=-dx;dy=-dy;}
        else if(a.rotation!=0){
            double angle=Math.toRadians(a.rotation),c=Math.cos(angle),s=Math.sin(angle);
            float localX=(float)(dx*c+dy*s);
            dy=(float)(dy*c-dx*s);dx=localX;
        }
        float u=(dx*a.face-p.m.m02)/p.m.m00,v=(dy-p.m.m12)/p.m.m11;
        // The original samples pixel (1,1) in a 2x2 local bitmap after its
        // point test. The 1.3 pixel inset matches the measured edge coverage.
        return contains(p.id,u,v)&&(!pixel||contains(p.id,u+1.3f,v+1.3f));
    }
    static boolean contains(int id,float x,float y){
        if(x<=0||y<0)return false;
        switch(id){
            case 4570:
                // Eight mirrored quadratic edges with a diagonal vertex at 60.1.
                float u=Math.abs(x-85),v=Math.abs(y-85);
                float d=Math.min(u,v);
                if(d>60.1f)return false;
                double t=2*d/(70.4+Math.sqrt(70.4*70.4-41.2*d));
                return Math.max(u,v)<=85-24.9*t*t;
            case 1851:return x<=21&&y<58;
            case 1019:return x<=35&&y<35;
            case 6517:return x<=390&&y<110&&(x>283||y>=69.9f);
            case 1737:
                if(x>159||y>=65.15f)return false;
                if(x<=21)return y>=29;
                if(x>56.75f+y/108)return y>=27;
                return y>=(56.75f-x)/35.75f;
            case 3097:
                if(x>263||y>=224)return false;
                if(x<=38)return y>=115.15f+x*13.65f/38;
                if(x<=83.8f)return y>=107.75f;
                return x<=226.05f||y>=(x<=246.05f?132:157);
            case 3312:
                if(x>141||y>=73)return false;
                if(x<=20.4f)return y>=38.85f;
                if(x<=44.35f)return y>=38.85f-(x-20.4f)*21.7f/23.95f;
                if(x<=103.95f)return true;
                if(x<=123.55f)return y>=17.15f+(x-103.95f)*.75f;
                return y>=31.85f+(x-123.55f)*13.75f/17.45f;
            default:return false; // Grey bodies can be hit but provide no footing.
        }
    }
}
