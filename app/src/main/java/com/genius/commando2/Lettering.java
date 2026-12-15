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
    private static final Color SHADE=new Color(0x00000072);
    final Face impact,keys,inventory;

    Lettering(){
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Gdx.files.internal("letters.bin").read()))){
            impact=new Face(in);
            keys=new Face(in);
            inventory=new Face(in);
        }catch(IOException e){throw new RuntimeException(e);}
    }
    void upload(){
        impact.upload(false);
        keys.upload(false);
        inventory.upload(true);
    }
    void dispose(){
        impact.dispose();keys.dispose();inventory.dispose();
    }
    void slot(SpriteBatch batch,String name,float x,float y){
        boolean empty=name.isEmpty();
        impact.draw(batch,empty?"EMPTY SAVE SLOT":name,x+164,y+49,25,181,.5f,empty?EMPTY:SAVED);
    }
    void draft(SpriteBatch batch,String name){
        impact.shadowed(batch,name,322,254,20,181,.5f,GOLD);
    }
    void key(SpriteBatch batch,String name,int row){
        keys.draw(batch,name,266,88+40*row,14,94,.5f,INK);
    }
    void credit(SpriteBatch batch){
        impact.draw(batch,"\u00a9 Copyright 2008 Miniclip Ltd",411.95f,377.3f,11,141,0,CREDIT);
    }
    private static final class Glyph {
        int x,y,dx,dy,w,h,advance;
        short[] pairs;
        TextureRegion region;
    }
    static final class Face {
        private final Glyph[] glyphs=new Glyph[160];
        private final String extra;
        private final int width,height,em;
        private byte[] alpha;
        private Texture texture;

        Face(DataInputStream in)throws IOException{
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
            alpha=null;
            texture=CommandoGame.managed(map);
            if(!pixel)texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
            for(Glyph g:glyphs)if(g!=null&&g.w>0){
                g.region=new TextureRegion(texture,g.x,g.y,g.w,g.h);
                g.region.flip(false,true);
            }
        }
        void dispose(){CommandoGame.release(texture);}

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
        void shadowed(SpriteBatch batch,String text,float x,float baseline,float size,float limit,float align,Color color){
            draw(batch,text,x+1.5f,baseline+1.5f,size,limit,align,SHADE);
            draw(batch,text,x,baseline,size,limit,align,color);
        }
        void draw(SpriteBatch batch,String text,float x,float baseline,float size,float limit,float align,Color color){
            float length=width(text,size);
            float horizontal=length>limit?size*limit/length:size;
            float sx=horizontal/em,sy=size/em;
            float pen=x-align*Math.min(length,limit);
            batch.setColor(color);
            for(int i=0;i<text.length();i++){
                Glyph g=glyphs[index(text.charAt(i))];
                if(g.region!=null)batch.draw(g.region,pen+g.dx*sx,baseline+g.dy*sy,g.w*sx,g.h*sy);
                pen+=advance(g,text,i)*horizontal/20480f;
            }
        }
    }
}
