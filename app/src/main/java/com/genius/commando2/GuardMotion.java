package com.genius.commando2;

/** Shared footing and movement for guards. Positions are stored in twentieths of a pixel. */
final class GuardMotion {
    static float advance(float pos,double step){
        return (int)((Math.round(pos*20)/20.0+step)*20)/20f;
    }

    private static boolean terrain(Battle b,float x,float y){
        // The mask can extend below the visible tile. Test its edges directly.
        for(int i=0;i<b.map.tiles.size();i++){
            Levels.Tile t=b.map.tiles.get(i);
            float local=x-t.x;
            if(t.active&&local>-10&&local<=600&&b.levels.ground.material(b.mission,t.frame,local,y-t.y,true)!=0)return true;
        }
        return false;
    }

    // A point ten pixels below the feet selects a support. Walk up or down
    // at most five whole pixels, keeping the fractional part of the fall.
    private static boolean support(Battle b,Battle.Actor a){
        float x=a.x,y=a.y;
        for(int i=b.actors.size()-1;i>=0;i--){
            Battle.Actor p=b.actors.get(i);
            if(p==a||!p.block||p.dead!=0||Math.abs(p.x-x)>180||Math.abs(p.y-y)>240)continue;
            if(!Landing.prop(p)&&p.id!=1806&&p.id!=3372&&!(p instanceof Breakable))continue;
            Art.Part mask=Landing.mask(b.art,p);
            if(mask==null||!Landing.contact(b,p,mask,x,y+10,false))continue;
            for(int j=0;j<5&&!Landing.contact(b,p,mask,x,a.y+1,false);j++)a.y++;
            for(int j=0;j<5&&Landing.contact(b,p,mask,x,a.y-1,false);j++)a.y--;
            return true;
        }
        float floor=9999;
        if(b.journey!=null)floor=b.journey.floor(x,y-10);
        if(b.city!=null)floor=Math.min(floor,b.city.floor(x,y-10));
        if(b.fortress!=null)floor=Math.min(floor,b.fortress.floor(x,y-10));
        if(floor<=y+10){
            a.y+=Battle.footAdjustment(y,floor);
            return true;
        }
        if(!terrain(b,x,y+10))return false;
        for(int j=0;j<5&&!terrain(b,x,a.y+1);j++)a.y++;
        for(int j=0;j<5&&terrain(b,x,a.y-1);j++)a.y--;
        return true;
    }

    // The ceiling probe uses the full animated clip height. These are the
    // successive heights during ascent, independent of the damage mask.
    private static final byte[] OFFICER_ATTACK={62,62,79,79,82,82,83,83,87,87,90,90};
    private static final byte[] AMBUSH={67,67,68,68,73,73,75,75,75,58};
    private static float jumpHeight(Battle.Actor a){
        switch(a.id){
            case 2869:return a.time<6?61:60;
            case 3193:return a.time<6?60:a.time<9?65:69;
            case 2741:return AMBUSH[Math.min(a.time,AMBUSH.length-1)];
            case 3093:
                if(a.frame==64)return OFFICER_ATTACK[Math.min(a.time,OFFICER_ATTACK.length-1)];
                return a.time<5?64:a.time<8?62:63;
            case 3984:
                // The uppercut reaches full height before its first upward step.
                if(a.frame==67)return 101;
                if(a.frame==77)return a.time<3?82:a.time<5?70:60;
                if(a.frame==88)return a.time%8<4?81:a.time%8<6?76:79;
                return a.time<3?70:a.time<6?89.5f:a.time<9?84:a.time<12?75:a.time<15?70:75;
            case 4508:return a.frame==41?77:87;
            case 3792:return 60;
            case 6415:return 72;
            default:return a.height;
        }
    }

    static boolean step(Battle b,Battle.Actor a,float dx,boolean inAir,boolean fly,boolean flee){
        float side=a.x+dx,waist=a.y-15;
        boolean ground=inAir||a.fallSpeed>=0&&support(b,a);
        boolean wall=terrain(b,side,waist);
        a.hitArea=false;
        a.blocked=ground&&wall;
        if(!wall){
            float step=ground?dx:dx*.5f;
            if(a.canTravel(step,flee))a.x=advance(a.x,step);
        }
        if(ground)a.fallSpeed=0;
        else{
            if(a.fallSpeed<0&&terrain(b,side,a.y-jumpHeight(a)))a.fallSpeed=-a.fallSpeed;
            a.fallSpeed=fly?2:Math.min(15,a.fallSpeed+.85);
            a.y=advance(a.y,a.fallSpeed);
            // In vertical shafts a lower platform can be outside the camera.
            float bottom=Math.abs(b.map.dir)==2?b.map.maxY:b.camY;
            if(a.y-a.height>bottom+450)a.dead=29;
        }
        return ground;
    }
}
