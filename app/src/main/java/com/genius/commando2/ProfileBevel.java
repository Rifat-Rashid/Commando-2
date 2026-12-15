package com.genius.commando2;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Affine2;
import java.io.IOException;

/** Zero-blur outer bevels on the name and portrait in a save slot. */
final class ProfileBevel {
    static final int NAME_WIDTH=384,NAME_HEIGHT=80,BASELINE=60;
    private final TextureRegion[] edges=new TextureRegion[6];
    private final String[] names=new String[4];

    // Both gradients have a transparent middle stop. Sample the silhouette
    // two stage pixels away at 45 degrees in opposite directions.
    static int color(int difference,boolean portrait){
        int value=Math.min(255,Math.abs(difference));
        if(!portrait)value=Math.round(value*(204/256f)*(204/256f));
        if(value==0)return 0;
        int mid=portrait?0x531005:0;
        int end=portrait?(difference>0?0x531005:0xd9a269):(difference>0?0x824e00:0xffffff);
        int rgb=0;
        for(int shift=0;shift<=16;shift+=8){
            int a=mid>>shift&255,b=end>>shift&255;
            rgb|=((a*(255-value)+b*value+127)/255)<<shift;
        }
        return (rgb<<8)|value;
    }
    private static int sample(byte[] pixels,int i,int step,int stride,float t){
        float a=pixels[i]&255,b=pixels[i+step]&255;
        float c=pixels[i+stride]&255,d=pixels[i+step+stride]&255;
        return Math.round((a+(b-a)*t)*(1-t)+(c+(d-c)*t)*t);
    }
    static int[] filter(byte[] mask,int width,boolean portrait){
        int[] rgba=new int[mask.length];
        float offset=portrait?1.414214f:2.828427f;
        int n=(int)offset;
        for(int y=n+1;y<mask.length/width-n-1;y++)for(int x=n+1;x<width-n-1;x++){
            int i=y*width+x;
            int a=sample(mask,i+n*(width+1),1,width,offset-n);
            int b=sample(mask,i-n*(width+1),-1,-width,offset-n);
            rgba[i]=color(a-b,portrait);
        }
        return rgba;
    }
    private static TextureRegion upload(byte[] mask,int width,boolean portrait){
        Pixmap p=new Pixmap(width,mask.length/width,Pixmap.Format.RGBA8888);
        java.nio.ByteBuffer data=p.getPixels();
        for(int c:filter(mask,width,portrait))data.put((byte)(c>>24)).put((byte)(c>>16)).put((byte)(c>>8)).put((byte)c);
        data.rewind();
        Texture tex=CommandoGame.managed(p);
        tex.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        TextureRegion edge=new TextureRegion(tex);
        edge.flip(false,true);
        return edge;
    }
    void name(SpriteBatch batch,int slot,Lettering.Face face,String text,float x,float y){
        if(!text.equals(names[slot])){
            if(edges[slot]!=null)CommandoGame.release(edges[slot].getTexture());
            edges[slot]=upload(face.slotMask(text),NAME_WIDTH,false);
            names[slot]=text;
        }
        batch.setColor(Color.WHITE);
        batch.draw(edges[slot],x-NAME_WIDTH/4f,y-BASELINE/2f,NAME_WIDTH/2f,NAME_HEIGHT/2f);
    }
    void portrait(Art art,int sex,float x,float y){
        int index=4+sex;
        if(edges[index]==null)edges[index]=upload(portraitMask(art,sex),44,true);
        art.batch.setColor(Color.WHITE);
        art.batch.draw(edges[index],x-6,y-6);
    }
    // Each portrait has three flipped or quarter-turned lossless pieces.
    private static byte[] portraitMask(Art art,int sex){
        byte[] mask=new byte[44*74];
        Art.Clip shape=art.clips[art.clips[179].frames[sex][0].id];
        for(Art.Part p:shape.frames[0]){
            Pixmap image;
            try{image=art.decode(art.clips[p.id]);}catch(IOException e){throw new IllegalStateException(e);}
            try{
                Affine2 m=p.m;
                for(int v=0;v<image.getHeight();v++)for(int u=0;u<image.getWidth();u++){
                    int x=(int)(6+m.m02+m.m00*(u+.5f)+m.m01*(v+.5f));
                    int y=(int)(6+m.m12+m.m10*(u+.5f)+m.m11*(v+.5f));
                    int i=y*44+x,a=image.getPixel(u,v)&255;
                    mask[i]=(byte)(a+((255-a)*(mask[i]&255)+127)/255);
                }
            }finally{image.dispose();}
        }
        return mask;
    }
    void clear(){
        for(int i=0;i<edges.length;i++)if(edges[i]!=null){
            CommandoGame.release(edges[i].getTexture());
            edges[i]=null;
        }
        java.util.Arrays.fill(names,null);
    }
}
