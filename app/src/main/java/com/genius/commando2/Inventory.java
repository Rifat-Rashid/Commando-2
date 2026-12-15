package com.genius.commando2;

import com.badlogic.gdx.graphics.Color;

/** The same panel is placed on the mission picker and in the victory clip. */
final class Inventory {
    private static final Color NAME=new Color(0xff9900ff), AMMO=new Color(0xffcc00ff), LOCKED=new Color(0x9fb482ff);
    private final CommandoGame g;
    private int tab,changed,hints;
    Inventory(CommandoGame game){g=game;}

    void open(int unlock){
        tab=0;changed=g.screen==62?119:0;hints=0;
        if(unlock>0)for(int i=0;i<9;i++)
            for(int w:g.weapons.tabs[i])if(g.weapons.level[w]==unlock)hints|=1<<i;
    }
    void restore(){
        int[] slots=g.loadout;
        slots[0]=1;slots[1]=15;
        for(int i=2;i<6;i++)slots[i]=0;
        // Keep valid saved equipment, including optional items in former starter slots.
        for(int i=2;i<8;i++){
            int slot=i%6;
            int id=g.prefs.getInteger("w"+g.slot+"-"+slot,0);
            if(id>0&&id<g.weapons.name.length&&g.weapons.name[id]!=null&&g.weapons.level[id]<=g.progress[g.slot])
                equip(id,slot);
        }
    }
    private void equip(int w,int preferred){
        int free=-1;
        for(int i=0;i<6;i++){
            if(g.loadout[i]==w)return;
            if(g.loadout[i]==0&&free<0)free=i;
        }
        if(preferred>=2&&g.loadout[preferred]==0)free=preferred;
        if(free>=0)g.loadout[free]=w;
    }
    void save(boolean start){
        int[] slots=g.loadout;
        if(start&&(slots[2]|slots[3]|slots[4]|slots[5])==0)
            System.arraycopy(CommandoGame.DEFAULT,0,slots,0,6);
        for(int i=0;i<6;i++)g.prefs.putInteger("w"+g.slot+"-"+i,slots[i]);
        g.save();
    }

    void tap(float x,float y){
        if(x>=13&&x<247&&y>=34&&y<64){
            tab=(int)((x-13)/26);changed=g.clock;
            hints&=~(1<<tab);
        }else if(x>=18&&x<266&&y>=66&&y<311){
            int row=(int)((y-66)/49);
            int[] group=g.weapons.tabs[tab];
            if(row>=group.length)return;
            int w=group[row];
            if(g.weapons.level[w]>g.progress[g.slot])return;
            equip(w,-1);
        }else if(x>=272&&x<387&&y>=124&&y<313){
            int slot=2+(int)((y-124)/47.5f);
            if(g.loadout[slot]==0)return;
            g.loadout[slot]=0;
        }else return;
        g.audio.play(91);
    }

    void draw(float x,float y){
        Art a=g.art;
        a.draw(271,1,0,x,y);
        a.draw(290,tab+1,0,x+13+26*tab,y+40);
        for(int i=0;i<9;i++)if((hints&(1<<i))!=0)
            a.draw(622,0,g.clock,x+31+26*i,y+30);
        int level=g.progress[g.slot],age=Math.max(0,g.clock-changed);
        int[] group=g.weapons.tabs[tab];
        for(int i=0;i<group.length;i++){
            int w=group[i];
            float left=x+18,top=y+66+i*49;
            boolean locked=g.weapons.level[w]>level;
            a.draw(292,1,0,left,top);
            a.item(w,left+30,top+22,locked,age<2);
            if(g.weapons.level[w]==level)a.draw(372,0,age,left+5,top+5);
            String name=locked?"LOCKED":g.weapons.name[w];
            // Leave room for the wider icons in the later tabs.
            float label=w==59?124:w>=24?104:62;
            g.text(name,left+label,top+6,name.length()>22?.77f:.86f,locked?LOCKED:NAME);
            if(locked)g.text("??? / ???",left+153,top+25,.8f,LOCKED);
            else{
                a.draw(2001,1,0,left+150,top+26);
                g.text("/",left+179,top+25,.85f,AMMO);
                a.draw(2001,1,0,left+183,top+26);
            }
        }
        for(Art.Part p:a.clips[378].frames[0])if(p.id==367){
            int w=g.loadout[p.name.charAt(5)-'0'];
            if(w!=0)a.draw(367,w,0,x+p.m.m02,y+p.m.m12);
        }
        a.draw(377,0,g.clock,x+20,y+11);
    }
}
