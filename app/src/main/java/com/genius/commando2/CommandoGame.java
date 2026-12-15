package com.genius.commando2;
import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.Align;
import static com.badlogic.gdx.Input.Keys.*;

public final class CommandoGame extends ApplicationAdapter {
    SpriteBatch batch;
    BitmapFont font;
    Art art;
    GameAudio audio;
    Preferences prefs;
    Texture white,button,staticTile;
    int dialogStart;
    final int[] slotFrame=new int[4];
    final Color nameInk=new Color(0x3c1c11ff);
    boolean skipHints;
    float scale,left,top,margin,elapsed;
    int screen=1,clock,dialog,slot,quality,tab,chosen,sex,mission=1,difficulty;
    boolean paused,music,sound;
    String draft="COMMANDO",nameError="";
    // All twelve mission choices are available for new profiles.
    static final int INITIAL_PROGRESS=12;
    final String[] names=new String[4];
    final int[] characters=new int[4],progress=new int[4],loadout={1,15,22,30,37,43};
    int movement=-1,shoot=-1,binding=-1,advance=-1;
    final int[] keys={W,S,A,D,Q,E};
    final int[] defaults=keys.clone();
    final String[] keyNames=new String[6];
    void configure(){
        for(int i=0;i<6;i++){
            keyNames[i]=Input.Keys.toString(keys[i]);
            prefs.putInteger("key"+i,keys[i]);
        }
        art.quality(quality);
        audio.settings(sound,music);
        prefs.flush();
    }
    float mx,my,tx,ty;
    boolean jump;
    final RunKeys runKeys=new RunKeys();

    // Keep key transitions until the simulation consumes them. Some keyboards
    // send a stream of down/up pairs instead of a single held key.
    static final class RunKeys {
        // Each direction has independent bits for the binding and its arrow key.
        private static final int LEFT_KEYS=1|2, RIGHT_KEYS=4|8;
        private int held, direction, lastPress, through;
        void press(int bit,int tick){
            if((held&bit)!=0)return;
            int next=(bit&LEFT_KEYS)!=0?-1:1;
            boolean repeating=next==direction&&tick-lastPress<=4;
            held|=bit;
            direction=next;
            lastPress=tick;
            // Buffer one tick for a short tap. Bridge rapid pairs for at most
            // three ticks (86 ms at 35 Hz). Long holds stop on key-up.
            through=tick+(repeating?3:1);
        }
        void release(int bit){
            held&=~bit;
        }
        int move(int tick){
            if(held==0)return tick<=through?direction:0;
            if((held&LEFT_KEYS)==0)return 1;
            if((held&RIGHT_KEYS)==0)return -1;
            return direction;
        }
        void clear(){held=direction=lastPress=through=0;}
    }
    int runBit(int key){
        if(key==keys[2])return 1;
        if(key==keys[3])return 4;
        if(key==LEFT)return 2;
        if(key==RIGHT)return 8;
        return 0;
    }
    void clearControls(){runKeys.clear();movement=shoot=-1;jump=false;}
    Battle battle;
    Weapons weapons;

    @Override public void create(){
        batch=new SpriteBatch();
        font=new BitmapFont(true);
        font.setUseIntegerPositions(false);
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        Pixmap pix=new Pixmap(128,128,Pixmap.Format.RGBA8888);
        pix.setColor(1,1,1,1);pix.fill();white=new Texture(pix);
        pix.setBlending(Pixmap.Blending.None);
        pix.setColor(0);pix.fill();pix.setColor(0xf7db97ca);pix.fillCircle(64,64,62);
        pix.setColor(0x191811b8);pix.fillCircle(64,64,59);button=new Texture(pix);pix.dispose();
        button.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        Pixmap grain=new Pixmap(128,128,Pixmap.Format.RGBA8888);
        java.util.Random noise=new java.util.Random(35);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            int v=noise.nextInt(226);
            grain.drawPixel(x,y,v*0x01010100|255);
        }
        staticTile=new Texture(grain);grain.dispose();
        staticTile.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
        prefs=Gdx.app.getPreferences("userSave_file");
        for(int i=0;i<4;i++){
            names[i]=prefs.getString("name"+i,"");characters[i]=prefs.getInteger("sex"+i);
            progress[i]=names[i].isEmpty()?0:Math.max(INITIAL_PROGRESS,prefs.getInteger("progress"+i));
        }
        slot=prefs.getInteger("slot",0);
        music=prefs.getBoolean("music",true);sound=prefs.getBoolean("sound",true);quality=prefs.getInteger("quality",2);
        art=new Art(batch);audio=new GameAudio();audio.settings(sound,music);audio.music(9);
        for(int i=0;i<6;i++)keys[i]=prefs.getInteger("key"+i,keys[i]);
        configure();
        weapons=new Weapons();battle=new Battle(this);
        Gdx.input.setCatchKey(BACK,true);
        Gdx.input.setInputProcessor(new InputAdapter(){
            public boolean keyDown(int key){
                if(screen==21&&binding>=0){
                    if(key!=BACK&&key!=ESCAPE&&key!=P&&key>0&&Input.Keys.toString(key)!=null){
                        for(int i=0;i<6;i++)if(keys[i]==key)keys[i]=keys[binding];
                        keys[binding]=key;configure();
                    }
                    binding=-1;return true;
                }
                if(key==BACK||key==ESCAPE||key==P){back();return true;}
                if(screen==0){
                    if(paused)return true;
                    int bit=runBit(key);
                    if(bit!=0)runKeys.press(bit,clock);
                    if(key==keys[0]||key==UP||key==SPACE)jump=true;
                    if(key==keys[4]||key==keys[5])battle.swap(key==keys[4]?-1:1);
                }else if(key==ENTER){if(dialog==14)tap(300,256);else if(dialog==4)tap(350,280);else if(dialog!=0)return true;
                    else if(screen==1)go(11);else if(screen==11)select();else tap(450,375);}
                return true;
            }
            public boolean keyUp(int key){
                runKeys.release(runBit(key));
                return true;
            }
            public boolean touchDown(int x,int y,int id,int btn){
                float u=(x-left)/scale,v=(y-top)/scale;
                if(screen!=0){tap(u,v);return true;}
                if(paused){
                    if(v>235&&v<290){audio.resume();paused=false;go(40);audio.music(9);}
                    else back();
                }else if(v<80&&u<65-margin)back();
                else if(v<70&&u>455+margin)battle.swap(1);
                else if(v>270&&u<150-margin){movement=id;mx=u;my=v;}
                else if(v>270&&u>490+margin){jump=true;}
                else{shoot=id;tx=u;ty=v;}
                return true;
            }
            public boolean touchDragged(int x,int y,int id){
                if(id==movement){mx=(x-left)/scale;my=(y-top)/scale;}
                if(id==shoot){tx=(x-left)/scale;ty=(y-top)/scale;}
                return true;
            }
            public boolean touchUp(int x,int y,int id,int btn){
                if(id==movement)movement=-1;if(id==shoot)shoot=-1;return true;
            }
            public boolean touchCancelled(int x,int y,int id,int btn){return touchUp(x,y,id,btn);}
            public boolean scrolled(float x,float y){if(screen==0)battle.swap(y<0?-1:1);return true;}
        });
    }
    void go(int state){
        if(screen==74&&state!=74)art.setPhoto(null);
        if(screen==0){audio.stop(109);audio.stop(77);}
        clock=0;binding=advance=-1;art.endClock=-1;screen=state;dialog=0;clearControls();
        if(state==11){java.util.Arrays.fill(slotFrame,1);chooseProfile();}
        if(state==40&&prefs.getBoolean("hints"+slot,true)){
            skipHints=false;
            openDialog(14);
        }
    }
    void openDialog(int frame){dialogStart=clock;dialog=frame;}
    void restoreSelection(){
        if(!names[slot].isEmpty())return;
        for(int i=0;i<4;i++)if(!names[i].isEmpty()){slot=i;return;}
        slot=0;
    }
    void chooseProfile(){
        restoreSelection();
        if(names[slot].isEmpty())newPlayer();
    }
    void back(){
        if(dialog!=0){dialog=0;restoreSelection();return;}
        if(screen==0){
            paused=!paused;clearControls();
            if(paused)audio.pause();else audio.resume();
        }else if(screen==1)Gdx.app.exit();
        else {go(screen==40?11:1);audio.music(9);}
    }
    void save(){
        prefs.putInteger("slot",slot).putString("name"+slot,names[slot]).putInteger("sex"+slot,characters[slot])
             .putInteger("progress"+slot,progress[slot]).putBoolean("music",music).putBoolean("sound",sound).putInteger("quality",quality).flush();
    }
    void newPlayer(){
        openDialog(4);sex=0;nameError="";
        draft="COMMANDO";
        for(int i=2;java.util.Arrays.asList(names).contains(draft);i++)draft="COMMANDO "+i;
    }
    void select(){
        if(names[slot].isEmpty()){newPlayer();return;}
        sex=characters[slot];mission=1;difficulty=0;
        for(int i=0;i<6;i++)loadout[i]=prefs.getInteger("w"+slot+"-"+i,DEFAULT[i]);
        chosen=1;tab=0;go(40);save();
    }
    static final int[] DEFAULT={1,15,22,30,37,43};
    void tap(float x,float y){
        if(dialog==14){
            if(x>=140&&x<=343&&y>=271&&y<=304){
                audio.play(91);skipHints=!skipHints;
            }else if(x>=252&&x<=349&&y>=234&&y<271){
                audio.play(53);
                if(skipHints)prefs.putBoolean("hints"+slot,false).flush();
                dialog=0;
            }
            return;
        }
        audio.play(53);
        if(dialog!=0){
            if(dialog==4&&x>=188&&x<=409&&y>125&&y<226){sex=x>295?1:0;return;}
            if(dialog==4&&x>=215&&x<410&&y>=226&&y<269){
                Gdx.input.getTextInput(new Input.TextInputListener(){
                    public void input(String s){s=s.replaceAll("[^a-zA-Z0-9 _-]","").trim();nameError="";draft=s.substring(0,Math.min(14,s.length()));}
                    public void canceled(){}
                },"Create new character",draft,"Name");return;
            }
            if(x>=195&&x<=400&&y>=(dialog==4?269:245)&&y<(dialog==4?304:280)){
                if(x>295&&x<430){
                    if(dialog==4){
                        if(draft.length()<2){nameError="Use at least two characters";return;}
                        if(java.util.Arrays.asList(names).contains(draft)){nameError="Name already in use";return;}
                        names[slot]=draft;characters[slot]=sex;progress[slot]=INITIAL_PROGRESS;save();select();return;
                    }
                    names[slot]="";characters[slot]=progress[slot]=0;prefs.remove("hints"+slot);
                    for(int i=0;i<6;i++)prefs.remove("w"+slot+"-"+i);
                    save();dialog=0;chooseProfile();return;
                }
                dialog=0;restoreSelection();
            }
            return;
        }
        switch(screen){
            case 1:
                if(x>=202&&x<=390&&y>=252&&y<=394)go(y<305?11:y<348?21:30);
                break;
            case 11:
                if(x<0||x>590)break;
                if(x<365){
                    if(y<58||y>=378)break;
                    int i=(int)((y-58)/80);
                    if(!names[i].isEmpty()){
                        if(i==slot)select();else slot=i;
                    }
                }
                else if(y<250)select();
                else if(y<300)go(1);
                else if(y<348){for(int i=0;i<4;i++)if(names[i].isEmpty()){slot=i;newPlayer();break;}}
                else if(!names[slot].isEmpty())openDialog(9);
                break;
            case 21:
                if(x>=211&&x<320&&y>=65&&y<302){binding=(int)((y-65)/40);break;}
                binding=-1;
                if(y>330){if(x<300)go(1);else{sound=music=true;quality=2;System.arraycopy(defaults,0,keys,0,6);}}
                else if(x>350){if(y<155)sound=x<410;else if(y<245)music=x<410;else quality=x<427?0:x<497?1:2;}
                configure();save();break;
            case 30:go(1);break;
            case 40:
                if(x<0||x>590)break;
                if(x<195){
                    int d=MathUtils.clamp((int)((y-55)/112),0,2),m=MathUtils.clamp((int)((x-22)/39),0,3);
                    if(d*4+m<progress[slot]){mission=m+1;difficulty=d;}
                }else if(y>350){
                    if(x<390)go(11);
                    else{for(int i=0;i<6;i++)prefs.putInteger("w"+slot+"-"+i,loadout[i]);save();go(0);battle.start();}
                }else if(x>462)chosen=MathUtils.clamp((int)((y-45)/46),0,5);
                else if(y<74)tab=MathUtils.clamp((int)((x-209)/26),0,8);
                else{
                    int row=(int)((y-75)/49);
                    if(row>=0&&row<weapons.tabs[tab].length){
                        int w=weapons.tabs[tab][row];
                        if(w>0&&weapons.level[w]<=progress[slot]+1){
                            for(int i=0;i<6;i++)if(loadout[i]==w)loadout[i]=loadout[chosen];
                            loadout[chosen]=w;
                        }
                    }
                }break;
            case 62:
                if(mission==4){if(advance<0)advance=0;break;}
                if(clock<133){clock=133;break;}
                if(advance<0)advance=0;
                break;
            case 87:
                if(art.endClock<0){art.endClock=0;break;}
                if(art.endClock>14){go(1);audio.music(9);}break;
            case 74:audio.music(9);if(x<295)select();else go(1);break;
            default:audio.music(9);select();
        }
    }
    void finish(boolean won){
        if(!won&&batch!=null){
            // Render the last stage before reading it. A swapped back buffer can be empty.
            batch.begin();battle.draw();batch.end();
            Pixmap capture=Pixmap.createFromFrameBuffer(Math.round(left),Math.round(top),Math.round(590*scale),Math.round(400*scale));
            Pixmap photo=new Pixmap(590,400,Pixmap.Format.RGBA8888);
            photo.setBlending(Pixmap.Blending.None);
            photo.drawPixmap(capture,0,0,capture.getWidth(),capture.getHeight(),0,0,590,400);
            capture.dispose();
            art.setPhoto(photo);
        }
        if(won){progress[slot]=Math.max(progress[slot],difficulty*4+mission);save();}
        audio.music(won?10:11);go(won?62:74);
    }
    @Override public void resize(int width,int height){
        scale=Math.min(width/590f,height/400f);left=(width-590*scale)/2;top=(height-400*scale)/2;
        margin=Math.max(0,Math.min(112,(left-Math.max(Gdx.graphics.getSafeInsetLeft(),Gdx.graphics.getSafeInsetRight()))/scale));
        art.side=left/scale;
        batch.setProjectionMatrix(new Matrix4().setToOrtho(-left/scale,590+left/scale,400+top/scale,-top/scale,-1,1));
    }
    void rect(float x,float y,float w,float h,float r,float g,float b,float a){
        batch.setColor(r,g,b,a);batch.draw(white,x,y,w,h);
    }
    void line(float x,float y,float w,float h){rect(x,y,w,h,1,.79f,.24f,.95f);}
    void text(String s,float x,float y,float size,Color c){
        font.getData().setScale(size);font.setColor(c);font.draw(batch,s,x,y);
    }
    void center(String s,float x,float y,float size){
        font.getData().setScale(size);font.setColor(Color.WHITE);font.draw(batch,s,x,y,0,Align.center,false);
    }
    void backdrop(){
        float side=left/scale;
        // The inventory wood grain has clean outer boards. Reuse these as full-height wings.
        art.draw(235,1,0,-side,0,(590+side*2)/590,1,0);
    }
    void menu(){
        if(screen==62&&mission==4)battle.draw();
        else{
            backdrop();
            rect(-left/scale,0,590+2*left/scale,400,.06f,.035f,.02f,.73f);
        }
        if(screen==87&&art.side>0){
            // Only reflect the outer scenery or fabric, keeping the lettering inside the stage.
            boolean escape=art.endClock<15;
            int sky=escape?477:469;
            float edge=escape?1:Math.max(1,art.side/67);
            art.draw(sky,1,clock,0,0,-edge,1,0);
            art.draw(sky,1,clock,590*(1+edge),0,-edge,1,0);
        }
        if(screen!=1&&!(screen==62&&mission==4)){batch.flush();Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor(Math.round(left),Math.round(top),Math.round(590*scale),Math.round(400*scale));}
        art.portrait=sex;art.menuMusic=music;art.menuSound=sound;
        art.emptyProfiles=true;
        if(screen==11)for(String name:names)if(!name.isEmpty()){art.emptyProfiles=false;break;}
        art.draw(2037,screen,clock,0,0);
        if(screen==11){
            // Lower plates sit behind the medals on the preceding row.
            for(int i=3;i>=0;i--){
                int y=58+80*i;
                float x=art.clips[181].frames[slotFrame[i]-1][0].m.m02;
                art.draw(154,1,0,x,y);
                if(!names[i].isEmpty()){
                    art.draw(179,characters[i]+1,0,x+26,y+7);
                    art.draw(168,progress[i]+1,0,x+83,y+62);
                }
                text(names[i].isEmpty()?"EMPTY SAVE SLOT":names[i],x+78,y+29,1f,nameInk);
            }
        }else if(screen==21){
            for(int i=0;i<6;i++)text(binding==i?"...":keyNames[i],232,76+40*i,1,Color.BLACK);
            line(sound?378:416,132,30,2);line(music?378:416,212,30,2);line(quality==0?379:quality==1?430:508,293,40,2);
        }else if(screen==30){
            rect(26,48,538,62,.12f,.055f,.01f,.81f);
            center("Hold the arrows to move or crouch. Tap JUMP to leap.",295,58,.97f);
            center("Drag to aim and fire. Tap SWAP to change weapons.",295,82,.97f);
            center("Copyright 2008 Miniclip Ltd",295,323,.86f);
        }else if(screen==40)inventory();
        else if(screen==62){
            int frame=advance<0?Math.min(133,clock+1):Math.min(195,142+advance);
            art.draw(425,frame,clock,0,0);
            if(frame>=120&&advance<0&&mission!=4){
                float dx=40-Math.max(0,138-clock)*23.88f;
                art.draw(271,1,0,dx,9);
                int row=0;
                for(int w=1;w<weapons.name.length&&row<5;w++){
                    if(weapons.level[w]!=difficulty*4+mission+1)continue;
                    int y=75+49*row++;
                    art.draw(292,1,0,dx+18,y);art.draw(367,w,0,dx+48,y+22);
                    text(weapons.name[w],dx+78,y+7,.9f,Color.WHITE);
                    text("UNLOCKED",dx+78,y+24,.72f,Color.GOLD);
                }
                for(int i=0;i<6;i++)art.draw(367,loadout[i],0,dx+294+(i%2)*12,65+46*i);
            }
        }else if(screen==74||screen==87&&art.endClock>=0){
            digits(battle.score,317,302,30,450);art.draw(196,1,0,354,350);
        }
        if(dialog!=0){
            int elapsedTicks=clock-dialogStart;
            rect(0,0,590,400,0,0,0,.68f);
            art.checkHints=skipHints;
            art.draw(619,dialog-3+Math.min(3,elapsedTicks),elapsedTicks,0,0);
            if(dialog==4&&elapsedTicks>=3){
                text(draft,236,236,1,Color.WHITE);
                center(nameError,295,318,.95f);
            }
        }
        batch.flush();Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);
        if(screen!=62&&clock<3){
            float w=590+2*art.side;
            if(clock==0)rect(-art.side,0,w,400,.8f,.8f,.8f,.8f);
            else{
                batch.setColor(1,1,1,.8f);
                batch.draw(staticTile,-art.side,0,w,400,clock*47,clock*23,(int)w,400,false,false);
            }
        }
    }
    void inventory(){
        art.draw(237,1,0,7,9);art.draw(271,1,0,196,9);
        for(int i=0;i<5;i++)art.draw(292,1,0,214,75+i*49);
        for(int i=0;i<12;i++){
            int x=22+i%4*39,y=69+i/4*112;
            art.draw(262,i+1,0,x,y);
            if(i>=progress[slot])art.draw(267,1,0,x,y);
            if(i==difficulty*4+mission-1)art.draw(265,1,0,x,y);
        }
        for(int i=0;i<9;i++)art.draw(290,i+1,0,209+i*26,49);
        line(209+tab*26,70,23,2);
        for(int i=0;i<6;i++){
            int y=65+46*i;art.draw(367,loadout[i],0,490+(i%2)*10,y);
            if(i==chosen)line(478,y+19,90,2);
        }
        int[] group=weapons.tabs[tab];
        for(int i=0;i<group.length;i++){
            int w=group[i],y=75+i*49;if(w==0)continue;
            art.draw(292,1,0,214,y);art.draw(367,w,0,244,y+22);
            text(weapons.name[w],275,y+8,.87f,Color.WHITE);
            if(weapons.level[w]>progress[slot]+1)text("LOCKED",275,y+25,.7f,Color.TAN);
        }
    }

    void digits(int value,int x,int y,int step,int id){
        for(int i=7;i>=0;i--){art.draw(id,1+value%10,0,x+step*i,y);value/=10;}
    }
    void control(float x,float y,float d,String title){
        boolean pressed=movement>=0&&((title.equals("<")&&mx<75-margin&&my<=365)||(title.equals(">")&&mx>=75-margin&&my<=365)||(title.equals("v")&&my>365));
        batch.setColor(pressed?Color.GOLD:Color.WHITE);batch.draw(button,x-d/2,y-d/2,d,d);
        if(title.equals("II")){
            rect(x-5,y-7,3,14,1,.94f,.77f,.95f);rect(x+2,y-7,3,14,1,.94f,.77f,.95f);
        }else if(title.length()==1){
            int direction=title.equals("<")?-1:1;
            float size=d*.16f;
            batch.setColor(1,.94f,.77f,.95f);
            for(int sign=-1;sign<=1;sign+=2){
                float a=title.equals("v")?90:direction==1?0:180;
                batch.draw(white,x+MathUtils.cosDeg(a)*size*.45f,y+MathUtils.sinDeg(a)*size*.45f-1.7f,0,1.7f,size*1.35f,3.4f,1,1,a+sign*138,0,0,1,1,false,false);
            }
        }else center(title,x,y-6,.94f);
    }
    void controls(){
        if(battle.intro>0&&!paused)return;
        control(38-margin,330,67,"<");control(112-margin,330,67,">");control(75-margin,375,41,"v");
        control(544+margin,330,78,"JUMP");control(536+margin,37,55,"SWAP");control(33-margin,60,38,"II");
        if(paused){
            rect(-left/scale,0,590+2*left/scale,400,0,0,0,.72f);
            center("PAUSED",295,132,2);center("RESUME",295,200,1.25f);center("SELECT MISSION",295,250,1.15f);
        }
    }
    void ending(){
        if(art.endClock>=0)art.endClock++;
        else if(clock>=139)art.endClock=0;
    }
    void missionEnd(){
        if(mission==4){
            battle.fortress.victory(clock);
            // Frame 120 jumps to the exit label at 142 on the final mission.
            if(clock==119&&advance<0){advance=0;return;}
        }
        if(advance<0||++advance<54)return;
        if(mission==4)go(87);
        else{
            int oldScore=battle.score,oldLives=battle.lives;
            mission++;go(0);battle.start();battle.score=oldScore;battle.lives=oldLives;
        }
    }
    @Override public void render(){
        elapsed+=Math.min(.14f,Gdx.graphics.getDeltaTime());
        while(elapsed>=1f/35){
            elapsed-=1f/35;
            if(!paused){
                clock++;
                if(screen==11){
                    for(int i=0;i<4;i++){
                        if(slot==i&&!names[i].isEmpty())slotFrame[i]=Math.min(5,slotFrame[i]+1);
                        else slotFrame[i]=Math.max(1,slotFrame[i]-1);
                    }
                }
                if(screen==87)ending();
                if(screen==62)missionEnd();
                if(screen==0){
                int move=movement==-1?0:mx<75-margin?-1:1;
                boolean down=my>365&&movement!=-1;
                if(down&&Math.abs(mx-75+margin)<24)move=0;
                int horizontal=runKeys.move(clock);
                if(horizontal!=0)move=horizontal;
                battle.step(move,jump,down||key(keys[1])||key(DOWN),shoot!=-1,tx-battle.shift,ty);jump=false;
            }}
        }
        Gdx.gl.glClearColor(.04f,.03f,.02f,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        art.next();batch.begin();if(screen==0){battle.draw();controls();}else menu();batch.end();
    }
    boolean key(int k){return Gdx.input.isKeyPressed(k);}
    public void audioFocus(boolean gained){if(audio!=null){if(!gained||paused)audio.pause();else audio.resume();}}
    @Override public void pause(){if(screen==0)paused=true;clearControls();audio.background();art.clear();}
    @Override public void resume(){elapsed=0;if(paused)audio.pause();else audio.resume();}
    @Override public void dispose(){audio.dispose();art.dispose();staticTile.dispose();white.dispose();button.dispose();batch.dispose();font.dispose();}
}
