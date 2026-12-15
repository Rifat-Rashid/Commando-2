package com.genius.commando2;

import com.badlogic.gdx.math.Affine2;
import static java.lang.Math.*;

/** The rocket's moving targets use their entire current pose, including the operator. */
final class MountContact {
    private final Art.Clip[] clips;
    private final Affine2[] stack=new Affine2[9];
    private float px,py,left,top,right,bottom;
    private boolean point;

    MountContact(Art art){
        clips=art.clips;
        for(int i=0;i<stack.length;i++)stack[i]=new Affine2();
    }

    boolean touches(int symbol,int frame,int age,float l,float t,float r,float b){
        point=l==r&&t==b;
        px=l;py=t;
        left=top=Float.POSITIVE_INFINITY;
        right=bottom=Float.NEGATIVE_INFINITY;
        boolean inside=visit(symbol,frame,age,0);
        return point?inside:l<=right&&r>=left&&t<=bottom&&b>=top;
    }

    private boolean visit(int id,int frame,int age,int depth){
        Affine2 m=stack[depth];
        // Unpainted collision shapes and the rectangular clipping path.
        if(id==921)return box(m,0,0,21,58);
        if(id==1841)return box(m,0,0,35,35);
        if(id==3)return box(m,-12,-25.95f,83,49.05f);
        // The bitmaps are flipped inside these paths. Keep the original edge directions.
        if(id==6576)return box(m,0,0,54,14);
        if(id==6644)return box(m,-31,-6,22,7);
        if(id==6590){
            if(!point)return box(m,-4,-24.7f,113.9f,48.8f);
            // This slanted plate has its four corners rounded to stage twips.
            float x=round((px-m.m02)*20)-51,y=round((py-m.m12)*20)+494;
            float u=x*1233+y*131,v=y*2227-x*237;
            int det=2227*1233+131*237;
            return u>0&&u<=det&&v>=0&&v<det;
        }
        Art.Clip clip=clips[id];
        if(clip.data!=null)return box(m,0,0,clip.w,clip.h);
        int n=clip.frames.length;
        if(frame==0)frame=clip.hold?1:1+age%n;
        Art.Part[] parts=clip.frames[frame-1];
        for(int i=0;i<parts.length;i++){
            Art.Part p=parts[i];
            stack[depth+1].setToProduct(m,p.m);
            int time=clip.childAge(id,frame,age,p);
            int child=p.id==6591||p.id==6662||p.id==6645?age+1:0;
            boolean hit=visit(p.id,child,time,depth+1);
            if(p.span>=0){
                // Area tests include the bounds of the mask and unclipped children.
                if(point&&!hit)i+=p.span;
            }else if(hit)return true;
        }
        return false;
    }

    private boolean box(Affine2 m,float l,float t,float r,float b){
        if(point){
            // Filled paths include the right and top edges at 1/20 pixel resolution.
            float dx=px-m.m02,dy=py-m.m12,det=m.det();
            if(det==0)return false;
            float x=(m.m11*dx-m.m01*dy)/det,y=(m.m00*dy-m.m10*dx)/det;
            return round(x*20)>l*20&&round(x*20)<=r*20&&round(y*20)>=t*20&&round(y*20)<b*20;
        }
        float x=m.m02+l*m.m00+t*m.m01,y=m.m12+l*m.m10+t*m.m11;
        float u=(r-l)*m.m00,v=(b-t)*m.m01,w=(r-l)*m.m10,h=(b-t)*m.m11;
        left=min(left,x+min(u,0)+min(v,0));
        right=max(right,x+max(u,0)+max(v,0));
        top=min(top,y+min(w,0)+min(h,0));
        bottom=max(bottom,y+max(w,0)+max(h,0));
        return false;
    }
}
