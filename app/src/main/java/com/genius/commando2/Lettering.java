package com.genius.commando2;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;

/** Three menu faces. Coordinates are stage pixels, with y at the baseline. */
final class Lettering {
    private static final Color EMPTY=new Color(0xd9a269ff), SAVED=new Color(0x3c1c11ff),
        GOLD=new Color(0xffcc00ff), INK=new Color(0x35291cff), CREDIT=new Color(0x241102ff);
    private static final Color GLOW=new Color(0xac9a7bff);
    final Face impact,keys,inventory;
    final ProfileBevel bevel=new ProfileBevel();

    Lettering(){
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Gdx.files.internal("letters.bin").read()))){
            impact=new Face(in,5,false);
            keys=new Face(in,5,true);
            inventory=new Face(in,3,false);
        }catch(IOException e){throw new RuntimeException(e);}
    }
    void upload(){
        impact.upload(false);
        keys.upload(false);
        inventory.upload(true);
    }
    void dispose(){
        bevel.clear();impact.dispose();keys.dispose();inventory.dispose();
    }
    void slot(SpriteBatch batch,int slot,String name,float x,float y){
        boolean empty=name.isEmpty();
        String label=empty?"EMPTY SAVE SLOT":name;
        bevel.name(batch,slot,impact,label,x+164,y+49);
        impact.draw(batch,label,x+164,y+49,25,181,.5f,empty?EMPTY:SAVED);
    }
    void draft(SpriteBatch batch,String name){
        impact.shadowed(batch,name,322,254,20,181,.5f,GOLD);
    }
    void key(SpriteBatch batch,String name,int row){
        keys.shadowed(batch,name,266,88+40*row,14,94,.5f,INK);
    }
    void credit(SpriteBatch batch){
        impact.draw(batch,"\u00a9 Copyright 2008 Miniclip Ltd",411.95f,377.3f,11,141,0,CREDIT);
    }
    private static final class Glyph {
        int x,y,dx,dy,w,h,advance,xSoft,ySoft;
        short[] pairs;
        TextureRegion region,soft;
    }
    static final class Face {
        private final Glyph[] glyphs=new Glyph[160];
        private final String extra;
        private final int width,height,em,widthPx;
        private final boolean glow;
        private byte[] alpha;
        private Texture texture,softTexture;
        private int border;

        Face(DataInputStream in,int widthPx,boolean glow)throws IOException{
            this.widthPx=widthPx;this.glow=glow;
            width=in.readUnsignedShort();height=in.readUnsignedShort();em=in.readUnsignedByte();
            int count=in.readUnsignedByte();
            extra=in.readUTF();
            for(int i=0;i<count;i++){
                Glyph g=glyphs[in.readUnsignedByte()]=new Glyph();
                g.x=in.readUnsignedShort();g.y=in.readUnsignedShort();
                g.dx=in.readByte();g.dy=in.readByte();
                g.w=in.readUnsignedByte();g.h=in.readUnsignedByte();
                g.advance=in.readUnsignedShort();
            }
            for(int i=in.readUnsignedShort();i>0;i--){
                Glyph first=glyphs[in.readUnsignedByte()];
                if(first.pairs==null)first.pairs=new short[glyphs.length];
                first.pairs[in.readUnsignedByte()]=in.readShort();
            }
            alpha=new byte[width*height];in.readFully(alpha);
        }
        void upload(boolean pixel){
            // SpriteBatch multiplies its tint by the sampled RGB. GL_ALPHA
            // returns black, so supply a white luminance channel on upload.
            Pixmap map=new Pixmap(width,height,Pixmap.Format.LuminanceAlpha);
            java.nio.ByteBuffer pixels=map.getPixels();
            for(byte a:alpha)pixels.put((byte)255).put(a);
            pixels.rewind();
            texture=CommandoGame.managed(map);
            if(!pixel)texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
            for(Glyph g:glyphs)if(g!=null&&g.w>0){
                g.region=new TextureRegion(texture,g.x,g.y,g.w,g.h);
                g.region.flip(false,true);
            }
        }
        // The source atlas has just a one-pixel gutter. Give filtered glyphs
        // separate padded cells so the blur cannot sample a neighboring letter.
        private void soften(float size){
            int kernel=Math.round(widthPx*em/size)|1;
            border=kernel/2+1;
            int x=0,y=0,row=0;
            for(Glyph g:glyphs)if(g!=null&&g.w>0){
                int w=g.w+2*border,h=g.h+2*border;
                if(x+w>512){x=0;y+=row;row=0;}
                g.xSoft=x;g.ySoft=y;
                x+=w;row=Math.max(row,h);
            }
            int height=y+row;
            byte[] pixels=new byte[512*height];
            for(Glyph g:glyphs)if(g!=null&&g.w>0)
                for(int i=0;i<g.h;i++)
                    System.arraycopy(alpha,(g.y+i)*width+g.x,pixels,(g.ySoft+border+i)*512+g.xSoft+border,g.w);
            // Profile names reuse the 50 px Impact coverage after the dialog closes.
            if(em!=50)alpha=null;
            SoftMask.blur(pixels,512,height,kernel,glow?3:1);
            Pixmap map=new Pixmap(512,height,glow?Pixmap.Format.LuminanceAlpha:Pixmap.Format.Alpha);
            java.nio.ByteBuffer data=map.getPixels();
            if(glow)for(byte a:pixels)data.put((byte)255).put(a);
            else data.put(pixels);
            data.rewind();
            softTexture=CommandoGame.managed(map);
            softTexture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
            for(Glyph g:glyphs)if(g!=null&&g.w>0){
                g.soft=new TextureRegion(softTexture,g.xSoft,g.ySoft,g.w+2*border,g.h+2*border);
                g.soft.flip(false,true);
            }
        }
        void dispose(){
            CommandoGame.release(texture);
            if(softTexture!=null)CommandoGame.release(softTexture);
        }

        // Printable ASCII has direct indices. Additional characters follow it.
        private int code(char c){
            if(c<127)return c;
            int i=extra.indexOf(c);
            return i<0?0:127+i;
        }
        private int index(char c){
            int i=code(c);
            return glyphs[i]!=null?i:'?';
        }
        String name(String input){
            StringBuilder out=new StringBuilder(12);
            for(int i=0;i<input.length()&&out.length()<12;i++){
                char c=input.charAt(i);
                if(glyphs[code(c)]!=null)out.append(c);
            }
            return out.toString().trim();
        }
        private int advance(Glyph g,String text,int i){
            return g.advance+(g.pairs!=null&&i+1<text.length()?g.pairs[index(text.charAt(i+1))]:0);
        }
        float width(String text,float size){
            int total=0;
            for(int i=0;i<text.length();i++)total+=advance(glyphs[index(text.charAt(i))],text,i);
            return total*size/20480f;
        }
        // Lettering uses 50 samples per em for this 25 px field.
        // Composite before filtering so adjacent letters share one silhouette.
        byte[] slotMask(String text){
            int stride=ProfileBevel.NAME_WIDTH;
            byte[] mask=new byte[stride*ProfileBevel.NAME_HEIGHT];
            float length=width(text,25),sx=length>181?181/length:1;
            float pen=stride/2f-Math.min(length,181);
            for(int i=0;i<text.length();i++){
                Glyph g=glyphs[index(text.charAt(i))];
                float left=pen+g.dx*sx;
                for(int v=0;v<g.h;v++)for(int x=(int)left;x<=left+g.w*sx;x++){
                    float src=(x+.5f-left)/sx-.5f;
                    int u=(int)Math.floor(src);
                    int j=(g.y+v)*width+g.x+u;
                    int a=u>=0&&u<g.w?alpha[j]&255:0;
                    int b=u>=-1&&u+1<g.w?alpha[j+1]&255:0;
                    int c=Math.round(a+(b-a)*(src-u));
                    int k=(ProfileBevel.BASELINE+g.dy+v)*stride+x;
                    mask[k]=(byte)(c+((255-c)*(mask[k]&255)+127)/255);
                }
                pen+=advance(g,text,i)*sx*50/20480f;
            }
            return mask;
        }
        void shadowed(SpriteBatch batch,String text,float x,float baseline,float size,float limit,float align,Color color){
            if(text.isEmpty())return;
            if(softTexture==null)soften(size);
            float offset=glow?0:widthPx*.707107f;
            draw(batch,text,x+offset,baseline+offset,size,limit,align,glow?GLOW:Color.BLACK,true);
            draw(batch,text,x,baseline,size,limit,align,color);
        }
        void draw(SpriteBatch batch,String text,float x,float baseline,float size,float limit,float align,Color color){
            draw(batch,text,x,baseline,size,limit,align,color,false);
        }
        private void draw(SpriteBatch batch,String text,float x,float baseline,float size,float limit,float align,Color color,boolean soft){
            float length=width(text,size);
            float horizontal=length>limit?size*limit/length:size;
            float sx=horizontal/em,sy=size/em;
            float pen=x-align*Math.min(length,limit);
            batch.setColor(color);
            for(int i=0;i<text.length();i++){
                Glyph g=glyphs[index(text.charAt(i))];
                if(g.region!=null){
                    int pad=soft?border:0;
                    batch.draw(soft?g.soft:g.region,pen+(g.dx-pad)*sx,baseline+(g.dy-pad)*sy,
                            (g.w+2*pad)*sx,(g.h+2*pad)*sy);
                }
                pen+=advance(g,text,i)*horizontal/20480f;
            }
        }
    }
}
