package com.genius.commando2;
import com.badlogic.gdx.*;
import com.badlogic.gdx.graphics.*;
import com.badlogic.gdx.graphics.g2d.*;
import com.badlogic.gdx.graphics.glutils.PixmapTextureData;
import com.badlogic.gdx.math.*;
import static com.badlogic.gdx.Input.Keys.*;

public final class CommandoGame extends ApplicationAdapter {
    SpriteBatch batch;
    Lettering letters;
    Art art;
    GameAudio audio;
    Preferences prefs;
    Texture white,button,staticTile;
    int dialogStart;
    final int[] slotFrame=new int[4];
    boolean skipHints;
    float scale,left,top,margin,elapsed;
    int screen=1,clock,dialog,slot,quality,sex,mission=1,difficulty;
    boolean paused,music,sound;
    String draft="",nameError="";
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
    boolean jump,hoverAim;
    final RunKeys runKeys=new RunKeys();

    // Keep key transitions until the simulation consumes them. Some keyboards
    // send a stream of down/up pairs instead of a single held key.
    static final class RunKeys {
        // Releasing one binding must leave its arrow and keypad aliases held.
        private static final int LEFT_KEYS=1|2|16;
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
            return (held&LEFT_KEYS)!=0?-1:1;
        }
        void clear(){held=direction=lastPress=through=0;}
    }
    int runBit(int key){
        if(key==keys[2])return 1;
        if(key==keys[3])return 4;
        if(key==LEFT)return 2;
        if(key==RIGHT)return 8;
        if(key==NUMPAD_4)return 16;
        if(key==NUMPAD_6)return 32;
        return 0;
    }
    // Read aliases as a single action on the 35 Hz tick. Preserve brief taps
    // that begin and end between ticks, including on slower displays.
    private final boolean[] held=new boolean[MAX_KEYCODE+1],tapped=new boolean[MAX_KEYCODE+1];
    private boolean jumping,previous,next;
    void gameKey(int code,boolean pressed){
        if(code<=0||code>=held.length)return;
        int bit=runBit(code);
        if(pressed){
            if(!held[code])tapped[code]=true;
            if(bit!=0)runKeys.press(bit,clock);
        }else runKeys.release(bit);
        held[code]=pressed;
    }
    private boolean key(int code){
        return code>0&&code<held.length&&(held[code]||tapped[code]);
    }
    boolean readKeys(boolean down){
        if(battle.intro==0&&battle.passed==0&&battle.death==0&&battle.hit<=Battle.PROTECTION){
            down|=key(keys[1])||key(DOWN)||key(NUMPAD_5);
            if(!down&&battle.captor==null){
                boolean up=key(keys[0])||key(UP)||key(SPACE)||key(NUMPAD_8);
                if(up&&!jumping)jump=true;
                jumping=up;
            }
            if(key(keys[4])||key(NUMPAD_7)){
                if(!previous)battle.swap(-1);
                previous=true;
            }else{
                previous=false;
                boolean forward=key(keys[5])||key(NUMPAD_9);
                if(forward&&!next)battle.swap(1);
                next=forward;
            }
        }
        java.util.Arrays.fill(tapped,false);
        return down;
    }
    int resultPointer=-1;
    void clearControls(){
        if(resultPointer!=-1){art.pressed=art.hover=0;resultPointer=-1;}
        java.util.Arrays.fill(held,false);
        java.util.Arrays.fill(tapped,false);
        jumping=previous=next=false;
        runKeys.clear();movement=shoot=-1;jump=hoverAim=false;
    }
    Battle battle;
    Weapons weapons;
    final Inventory equipment=new Inventory(this);

    // Android can destroy the GL context while the game is in the background.
    // Keep one pixmap per generated texture so libGDX can upload it again.
    static Texture managed(Pixmap pixels){
        return new Texture(new PixmapTextureData(pixels,pixels.getFormat(),false,false,true));
    }
    static void release(Texture texture){
        texture.getTextureData().consumePixmap().dispose();
        texture.dispose();
    }

    @Override public void create(){
        batch=new SpriteBatch();
        letters=new Lettering();
        letters.upload();
        Pixmap pixel=new Pixmap(1,1,Pixmap.Format.RGBA8888);
        pixel.drawPixel(0,0,0xffffffff);
        // libGDX reloads this managed pixel when Android recreates the GL context.
        white=new Texture(new PixmapTextureData(pixel,pixel.getFormat(),false,false,true)){
            @Override protected void reload(){
                super.reload();
                art.contextLost();
            }
        };
        Pixmap pix=new Pixmap(128,128,Pixmap.Format.RGBA8888);
        pix.setBlending(Pixmap.Blending.None);
        pix.setColor(0);pix.fill();pix.setColor(0xf7db97ca);pix.fillCircle(64,64,62);
        pix.setColor(0x191811b8);pix.fillCircle(64,64,59);button=managed(pix);
        button.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        Pixmap grain=new Pixmap(128,128,Pixmap.Format.RGBA8888);
        java.util.Random noise=new java.util.Random(35);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            int v=noise.nextInt(226);
            grain.drawPixel(x,y,v*0x01010100|255);
        }
        staticTile=managed(grain);
        staticTile.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat);
        prefs=Gdx.app.getPreferences("userSave_file");
        for(int i=0;i<4;i++){
            names[i]=prefs.getString("name"+i,"");characters[i]=prefs.getInteger("sex"+i);
            progress[i]=names[i].isEmpty()?0:MathUtils.clamp(prefs.getInteger("progress"+i,INITIAL_PROGRESS),1,13);
        }
        slot=prefs.getInteger("slot",0);
        music=prefs.getBoolean("music",true);sound=prefs.getBoolean("sound",true);quality=prefs.getInteger("quality",1);
        art=new Art(batch);audio=new GameAudio();audio.settings(sound,music);audio.music(9);
        for(int i=0;i<6;i++)keys[i]=prefs.getInteger("key"+i,keys[i]);
        configure();
        weapons=new Weapons();battle=new Battle(this);
        Gdx.input.setCatchKey(BACK,true);
        Gdx.input.setInputProcessor(inputAdapter());
    }
    InputAdapter inputAdapter(){
        return new InputAdapter(){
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
                    gameKey(key,true);
                }else if(key==ENTER){if(dialog==14)tap(300,256);else if(dialog==4)tap(350,280);else if(dialog!=0)return true;
                    else if(screen==1)go(11);else if(screen==11)select();
                    else if(screen==62)tap(295,375);
                    else if(screen==74||screen==87)tap(150,370);
                    else tap(450,375);}
                return true;
            }
            public boolean keyUp(int key){
                gameKey(key,false);
                return true;
            }
            public boolean mouseMoved(int x,int y){
                if(screen==0&&!paused&&shoot==-1){
                    hoverAim=true;tx=(x-left)/scale;ty=(y-top)/scale;
                    return true;
                }
                if(screen!=1&&screen!=62&&screen!=74&&screen!=87)return false;
                float u=(x-left)/scale,v=(y-top)/scale;
                art.hover=screen==1?titleButton(u,v):resultButton(u,v);
                return true;
            }
            public boolean touchDown(int x,int y,int id,int btn){
                float u=(x-left)/scale,v=(y-top)/scale;
                if(screen==74||screen==87&&art.endClock>=0){
                    if(resultPointer==-1){
                        art.pressed=art.hover=resultButton(u,v);
                        if(art.pressed!=0)resultPointer=id;
                    }
                    return true;
                }
                if(screen!=0){tap(u,v);return true;}
                hoverAim=false;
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
                if(id==resultPointer)art.hover=resultButton((x-left)/scale,(y-top)/scale);
                if(id==movement){mx=(x-left)/scale;my=(y-top)/scale;}
                if(id==shoot){tx=(x-left)/scale;ty=(y-top)/scale;}
                return true;
            }
            public boolean touchUp(int x,int y,int id,int btn){
                if(id==resultPointer){
                    float u=(x-left)/scale,v=(y-top)/scale;
                    boolean activate=resultButton(u,v)==art.pressed;
                    touchCancelled(x,y,id,btn);
                    if(activate)tap(u,v);
                    return true;
                }
                return touchCancelled(x,y,id,btn);
            }
            public boolean touchCancelled(int x,int y,int id,int btn){
                if(id==resultPointer){resultPointer=-1;art.pressed=art.hover=0;}
                if(id==movement)movement=-1;if(id==shoot)shoot=-1;return true;
            }
            public boolean scrolled(float x,float y){if(screen==0)battle.swap(y<0?-1:1);return true;}
        };
    }
    void go(int state){
        if(screen==11&&state!=11)letters.bevel.clear();
        if(screen==74&&state!=74)art.setPhoto(null);
        if(screen==0){audio.stop(109);audio.stop(77);audio.stop(93);}
        art.hover=0;clock=0;binding=advance=-1;art.endClock=-1;screen=state;dialog=0;clearControls();
        if(state==11){java.util.Arrays.fill(slotFrame,1);chooseProfile();}
        if(state==40)equipment.open(0);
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
        draft="";
    }
    void select(){
        if(names[slot].isEmpty()){newPlayer();return;}
        sex=characters[slot];
        int last=MathUtils.clamp(progress[slot],1,12)-1;
        mission=last%4+1;difficulty=last/4;
        equipment.restore();
        go(40);save();
    }
    static final int[] DEFAULT={1,15,22,30,37,43};
    // Touch targets retain a small margin around the painted buttons.
    static int titleButton(float x,float y){
        if(x<202||x>390||y<252||y>394)return 0;
        return y<305?136:y<348?141:146;
    }
    int resultButton(float x,float y){
        if(screen==62)return mission!=4&&advance<0&&clock>=132&&x>=198&&x<=398&&y>=354&&y<=399?424:0;
        if(screen!=74&&(screen!=87||art.endClock<15)||y<342||y>390)return 0;
        if(x>=62&&x<=262)return screen==74?459:474;
        return x>=346&&x<=502?196:0;
    }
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
        if(dialog!=0||screen!=40&&screen!=62&&screen!=74&&screen!=87)audio.play(53);
        if(dialog!=0){
            if(dialog==4&&x>=188&&x<=409&&y>125&&y<226){sex=x>295?1:0;return;}
            if(dialog==4&&x>=215&&x<410&&y>=226&&y<269){
                Gdx.input.getTextInput(new Input.TextInputListener(){
                    public void input(String s){nameError="";draft=letters.impact.name(s);}
                    public void canceled(){}
                },"Create new character",draft,"Name");return;
            }
            if(x>=195&&x<=400&&y>=(dialog==4?269:245)&&y<(dialog==4?304:280)){
                if(x>295&&x<430){
                    if(dialog==4){
                        if(draft.isEmpty())draft="Player"+MathUtils.random(99998);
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
                int buttonId=titleButton(x,y);
                if(buttonId!=0)go(buttonId==136?11:buttonId==141?21:30);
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
                if(y>330){if(x<300)go(1);else{sound=music=true;quality=1;System.arraycopy(defaults,0,keys,0,6);}}
                else if(x>350){if(y<155)sound=x<410;else if(y<245)music=x<410;else quality=x<427?0:x<497?1:2;}
                configure();save();break;
            case 30:go(1);break;
            case 40:
                if(x>=22&&x<178&&y>=69&&y<377&&(y-69)%112<84){
                    int d=(int)((y-69)/112),m=(int)((x-22)/39);
                    if(d*4+m<progress[slot]){mission=m+1;difficulty=d;audio.play(91);}
                }else if(y>=354&&y<=399&&x>=220&&x<=378){audio.play(53);go(11);}
                else if(y>=354&&y<=399&&x>=393&&x<=551){
                    audio.play(53);equipment.save(true);go(0);battle.start();
                }else equipment.tap(x-196,y-9);
                break;
            case 62:
                if(advance>=0||mission==4)break;
                if(resultButton(x,y)==424){
                    audio.play(53);equipment.save(false);advance=0;art.hover=0;
                }else if(clock<132)clock=137;
                else if(clock>=137)equipment.tap(x-40,y-9);
                break;
            case 74:case 87:
                if(screen==87&&art.endClock<0){
                    if(x>=0&&x<590&&y>=0&&y<400)art.endClock=0;
                    break;
                }
                int action=resultButton(x,y);
                if(action==0)break;
                battle.score=0;audio.play(53);audio.music(9);
                if(action==459)select();else go(1);
                break;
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
        int unlock=difficulty*4+mission+1;
        boolean gained=won&&unlock>progress[slot];
        if(gained){progress[slot]=unlock;save();}
        audio.music(won?10:11);go(won?62:74);
        if(won)equipment.open(gained?unlock:0);
    }
    @Override public void resize(int width,int height){
        scale=Math.min(width/590f,height/400f);left=(width-590*scale)/2;top=(height-400*scale)/2;
        margin=Math.max(0,Math.min(112,(left-Math.max(Gdx.graphics.getSafeInsetLeft(),Gdx.graphics.getSafeInsetRight()))/scale));
        art.side=left/scale;art.verticalMargin=top/scale;
        batch.setProjectionMatrix(new Matrix4().setToOrtho(-left/scale,590+left/scale,400+top/scale,-top/scale,-1,1));
    }
    void rect(float x,float y,float w,float h,float r,float g,float b,float a){
        batch.setColor(r,g,b,a);batch.draw(white,x,y,w,h);
    }
    void center(String s,float x,float y,float size){
        center(s,x,y,size,Color.WHITE);
    }
    private void center(String s,float x,float y,float size,Color tint){
        letters.keys.draw(batch,s,x,y+11*size,14*size,526,.5f,tint);
    }
    void backdrop(){
        float side=left/scale;
        // The inventory wood grain has clean outer boards. Reuse these as full-height wings.
        art.draw(235,1,0,-side,0,(590+side*2)/590,1,0);
    }
    void menu(){
        if(screen==62)battle.draw();
        else{
            backdrop();
            rect(-left/scale,0,590+2*left/scale,400,.06f,.035f,.02f,.73f);
        }
        if(screen==87&&art.side>0){
            // Only reflect the outer scenery or fabric, keeping the lettering inside the stage.
            boolean escape=art.endClock<=0;
            int sky=escape?477:469;
            float edge=escape?1:Math.max(1,art.side/67);
            art.draw(sky,1,clock,0,0,-edge,1,0);
            art.draw(sky,1,clock,590*(1+edge),0,-edge,1,0);
        }
        if(screen!=1&&screen!=62){batch.flush();Gdx.gl.glEnable(GL20.GL_SCISSOR_TEST);
        Gdx.gl.glScissor(Math.round(left),Math.round(top),Math.round(590*scale),Math.round(400*scale));}
        art.portrait=sex;art.menuMusic=music;art.menuSound=sound;
        art.emptyProfiles=true;
        if(screen==11)for(String name:names)if(!name.isEmpty()){art.emptyProfiles=false;break;}
        art.finalScore=battle.score;
        art.draw(2037,screen,clock,0,0);
        if(screen==11){
            // Lower plates sit behind the medals on the preceding row.
            for(int i=3;i>=0;i--){
                int y=58+80*i;
                float x=art.clips[181].frames[slotFrame[i]-1][0].m.m02;
                art.draw(154,1,0,x,y);
                if(!names[i].isEmpty()){
                    letters.bevel.portrait(art,characters[i],x+26,y+7);
                    art.draw(179,characters[i]+1,0,x+26,y+7);
                    art.draw(168,progress[i]+1,0,x+83,y+62);
                }
                letters.slot(batch,i,names[i],x,y);
            }
        }else if(screen==21){
            for(int i=0;i<6;i++)letters.key(batch,binding==i?"PRESS A KEY":keyNames[i],i);
        }else if(screen==30){
            rect(26,48,538,62,.12f,.055f,.01f,.81f);
            center("Hold the arrows to move or crouch. Tap JUMP to leap.",295,58,.97f);
            center("Drag to aim and fire. Tap SWAP to change weapons.",295,82,.97f);
            letters.credit(batch);
        }else if(screen==40)inventory();
        else if(screen==62){
            int frame=advance<0?Math.min(133,clock+1):(mission==4?142:133)+advance;
            art.boxFrame=inventoryFrame();
            art.draw(425,frame,clock,0,0);
            if(mission!=4&&frame>=120&&frame<142&&art.boxFrame<=25){
                Art.Part panel=art.clips[416].frames[art.boxFrame-1][0];
                equipment.draw(40+panel.m.m02,9+panel.m.m12);
            }
        }
        if(dialog!=0){
            int elapsedTicks=clock-dialogStart;
            rect(0,0,590,400,0,0,0,.68f);
            art.checkHints=skipHints;
            art.draw(619,dialog-3+Math.min(3,elapsedTicks),elapsedTicks,0,0);
            if(dialog==4&&elapsedTicks>=3){
                letters.draft(batch,draft);
                if(draft.isEmpty()&&elapsedTicks%35<18)rect(321,234,1,25,1,.8f,0,1);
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
        art.draw(237,1,0,7,9);equipment.draw(196,9);
        for(int i=0;i<12;i++){
            int x=22+i%4*39,y=69+i/4*112;
            art.draw(262,i+1,0,x,y);
            if(i>=progress[slot])art.draw(267,1,0,x,y);
            if(i==difficulty*4+mission-1)art.draw(265,1,0,x,y);
        }
    }

    void digits(int value,int x,int y,int step,int id){
        for(int i=7;i>=0;i--){art.draw(id,1+value%10,0,x+step*i,y);value/=10;}
    }
    private final Color controlTint=new Color();
    // Dim only buttons that approach the player. Keep the hit regions fixed.
    float controlOpacity(float x,float y,float size){
        if(paused)return 1;
        float dx=Math.max(0,Math.abs(x-(battle.x-battle.camX+battle.shift))-12);
        float dy=battle.y-battle.camY-y;
        dy=Math.max(-dy,Math.max(0,dy-battle.bodyHeight()));
        float gap=(float)Math.sqrt(dx*dx+dy*dy)-size*.5f;
        return MathUtils.clamp(.2f+gap*.04f,.2f,1);
    }
    void control(float x,float y,float d,String title,boolean background){
        float alpha=controlOpacity(x,y,d);
        if(background){
            boolean pressed=movement>=0&&((title.equals("<")&&mx<75-margin&&my<=365)
                ||(title.equals(">")&&mx>=75-margin&&my<=365)||(title.equals("v")&&my>365));
            controlTint.set(pressed?Color.GOLD:Color.WHITE).a=alpha;
            batch.setColor(controlTint);batch.draw(button,x-d/2,y-d/2,d,d);
            return;
        }
        if(title.equals("II")){
            rect(x-5,y-7,3,14,1,.94f,.77f,.95f*alpha);rect(x+2,y-7,3,14,1,.94f,.77f,.95f*alpha);
        }else if(title.length()==1){
            int direction=title.equals("<")?-1:1;
            float size=d*.16f;
            batch.setColor(1,.94f,.77f,.95f*alpha);
            for(int sign=-1;sign<=1;sign+=2){
                float a=title.equals("v")?90:direction==1?0:180;
                batch.draw(white,x+MathUtils.cosDeg(a)*size*.45f,y+MathUtils.sinDeg(a)*size*.45f-1.7f,0,1.7f,size*1.35f,3.4f,1,1,a+sign*138,0,0,1,1,false,false);
            }
        }else{
            controlTint.set(Color.WHITE).a=alpha;
            center(title,x,y-6,.94f,controlTint);
        }
    }
    void controls(){
        if(battle.restartFlash>0)rect(-left/scale,0,590+2*left/scale,400,0,0,0,.55f);
        if(battle.intro>0&&!paused)return;
        // Buttons never overlap. Batch their circles, strokes and labels by texture.
        for(int pass=0;pass<2;pass++){
            boolean background=pass==0;
            control(38-margin,330,67,"<",background);
            control(112-margin,330,67,">",background);
            control(75-margin,375,41,"v",background);
            control(33-margin,60,38,"II",background);
            control(544+margin,330,78,"JUMP",background);
            control(536+margin,37,55,"SWAP",background);
        }
        if(paused){
            rect(-left/scale,0,590+2*left/scale,400,0,0,0,.72f);
            center("PAUSED",295,132,2);center("RESUME",295,200,1.25f);center("SELECT MISSION",295,250,1.15f);
        }
    }
    int inventoryFrame(){
        // Next can be pressed five ticks before the panel stops at frame 19.
        // Only a panel already stopped there plays its exit on that press.
        if(advance<0||clock-advance<137)return Math.min(19,clock-118);
        return Math.min(26,19+advance);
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
        }else battle.victory();
        if(advance<0||++advance<(mission==4?54:62))return;
        if(mission==4)go(87);
        else{
            int oldScore=battle.score,oldLives=battle.lives;
            mission++;go(0);battle.start();battle.score=oldScore;battle.lives=oldLives;
        }
    }
    private float frameDelta(){
        // A paused scene needs a draw only for input or a surface change.
        // The first input after an idle pause can carry a multi-second delta.
        boolean continuous=Gdx.graphics.isContinuousRendering();
        boolean animate=!paused;
        if(continuous!=animate)Gdx.graphics.setContinuousRendering(animate);
        return continuous&&animate?Math.min(.14f,Gdx.graphics.getDeltaTime()):0;
    }
    @Override public void render(){
        elapsed+=frameDelta();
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
                down=readKeys(down);
                battle.step(move,jump,down,shoot!=-1,tx-battle.shift,ty);jump=false;
            }}
        }
        Gdx.gl.glClearColor(.04f,.03f,.02f,1);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        art.next();batch.begin();if(screen==0){battle.draw();controls();}else menu();batch.end();
    }
    public void audioFocus(boolean gained){if(audio!=null){if(!gained||paused)audio.pause();else audio.resume();}}
    @Override public void pause(){if(screen==0)paused=true;clearControls();audio.background();art.trim();}
    @Override public void resume(){elapsed=0;if(paused)audio.pause();else audio.resume();}
    @Override public void dispose(){audio.dispose();art.dispose();release(staticTile);release(white);release(button);batch.dispose();letters.dispose();}
}
