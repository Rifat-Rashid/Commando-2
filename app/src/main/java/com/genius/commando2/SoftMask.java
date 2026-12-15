package com.genius.commando2;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;

/** Single-pass box filters used by the menu artwork and lettering. */
final class SoftMask {
    private SoftMask(){}

    // One horizontal and one vertical sum. The even two-pixel box has
    // half a sample at each end. Input has transparent padding on all sides.
    static void blur(byte[] a,int w,int h,int width,int strength){
        int r=width/2,weight=(width&1)==0?2:1;
        int divisor=width*width*weight*weight;
        short[] row=new short[a.length];
        for(int y=0;y<h;y++){
            int sum=0;
            for(int x=0,i=y*w;x<w;x++,i++){
                if(x+r<w)sum+=a[i+r]&255;
                if(x>r)sum-=a[i-r-1]&255;
                int v=sum*weight;
                if(weight==2){
                    if(x>=r)v-=a[i-r]&255;
                    if(x+r<w)v-=a[i+r]&255;
                }
                row[i]=(short)v;
            }
        }
        for(int x=0;x<w;x++){
            int sum=0;
            for(int y=0,i=x;y<h;y++,i+=w){
                if(y+r<h)sum+=row[i+r*w];
                if(y>r)sum-=row[i-(r+1)*w];
                int v=sum*weight;
                if(weight==2){
                    if(y>=r)v-=row[i-r*w];
                    if(y+r<h)v-=row[i+r*w];
                }
                a[i]=(byte)Math.min(255,(v*strength+divisor/2)/divisor);
            }
        }
    }

    static TextureRegion shadow(Pixmap image,int width){
        int pad=1+width/2;
        int w=image.getWidth()+2*pad,h=image.getHeight()+2*pad;
        byte[] alpha=new byte[w*h];
        for(int y=pad;y<h-pad;y++)for(int x=pad;x<w-pad;x++)
            alpha[y*w+x]=(byte)image.getPixel(x-pad,y-pad);
        blur(alpha,w,h,width,1);
        Pixmap p=new Pixmap(w,h,Pixmap.Format.Alpha);
        try{
            p.getPixels().put(alpha).rewind();
            Texture t=new Texture(p);
            t.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
            TextureRegion region=new TextureRegion(t);
            region.flip(false,true);
            return region;
        }finally{p.dispose();}
    }
}
