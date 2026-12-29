package org.oxideshift.corner;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.io.IOException;

/** Fight Setup: a fight bill (drawn, or the player's own disc artwork once imported) beside the main action and
 *  the bout settings. Launcher design directive (2026-11-29): one action bay whose button follows the launcher's
 *  state, every setting below it, and ambient motion paced by LauncherMotion. */
final class FightMenu extends LinearLayout {
    static final int INK=GameInk.DARK, PAPER=GameInk.TEXT, MUTED=GameInk.MUTED;
    static final int[] HEIGHTS={480,720,1080,0,900};
    private static final int GOLD=GameInk.GOLD, LINE=0xff71604a, TILE=0xff2a231e, RED=0xff873a2c, PANEL=0xff1c1613;
    private final SharedPreferences prefs;
    private final LauncherMotion motion;
    private final Poster poster;
    private final ScrollView settingsPane;
    private final SetupBackdrop setupArt=new SetupBackdrop();
    private final LinearLayout panel,details,graphicsDetails,settingsBody;
    private LinearLayout into;
    private final TextView heading,versionLabel,state,discDetail,qualityHint,settingsCaption;
    /** Takes the action bay's place while a disc imports or the game is prepared. */
    private final ProgressBay bay;
    private BuildProgress job;
    private BuildProgress.State lastJobState=BuildProgress.State.IDLE;
    private boolean jobRunning,playWanted,discWanted;
    private static final java.util.regex.Pattern COUNTS=java.util.regex.Pattern.compile("(\\d+) / (\\d+)");
    private final Button play,disc,save,exportSave,settings,advanced,settingsToggle;
    private final ActionPlate playPlate,discPlate;
    final Button card,defaultSave,updates,problem;
    /** Set by the activity: opens the project's Discord page. */
    Runnable openDiscord;
    Runnable showArtwork;
    /** Set by the activity: a finished game can be reported, and what tapping "Report a problem" does. */
    boolean problemAvailable;
    Runnable reportProblem;
    final Switch soundtrack;
    final TextView backupStatus;
    final Button saveFolder;
    final Spinner rumble;
    final Spinner renderer,resolution,displayRoute,animations,gpuDriver;
    /** Custom GPU driver row (Adreno only): the installed driver's name, and what its buttons do. */
    private final TextView driverStatus;
    private final Button driverGet,driverPick,driverRemove;
    private String driverName,driverNote;
    Runnable driverChosen,getDriver,pickDriver,removeDriver;
    Runnable displayRouteChanged;
    /** Android's reported Vulkan driver version (0 when unreported). */
    int vulkanVersion;
    /** Runs after the player changes the button map; the new map is already in prefs ("padMap"). */
    Runnable padMapChanged;
    final PresetStrip quality,pacing,aspect;
    final Switch antiAlias;
    final ToggleButton vsync;
    private GraphicsPreset preset;
    private boolean sessionActive,fresh,settingsOpened;
    private DiscFonts faces;
    /** Launcher language (Lang.EN / Lang.FR) and every text that follows it, as (view, English key). */
    private String lang;
    private final java.util.List<Object[]> words=new java.util.ArrayList<>();
    private String tr(String english){return Lang.tr(lang,english);}
    private <T extends TextView> T word(T view,String english){view.setText(tr(english));words.add(new Object[]{view,english});return view;}
    /** Runs after the player picks another launcher language (the activity redraws its notes and dialogs). */
    Runnable languageChanged;
    private LinearLayout gameLanguageRow;
    private TextView usDiscNote;
    final Spinner launcherLanguage,gameLanguage;
    /** The disc's plain UI face (05_body.ttf) for instructions and settings; null before import. */
    private Typeface launcherBody;
    private Typeface body(){return launcherBody!=null?launcherBody:faces.body;}
    private boolean landscape,requestedArt;
    private Bitmap cornerArt;
    private Bitmap[] mainMenuArt;
    Bitmap[] mainMenuArt(){return mainMenuArt;}
    private Bitmap[] rootArt;
    Bitmap[] rootArt(){return rootArt;}
    private Bitmap[] trainingArt;
    private CareerArt careerArt;
    CareerArt careerArt(){return careerArt;}
    private Bitmap[] traxArt;
    Bitmap[] traxArt(){return traxArt;}

    FightMenu(Context c,SharedPreferences prefs,DiscFonts initialFonts,String version,Runnable pick,Runnable importSave,Runnable writeSave,Runnable launch,
              Runnable onCard,Runnable useDefault,Runnable checkUpdates){
        super(c);this.prefs=prefs;faces=initialFonts;setBackgroundColor(INK);lang=Lang.launcher(prefs);
        motion=new LauncherMotion(prefs,this,this::ambientFrame);
        poster=new Poster(c);addView(poster);
        settingsPane=new ScrollView(c);settingsPane.setFillViewport(true);settingsPane.setVerticalScrollBarEnabled(false);addView(settingsPane);
        panel=column();panel.setGravity(Gravity.TOP);
        panel.setPadding(dp(26),dp(24),dp(26),dp(22));settingsPane.addView(panel);
        into=panel;
        // Sections opening and closing, and rows that come and go with the session, move instead of jumping.
        android.animation.LayoutTransition moves=new android.animation.LayoutTransition();
        moves.enableTransitionType(android.animation.LayoutTransition.CHANGING);
        moves.setDuration(180);panel.setLayoutTransition(moves);
        // The rail lives on the panel's overlay and follows controller focus (touch mode hides it).
        panel.getOverlay().add(rail);
        panel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->rail.setBounds(0,0,r-l,b-t));
        getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus,newFocus)->{
            if(newFocus!=null && !newFocus.isInTouchMode() && isDescendant(newFocus))rail.moveTo(newFocus);
            else rail.fade(0f);
        });
        getViewTreeObserver().addOnTouchModeChangeListener(touch->{if(touch)rail.fade(0f);});
        settingsPane.setBackground(setupArt);

        LinearLayout title=row();title.setGravity(Gravity.BOTTOM);
        heading=label("FIGHT SETUP",33,PAPER);heading.setTypeface(displayFace());heading.setLetterSpacing(.01f);
        heading.setIncludeFontPadding(false);heading.setMaxLines(1);
        // Longer languages (PRÉPARATION DU COMBAT) shrink to fit beside the version instead of running into it.
        heading.setAutoSizeTextTypeUniformWithConfiguration(18,33,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        title.addView(heading,new LayoutParams(0,-2,1));
        versionLabel=label(version,13,MUTED);versionLabel.setTypeface(Typeface.MONOSPACE);versionLabel.setPadding(dp(8),0,0,dp(5));
        if(!version.isEmpty())title.addView(versionLabel);
        state=label("",17,PAPER);state.setPadding(0,dp(12),0,0);panel.addView(state);
        discDetail=label("Original Xbox Fight Night Round 3  ·  ISO, ZIP or 7z",14,MUTED);
        discDetail.setPadding(0,dp(3),0,0);discDetail.setVisibility(GONE);panel.addView(discDetail);
        space(panel,10);
        bay=new ProgressBay(c,()->motion.on());bay.setVisibility(GONE);bay.fonts(displayFace(),body());
        LayoutParams baySlot=new LayoutParams(-1,-2);baySlot.topMargin=dp(6);baySlot.bottomMargin=dp(6);panel.addView(bay,baySlot);
        playPlate=new ActionPlate(density(),true);discPlate=new ActionPlate(density(),true);
        play=action("Enter the ring",launch,playPlate);
        disc=action("Choose disc file",pick,discPlate);
        LinearLayout links=new LinearLayout(c);links.setGravity(Gravity.CENTER_VERTICAL);panel.addView(links);
        updates=link("Check for updates",checkUpdates);links.addView(updates,new LayoutParams(-2,dp(46)));
        // After a game that ended without a crash: tell the project something went wrong (sound, graphics...).
        problem=link("Report a problem",()->{if(reportProblem!=null)reportProblem.run();});problem.setVisibility(GONE);
        LayoutParams problemSlot=new LayoutParams(-2,dp(46));problemSlot.leftMargin=dp(8);links.addView(problem,problemSlot);
        links.addView(new View(c),new LayoutParams(0,1,1));
        card=link("Open scorecard",onCard);links.addView(card,new LayoutParams(-2,dp(46)));
        divider(panel,8);

        // Before a disc is imported every setting folds under one header, so the first screen asks one thing.
        settingsBody=column();
        settingsToggle=button("Settings",null,false);
        LayoutParams toggleSlot=new LayoutParams(-1,-2);panel.addView(settingsToggle,toggleSlot);
        settingsCaption=label("Graphics, controller buttons, saves and privacy.",14,MUTED);
        settingsCaption.setPadding(dp(19),0,0,dp(8));panel.addView(settingsCaption);
        Chevron settingsChevron=chevron(settingsToggle);
        settingsToggle.setOnClickListener(v->{settingsOpened=settingsBody.getVisibility()!=VISIBLE;showSettings(settingsOpened,settingsChevron);});
        panel.addView(settingsBody);
        into=settingsBody;

        // Language: the launcher's own, and (European disc only) the game's text.
        section("LANGUAGE");
        LinearLayout languages=row();
        launcherLanguage=choice(languages,"Launcher language",new String[]{"Device language","English","Français"},Lang.KEY,0);
        gameLanguageRow=new LinearLayout(c);settingsBody.addView(gameLanguageRow);
        gameLanguage=choice(gameLanguageRow,"Game language",new String[]{"Same as the launcher","English","Français"},Lang.GAME_KEY,0);
        gameLanguageRow.setVisibility(GONE);
        usDiscNote=label("The US disc has English text only.",13,MUTED);usDiscNote.setPadding(0,dp(6),0,0);settingsBody.addView(usDiscNote);
        divider(settingsBody,14);
        LinearLayout rateHeader=row();rateHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView rateLabel=sectionLabel("FRAME RATE");rateHeader.setPadding(0,dp(8),0,0);
        rateHeader.addView(rateLabel,new LayoutParams(0,-2,1));
        vsync=new ToggleButton(c,null,android.R.attr.borderlessButtonStyle);
        vsync.setAllCaps(false);vsync.setTextOn(tr("VSync  On"));vsync.setTextOff(tr("VSync  Off"));
        vsync.setTextSize(15);vsync.setTextColor(PAPER);vsync.setTypeface(body());
        vsync.setPadding(dp(10),0,dp(10),0);vsync.setGravity(Gravity.CENTER);vsync.setBackground(linkBack());
        vsync.setChecked(prefs.getBoolean("vsync",true));vsync.setText(vsync.isChecked()?vsync.getTextOn():vsync.getTextOff());
        vsync.setOnCheckedChangeListener((button,on)->prefs.edit().putBoolean("vsync",on).apply());
        LayoutParams syncSlot=new LayoutParams(-2,dp(48));syncSlot.setMargins(0,dp(4),0,dp(3));
        rateHeader.addView(vsync,syncSlot);
        int savedTarget=prefs.getInt("frameTargetIndex",DisplayCadence.legacyIndex(prefs.getInt("pacing",0)));
        pacing=new PresetStrip(c,"Frame rate",new String[]{"30 FPS","45 FPS","60 FPS"},
                savedTarget>=0 && savedTarget<DisplayCadence.TARGETS.length?savedTarget:2,
                index->prefs.edit().putInt("frameTargetIndex",index).apply());
        settingsBody.addView(pacing);
        section("GRAPHICS QUALITY");
        preset=GraphicsPreset.stored(prefs.getInt("quality",1));
        quality=new PresetStrip(c,"Graphics quality",new String[]{"Low","Medium","High"},preset.tier,
                tier->savePreset(GraphicsPreset.select(tier,tier==2)));
        settingsBody.addView(quality);
        pacing.animated=motion::on;quality.animated=motion::on;
        qualityHint=label("",14,MUTED);qualityHint.setPadding(0,dp(6),0,dp(4));settingsBody.addView(qualityHint);
        section("PICTURE SHAPE");
        ScreenShape.chooseDefault(prefs,c);
        aspect=new PresetStrip(c,"Picture shape",new String[]{"Widescreen 16:9","Original 4:3"},prefs.getInt(ScreenShape.KEY,ScreenShape.WIDE)==ScreenShape.ORIGINAL?1:0,
                index->prefs.edit().putInt(ScreenShape.KEY,index).apply());
        aspect.animated=motion::on;settingsBody.addView(aspect);
        LinearLayout format=row();
        resolution=choice(format,"Resolution",new String[]{"480p","720p","1080p","Fit screen","900p upscaled"},"resolution",0);
        divider(settingsBody,14);

        graphicsDetails=column();advanced=disclosure("Advanced graphics",graphicsDetails);
        LinearLayout backend=new LinearLayout(c);graphicsDetails.addView(backend);
        vulkanVersion=VulkanSupport.systemVersion(c.getPackageManager());
        VulkanSupport.chooseDefault(prefs,vulkanVersion);
        renderer=choice(backend,"Renderer",new String[]{"Vulkan","Software (480p)","Vulkan (general shaders)","Vulkan (shared GPU frames)"},"renderer",0);
        LinearLayout drivers=column();graphicsDetails.addView(drivers);
        LinearLayout driverTile=new LinearLayout(c);drivers.addView(driverTile);
        gpuDriver=choice(driverTile,"GPU driver",new String[]{"Device driver","Custom driver"},GpuDriver.KEY,GpuDriver.DEVICE);
        driverStatus=label("",13,MUTED);driverStatus.setPadding(dp(9),dp(4),dp(6),0);drivers.addView(driverStatus);
        driverGet=link("Download a driver",()->{if(getDriver!=null)getDriver.run();});
        LayoutParams getSlot=new LayoutParams(-2,dp(46));getSlot.leftMargin=dp(9);drivers.addView(driverGet,getSlot);
        LinearLayout driverLinks=new LinearLayout(c);driverLinks.setPadding(dp(9),0,0,0);drivers.addView(driverLinks);
        driverPick=link("Choose driver ZIP",()->{if(pickDriver!=null)pickDriver.run();});driverLinks.addView(driverPick,new LayoutParams(-2,dp(46)));
        driverRemove=link("Remove driver",()->{if(removeDriver!=null)removeDriver.run();});
        LayoutParams removeSlot=new LayoutParams(-2,dp(46));removeSlot.leftMargin=dp(8);driverLinks.addView(driverRemove,removeSlot);
        drivers.setVisibility(GpuDriver.supported()?VISIBLE:GONE);
        LinearLayout route=new LinearLayout(c);graphicsDetails.addView(route);
        displayRoute=choice(route,"Companion display",new String[]{"Use second screen when available","Use main screen only"},"displayRoute",0);
        antiAlias=new Switch(c);word(antiAlias,"Edge smoothing (2× MSAA)");antiAlias.setTextColor(PAPER);
        antiAlias.setPadding(dp(9),0,dp(6),0);antiAlias.setMinHeight(dp(48));graphicsDetails.addView(antiAlias);
        antiAlias.setOnCheckedChangeListener((v,on)->{
            if(v.isEnabled() && on!=(preset.samples==2))savePreset(GraphicsPreset.select(preset.tier,on));
        });
        Switch counter=new Switch(c);
        word(counter,"Show FPS counter");counter.setTextColor(PAPER);counter.setTypeface(body());
        counter.setPadding(dp(9),0,dp(6),0);counter.setMinHeight(dp(48));
        counter.setChecked(prefs.getBoolean("showFpsCounter",false));
        counter.setOnCheckedChangeListener((button,on)->prefs.edit().putBoolean("showFpsCounter",on).apply());
        graphicsDetails.addView(counter);
        // Alpha 80: GPU renders one frame while the game builds the next. Higher mean FPS on the Thor, one extra
        // frame (~17 ms) before a frame is shown, and a worse single worst frame at Palace, so it is opt-in.
        Switch pipelined=new Switch(c);
        // Thor, 2026-11-25: commentary audio chops with this on and is clean without it.
        word(pipelined,"Pipelined frames (experimental: smoother video, +1 frame delay, can make commentary choppy)");pipelined.setTextColor(PAPER);pipelined.setTypeface(body());
        pipelined.setPadding(dp(9),0,dp(6),0);pipelined.setMinHeight(dp(48));
        pipelined.setChecked(prefs.getBoolean("pipelinedFrames",false));
        pipelined.setOnCheckedChangeListener((button,on)->prefs.edit().putBoolean("pipelinedFrames",on).apply());
        graphicsDetails.addView(pipelined);
        // Fight Setup's own motion: how smoothly the poster, lights and transitions move here (or not at all).
        LinearLayout pace=new LinearLayout(c);graphicsDetails.addView(pace);
        animations=choice(pace,"Launcher animations",LauncherMotion.LABELS,LauncherMotion.KEY,LauncherMotion.DEFAULT);
        updateGraphics();

        details=column();settings=disclosure("Save & sound",details);
        save=button("Import Xbox save",importSave,false);details.addView(save);
        exportSave=button("Export save",writeSave,false);details.addView(exportSave);
        defaultSave=button("Use default save",useDefault,false);details.addView(defaultSave);
        soundtrack=new Switch(c);word(soundtrack,"Menu music");soundtrack.setTextColor(PAPER);
        soundtrack.setTypeface(body());soundtrack.setMinHeight(dp(46));soundtrack.setPadding(dp(9),0,dp(6),0);
        soundtrack.setChecked(prefs.getBoolean("music",true));details.addView(soundtrack);
        saveFolder=button("Choose save backup folder",()->{},false);details.addView(saveFolder);
        backupStatus=label("Automatic backups · Downloads / Fight Night Round 3",13,MUTED);backupStatus.setPadding(dp(9),dp(2),0,dp(4));details.addView(backupStatus);
        details.addView(button(BrandArt.TITLE,()->{if(showArtwork!=null)showArtwork.run();},false));
        LinearLayout strength=new LinearLayout(c);details.addView(strength);
        rumble=choice(strength,"Controller rumble",new String[]{"Off","Light","Medium","Full"},
                "rumbleLevel",prefs.getBoolean("rumble",true)?3:0);
        disclosure("Controller buttons",new ButtonMapSection(c,prefs,body(),()->{if(padMapChanged!=null)padMapChanged.run();}));
        LinearLayout privacy=column();disclosure("Privacy",privacy);
        Switch usage=new Switch(c);
        word(usage,"Anonymous player count");usage.setTextColor(PAPER);usage.setTypeface(body());
        usage.setPadding(dp(9),0,dp(6),0);usage.setMinHeight(dp(48));
        usage.setChecked(DeviceCheckin.enabled(prefs));
        usage.setOnCheckedChangeListener((button,on)->prefs.edit().putBoolean(DeviceCheckin.SETTING,on).apply());
        privacy.addView(usage);
        TextView usageNote=label("While the app is open, it tells the project server every 5 minutes that a copy is running: a random "
                +"install ID, the app and Android versions, the device type (Thor, phone, tablet…), the device's maker and model, the language and whether the game is running. "
                +"No name, account, location or saves.",13,MUTED);
        usageNote.setPadding(dp(9),0,dp(6),dp(6));privacy.addView(usageNote);
        into=panel;
        divider(panel,8);
        Button community=link("Join our Discord",()->{if(openDiscord!=null)openDiscord.run();});
        LayoutParams communitySlot=new LayoutParams(-2,dp(46));communitySlot.leftMargin=dp(9);panel.addView(community,communitySlot);
        settingsToggle.setVisibility(GONE);settingsCaption.setVisibility(GONE);
        if(Lang.FR.equals(lang))relabel();
        applyFonts(panel);
        arrange(c.getResources().getConfiguration().orientation==2);
    }

    private float density(){return getResources().getDisplayMetrics().density;}
    private int dp(float n){return Math.round(n*density());}
    /** The display face: the disc's stencil once imported, Android's condensed bold before that (never italic). */
    private Typeface displayFace(){
        return faces==DiscFonts.FALLBACK?Typeface.create("sans-serif-condensed",Typeface.BOLD):faces.stencil;
    }
    private LinearLayout column(){
        LinearLayout box=new LinearLayout(getContext());box.setOrientation(VERTICAL);return box;
    }
    private LinearLayout row(){
        LinearLayout row=new LinearLayout(getContext());row.setBaselineAligned(false);into.addView(row);return row;
    }
    private void space(LinearLayout parent,int height){parent.addView(new View(getContext()),new LayoutParams(1,dp(height)));}
    private void divider(LinearLayout parent,int around){
        View rule=new View(getContext());rule.setBackgroundColor(0x5571604a);
        LayoutParams lp=new LayoutParams(-1,Math.max(1,dp(1)));lp.topMargin=dp(around*.6f);lp.bottomMargin=dp(around*.6f);
        parent.addView(rule,lp);
    }
    private TextView label(String s,int size,int color){
        TextView view=new TextView(getContext());word(view,s);view.setTextSize(size);
        view.setTextColor(color);view.setTypeface(body());return view;
    }
    private TextView sectionLabel(String text){
        TextView caption=label(text,12,GOLD);caption.setLetterSpacing(.16f);
        caption.setTag("section");caption.setTypeface(displayFace());return caption;
    }
    private void section(String text){
        TextView caption=sectionLabel(text);
        caption.setPadding(0,dp(14),0,dp(6));into.addView(caption);
    }
    private void showSettings(boolean open,Chevron arrow){
        settingsBody.setVisibility(open?VISIBLE:GONE);
        settingsToggle.setStateDescription(open?"Expanded":"Collapsed");
        arrow.turn(open,motion.on());
        if(open && motion.on())SheetMotion.enter(settingsBody);
    }
    private Button disclosure(String text,LinearLayout contents){
        Button b=button(text,null,false);
        Chevron arrow=chevron(b);
        b.setStateDescription("Collapsed");
        b.setOnClickListener(v->{
            boolean open=contents.getVisibility()!=VISIBLE;
            if(!open && contents.findFocus()!=null)b.requestFocus();
            contents.setVisibility(open?VISIBLE:GONE);
            b.setStateDescription(open?"Expanded":"Collapsed");arrow.turn(open,motion.on());
            if(open && motion.on())SheetMotion.enter(contents);
        });
        LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=dp(4);into.addView(b,lp);
        contents.setPadding(dp(4),0,dp(4),dp(6));into.addView(contents);contents.setVisibility(GONE);return b;
    }
    private Chevron chevron(Button b){
        Chevron arrow=new Chevron(density());arrow.setBounds(0,0,dp(18),dp(18));
        b.setCompoundDrawablesRelative(null,null,arrow,null);return arrow;
    }
    int qualityValue(){return preset.ordinal();}
    private void savePreset(GraphicsPreset selected){
        preset=selected;prefs.edit().putInt("quality",qualityValue()).apply();updateGraphics();
    }
    private void updateGraphics(){
        boolean software=renderer.getSelectedItemPosition()==1;
        resolution.setEnabled(!sessionActive && !software);
        antiAlias.setEnabled(!sessionActive && !software && preset.tier!=0);
        antiAlias.setChecked(!software && preset.samples==2);
        String hint;
        // Android describes its own driver; that says nothing about a custom one.
        boolean custom=customDriver() && !software;
        String driver=custom?null:VulkanSupport.notice(vulkanVersion,software);
        if(software)hint=VulkanSupport.tooOld(vulkanVersion)?driver:"Software renderer · 480p";
        else if(preset==GraphicsPreset.LOW)hint="Nearest-neighbor scaling · edge smoothing off";
        else hint=(preset.tier==2?"Sharpened image · 4× filtering":"Linear scaling · 2× filtering")
                +(preset.samples==2?" · 2× MSAA":" · edge smoothing off");
        if(renderer.getSelectedItemPosition()==3)hint+=" · Experimental shared presentation";
        if(custom)hint+=" · Custom GPU driver";
        if(!software && driver!=null)hint+=" · "+driver;
        hint=Lang.counts(lang,hintWords(hint));
        if(!hint.contentEquals(qualityHint.getText()))qualityHint.setText(hint);
    }
    /** The installed custom driver's name, or null when there is none. */
    void driver(String name){driverName=name;driverNote=null;updateDriver();updateGraphics();}
    /** What is happening to the driver, or went wrong, right under its setting: the status line at the top is out of sight here. */
    void driverNote(String note){driverNote=note;updateDriver();}
    String driverName(){return driverName;}
    boolean customDriver(){return driverName!=null && GpuDriver.supported() && gpuDriver.getSelectedItemPosition()==GpuDriver.CUSTOM;}
    private void updateDriver(){
        driverStatus.setTextColor(driverNote==null?MUTED:GOLD);
        driverStatus.setText(driverNote!=null?driverNote:driverName!=null?driverName:tr("Optional: download a community driver, or add a driver ZIP you trust. If it can't start the game, the device driver is used."));
        driverRemove.setVisibility(driverName!=null?VISIBLE:GONE);
    }
    private GradientDrawable surface(int fill,int outline,int stroke){
        GradientDrawable drawable=new GradientDrawable();drawable.setCornerRadius(dp(3));
        drawable.setColor(fill);drawable.setStroke(dp(stroke),outline);return drawable;
    }
    /** Borderless rows (links, VSync): a warm wash and gold foot when focused or pressed. */
    private StateListDrawable linkBack(){
        StateListDrawable bg=new StateListDrawable();
        GradientDrawable lit=surface(0x26f6bf55,0x99f6bf55,1);
        bg.addState(new int[]{android.R.attr.state_focused},lit);
        bg.addState(new int[]{android.R.attr.state_pressed},lit);
        bg.addState(new int[0],new ColorDrawable(0));return bg;
    }
    private Button button(String text,Runnable action,boolean primary){
        Button b=new Button(getContext(),null,android.R.attr.borderlessButtonStyle);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44f8d58a),
                new BillSelect(density(),primary),null));
        word(b,text);b.setAllCaps(false);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setMinHeight(dp(52));b.setMinimumHeight(dp(52));
        b.setTextSize(primary?20:17);b.setTypeface(primary?displayFace():body());
        b.setPadding(dp(19),dp(3),dp(14),dp(4));b.setTextColor(PAPER);
        b.setStateListAnimator(pressAndLift());
        if(action!=null)b.setOnClickListener(v->action.run());return b;
    }
    /** The action bay's big plate (Enter the ring, Choose disc file, Resume bout, End session). */
    private Button action(String text,Runnable run,ActionPlate plate){
        Button b=new Button(getContext(),null,android.R.attr.borderlessButtonStyle);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),plate,null));
        word(b,text.toUpperCase(java.util.Locale.ROOT));b.setAllCaps(false);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setTextSize(22);b.setTypeface(displayFace());b.setLetterSpacing(.02f);
        b.setMinHeight(dp(64));b.setMinimumHeight(dp(64));b.setPadding(dp(26),dp(4),dp(48),dp(7));
        b.setTextColor(plate.text());b.setStateListAnimator(pressAndLift());
        b.setOnClickListener(v->run.run());
        LayoutParams lp=new LayoutParams(-1,-2);lp.topMargin=dp(6);lp.bottomMargin=dp(4);panel.addView(b,lp);
        return b;
    }
    private Button link(String text,Runnable run){
        Button b=new Button(getContext(),null,android.R.attr.borderlessButtonStyle);
        b.setBackground(linkBack());word(b,text);b.setAllCaps(false);b.setTextSize(15);
        b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{0xff7d7266,0xffe9dcc4}));
        b.setTypeface(body());b.setPadding(dp(2),0,dp(10),0);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setStateListAnimator(pressAndLift());b.setOnClickListener(v->run.run());return b;
    }
    /** Pressed rows dip, controller-focused rows lift slightly, everything else rests (the framework skips the
     *  animation when animations are off). */
    static android.animation.StateListAnimator pressAndLift(){
        android.animation.StateListAnimator states=new android.animation.StateListAnimator();
        states.addState(new int[]{android.R.attr.state_pressed},scaleTo(.975f,75));
        states.addState(new int[]{android.R.attr.state_focused},scaleTo(1.018f,110));
        states.addState(new int[0],scaleTo(1f,100));
        return states;
    }
    private static android.animation.Animator scaleTo(float scale,long ms){
        android.animation.ObjectAnimator a=android.animation.ObjectAnimator.ofPropertyValuesHolder((Object)null,
                android.animation.PropertyValuesHolder.ofFloat("scaleX",scale),android.animation.PropertyValuesHolder.ofFloat("scaleY",scale));
        a.setDuration(ms);a.setInterpolator(SheetMotion.settle());return a;
    }
    /** A gold rail on the left edge that glides to whichever row has controller focus. */
    private final FocusRail rail=new FocusRail();
    private final class FocusRail extends Drawable {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF at=new RectF(),from=new RectF(),to=new RectF();
        float shown;android.animation.ValueAnimator glide;
        void moveTo(View row){
            if(row==null || row.getParent()==null){fade(0f);return;}
            Rect r=new Rect();row.getDrawingRect(r);
            try{panel.offsetDescendantRectToMyCoords(row,r);}catch(IllegalArgumentException notInside){fade(0f);return;}
            to.set(r.left-dp(11),r.top+dp(4),r.left-dp(7),r.bottom-dp(4));
            if(shown<=0f || !motion.on()){at.set(to);fade(1f);invalidateSelf();return;}
            from.set(at);
            if(glide!=null)glide.cancel();
            glide=android.animation.ValueAnimator.ofFloat(0f,1f).setDuration(120);
            glide.setInterpolator(SheetMotion.settle());
            glide.addUpdateListener(a->{float f=(float)a.getAnimatedValue();
                at.set(from.left+(to.left-from.left)*f,from.top+(to.top-from.top)*f,from.right+(to.right-from.right)*f,from.bottom+(to.bottom-from.bottom)*f);
                invalidateSelf();});
            glide.start();fade(1f);
        }
        void fade(float target){shown=target;invalidateSelf();}
        @Override public void draw(Canvas c){
            if(shown<=0f || at.isEmpty())return;
            pen.setShader(new LinearGradient(0,at.top,0,at.bottom,0xfff6bf55,0xffaf3927,Shader.TileMode.CLAMP));
            c.drawRoundRect(at,dp(2),dp(2),pen);pen.setShader(null);
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private boolean isDescendant(View v){
        for(android.view.ViewParent p=v.getParent();p!=null;p=p.getParent())if(p==panel)return true;
        return false;
    }
    private boolean entered;
    /** First time the setup screen is on screen: rows rise in, top to bottom (capped so the last ones are not late).
     *  Everything is operable at once; the motion is decoration only. */
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        motion.input();
        if(entered || !motion.on())return;
        entered=true;
        post(()->{
            int k=0;
            for(int i=0;i<panel.getChildCount();i++){
                View child=panel.getChildAt(i);
                if(child.getVisibility()!=VISIBLE)continue;
                child.setAlpha(0f);child.setTranslationY(dp(k==0?18:14));
                child.animate().alpha(1f).translationY(0).setStartDelay(35L*Math.min(k++,8)+40)
                        .setDuration(240).setInterpolator(k<=2?SheetMotion.arrive():SheetMotion.settle()).start();
            }
        });
    }
    @Override protected void onDetachedFromWindow(){motion.stop();super.onDetachedFromWindow();}
    @Override protected void onVisibilityChanged(View changed,int visibility){
        super.onVisibilityChanged(changed,visibility);
        if(visibility==VISIBLE && motion!=null)motion.input();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){motion.input();return super.dispatchTouchEvent(e);}
    @Override public boolean dispatchKeyEvent(KeyEvent e){motion.input();return super.dispatchKeyEvent(e);}
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){motion.input();return super.dispatchGenericMotionEvent(e);}

    /** One ambient tick: the poster's light and dust, and the sheen that crosses the main action. */
    private void ambientFrame(){
        poster.invalidate();
        long t=motion.time();
        float sheen=((t+2400)%6800)/900f;
        Button main=play.getVisibility()==VISIBLE?play:disc;
        ActionPlate plate=main==play?playPlate:discPlate;
        ActionPlate other=plate==playPlate?discPlate:playPlate;
        other.sheen(-1f);
        plate.sheen(main.isEnabled() && sheen<1f?sheen:-1f);
    }
    private void arrange(boolean wide){
        landscape=wide;setOrientation(wide?HORIZONTAL:VERTICAL);
        poster.setLayoutParams(wide?new LayoutParams(0,-1,.42f):new LayoutParams(-1,dp(132)));
        settingsPane.setLayoutParams(wide?new LayoutParams(0,-1,.58f):new LayoutParams(-1,0,1));
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w),height=MeasureSpec.getSize(h);
        boolean wide=width>height;
        if(wide!=landscape)arrange(wide);
        if(!wide){
            int strip=height<dp(640)?dp(108):dp(132);
            if(poster.getLayoutParams().height!=strip)poster.getLayoutParams().height=strip;
        }
        // Cap the reading column near 560 dp; wide panes keep the extra room on the right.
        int pane=wide?Math.round(width*.58f):width,side=wide?dp(26):dp(18);
        int right=Math.max(side,pane-side-dp(560));
        if(panel.getPaddingRight()!=right || panel.getPaddingLeft()!=side)panel.setPadding(side,dp(wide?28:16),right,dp(22));
        super.onMeasure(w,h);
    }
    private Spinner choice(LinearLayout row,String title,String[] options,String key,int initial){
        LinearLayout tile=column();tile.setAddStatesFromChildren(true);tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30f6bf55),new PickerTile(density()),null));
        tile.setPadding(dp(12),dp(6),dp(34),dp(6));
        LayoutParams lp=new LayoutParams(0,-2,1);lp.topMargin=dp(6);
        if(row.getChildCount()>0)lp.leftMargin=dp(8);row.addView(tile,lp);
        TextView caption=label(title,13,MUTED);tile.addView(caption);
        Spinner picker=new Spinner(getContext(),Spinner.MODE_DROPDOWN);picker.setContentDescription(tr(title));
        picker.setBackground(null);picker.setMinimumHeight(dp(30));picker.setPadding(0,0,0,0);
        picker.setPopupBackgroundDrawable(surface(0xff2a231e,LINE,1));tile.addView(picker,new LayoutParams(-1,-2));
        caption.setOnClickListener(v->{if(picker.isEnabled())picker.performClick();});caption.setFocusable(false);
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(getContext(),android.R.layout.simple_spinner_item,options){
            private View option(int index,View recycled,boolean dropdown){
                TextView t=recycled instanceof TextView?(TextView)recycled:new TextView(getContext());
                t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dropdown?dp(12):0,0,dp(4),0);
                String item=tr(getItem(index));
                if("Device language".equals(getItem(index)))item+=" ("+(Lang.FR.equals(Lang.device())?"Français":"English")+")";
                t.setText(item);t.setTextColor(PAPER);t.setTextSize(17);t.setTypeface(body());
                t.setSingleLine(false);
                if(dropdown){t.setMinHeight(dp(48));t.setGravity(Gravity.CENTER_VERTICAL);}
                return t;
            }
            @Override public View getView(int index,View old,ViewGroup parent){
                return option(index,old,false);
            }
            @Override public View getDropDownView(int index,View old,ViewGroup parent){
                return option(index,old,true);
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);picker.setAdapter(adapter);
        picker.setSelection(Math.max(0,Math.min(options.length-1,prefs.getInt(key,initial))));
        picker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p,View v,int index,long id){
                boolean changed=prefs.getInt(key,initial)!=index;
                prefs.edit().putInt(key,index).apply();
                if(changed && "displayRoute".equals(key) && displayRouteChanged!=null)displayRouteChanged.run();
                if("renderer".equals(key) && antiAlias!=null)updateGraphics();
                if(changed && GpuDriver.KEY.equals(key)){updateGraphics();if(driverChosen!=null)driverChosen.run();}
                if(changed && Lang.KEY.equals(key)){lang=Lang.launcher(prefs);relabel();if(languageChanged!=null)languageChanged.run();}
                if(changed && LauncherMotion.KEY.equals(key)){motion.stop();motion.input();poster.invalidate();ambientFrame();}
            }
            public void onNothingSelected(AdapterView<?> p){}
        });
        return picker;
    }
    static String buildPhase(String message){
        if(message.startsWith("Linking") || message.startsWith("Saving prepared") || message.startsWith("Installing disc") || message.startsWith("Game ready"))
            return "4/4 · Finish install";
        if(message.startsWith("Compiling") || message.startsWith("Preparing shared") || message.startsWith("Reusing compiled") || message.startsWith("Retrying interrupted") || message.startsWith("Resuming saved"))
            return "3/4 · Compile";
        if(message.startsWith("Finding") || message.startsWith("Identifying") || message.startsWith("Analyzing") || message.startsWith("Translating") ||
                message.startsWith("Writing translated") || message.startsWith("Applying game fixes"))
            return "2/4 · Translate";
        return "1/4 · Prepare";
    }
    /** Fight Setup reads the running job from here (CornerActivity's import and Prepare game workers fill it). */
    void watch(BuildProgress progress){job=progress;}
    private final Runnable poll=this::pollJob;
    /** Called on every launcher refresh; while a job runs it also polls itself at 4 Hz for smooth counts. */
    void showBuildProgress(String message,long started){pollJob();}
    private void pollJob(){
        removeCallbacks(poll);
        if(job==null)return;
        BuildProgress.Snapshot s=job.snapshot();
        long now=android.os.SystemClock.elapsedRealtime();
        switch(s.state){
            case RUNNING:
                if(!jobRunning){jobRunning=true;bay.reset();applyActions();
                    bay.setVisibility(VISIBLE);if(motion.on())SheetMotion.appear(bay);}
                bay.show(s,now);
                postDelayed(poll,250);
                break;
            case READY:
                if(jobRunning && lastJobState==BuildProgress.State.RUNNING){
                    bay.show(s,now);
                    bay.stamp(motion.on() && isShown(),()->{job.clear();jobRunning=false;bay.setVisibility(GONE);applyActions();
                        if(motion.on() && play.getVisibility()==VISIBLE)SheetMotion.appear(play);
                        if(play.getVisibility()==VISIBLE && !play.isInTouchMode())play.requestFocus();});
                }else if(!bay.stamping()){job.clear();jobRunning=false;bay.setVisibility(GONE);applyActions();}
                break;
            default:
                // A failed job hands straight back: the status line carries the reason and the plate offers the retry.
                if(!bay.stamping()){if(s.state==BuildProgress.State.FAILED)job.clear();
                    if(jobRunning || bay.getVisibility()==VISIBLE){jobRunning=false;bay.setVisibility(GONE);applyActions();}}
        }
        lastJobState=s.state;
    }
    /** The action plates as the launcher state wants them, unless the progress bay holds their place. */
    private void applyActions(){
        play.setVisibility(playWanted && !jobRunning?VISIBLE:GONE);
        disc.setVisibility(discWanted && !jobRunning?VISIBLE:GONE);
        post(this::focusMain);
    }
    /** Controllers land on the action for the launcher's state (Enter the ring, Choose disc file, Resume bout) when
     *  nothing visible holds focus; touch mode is left alone. */
    private void focusMain(){
        if(isInTouchMode() || !isShown())return;
        View held=findFocus();
        if(held!=null && held.isShown())return;
        View main=play.getVisibility()==VISIBLE?play:disc.getVisibility()==VISIBLE?disc:null;
        if(main!=null)main.requestFocus();
    }
    void showState(String message,boolean ready,boolean busy,boolean active,boolean canPlay,
                   boolean customSave,boolean hasLower,boolean needsBuild,boolean startupFailed,boolean repair){
        // While the bay shows the worker's own lines, the heading says what is happening in plain words.
        if(jobRunning && job!=null)message=job.snapshot().stage>=0?"Preparing the game on this device":"Installing your disc";
        message=tr(message);
        if(!message.contentEquals(state.getText()))state.setText(message);
        playWanted=(ready&&!repair)||active||startupFailed;play.setEnabled(active||((ready||startupFailed)&&!busy&&canPlay));
        String action=startupFailed?"STARTUP DETAILS":active?"RESUME BOUT":needsBuild?"PREPARE GAME":"ENTER THE RING";action=tr(action);if(!action.contentEquals(play.getText()))play.setText(action);
        discWanted=active||!ready||repair;applyActions();disc.setEnabled(active||!busy);
        String pick=active?"End session":repair?"REPAIR DISC INSTALLATION":"CHOOSE DISC FILE";
        pick=tr(pick);if(!pick.contentEquals(disc.getText()))disc.setText(pick);
        // End session sits beside Resume bout as the quieter, red-edged choice; otherwise the disc plate is gold.
        if(discPlate.gold()==active){
            discPlate.gold(!active);disc.setTextColor(discPlate.text());
            disc.setTextSize(active?18:22);disc.setTypeface(active?body():displayFace());
            disc.setMinHeight(dp(active?52:64));disc.setMinimumHeight(dp(active?52:64));
        }
        playPlate.gold(true);
        boolean nowFresh=!ready&&!active&&!repair&&!startupFailed;
        String detail=jobRunning?"Keep Fight Setup open while it works. Settings stay available below."
                :"Original Xbox Fight Night Round 3  ·  ISO, ZIP or 7z";
        detail=tr(detail);if(!detail.contentEquals(discDetail.getText()))discDetail.setText(detail);
        discDetail.setVisibility(nowFresh || jobRunning?VISIBLE:GONE);
        if(nowFresh!=fresh || settingsToggle.getVisibility()==(nowFresh?GONE:VISIBLE)){
            fresh=nowFresh;
            settingsToggle.setVisibility(fresh?VISIBLE:GONE);settingsCaption.setVisibility(fresh?VISIBLE:GONE);
            settingsBody.setVisibility(!fresh || settingsOpened?VISIBLE:GONE);
        }
        saveFolder.setEnabled(!busy&&!active);updates.setEnabled(!busy&&!active);save.setEnabled(!busy&&!active);exportSave.setEnabled(!busy&&!active);defaultSave.setVisibility(customSave?VISIBLE:GONE);
        defaultSave.setEnabled(!busy&&!active);aspect.setEnabled(!active);quality.setEnabled(!active);
        pacing.setEnabled(!active);vsync.setEnabled(!active);
        sessionActive=active;renderer.setEnabled(!active);updateGraphics();
        gpuDriver.setEnabled(!active && !busy);driverGet.setEnabled(!active && !busy);driverPick.setEnabled(!active && !busy);driverRemove.setEnabled(!active && !busy);
        card.setVisibility(hasLower?GONE:VISIBLE);
        problem.setVisibility(problemAvailable && !busy && !active?VISIBLE:GONE);
    }
    /** The graphics hint is built from fixed pieces; translate each one. */
    private String hintWords(String hint){
        if(!Lang.FR.equals(lang))return hint;
        StringBuilder out=new StringBuilder();
        for(String part:hint.split(" \u00b7 ")){if(out.length()>0)out.append(" \u00b7 ");out.append(tr(part));}
        return out.toString();
    }
    /** A European disc carries English and French text: offer the game language; the US disc gets a note. */
    void europeanDisc(boolean european,boolean installed){
        int game=european?VISIBLE:GONE,note=installed && !european?VISIBLE:GONE;
        if(gameLanguageRow.getVisibility()!=game)gameLanguageRow.setVisibility(game);
        if(usDiscNote.getVisibility()!=note)usDiscNote.setVisibility(note);
    }
    /** Every text again in the chosen language, without rebuilding the screen (focus and scroll stay). */
    private void relabel(){
        for(Object[] w:words)((TextView)w[0]).setText(tr((String)w[1]));
        vsync.setTextOn(tr("VSync  On"));vsync.setTextOff(tr("VSync  Off"));vsync.setText(vsync.isChecked()?vsync.getTextOn():vsync.getTextOff());
        quality.relabel(new String[]{tr("Low"),tr("Medium"),tr("High")});
        pacing.relabel(new String[]{tr("30 FPS"),tr("45 FPS"),tr("60 FPS")});
        aspect.relabel(new String[]{tr("Widescreen 16:9"),tr("Original 4:3")});
        for(Spinner picker:new Spinner[]{renderer,resolution,rumble,displayRoute,animations,launcherLanguage,gameLanguage,gpuDriver}){
            ((ArrayAdapter<?>)picker.getAdapter()).notifyDataSetChanged();
        }
        bay.language(lang);
        updateDriver();updateGraphics();
        settingsToggle.setStateDescription(tr(settingsBody.getVisibility()==VISIBLE?"Expanded":"Collapsed"));
    }
    DiscFonts fonts(){return faces;}
    /** Faces GameDialog uses so dialogs match the launcher. */
    Typeface display(){return displayFace();}
    Typeface plain(){return body();}
    void openAdvancedGraphics(){
        if(settingsBody.getVisibility()!=VISIBLE){settingsOpened=true;settingsBody.setVisibility(VISIBLE);}
        if(graphicsDetails.getVisibility()!=VISIBLE)advanced.performClick();
    }
    Bitmap cornerArt(){return cornerArt;}
    Bitmap[] trainingArt(){return trainingArt;}

    private Bitmap art(File game,String name){
        try{
            return Bitmap.createBitmap(DiscPoster.read(game,name),DiscPoster.WIDTH,DiscPoster.HEIGHT,Bitmap.Config.ARGB_8888);
        }catch(IOException ignored){return null;}
    }
    private void applyFonts(View v){
        if(v instanceof TextView){
            TextView t=(TextView)v;
            boolean display=v==play||v==heading||(v==disc&&discPlate.gold())||v instanceof RadioButton||"section".equals(v.getTag());
            t.setTypeface(v==versionLabel?Typeface.MONOSPACE:display?displayFace():body());
        }
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)applyFonts(g.getChildAt(i));
        }
    }
    void loadDiscPoster(File game){
        if(requestedArt)return;
        requestedArt=true;
        DiscFonts current=faces;
        new Thread(()->{
            DiscFonts fonts=current==DiscFonts.FALLBACK?DiscFonts.load(game):current;
            Typeface plain=DiscFonts.plain(game);
            post(()->{
                faces=fonts;launcherBody=plain;applyFonts(panel);bay.fonts(displayFace(),body());
                for(Spinner picker:new Spinner[]{renderer,resolution,rumble,displayRoute,animations,gpuDriver})
                    ((ArrayAdapter<?>)picker.getAdapter()).notifyDataSetChanged();
            });
            Bitmap title=art(game,"xldstr.bin"),photo=art(game,"xldout.bin"),portrait=art(game,"xpreload.bin");
            Bitmap graded=gradePortrait(portrait);
            Bitmap[] photos=null;
            try{
                int[][] pixels=TraxArt.training(game);photos=new Bitmap[pixels.length];
                for(int i=0;i<photos.length;i++)photos[i]=Bitmap.createBitmap(pixels[i],TraxArt.CAMP_WIDTH[i],TraxArt.CAMP_WIDTH[i],Bitmap.Config.ARGB_8888);
            }catch(IOException ignored){}
            final Bitmap[] camp=photos;
            CareerArt career=new CareerArt(game);
            Bitmap[] music=null;
            try{
                int[][] pixels=TraxArt.load(game);music=new Bitmap[pixels.length];
                for(int i=0;i<music.length;i++)music[i]=Bitmap.createBitmap(pixels[i],TraxArt.WIDTH[i],64,Bitmap.Config.ARGB_8888);
            }catch(IOException ignored){}
            final Bitmap[] sprites=music;
            Bitmap[] mainSprites=null;
            try{
                int[][] pixels=TraxArt.mainMenu(game,DiscFonts.ogxStencil(game));
                mainSprites=new Bitmap[pixels.length];
                for(int i=0;i<pixels.length;i++)mainSprites[i]=Bitmap.createBitmap(pixels[i],
                        TraxArt.MENU_WIDTH[i],TraxArt.MENU_HEIGHT[i],Bitmap.Config.ARGB_8888);
            }catch(IOException ignored){}
            final Bitmap[] importedMenu=mainSprites;
            Bitmap[] bills=RootIllustration.load(game,camp,importedMenu);
            post(()->{
                mainMenuArt=importedMenu;rootArt=bills;
                careerArt=career;trainingArt=camp;traxArt=sprites;cornerArt=photo;poster.setArt(title);
                setupArt.portrait(graded,motion.on() && isShown());
            });
        },"fight-artwork").start();
    }

    /** The main action's plate: gold with a clipped corner and a chevron, or (End session) a dark plate with a red
     *  edge. A sheen crosses the gold plate now and then while the launcher's ambient clock runs. */
    static final class ActionPlate extends Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape=new Path(),chevron=new Path();
        private final RectF inner=new RectF();
        private final float d;
        private boolean gold,lit,pressed,enabled=true;
        private float sheen=-1f;
        private Shader face,grain,glint;
        private final Matrix band=new Matrix();
        ActionPlate(float density,boolean gold){d=density;this.gold=gold;grain=FightBill.Grain.shader();
            glint=new LinearGradient(-1,0,1,0,new int[]{0x00fffaf0,0x80fffaf0,0x00fffaf0},null,Shader.TileMode.CLAMP);}
        boolean gold(){return gold;}
        void gold(boolean value){if(gold==value)return;gold=value;rebuild();invalidateSelf();}
        ColorStateList text(){
            return new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},
                    gold?new int[]{0xff4a3d2f,0xff1b120b}:new int[]{0xff7d7266,PAPER});
        }
        void sheen(float phase){
            if(phase==sheen)return;
            boolean was=sheen>=0f;sheen=phase;
            if(was || phase>=0f)invalidateSelf();
        }
        @Override public boolean isStateful(){return true;}
        @Override protected boolean onStateChange(int[] states){
            boolean f=false,p=false,e=false;
            for(int s:states){
                if(s==android.R.attr.state_focused)f=true;
                if(s==android.R.attr.state_pressed)p=true;
                if(s==android.R.attr.state_enabled)e=true;
            }
            if(f==lit && p==pressed && e==enabled)return false;
            lit=f;pressed=p;enabled=e;rebuild();invalidateSelf();return true;
        }
        @Override protected void onBoundsChange(Rect b){rebuild();}
        private void rebuild(){
            Rect b=getBounds();if(b.isEmpty())return;
            inner.set(b.left+3*d,b.top+3*d,b.right-3*d,b.bottom-3*d);
            float cut=gold?Math.min(14*d,inner.height()*.3f):0;
            shape.reset();shape.moveTo(inner.left,inner.top);shape.lineTo(inner.right-cut,inner.top);
            shape.lineTo(inner.right,inner.top+cut);shape.lineTo(inner.right,inner.bottom);shape.lineTo(inner.left,inner.bottom);shape.close();
            int top,bottom;
            if(!enabled){top=gold?0xff6c5a42:0xff27221e;bottom=gold?0xff5a4a36:0xff221d19;}
            else if(gold){top=pressed?0xffe0a443:0xfff8c963;bottom=pressed?0xffc98a30:0xffe7a83f;}
            else{top=pressed?0xff3a2a22:0xff2c2420;bottom=pressed?0xff30221b:0xff241d19;}
            face=new LinearGradient(0,inner.top,0,inner.bottom,top,bottom,Shader.TileMode.CLAMP);
            float cx=inner.right-24*d,cy=inner.centerY(),s=5.5f*d;
            chevron.reset();chevron.moveTo(cx-s*.5f,cy-s);chevron.lineTo(cx+s*.5f,cy);chevron.lineTo(cx-s*.5f,cy+s);
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();if(b.isEmpty())return;
            if(face==null)rebuild();
            paint.setStyle(Paint.Style.FILL);paint.setShader(face);paint.setAlpha(255);c.drawPath(shape,paint);
            paint.setShader(grain);paint.setColor(gold?0xff6b3a10:0xffffe8c8);paint.setAlpha(gold?26:14);c.drawPath(shape,paint);paint.setShader(null);
            if(gold){
                paint.setColor(enabled?0xffb7772b:0xff4a3d2f);c.drawRect(inner.left,inner.bottom-3*d,inner.right,inner.bottom,paint);
                paint.setColor(0x66fff4d8);c.drawRect(inner.left,inner.top,inner.right-Math.min(14*d,inner.height()*.3f),inner.top+Math.max(1,d),paint);
            }else{
                paint.setColor(enabled?0xffb4503a:0xff4a3a30);c.drawRect(inner.left,inner.top,inner.left+4*d,inner.bottom,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,d));paint.setColor(enabled?0xff7a3a2a:0xff3a302a);
                c.drawPath(shape,paint);paint.setStyle(Paint.Style.FILL);
            }
            if(sheen>=0f && enabled && gold){
                float w=inner.width()*.28f,x=inner.left-w+sheen*(inner.width()+w*2);
                band.setScale(w,1);band.postTranslate(x,0);glint.setLocalMatrix(band);
                c.save();c.clipPath(shape);paint.setShader(glint);paint.setAlpha(255);c.drawRect(inner,paint);paint.setShader(null);c.restore();
            }
            if(gold){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.2f*d);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(enabled?0xff1b120b:0xff4a3d2f);c.drawPath(chevron,paint);paint.setStyle(Paint.Style.FILL);
            }
            if(lit || pressed){
                // Focus: a cream outline just outside the plate, the same cut as the plate itself.
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2*d);paint.setColor(0xfffff3da);
                c.save();float sx=(b.width()-2*d)/inner.width(),sy=(b.height()-2*d)/inner.height();
                c.scale(sx,sy,inner.centerX(),inner.centerY());c.drawPath(shape,paint);c.restore();paint.setStyle(Paint.Style.FILL);
            }
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    /** A dropdown tile: dark plate, hairline, gold chevron on the right; a cream outline under controller focus. */
    private static final class PickerTile extends Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r=new RectF();
        private final Path arrow=new Path();
        private final float d;private boolean lit,enabled=true;
        PickerTile(float density){d=density;}
        @Override public boolean isStateful(){return true;}
        @Override protected boolean onStateChange(int[] states){
            boolean f=false,e=false;
            for(int s:states){if(s==android.R.attr.state_focused || s==android.R.attr.state_pressed)f=true;if(s==android.R.attr.state_enabled)e=true;}
            if(f==lit && e==enabled)return false;
            lit=f;enabled=e;invalidateSelf();return true;
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();r.set(b.left+d,b.top+d,b.right-d,b.bottom-d);
            paint.setStyle(Paint.Style.FILL);paint.setColor(!enabled?0xff221d19:lit?0xff3a2e24:TILE);c.drawRoundRect(r,3*d,3*d,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(lit?2*d:Math.max(1,d));
            paint.setColor(lit?0xfffff3da:!enabled?0xff3a332c:0xff5d4f40);c.drawRoundRect(r,3*d,3*d,paint);
            float cx=r.right-18*d,cy=r.centerY(),s=5*d;
            arrow.reset();arrow.moveTo(cx-s,cy-s*.45f);arrow.lineTo(cx,cy+s*.5f);arrow.lineTo(cx+s,cy-s*.45f);
            paint.setStrokeWidth(2*d);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setColor(enabled?GOLD:0xff5a4e40);c.drawPath(arrow,paint);
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    /** Disclosure chevron that turns as its section opens or closes. */
    private static final class Chevron extends Drawable {
        private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;private float turn;private android.animation.ValueAnimator spin;
        Chevron(float density){d=density;}
        void turn(boolean open,boolean animate){
            float target=open?1f:0f;
            if(spin!=null)spin.cancel();
            if(!animate){turn=target;invalidateSelf();return;}
            spin=android.animation.ValueAnimator.ofFloat(turn,target).setDuration(180);
            spin.setInterpolator(SheetMotion.settle());
            spin.addUpdateListener(a->{turn=(float)a.getAnimatedValue();invalidateSelf();});spin.start();
        }
        @Override public void draw(Canvas c){
            Rect r=getBounds();float cx=r.exactCenterX(),cy=r.exactCenterY(),s=r.width()*.28f;
            c.save();c.rotate(180f*turn,cx,cy);
            pen.setColor(GOLD);pen.setStrokeWidth(2*d);pen.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(cx-s,cy-s*.45f,cx,cy+s*.5f,pen);c.drawLine(cx,cy+s*.5f,cx+s,cy-s*.45f,pen);
            c.restore();
        }
        @Override public void setAlpha(int value){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    /** The portrait crop (directive: about x=180-466, y=12-242 of the 640x480 decode), desaturated toward warm ink. */
    static Bitmap gradePortrait(Bitmap source){
        if(source==null)return null;
        Bitmap out=Bitmap.createBitmap(286,230,Bitmap.Config.ARGB_8888);
        Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix m=new ColorMatrix();m.setSaturation(.45f);
        m.postConcat(new ColorMatrix(new float[]{1.05f,0,0,0,10, 0,.9f,0,0,2, 0,0,.78f,0,-4, 0,0,0,1,0}));
        p.setColorFilter(new ColorMatrixColorFilter(m));
        new Canvas(out).drawBitmap(source,new Rect(180,12,466,242),new Rect(0,0,286,230),p);
        return out;
    }
    /** Behind the settings: the walkout portrait (from the player's disc), graded toward warm ink and fixed top right;
     *  before that, a quiet repeat of the bill's ropes. Static paper grain over both. */
    private final class SetupBackdrop extends Drawable {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF position=new RectF();
        private LinearGradient shade,fade;
        private Shader grain;
        private Bitmap portrait;
        private long arrived=-1;
        void portrait(Bitmap graded,boolean animate){
            portrait=graded;arrived=animate?android.os.SystemClock.uptimeMillis():-1;
            onBoundsChange(getBounds());invalidateSelf();
            if(animate)settingsPane.postInvalidateOnAnimation();
        }
        @Override protected void onBoundsChange(Rect b){
            if(b.isEmpty())return;
            float w=b.width(),h=b.height();
            float pw=Math.min(w*.66f,h*.62f*286f/230f),ph=pw*230f/286f;
            position.set(b.right-pw,b.top,b.right,b.top+ph);
            shade=new LinearGradient(b.left,0,b.right,0,new int[]{PANEL,0xf21c1613,0x991c1613,0x801c1613},
                    new float[]{0,.36f,.78f,1},Shader.TileMode.CLAMP);
            fade=new LinearGradient(0,position.top+ph*.35f,0,position.bottom,0x001c1613,PANEL,Shader.TileMode.CLAMP);
            grain=FightBill.Grain.shader();
        }
        @Override public void draw(Canvas c){
            Rect b=getBounds();if(b.isEmpty())return;
            paint.setShader(null);paint.setColor(PANEL);c.drawRect(b,paint);
            if(portrait!=null){
                float mix=1f;
                if(arrived>=0){mix=Math.min(1f,(android.os.SystemClock.uptimeMillis()-arrived)/600f);
                    if(mix<1f)settingsPane.postInvalidateOnAnimation();else arrived=-1;}
                paint.setColor(-1);paint.setAlpha(Math.round(255*mix));c.drawBitmap(portrait,null,position,paint);paint.setAlpha(255);
                paint.setShader(shade);c.drawRect(b,paint);
                paint.setShader(fade);c.drawRect(position,paint);paint.setShader(null);
            }else{
                // The bill's ropes again, faint, angled out of the poster behind the heading.
                float w=b.width(),h=b.height();
                paint.setColor(0xff3a2c24);paint.setStrokeWidth(Math.max(2,w*.004f));
                for(int i=0;i<3;i++)c.drawLine(b.left+w*.35f,b.top+h*(.2f+i*.045f),b.right,b.top+h*(.1f+i*.04f),paint);
                paint.setColor(0xff2e231d);c.drawRect(b.right-w*.035f,b.top,b.right-w*.02f,b.top+h*.3f,paint);
            }
            paint.setShader(grain);paint.setColor(0xfffff0d8);paint.setAlpha(14);c.drawRect(b,paint);paint.setShader(null);paint.setAlpha(255);
        }
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
        @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    }

    /** The poster: the drawn fight bill until the player's disc artwork arrives, then the title art with a slow
     *  push-in, a light pass and drifting dust. Ambient motion follows LauncherMotion. */
    private final class Poster extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final Matrix transform=new Matrix(),drift=new Matrix(),band=new Matrix();
        final FightBill bill;
        final FightBill.Dust dust;
        Bitmap artwork;
        long artAt=-1;
        LinearGradient topFade,bottomFade,sweep,vignette;
        Shader grain;
        float artTop,artBottom;
        Poster(Context c){super(c);setContentDescription("Fight Night Round 3");
            bill=new FightBill(c.getResources().getDisplayMetrics().density);
            dust=new FightBill.Dust(c.getResources().getDisplayMetrics().density,18);grain=FightBill.Grain.shader();
            sweep=new LinearGradient(-1,0,1,0,new int[]{0x00fff3d6,0x3cfff3d6,0x00fff3d6},null,Shader.TileMode.CLAMP);}
        void setArt(Bitmap image){
            if(image==null)return;
            artwork=Bitmap.createBitmap(image,0,0,image.getWidth(),416);
            artAt=motion.awake()?android.os.SystemClock.uptimeMillis():-1;
            positionArt(getWidth(),getHeight());invalidate();motion.kick();
        }
        @Override protected void onSizeChanged(int w,int h,int oldWidth,int oldHeight){
            bill.size(w,h,landscape,Typeface.create("sans-serif-condensed",Typeface.BOLD));
            positionArt(w,h);
        }
        private void positionArt(int w,int h){
            if(w<=0 || h<=0)return;
            vignette=new LinearGradient(0,0,0,h,new int[]{0x55000000,0x00000000,0x00000000,0x66000000},new float[]{0,.22f,.7f,1},Shader.TileMode.CLAMP);
            if(artwork==null)return;
            float scale=Math.min(Math.max(w/640f,h/416f),Math.min(w/520f,h/285f));
            artTop=h*(landscape?.45f:.5f)-160*scale;artBottom=artTop+artwork.getHeight()*scale;
            transform.setScale(scale,scale);transform.postTranslate((w-640*scale)*.5f,artTop);
            float fade=Math.min(dp(60),(artBottom-artTop)*.18f);
            topFade=new LinearGradient(0,artTop,0,artTop+fade,0xff211912,0x00211912,Shader.TileMode.CLAMP);
            bottomFade=new LinearGradient(0,artBottom-fade,0,artBottom,0x00211912,0xff211912,Shader.TileMode.CLAMP);
            dust.area(w*.08f,Math.max(0,artTop),w*.92f,Math.min(h,artBottom));
            // A narrow banner wider than the art: melt the art's sides into the poster ink.
            artLeft=(w-640*scale)*.5f;artRight=artLeft+640*scale;
            float side=Math.min(dp(48),640*scale*.12f);
            leftFade=new LinearGradient(artLeft,0,artLeft+side,0,0xff211912,0x00211912,Shader.TileMode.CLAMP);
            rightFade=new LinearGradient(artRight-side,0,artRight,0,0x00211912,0xff211912,Shader.TileMode.CLAMP);
            sideFade=side;
        }
        float artLeft,artRight,sideFade;
        LinearGradient leftFade,rightFade;
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();
            long t=motion.time();boolean moving=motion.awake();
            float mix=artwork==null?0f:artAt<0?1f:Math.min(1f,(android.os.SystemClock.uptimeMillis()-artAt)/600f);
            if(mix>=1f)artAt=-1;else if(artwork!=null)postInvalidateOnAnimation();
            if(mix<1f)bill.draw(c,t,moving,1f);
            if(artwork!=null && topFade!=null){
                int a=Math.round(255*mix);
                paint.setShader(null);paint.setColor(0xff211912);paint.setAlpha(a);c.drawRect(0,0,w,h,paint);
                paint.setColor(-1);paint.setAlpha(a);
                if(moving && landscape){
                    // A slow push-in and drift over 22 s, centred on the title lockup.
                    float phase=(float)(.5-.5*Math.cos(2*Math.PI*(t%22000)/22000.0));
                    drift.set(transform);
                    drift.postScale(1f+.025f*phase,1f+.025f*phase,w*.5f,(artTop+artBottom)*.5f);
                    drift.postTranslate(-dp(4)*phase,0);
                    c.drawBitmap(artwork,drift,paint);
                }else c.drawBitmap(artwork,transform,paint);
                // Every 7 s a band of light crosses the title.
                float pass=moving?((t+1600)%7000)/900f:2f;
                if(pass<1f){
                    float bw=w*.22f,x=-bw+pass*(w+bw*2);
                    band.setScale(bw,1);band.postTranslate(x,0);sweep.setLocalMatrix(band);
                    paint.setShader(sweep);paint.setAlpha(a);
                    c.drawRect(0,Math.max(0,artTop),w,Math.min(h,artBottom),paint);paint.setShader(null);
                }
                if(artTop>0){paint.setShader(topFade);paint.setAlpha(a);c.drawRect(0,artTop,w,Math.min(h,artTop+dp(60)),paint);}
                if(artBottom<h){paint.setShader(bottomFade);paint.setAlpha(a);c.drawRect(0,Math.max(0,artBottom-dp(60)),w,artBottom,paint);}
                if(artLeft>0 && leftFade!=null){
                    paint.setShader(leftFade);paint.setAlpha(a);c.drawRect(artLeft-1,0,artLeft+sideFade,h,paint);
                    paint.setShader(rightFade);c.drawRect(artRight-sideFade,0,artRight+1,h,paint);
                }
                paint.setShader(null);
                dust.draw(c,t,moving,a,paint);
                paint.setShader(vignette);paint.setAlpha(a);c.drawRect(0,0,w,h,paint);
                paint.setShader(grain);paint.setColor(0xfffff0d8);paint.setAlpha(Math.round(a*.07f));c.drawRect(0,0,w,h,paint);paint.setShader(null);
            }
            paint.setShader(null);paint.setColor(0xff8a5a32);paint.setAlpha(255);
            if(landscape)c.drawRect(w-Math.max(1,dp(1.5f)),0,w,h,paint);else c.drawRect(0,h-Math.max(1,dp(1.5f)),w,h,paint);
        }
    }
}
