package com.genius.commando2;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import java.util.ArrayList;
import java.util.Random;

final class Levels {
    final Ground ground=new Ground();
    static class Tile {
        int frame,x,y,height=400;
        int backdrop;
        boolean reversed,active;
        ArrayList<Spawn> actors=new ArrayList<>();
    }
    static class Spawn {
        int id,x,y,dir,mode,attacks,moves,typ,come,speed,target,child;
        boolean fixed,inAir;
        int xRange,yRange,moveRange;
        // A signed count after ~ adds or subtracts a draw in [0, count).
        static int draw(Random random,int count){
            return count==0?0:count<0?-random.nextInt(-count):random.nextInt(count);
        }
        int movement(Random random){return moves+draw(random,moveRange);}
        int minX=Integer.MIN_VALUE,maxX=Integer.MAX_VALUE;
        int patrolLeft,patrolRight;
        void limits(int origin,String field){
            String[] bounds=field.split(":",-1);
            if(!bounds[0].isEmpty())minX=origin+num(bounds[0]);
            if(!bounds[1].isEmpty())maxX=origin+num(bounds[1]);
            if(bounds.length==4){
                patrolLeft=origin+num(bounds[2]);
                patrolRight=origin+num(bounds[3]);
            }
        }
        String label,drop;
    }
    static class Section {
        int dir,sx,sy,ex,low,high,minX,maxX,minY,maxY;
        boolean atExit(float x,float y){
            return (ex<0||Math.abs(x-ex)<=5)&&(low<0||y<=low||y>=high);
        }
        ArrayList<Tile> tiles=new ArrayList<>();

        // A side copy is unnecessary where the neighboring panel covers
        // the entire visible strip. Heights change at bends in the level.
        boolean covered(int x,float top,float bottom){
            for(int i=0;i<tiles.size();i++){
                Tile t=tiles.get(i);
                if(t.x==x&&t.backdrop!=0&&t.y<=top&&t.y+t.height>=bottom)return true;
            }
            return false;
        }
    }
    final Section[][] maps=new Section[5][25];
    final Tile[][] tiles=new Tile[5][171];
    static final int[] BG={0,3502,4590,5811,6785};
    static String[] rows(String filename){return Gdx.files.internal(filename+".csv").readString("UTF-8").trim().split("\\r?\\n");}
    static int num(String s){return Integer.parseInt(s);}
    static int range(String[] fields,int index){
        String value=fields[index];
        int split=value.indexOf('~');
        if(split<0)return 0;
        fields[index]=value.substring(0,split);
        return num(value.substring(split+1));
    }
    Levels(Art art){
        for(String line:rows("sections")){
            String[] a=line.split(",");
            Section s=maps[num(a[0])][num(a[1])]=new Section();
            s.dir=num(a[2]);s.sx=num(a[3]);s.sy=num(a[4]);s.ex=num(a[6]);s.low=num(a[7]);s.high=num(a[8]);
        }
        for(String line:rows("tiles")){
            String[] a=line.split(",");
            int m=num(a[0]),f=num(a[2]);Section s=maps[m][num(a[1])];
            Tile t=tiles[m][f]=new Tile();t.frame=f;t.x=num(a[3]);t.y=num(a[4]);
            for(Art.Part layer:art.clips[BG[m]].frames[f-1]){
                Art.Clip c=art.clips[layer.id];
                if(c!=null&&c.frames!=null&&c.frames.length==1)
                    for(Art.Part p:c.frames[0]){
                        Art.Clip img=art.clips[p.id];
                        if(img==null||img.w<500)continue;
                        t.height=Math.max(t.height,img.h);
                        if(img.w>=590&&img.h>=400){
                            t.backdrop=p.id;
                            t.reversed=layer.m.m00*p.m.m00<0;
                        }
                    }
            }
            s.tiles.add(t);s.minX=Math.min(s.minX,t.x);s.maxX=Math.max(s.maxX,t.x);
            s.minY=Math.min(s.minY,t.y);s.maxY=Math.max(s.maxY,t.y+t.height-400);
        }
        for(int mode=0;mode<2;mode++)for(String line:rows(mode==0?"spawns":"spawns1")){
            String[] a=line.split(",",-1);
            Tile t=tiles[num(a[0])][num(a[1])];if(t==null)continue;
            Spawn p=new Spawn();
            p.xRange=range(a,3);p.yRange=range(a,4);p.moveRange=range(a,8);
            p.mode=mode;p.id=num(a[2]);p.x=t.x+num(a[3]);p.y=t.y+num(a[4]);p.dir=num(a[5]);
            String[] detail=a[6].split(":",-1);
            p.attacks=num(a[7]);p.moves=num(a[8]);p.fixed=num(a[9])!=0;p.inAir=num(a[10])!=0;p.typ=num(a[11]);
            if(a.length>=16){p.come=num(a[12]);p.speed=num(a[13]);p.target=num(a[14]);p.child=num(a[15]);}
            // Optional area and patrol edges follow the regular 12 or 16 columns.
            if(a.length==13||a.length==17)p.limits(t.x,a[a.length-1]);
            p.label=detail[0];
            p.drop=detail.length>1?detail[1]:"";t.actors.add(p);
        }
    }
    int material(int mission,Section s,float x,float y){
        for(int i=0;i<s.tiles.size();i++){
            Tile t=s.tiles.get(i);
            if(x<t.x||x>=t.x+590||y<t.y||y>t.y+t.height)continue;
            int code=ground.material(mission,t.frame,x-t.x,y-t.y);
            if(code!=0)return code;
        }
        return 0;
    }
    float floor(int mission,Section s,float x,float y){
        float best=9999;
        for(int i=0;i<s.tiles.size();i++){
            Tile t=s.tiles.get(i);
            if(x<t.x||x>=t.x+590||y>t.y+t.height+30)continue;
            float h=ground.floor(mission,t.frame,x-t.x,y-t.y);
            if(h<9999)best=Math.min(best,h+t.y);
        }
        return best;
    }
    static float clampX(Section s,float x){return MathUtils.clamp(x,s.minX,s.maxX);}
}
