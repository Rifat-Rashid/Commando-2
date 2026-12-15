package com.genius.commando2;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.math.Affine2;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import java.io.*;
import java.util.zip.InflaterInputStream;

/** C2 display lists. All coordinates are stage pixels, Y down. */
final class Art {
    static final class Part {
        int id, start, span=-1, shadow;
        String name="";
        Affine2 m=new Affine2();
        float r=1,g=1,b=1,a=1;
        short[] offset;
        float[] filter;
        Part(DataInputStream in,boolean fill)throws IOException{
            id=in.readUnsignedShort();
            if(!fill)start=in.readUnsignedShort();
            int flags=fill?1:in.readUnsignedByte();
            shadow=flags>>>5;
            if((flags&1)!=0){
                m.m00=in.readFloat();m.m10=in.readFloat();m.m01=in.readFloat();m.m11=in.readFloat();
            }
            m.m02=in.readFloat();m.m12=in.readFloat();
            if((flags&2)!=0){
                r=in.readShort()/256f;g=in.readShort()/256f;b=in.readShort()/256f;a=in.readShort()/256f;
                short dr=in.readShort(),dg=in.readShort(),db=in.readShort(),da=in.readShort();
                if((dr|dg|db|da)!=0)offset=new short[]{dr,dg,db,da};
            }
            if((flags&4)!=0)name=in.readUTF();
            if((flags&8)!=0)span=in.readUnsignedByte();
            if((flags&16)!=0){
                filter=new float[12];
                for(int i=0;i<filter.length;i++)filter[i]=in.readFloat();
            }
        }
    }
    /** Two samples per stage pixel, including a transparent border on each side. */
    static final class Mask {
        final int x,y,w,h;
        final byte[] data;
        Texture texture;
        Mask(DataInputStream in)throws IOException{
            x=in.readShort();y=in.readShort();w=in.readUnsignedShort();h=in.readUnsignedShort();
            data=new byte[in.readInt()];in.readFully(data);
        }
        byte[] pixels()throws IOException{
            byte[] alpha=new byte[w*h];
            try(DataInputStream in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(data)))){
                in.readFully(alpha);
            }
            return alpha;
        }
        void bind(){
            if(texture==null){
                Pixmap p=new Pixmap(w,h,Pixmap.Format.Alpha);
                try{
                    p.getPixels().put(pixels()).rewind();
                    texture=new Texture(p);
                    texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
                }catch(IOException e){throw new RuntimeException(e);}
                finally{p.dispose();}
            }
            texture.bind(1);
            Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        }
        void clear(){if(texture!=null){texture.dispose();texture=null;}}
    }
    private final com.badlogic.gdx.utils.IntMap<Mask> masks=new com.badlogic.gdx.utils.IntMap<>(14);
    private final Affine2 maskTransform=new Affine2();
    private Mask active;
    static final class Clip {
        Part[][] frames;
        String[] labels;
        boolean hold;
        int w,h,pal,last;
        boolean opaque;
        byte[] data;
        TextureRegion region;
        TextureRegion[] shadows;

        int childAge(int parent,int frame,int age,Part child){
            // 6645 advances continuously through its label. Each child starts at placement.
            if((hold&&parent!=6645)||frame!=age%frames.length+1||child.id==899||child.id==1700)return age;
            return Math.max(0,age-child.start+1);
        }
    }

    // Upload rows in small blocks. Palette entries are expanded once per
    // image and the render thread reuses the same buffers across frames.
    private final java.util.zip.Inflater inflater=new java.util.zip.Inflater();
    private final int[] palette=new int[256],rgba=new int[4096];
    private final byte[] raw=new byte[rgba.length*4];

    private void unpack(int length)throws IOException{
        try{
            for(int pos=0;pos<length;){
                int n=inflater.inflate(raw,pos,length-pos);
                if(n==0)throw new EOFException("Truncated bitmap");
                pos+=n;
            }
        }catch(java.util.zip.DataFormatException e){throw new IOException(e);}
    }
    Pixmap decode(Clip s)throws IOException{
        if(s.pal==0)return new Pixmap(s.data,0,s.data.length);
        int w=s.w,h=s.h;
        if(w>rgba.length)throw new IOException("Bitmap row too wide");
        int stride=s.pal<0?w*4:(w+3)&~3;
        Pixmap pix=new Pixmap(w,h,Pixmap.Format.RGBA8888);
        try{
            inflater.setInput(s.data);
            if(s.pal>0){
                int channels=s.opaque?3:4;
                unpack(s.pal*channels);
                for(int i=0,p=0;i<s.pal;i++,p+=channels){
                    int a=s.opaque?255:raw[p+3]&255;
                    palette[i]=(raw[p]&255)|(raw[p+1]&255)<<8|(raw[p+2]&255)<<16|a<<24;
                }
            }
            java.nio.IntBuffer out=pix.getPixels().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer();
            for(int y=0;y<h;){
                int lines=Math.min(h-y,rgba.length/w),count=lines*w;
                unpack(lines*stride);
                if(s.pal>0){
                    for(int k=0,j=0;j<lines;j++)
                        for(int x=0;x<w;x++)rgba[k++]=palette[raw[j*stride+x]&255];
                }else{
                    // Direct-color bitmaps store premultiplied ARGB.
                    for(int i=0,p=0;i<count;i++,p+=4){
                        int a=s.opaque?255:raw[p]&255;
                        int r=raw[p+1]&255,g=raw[p+2]&255,b=raw[p+3]&255;
                        if(a>0&&a<255){
                            r=Math.min(255,(r*255+a/2)/a);
                            g=Math.min(255,(g*255+a/2)/a);
                            b=Math.min(255,(b*255+a/2)/a);
                        }
                        rgba[i]=r|g<<8|b<<16|a<<24;
                    }
                }
                out.put(rgba,0,count);
                y+=lines;
            }
            return pix;
        }catch(IOException|RuntimeException e){
            pix.dispose();throw e;
        }finally{inflater.reset();}
    }
    final Clip[] clips=new Clip[6788];
    final Affine2[] stack=new Affine2[40];
    final SpriteBatch batch;
    int clock,bytes,weapon=15,fire,sex,slot=1,mission=1,difficulty;
    float aim,side,verticalMargin,worldOffset;
    boolean checkHints,menuSound,menuMusic,emptyProfiles;
    int portrait,boxFrame;
    private static final float[] IDENTITY={1,0,0,0, 0,1,0,0, 0,0,1,0};
    private static final float[] FIGHTER_RED={
        1.6242778f,.3127945f,-.9370723f,0,
        -.35937047f,1.1459928f,.21337773f,0,
        .5241295f,-1.0457056f,1.5215759f,0
    };
    private static final float[] STRONG={
        .8246972f,.7837558f,-.608453f,-50f/255,
        .0007476954f,.7727934f,.22645888f,-50f/255,
        .6419269f,-.20214343f,.56021655f,-50f/255
    };
    private static final float[] MONO={.3086f,.6094f,.082f,0, .3086f,.6094f,.082f,0, .3086f,.6094f,.082f,0};
    int beamFrame,launchFrame=1,cannonFrame=1;
    private RocketCrew crew;
    private Opponents opponent;
    private Truck truck;
    private Airship airship;
    private int actorTick;
    private Pixmap photo;
    private final Affine2 shadePosition=new Affine2();
    private int shadow;
    int hover,pressed,finalScore;
    int buttonFrame(int id){
        return hover!=id?1:pressed==id?3:2;
    }
    void setPhoto(Pixmap pixels){
        Clip slot=clips[429];
        if(slot.region!=null)free(slot);
        if(photo!=null)photo.dispose();
        photo=pixels;
        slot.w=590;slot.h=400;
    }
    private ShaderProgram effects;
    private ShaderProgram colorShader(){
        if(effects!=null)return effects;
        String vertex="attribute vec4 a_position;attribute vec2 a_texCoord0;"
            +"uniform mat4 u_projTrans;varying vec2 uv;"
            +"uniform vec3 maskX,maskY;varying vec2 maskUV;"
            +"void main(){uv=a_texCoord0;vec3 p=vec3(a_position.xy,1.0);"
            +"maskUV=vec2(dot(maskX,p),dot(maskY,p));gl_Position=u_projTrans*a_position;}";
        String fragment="#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            +"varying vec2 uv;uniform sampler2D u_texture;"
            +"uniform sampler2D u_mask;varying vec2 maskUV;uniform float clipped;"
            +"uniform vec4 scaleColor;uniform vec4 addColor;uniform vec4 rows[3];"
            +"void main(){vec4 c=texture2D(u_texture,uv);"
            +"c=clamp(c*scaleColor+addColor,0.0,1.0);vec4 p=vec4(c.rgb,1.0);"
            +"c.rgb=clamp(vec3(dot(rows[0],p),dot(rows[1],p),dot(rows[2],p)),0.0,1.0);"
            +"if(clipped>0.5)c.a*=texture2D(u_mask,maskUV).a;gl_FragColor=c;}";
        effects=new ShaderProgram(vertex,fragment);
        if(!effects.isCompiled())throw new IllegalStateException(effects.getLog());
        return effects;
    }
    void dispose(){inflater.end();setPhoto(null);clear();if(effects!=null)effects.dispose();}
    private boolean inactive(int parent,Part p){
        if(parent==619)return (p.id==606&&portrait==1)||(p.id==609&&portrait==0);
        if(parent==202)return emptyProfiles&&(p.id==191||p.id==201);
        if(parent!=2037)return false;
        switch(p.name){
            case "sound_1":return !menuSound;
            case "sound_2":return menuSound;
            case "music_1":return !menuMusic;
            case "music_2":return menuMusic;
            case "quality_1":return quality!=0;
            case "quality_2":return quality!=1;
            case "quality_3":return quality!=2;
            default:return false;
        }
    }
    int quality=2,endClock=-1;
    void quality(int value){
        quality=value;
        for(Clip c:clips)if(c!=null&&c.region!=null)filter(c,c.region.getTexture());
    }
    void filter(Clip c,Texture tex){
        Texture.TextureFilter f=quality==0||quality==1&&c.w<500?Texture.TextureFilter.Nearest:Texture.TextureFilter.Linear;
        tex.setFilter(f,f);
    }
    Bosses boss;
    Art(SpriteBatch b){
        batch=b;
        for(int i=0;i<stack.length;i++)stack[i]=new Affine2();
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Gdx.files.internal("art.bin").read(),65536))){
            for(int id;(id=in.readUnsignedShort())!=0;){
                Clip s=clips[id]=new Clip();
                int type=in.readUnsignedByte();
                if(type==5){clips[id]=clips[in.readUnsignedShort()];continue;}
                if(type==1||type==4){
                    s.opaque=type==4;s.w=in.readUnsignedShort();s.h=in.readUnsignedShort();s.pal=in.readShort();
                    s.data=new byte[in.readInt()];in.readFully(s.data);continue;
                }
                int n=type==2?1:in.readUnsignedShort();
                s.frames=new Part[n][];s.labels=new String[n];
                for(int j=0;j<n;j++){
                    int len=type==2?in.readUnsignedByte():in.readUnsignedShort();
                    if(len==65535){s.labels[j]="";s.frames[j]=s.frames[j-1];continue;}
                    s.labels[j]=type==2?"":in.readUTF();
                    s.hold|=!s.labels[j].isEmpty();
                    Part[] parts=s.frames[j]=new Part[len];
                    for(int k=0;k<parts.length;k++)parts[k]=new Part(in,type==2);
                }
            }
            for(int id;(id=in.readUnsignedShort())!=0;)masks.put(id,new Mask(in));
        }catch(IOException e){throw new RuntimeException(e);}
    }
    int label(int id,String name){
        if(name==null||name.isEmpty())return 1;
        Clip s=clips[id];if(s==null||s.labels==null)return 1;
        for(int j=0;j<s.labels.length;j++)if(name.equals(s.labels[j]))return j+1;
        return 1;
    }
    void clear(){
        for(Clip s:clips)if(s!=null&&s.region!=null)free(s);
        for(Mask mask:masks.values())mask.clear();
        bytes=0;
    }
    // Keep only the previous draw's images while Android preserves the surface.
    void trim(){
        for(Clip s:clips)if(s!=null&&s.region!=null&&s.last!=clock)free(s);
        for(Mask mask:masks.values())if(mask.texture!=null){
            bytes-=mask.w*mask.h;
            mask.clear();
        }
    }
    void contextLost(){
        // These unmanaged handles belonged to the old context. Deleting them
        // here could delete new textures that reused the same handle numbers.
        for(Clip s:clips)if(s!=null){s.region=null;s.shadows=null;}
        for(Mask mask:masks.values())mask.texture=null;
        bytes=0;
    }
    void free(Clip s){
        s.region.getTexture().dispose();s.region=null;bytes-=s.w*s.h*4;
        if(s.shadows!=null){
            for(TextureRegion shade:s.shadows)if(shade!=null){
                shade.getTexture().dispose();
                bytes-=shade.getRegionWidth()*shade.getRegionHeight();
            }
            s.shadows=null;
        }
    }
    private void shade(int id,int frame,int time,int depth,float alpha,int width){
        // Draw the entire shadow behind the group, including secondary fills.
        shadow=width;
        render(id,frame,time,depth,1,1,1,alpha,0,0,0,0,null);
        shadow=0;
    }
    void next(){
        clock++;
        if(bytes>36*1024*1024)for(Clip s:clips)if(s!=null&&s.region!=null&&clock-s.last>45)free(s);
    }
    void draw(int id,int frame,int time,float x,float y){draw(id,frame,time,x,y,1,1,0);}
    void draw(int id,int frame,int time,float x,float y,float sx,float sy,float deg){
        draw(id,frame,time,x,y,sx,sy,deg,false);
    }
    void draw(int id,int frame,int time,float x,float y,float sx,float sy,float deg,boolean submerged){
        stack[0].setToTrnRotScl(x,y,deg,sx,sy);
        // The picker and score fields are laid out by the live UI.
        if(id==237||id==262||id==367||id==196)
            shade(id,frame,time,0,1,id==237?2:id==262?3:5);
        if(submerged)blue(id,frame,time,1);
        else render(id,frame,time,0,1,1,1,1,0,0,0,0,null);
    }
    private void blue(int id,int frame,int time,float alpha){
        // AVM1 Color rounds the red and green multipliers down to 8.8 fixed point.
        render(id,frame,time,0,153f/256,204f/256,1,alpha,0,0,128f/255,0,null);
    }
    Part part(int id,int frame,String name){
        for(Part p:clips[id].frames[frame-1])if(name.equals(p.name))return p;
        return null;
    }
    Part body(Battle.Actor a){
        Part[][] frames=clips[a.id].frames;
        if(frames==null||a.frame<1||a.frame>frames.length)return null;
        for(Part p:frames[a.frame-1])
            if(p.name.equals("g")&&(p.id==1851||p.id==4954||p.id==1019||p.id==1842||p.id==488))return p;
        return null;
    }
    private int gear=4;
    void item(int w,float x,float y,boolean locked,boolean flash){
        stack[0].setToTranslation(x,y);
        float scale=locked?.25f:flash?0:1,add=!locked&&flash?1:0;
        shade(367,w,0,0,locked?.5f:1,3);
        render(367,w,0,0,scale,scale,scale,locked?.5f:1,add,add,add,0,null);
    }
    void lob(Battle.Lob shot,float camX,float camY){
        for(int i=shot.copies()-1;i>=0;i--){
            stack[0].setToTranslation(shot.trail[i*2]-camX,shot.trail[i*2+1]-camY);
            render(6473,1,i,0,1,1,1,shot.opacity(i),0,0,0,0,null);
        }
        if(shot.fade==0)draw(6473,1,shot.age,shot.x-camX,shot.y-camY);
    }
    void dropped(Battle.Effect e,float x,float y){
        stack[0].setToTrnRotScl(x,y+e.age,e.age*20,e.face,1);
        float alpha=e.age>=6&&e.age<10?.2f:1;
        render(e.id,e.frame,0,0,1,1,1,alpha,0,0,0,0,null);
    }
    void actor(Battle.Actor a,int tick,float x,float y,float tilt,float alpha){
        int flash=a.flashTick>=tick?a.flash:0;
        float scale=1,dr=0,dg=0,db=0;
        switch(flash){
            case Battle.PINK:dr=100f/255;break;
            case Battle.WHITE:scale=0;dr=dg=db=1;break;
            case Battle.RED:scale=.5f;dr=185f/255;dg=-50f/255;db=-1;break;
            case Battle.YELLOW:scale=0;dr=dg=1;break;
        }
        stack[0].setToTrnRotScl(x,y,tilt,a.face,1);
        if(a instanceof Boulder&&a.frame==1)
            stack[0].translate(0,-87).rotate(((Boulder)a).angle).translate(0,87);
        float[] filter=boss!=null&&boss.red?FIGHTER_RED:a.strong?STRONG:null;
        gear=Defeat.gear(a);
        crew=a.crew;
        airship=a instanceof Airship?(Airship)a:null;
        truck=a instanceof Truck?(Truck)a:null;
        opponent=a.opponent;
        actorTick=tick;
        if(a.submerged&&flash==0)blue(a.id,a.frame,a.time,alpha);
        else render(a.id,a.frame,a.time,0,scale,scale,scale,alpha,dr,dg,db,0,filter);
        gear=4;crew=null;opponent=null;truck=null;airship=null;
        int age=tick-a.contactTick;
        if(age>=0&&age<11){
            stack[0].translate(0,-a.contactHeight*.5f);
            render(1205,age+1,age,0,scale,scale,scale,alpha,dr,dg,db,0,filter);
        }
    }
    private int rewardItem,rewardValue,ammunition;
    void reward(int frame,int time,float x,float y,int item,int value,boolean blue,float alpha){
        rewardItem=item;rewardValue=value;
        stack[0].setToTranslation(x,y);
        if(blue)blue(1194,frame,time,alpha);
        else render(1194,frame,time,0,1,1,1,alpha,0,0,0,0,null);
    }
    void equipment(int item,int amount,int capacity,boolean changed,boolean refilled){
        hudPart(2029,item,506,31,changed);
        ammunition=amount;
        hudPart(2002,amount>999?8:1,523,28,changed||refilled);
        ammunition=capacity;
        hudPart(2026,capacity>999?8:1,562,30,changed||refilled);
        draw(2028,1,0,0,0);
    }
    private void hudPart(int id,int frame,int x,int y,boolean flash){
        stack[0].setToTranslation(x,y);
        float scale=flash?0:1,add=flash?1:0;
        render(id,frame,0,0,scale,scale,scale,1,add,add,add,0,null);
    }
    private int bossName,bossPixels;
    void bossHealth(int name,int pixels,boolean flash){
        bossName=name;bossPixels=pixels;
        stack[0].setToTranslation(5,374);
        float scale=flash?0:1,add=flash?1:0;
        render(1920,1,0,0,scale,scale,scale,1,add,add,add,0,null);
    }
    private int lives,frontBar,backBar;
    void health(int count,int front,int back,boolean red){
        lives=Math.min(10,count);frontBar=front;backBar=back;
        stack[0].setToTranslation(5,5);
        float scale=red?.5f:1;
        render(1956,1,0,0,scale,scale,scale,1,red?185f/255:0,red?-50f/255:0,red?-1:0,0,null);
    }
    void player(int id,int frame,int time,float x,float y,int face,float alpha,boolean flash,boolean submerged){
        stack[0].setToTrnRotScl(x,y,0,face,1);
        if(submerged&&!flash){blue(id,frame,time,alpha);return;}
        float scale=flash?0:1,add=flash?1:0;
        render(id,frame,time,0,scale,scale,scale,alpha,add,add,add,0,null);
    }
    // Project both edge vectors, including flipped, rotated and sheared art.
    // Leave one stage pixel at each edge for rasterization and rounding.
    static boolean outside(float origin,float u,float v,float margin,int extent){
        return origin+Math.max(0,u)+Math.max(0,v)<-margin-1
                ||origin+Math.min(0,u)+Math.min(0,v)>extent+margin+1;
    }
    private boolean offscreen(Clip s,Affine2 m){
        // Battle translates the whole batch for widescreen scrolling and shake.
        float[] world=batch.getTransformMatrix().val;
        return outside(m.m02+world[Matrix4.M03],s.w*m.m00,s.h*m.m01,side,590)
                ||outside(m.m12+world[Matrix4.M13],s.w*m.m10,s.h*m.m11,verticalMargin,400);
    }
    private void render(int id,int frame,int time,int depth,float r,float g,float b,float alpha,
                        float dr,float dg,float db,float da,float[] matrix){
        Clip s=clips[id];if(s==null||depth>=38||alpha<=0&&da<=0)return;
        Affine2 m=stack[depth];
        boolean snapshot=id==429&&photo!=null;
        if(s.data!=null||snapshot){
            // Shadow padding and offsets can extend past the source rectangle.
            if(shadow==0&&offscreen(s,m))return;
            if(snapshot&&s.region==null){
                Texture texture=new Texture(photo);
                filter(s,texture);
                s.region=new TextureRegion(texture);
                bytes+=4*s.w*s.h;
            }
            if(s.region==null||shadow!=0&&(s.shadows==null||s.shadows[shadow]==null)){
                Pixmap p=null;
                try{
                    p=decode(s);
                    if(s.region==null){
                        Texture tex=new Texture(p);filter(s,tex);
                        s.region=new TextureRegion(tex);s.region.flip(false,true);bytes+=4*s.w*s.h;
                    }
                    if(shadow!=0){
                        if(s.shadows==null)s.shadows=new TextureRegion[6];
                        TextureRegion shade=s.shadows[shadow]=SoftMask.shadow(p,shadow);
                        bytes+=shade.getRegionWidth()*shade.getRegionHeight();
                    }
                }catch(IOException e){throw new RuntimeException("Bitmap "+id,e);}
                finally{if(p!=null)p.dispose();}
            }
            s.last=clock;
            if(shadow!=0){
                TextureRegion region=s.shadows[shadow];
                float pad=1+shadow/2;
                shadePosition.set(m).translate(-pad,-pad);
                // The menu shadows all have a 45 degree stage-space offset.
                shadePosition.m02+=shadow*.707107f;shadePosition.m12+=shadow*.707107f;
                batch.setColor(0,0,0,clamp(alpha));
                batch.draw(region,region.getRegionWidth(),region.getRegionHeight(),shadePosition);
                return;
            }
            if(active!=null||matrix!=null||dr!=0||dg!=0||db!=0||da!=0||r>1||g>1||b>1||alpha>1){
                ShaderProgram shader=colorShader();
                batch.setShader(shader);
                shader.setUniformf("clipped",active==null?0f:1f);
                if(active!=null){
                    boolean upload=active.texture==null;
                    active.bind();
                    if(upload)bytes+=active.w*active.h;
                    shader.setUniformi("u_mask",1);
                    Affine2 v=maskTransform;
                    shader.setUniformf("maskX",2*v.m00/active.w,2*v.m01/active.w,(2*v.m02-active.x)/active.w);
                    shader.setUniformf("maskY",2*v.m10/active.h,2*v.m11/active.h,(2*v.m12-active.y)/active.h);
                }
                shader.setUniformf("scaleColor",r,g,b,alpha);
                shader.setUniformf("addColor",dr,dg,db,da);
                shader.setUniform4fv("rows[0]",matrix==null?IDENTITY:matrix,0,12);
                batch.draw(s.region,s.w,s.h,m);
                batch.setShader(null);
            }else{
                batch.setColor(clamp(r),clamp(g),clamp(b),clamp(alpha));
                batch.draw(s.region,s.w,s.h,m);
            }
            return;
        }
        int n=s.frames.length;if(n==0)return;
        if(frame<=0)frame=s.hold?1:1+Math.max(0,time)%n;
        frame=Math.min(frame,n);
        // No two clip ranges in these assets nest. Descendants inherit the
        // inverse placement until the parent's last clipped depth has passed.
        Mask inherited=active;
        Part[] parts=s.frames[frame-1];
        int last=-1;
        for(int i=0;i<parts.length;i++){
            Part p=parts[i];
            if(i>last)active=inherited;
            if(p.span>=0){
                if(p.span>0){
                    active=masks.get(p.id);
                    last=i+p.span;
                    maskTransform.setToProduct(m,p.m);
                    if(maskTransform.det()==0){i=last;continue;}
                    maskTransform.inv();
                }
                continue;
            }
            if(p.id==6623&&beamFrame==0)continue;
            if(id==4590&&p.name.equals("barrel"))continue;
            if(id==6785&&(p.name.equals("rocket")||p.name.equals("door_mc")||p.id==1842))continue;
            if((p.id==521&&sex==0)||(p.id==558&&sex==1))continue;
            if(id==425&&p.id==419||id==416&&p.id==378)continue;
            if(id==2037&&frame==87&&endClock<0&&p.id!=588&&p.id!=469)continue;
            if(id==2037&&p.id==464){
                // Offline Back replaces Submit at its original depth under the closing film.
                stack[depth+1].set(m).translate(354,350);
                render(196,buttonFrame(196),0,depth+1,r,g,b,alpha,dr,dg,db,da,matrix);
                continue;
            }
            if(id==2037&&(p.id==181||p.id==269||p.id==378||p.id==467||p.id==425))continue;
            if(id!=5774&&id!=4249&&p.name.equals("g")||p.id==2051||p.id==2105||p.id==1851)continue;
            Affine2 child=stack[depth+1].setToProduct(m,p.m);
            if(id==4339&&p.id==2348&&opponent!=null)child.translate(-opponent.windowSlide,0);
            if(id==425&&p.id==390)child.setToTrnRotScl(-side,0,0,1+2*side/590,1);
            if(id==126){
                // Scale only the painted layers, keeping logo, faces and hit targets independent.
                float zoom=(590+2*side)/590;
                child.setToTrnRotScl(-side,-(zoom-1)*108,0,zoom,zoom);
            }
            int f=0,t=s.childAge(id,frame,time,p);
            if(p.name.equals("r_arm")){child.rotate(aim);f=weapon;}
            if(p.name.equals("l_arm")){if(weapon==3)continue;child.rotate(aim*1.15f);f=1;}
            if(id==850||id==1652)f=Math.max(1,fire);
            if(id==2037&&p.id!=126&&p.id!=588||id==425&&p.id==424)f=buttonFrame(p.id);
            if(id==619){if(p.id==618&&!checkHints)continue;f=1;}
            if(p.id==415)f=sex+1;
            if(p.id==3486){child.m02-=worldOffset;f=Math.min(80,time+1);}
            if(p.id==3485)f=mission+20;
            if(p.id==521||p.id==558){
                if(id==3498)f=Math.max(1,frame-56);
                if(id==4585)f=Math.max(14,frame-96);
                if(id==5807)f=Math.max(1,frame-54);
                if(id==587)f=1+Math.max(0,time-54)%clips[p.id].frames.length;
                if(id==6780)f=frame<100?25:frame<113?15:frame<117?16:18+frame-117;
            }
            if(p.id==588)f=endClock<0?1:Math.min(16,endClock+1);
            if(p.id==416)f=boxFrame;
            if(p.id==587)f=Math.min(140,time+1);
            if(id==454)f=1;
            if(id==451){
                int value=finalScore;
                for(int j=1;j<p.name.length()-3;j++)value/=10;
                f=1+value%10;
            }
            if(id==202||id==269||id==378||id==181||id==180||id==268||id==290||id==374||id==367)f=1;
            if(id==1194&&p.id==1169){f=rewardItem;t=Math.max(0,time-6);}
            if(id==1191&&p.id==1190){
                int place=p.name.charAt(3)-'1';
                int num=rewardValue;
                for(int k=0;k<place;k++)num/=10;
                if(num==0)continue;
                f=1+num%10;
            }
            if(id==2002||id==2026){
                if(p.id==1999||p.id==2023){
                    int divisor=p.name.equals("amr1")?1:p.name.equals("amr10")?10:100;
                    f=1+ammunition/divisor%10;
                }
            }
            if(id==1920){
                if(p.id==1919)f=bossName;
                if(p.id==1908)child.m02+=bossPixels-200;
            }
            if(id==1956){
                if(p.id==1929)f=sex+1;
                if(p.id==1950)f=lives;
                if(p.id==1955){
                    f=p.name.equals("hp1")?1:2;
                    child.m02+=(f==1?frontBar:backBar)-200;
                }
            }
            if(id==5720&&airship!=null){
                if(p.id==5713)f=p.name.equals("gun1")?airship.left:airship.right;
                if(p.id==5692)f=airship.center;
            }
            if(p.id==6623)f=beamFrame;
            if(p.id==6681){f=cannonFrame;t=f-1;}
            if(p.id==6775||p.id==6762)f=1+time;
            if(p.id==5312)f=gear;
            if(p.id==5296)f=1;
            if(p.id==6578){f=launchFrame;t=f-1;}
            if(p.id==6575){
                f=crew==null?1:crew.frame[0];
                if(f==9)t=crew.age[0];
            }
            if(crew!=null&&id==6580&&(p.id==2741||p.id==6578)){
                int index=p.name.charAt(1)-'1';
                if(index!=0){
                    f=crew.frame[index];t=crew.age[index];
                    if(crew.hp[index]<=0&&t>=(f==318?51:f==326?59:55))continue;
                }
                if(crew.flash[index]==actorTick){
                    if(index==0)render(p.id,f,t,depth+1,0,0,0,alpha,1,1,1,0,matrix);
                    else render(p.id,f,t,depth+1,r,g,b,alpha,dr+r*100f/255,dg,db,da,matrix);
                    continue;
                }
            }
            if(crew!=null&&id==6674&&p.name.length()==2){
                int index=p.name.charAt(1)-'1';
                char type=p.name.charAt(0);
                if(type=='r'){
                    index+=6;
                    child.translate(crew.x[index]-p.m.m02,crew.y[index]-p.m.m12);
                }else if(crew.separation>0){
                    if(crew.separation>=43)continue;
                    boolean left=type=='b'?index==0:index<3;
                    child.translate((left?-2:2)*crew.separation,8*crew.separation);
                }
                if(type!='b'){
                    boolean broken=crew.hp[index]<=0;
                    f=broken?9:1;
                    t=broken?crew.age[index]:type=='r'?time:crew.frame[index]-1;
                    if(crew.flash[index]==actorTick){
                        render(p.id,f,t,depth+1,0,0,0,alpha,1,1,1,0,matrix);
                        continue;
                    }
                }
            }
            if(crew!=null&&id==6629&&p.name.length()==2){
                int index=p.name.charAt(1)-'1';
                if(p.name.charAt(0)=='g'){
                    boolean broken=crew.hp[index]<=0;
                    f=broken?9:1;
                    t=broken?crew.age[index]:crew.frame[index]-1;
                    if(crew.flash[index]==actorTick){
                        render(p.id,f,t,depth+1,0,0,0,alpha,1,1,1,0,matrix);
                        continue;
                    }
                }else if(p.name.charAt(0)=='m'){
                    f=1;
                    if(crew.hp[0]<=0){
                        f=index==0?55:index==1?254:270;
                        t=crew.age[0];
                        if(t>=(index==0?49:index==1?52:56))continue;
                    }else if(index==0&&crew.frame[0]>1){
                        f=23;t=crew.frame[0]-1;
                    }else if(index!=0&&crew.reaction>0&&(index==2||crew.reaction<=18)){
                        f=index==1?142:160;t=crew.reaction-1;
                    }
                }
            }
            if(p.id==1838)f=Math.min(9,t+1);
            if(p.id==6591||p.id==6662||p.id==6645)f=1+time;
            if((id==6575||id==6594||id==6585||id==6665||id==6648||id==6637)&&frame==9&&p.id==1294&&time>=31)continue;
            if(id==4574&&p.id==1899)continue;
            if(id==3794&&p.id==1899){
                if(frame!=1||time>=60)continue;
                f=1+time;
            }
            if(id==6518&&p.id==6515)child.rotate(-40*(time%9));
            if(id==1806&&frame==1&&truck!=null){
                if(p.id==1735&&!truck.cargo)continue;
                if(p.id==1732)f=truck.bodyFrame();
                // The wheel placements already reflect the horizontal axis.
                if(p.id==1729&&!truck.block)child.rotate(60*(truck.time%6));
            }
            if(id==4581&&opponent!=null){
                if(p.id==4580)child.rotate(opponent.wheel);
                if(p.id==3193){
                    if(opponent.manFrame==0)continue;
                    child.scale(opponent.manFace,1);
                    f=opponent.manFrame;t=opponent.manAge;
                }
            }
            if(p.id==3923)t=Math.min(t,35);
            if(id==3269&&boss!=null){
                if(p.id==3193){f=boss.manFrame;t=boss.manTime;}
                if(p.id==3206)t=boss.stoneTime;
                if(p.id==3215)t=boss.wheelTime;
            }
            // Parent transforms act on the child's result, including signed offsets.
            short[] add=p.offset;
            // Filtered placements in this display list never nest.
            float[] color=p.filter!=null?p.filter:inactive(id,p)?MONO:matrix;
            if(p.shadow!=0&&shadow==0)shade(p.id,f,t,depth+1,alpha*p.a,p.shadow);
            if(add==null)render(p.id,f,t,depth+1,r*p.r,g*p.g,b*p.b,alpha*p.a,dr,dg,db,da,color);
            else render(p.id,f,t,depth+1,r*p.r,g*p.g,b*p.b,alpha*p.a,
                dr+r*add[0]/255f,dg+g*add[1]/255f,db+b*add[2]/255f,da+alpha*add[3]/255f,color);
        }
        active=inherited;
    }
    static float clamp(float v){return Math.max(0,Math.min(1,v));}
}
