package org.oxideshift.corner;

import android.app.*;
import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.hardware.display.DisplayManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.input.InputManager;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.*;
import java.util.Map;

public class CornerActivity extends Activity implements DisplayManager.DisplayListener, InputManager.InputDeviceListener {
    static final int DISC=1, SAVE=2;
    private static final int EXPORT_FOLDER=3, WRITE_SAVE=4, BACKUP_FOLDER=5, DRIVER=6;
    private static final class Engine {
        volatile boolean importing,discNeedsRepair;
        volatile long buildStarted;
        volatile String note="";
        volatile CornerSession session;
        volatile File frame;
        /** The running disc import or game preparation, for Fight Setup's progress bay. */
        final BuildProgress progress=new BuildProgress();
    }
    /** A worker's status line: shown as the setup note and read into the progress snapshot. */
    private static void note(String message){engine.note=message;engine.progress.accept(message,SystemClock.elapsedRealtime());}
    private static final Engine engine=new Engine();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final FightPad pad=new FightPad();
    private SharedPreferences prefs;
    private DisplayManager displays;
    private InputManager inputs;
    private LinearLayout root;
    private FrameLayout body;
    private FightMenu menu;
    /** Launcher text in the player's language (Lang). */
    private String tr(String english){return Lang.tr(Lang.launcher(prefs),english);}
    android.graphics.Typeface customFace(){return menu==null?DiscFonts.FALLBACK.stencil:menu.fonts().stencil;}
    /** Dialog heading and button face (the disc's stencil once imported, condensed bold before). */
    android.graphics.Typeface displayFace(){return menu==null?android.graphics.Typeface.create("sans-serif-condensed",android.graphics.Typeface.BOLD):menu.display();}
    /** Dialog copy face (the disc's plain face once imported). */
    android.graphics.Typeface plainFace(){return menu==null?DiscFonts.FALLBACK.body:menu.plain();}
    private ReleaseUpdates updates;
    private CrashReports crashReports;
    private DeviceCheckin checkin;
    private PadRumble rumble;
    private boolean resumed,awake,screenOff,hingeClosed;
    private SensorManager sensors;
    private final BroadcastReceiver powerEvents=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent){
            // A suspended hinge sensor may never deliver the opening sample. A new
            // Android screen-on cycle invalidates the angle sampled before sleep.
            if(screenOff && Intent.ACTION_SCREEN_ON.equals(intent.getAction()))hingeClosed=false;
            screenOff=Intent.ACTION_SCREEN_OFF.equals(intent.getAction());
            syncPower();
        }
    };
    private final SensorEventListener hinge=new SensorEventListener(){
        public void onAccuracyChanged(Sensor sensor,int accuracy){}
        public void onSensorChanged(SensorEvent event){
            float angle=event.values[0];
            boolean closed=angle<=3f || (hingeClosed && angle<12f);
            if(closed!=hingeClosed){hingeClosed=closed;syncPower();}
        }
    };
    private int hapticGeneration;
    private final MenuContext soundMenus=new MenuContext();
    private GameScreen screen;
    private TopFpsCounter fpsCounter;
    private WebView local;
    private Button back;
    private Presentation presentation;
    private FrameLayout lowerPanel;
    private AchievementDisplay achievementDisplay;
    private RingsideView ringside;
    private final java.util.HashSet<Long> backKeys=new java.util.HashSet<>();
    private CornerControls.Key touchKey;
    private final CutmanGesture primaryTreatment=new CutmanGesture(this::treatmentStick,this::primaryTreatmentReady);
    private boolean treating;
    private int treatX,treatY;
    private final Runnable release=()->{touchKey=null;sendPad();};
    private MediaPlayer music;
    private SaveBackups backups;
    private boolean folderPromptShown;
    private TraxOverlay traxOverlay;
    private String html,lastJson="";
    private File base,host;
    private DiscBuild discBuild;
    private String startupIssue="";
    private int startupExit=-2;
    private boolean foreground, viewingGame,viewingCard;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        base=getFilesDir();prefs=getSharedPreferences("fight-setup",MODE_PRIVATE);breadcrumb=new Breadcrumb(this);
        TrackLog.attach(base);
        try{GameLibrary.recoverDisc(base.toPath());}catch(IOException e){engine.note="Could not recover the previous disc installation";}
        refreshDiscRepair();
        File installRoot=base;
        if(new File(installRoot,"disc-copy.tmp").exists())new Thread(()->{
            try{GameLibrary.clearInterruptedImport(installRoot.toPath());}
            catch(IOException e){android.util.Log.i("FightNight","Interrupted import cleanup will retry",e);}
        },"Fight Night import cleanup").start();
        crashReports=new CrashReports(this);
        review=new ReviewPrompt(this);discord=new DiscordNotice(this);
        checkin=new DeviceCheckin(this,prefs,this::active);
        backups=SaveBackups.get(this);
        if(!active() && !backups.selectionPending())backups.snapshot(saves());
        inputs=getSystemService(InputManager.class);
        sensors=getSystemService(SensorManager.class);
        displays=(DisplayManager)getSystemService(DISPLAY_SERVICE);
        host=new File(getApplicationInfo().nativeLibraryDir,"libfightnight_host.so");
        if(new File(getApplicationInfo().nativeLibraryDir,"libdisc_runner.so").isFile()){
            DiscImage.palSupported=DiscRegion.palBundled(this);
            try{discBuild=new DiscBuild(this,()->new File(game(),"default.xbe"));host=discBuild.runner;}
            catch(IOException e){startupExit=-3;startupIssue="The signed compiler kit could not be read. Install the complete APK over this app to repair it.";}
        }
        if(startupIssue.isEmpty() && !host.canExecute())startupIssue="Android could not open the game runtime. Install the complete ARM64 APK over this app to repair it.";
        if(startupIssue.isEmpty() && !GameScreen.readerAvailable){
            startupExit=-4;startupIssue="Android could not load the display library. Install the complete ARM64 APK over this app to repair it.";
        }
        try(InputStream in=getAssets().open("corner.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);html=out.toString("UTF-8");
        }catch(IOException e){throw new IllegalStateException(e);}
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(FightMenu.INK);
        back=new Button(this);back.setTypeface(customFace());back.setText("Return to fight setup");back.setOnClickListener(v->setup());root.addView(back);
        body=new FrameLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        // Over everything: asks for landscape when Android hands the app a portrait window (split screen, large screens).
        addContentView(new RotateCard(this,prefs,this::displayFace,this::plainFace),new ViewGroup.LayoutParams(-1,-1));
        updates=new ReleaseUpdates(this,()->awake && !viewingGame && !viewingCard && !active() && !engine.importing);
        String version="";
        try{version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        menu=new FightMenu(this,prefs,DiscFonts.load(game()),version==null?"":ReleaseVersion.display(version),()->{if(active()){
            CornerSession current=engine.session;
            new GameDialog(this).focus(AlertDialog.BUTTON_NEGATIVE).destructive(AlertDialog.BUTTON_POSITIVE).setTitle(tr("End this game session?"))
                    .setNegativeButton(tr("Cancel"),null).setPositiveButton(tr("End session"),(dialog,which)->{
                        if(engine.session==current){current.stop();setup();}
                    }).show();
        }else choose(DISC);},
                this::saveOptions,this::prepareSaveExport,this::launch,this::showCard,()->{
            prefs.edit().remove("save").apply();engine.note="Default save selected";
        },updates::tap);
        menu.displayRouteChanged=this::layout;
        showDriver();
        menu.pickDriver=()->choose(DRIVER);
        menu.getDriver=this::offerDrivers;
        // "Custom driver" with nothing installed offers the downloads; the choice is made once a driver is in place.
        menu.driverChosen=()->{
            if(menu.gpuDriver.getSelectedItemPosition()==GpuDriver.CUSTOM && GpuDriver.installed(base)==null){
                selectDriver(GpuDriver.DEVICE);offerDrivers();
            }
        };
        menu.removeDriver=this::removeDriver;
        menu.openDiscord=()->DiscordNotice.open(this);menu.showArtwork=()->BrandArt.show(this);menu.reportProblem=this::reportProblem;
        menu.languageChanged=this::refresh;
        menu.watch(engine.progress);
        // Player button map applies at once, also while Fight Setup sits over a live bout.
        pad.map(PadMap.decode(prefs.getString(ButtonMapSection.KEY,"")));
        menu.padMapChanged=()->{if(pad.map(PadMap.decode(prefs.getString(ButtonMapSection.KEY,""))))sendRelease();};
        rumble=new PadRumble(this);
        menu.soundtrack.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("music",on).apply();syncMusic();});
        menu.saveFolder.setOnClickListener(v->chooseBackupFolder());
        body.addView(menu);back.setVisibility(View.GONE);
        BrandArt.firstStart(this);
        root.post(this::immersive);
        if(state!=null && state.getBoolean("game") && engine.frame!=null)showGame();
    }
    private File game(){
        File fresh=new File(base,"retail/game");
        return new File(fresh,"default.xbe").isFile()?fresh:new File(base,"game");
    }
    private void refreshDiscRepair(){
        try{engine.discNeedsRepair=GameLibrary.needsDiscRepair(game().toPath());}
        catch(IOException e){engine.note="Could not read installed disc files";}
    }
    private File saves(){
        String id=prefs.getString("save","");
        return id.isEmpty()?new File(base,"saves"):new File(new File(base,"save-slots"),id);
    }
    private void choose(int type){
        if(updates.installing())return;
        if(engine.importing||active())return;
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(intent,type);
    }
    private void showDriver(){
        GpuDriver driver=GpuDriver.installed(base);
        if(driver==null)selectDriver(GpuDriver.DEVICE);
        menu.driver(driver==null?null:driver.title);
    }
    private void selectDriver(int choice){
        prefs.edit().putInt(GpuDriver.KEY,choice).apply();menu.gpuDriver.setSelection(choice);
    }
    private void removeDriver(){
        if(engine.importing || active())return;
        try{GpuDriver.remove(base);engine.note="Custom GPU driver removed";}
        catch(IOException e){engine.note="The custom GPU driver could not be removed.";}
        showDriver();refresh();
    }
    private void offerDrivers(){
        if(engine.importing || active() || updates.installing())return;
        GpuDriver driver=GpuDriver.installed(base);
        DriverList.show(this,driver==null?"":driver.title,entry->{
            String doing=tr("Downloading the GPU driver");
            addDriver(doing,"The driver couldn't be downloaded. Check your connection, or try another driver.",()->{
                java.net.HttpURLConnection[] link={null};
                try{
                    DriverCatalog.download(entry,e->(link[0]=GameUpdate.openRelease(e.url)).getInputStream(),base,
                            android.os.Build.VERSION.SDK_INT,percent->{
                                String now=doing+" \u00b7 "+percent+"%";engine.note=now;main.post(()->{if(engine.importing)menu.driverNote(now);});
                            });
                }finally{if(link[0]!=null)link[0].disconnect();}
            });
        });
    }
    private void importDriver(Uri uri){
        Context app=getApplicationContext();
        addDriver("Adding the GPU driver","The driver file could not be read. Choose it again.",()->{
            try(InputStream in=app.getContentResolver().openInputStream(uri)){
                if(in==null)throw new FileNotFoundException();
                GpuDriver.install(in,base,android.os.Build.VERSION.SDK_INT);
            }
        });
    }
    private interface DriverSource { void install()throws IOException; }
    private void addDriver(String doing,String failed,DriverSource source){
        if(engine.importing || active())return;
        engine.importing=true;engine.note=doing;menu.driverNote(tr(doing));refresh();
        new Thread(()->{
            String note;
            boolean added=false;
            try{
                source.install();
                added=true;note="Custom GPU driver ready. It is used the next time you start the game.";
            }catch(GpuDriver.Rejected e){note=e.getMessage();}
            catch(IOException | RuntimeException e){note=failed;}
            engine.note=note;engine.importing=false;
            if(added)prefs.edit().putInt(GpuDriver.KEY,GpuDriver.CUSTOM).apply();
            final boolean ready=added;final String said=note;
            main.post(()->{
                if(isDestroyed())return;
                showDriver();menu.driverNote(ready?menu.driverName()+"\n"+tr(said):tr(said));
                if(ready){
                    selectDriver(GpuDriver.CUSTOM);
                    // The Software renderer uses no GPU driver, so a new one would do nothing there.
                    if(menu.renderer.getSelectedItemPosition()==VulkanSupport.RENDERER_SOFTWARE)
                        menu.renderer.setSelection(VulkanSupport.RENDERER_VULKAN);
                }
                refresh();
            });
        },"add-gpu-driver").start();
    }
    private void chooseBackupFolder(){
        if(engine.importing || active() || updates.installing())return;
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        if(backups.folder()!=null)picker.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,backups.folder());
        startActivityForResult(picker,BACKUP_FOLDER);
    }
    private void offerBackupFolder(){
        if(folderPromptShown || !hasWindowFocus() || isFinishing() || isDestroyed())return;
        folderPromptShown=true;
        if(backups.hasFolder()){
            if(backups.selectionPending())configureBackupFolder(backups.folder());
            return;
        }
        if(!FolderAsk.due(prefs,System.currentTimeMillis()))return;
        FolderAsk.asked(prefs,System.currentTimeMillis());
        new GameDialog(this).setTitle(tr("Where should we back up your career?"))
                .setMessage(tr("Choose a folder you can find after reinstalling. Each profile gets its own backup folder. On a fresh install, we\u2019ll restore your most recent career from here."))
                .setPositiveButton(tr("Choose folder"),(d,w)->chooseBackupFolder())
                .setNegativeButton(tr("Later"),null).show();
    }
    private void saveOptions(){
        if(updates.installing())return;
        if(engine.importing || active())return;
        new GameDialog(this).setTitle(tr("Import a Fight Night save"))
            .setPositiveButton(tr("Choose ZIP"),(d,w)->choose(SAVE))
            .setNeutralButton(tr("Find in export folder"),(d,w)->findExport())
            .setNegativeButton(tr("Cancel"),null).show();
    }
    private void pickExportFolder(){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent,EXPORT_FOLDER);
    }
    private File stagedExport(){return new File(getCacheDir(),"fight-night-save-export.zip");}
    private void prepareSaveExport(){
        if(engine.importing || active() || updates.installing())return;
        File source=saves(),stage=stagedExport();
        engine.importing=true;engine.note="Preparing save export";
        new Thread(()->{
            try{
                try(OutputStream out=new BufferedOutputStream(new FileOutputStream(stage))){
                    GameLibrary.exportSave(source.toPath(),out);
                }
                main.post(()->{
                    engine.importing=false;engine.note="";
                    if(isFinishing() || isDestroyed()){stage.delete();return;}
                    Intent pick=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/zip").putExtra(Intent.EXTRA_TITLE,"Fight Night Round 3 saves.zip");
                    startActivityForResult(pick,WRITE_SAVE);
                });
            }catch(Exception ex){
                stage.delete();engine.note="Export failed \u2014 "+ex.getMessage();engine.importing=false;
            }
        },"prepare-fight-save").start();
    }
    private void writeSaveExport(Uri destination){
        File stage=stagedExport();engine.importing=true;engine.note="Exporting save";
        ContentResolver resolver=getApplicationContext().getContentResolver();
        new Thread(()->{
            try(OutputStream out=resolver.openOutputStream(destination,"wt")){
                if(out==null)throw new IOException("Could not open the selected destination");
                Files.copy(stage.toPath(),out);
            }catch(Exception ex){
                engine.note="Export failed \u2014 "+ex.getMessage();engine.importing=false;stage.delete();return;
            }
            stage.delete();engine.note="Save exported for hakuX";engine.importing=false;
        },"write-fight-save").start();
    }
    private void findExport(){
        String saved=prefs.getString("exportFolder","");
        Uri folder=saved.isEmpty()?backups.folder():Uri.parse(saved);
        if(folder==null)pickExportFolder();else scanExportFolder(folder);
    }
    private void scanExportFolder(Uri tree){
        if(engine.importing || active())return;
        engine.importing=true;engine.note="Looking for Fight Night saves";
        ContentResolver resolver=getContentResolver();
        new Thread(()->{
            java.util.List<SaveExports.Entry> found=new java.util.ArrayList<>();
            String failure=null;
            try{found=SaveExports.find(resolver,tree);}catch(Exception e){failure="This folder could not be read.";}
            final java.util.List<SaveExports.Entry> choices=found;
            String message=failure!=null?failure:"No Fight Night save ZIP was found in this folder.";
            main.post(()->{
                engine.importing=false;engine.note="";
                if(isFinishing()||isDestroyed()||active())return;
                AlertDialog.Builder dialog=new GameDialog(this)
                    .setNeutralButton(tr("Change folder"),(d,w)->pickExportFolder()).setNegativeButton(tr("Cancel"),null);
                if(choices.isEmpty())dialog.setTitle(tr("Find an exported save")).setMessage(message)
                    .setPositiveButton(tr("Choose ZIP"),(d,w)->choose(SAVE));
                else{
                    String[] labels=new String[choices.size()];
                    for(int i=0;i<labels.length;i++)labels[i]=choices.get(i).name;
                    dialog.setTitle(tr("Choose a Fight Night save")).setItems(labels,(d,w)->importDocument(SAVE,choices.get(w).uri));
                }
                dialog.show();
            });
        },"find-fight-save").start();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==BACKUP_FOLDER){
            if(result==RESULT_OK && data!=null && data.getData()!=null){
                Uri uri=data.getData();
                try{
                    getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    configureBackupFolder(uri);
                }catch(SecurityException e){engine.note="Folder access unavailable. Choose a writable folder under Save & sound.";}
            }
            return;
        }
        if(request==WRITE_SAVE){
            if(result==RESULT_OK && data!=null && data.getData()!=null)writeSaveExport(data.getData());
            else{stagedExport().delete();engine.note="";}
            return;
        }
        if(request==ReleaseUpdates.INSTALL_PERMISSION){updates.permissionResult();return;}
        if(result!=RESULT_OK||data==null||data.getData()==null||engine.importing||active())return;
        Uri uri=data.getData();
        if(request==EXPORT_FOLDER){
            try{
                getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                prefs.edit().putString("exportFolder",uri.toString()).apply();
            }catch(SecurityException ignored){}
            scanExportFolder(uri);
        }else if(request==DISC || request==SAVE)importDocument(request,uri);
        else if(request==DRIVER)importDriver(uri);
    }
    private String importCareer(Uri uri,boolean requireProfile)throws IOException{
        return SaveExports.importDocument(getContentResolver(),uri,base.toPath(),keys->{
            SharedPreferences.Editor restored=getSharedPreferences("achievements",MODE_PRIVATE).edit();
            for(Achievements.Award award:Achievements.Award.values())
                if(keys.contains(award.name()))restored.putBoolean(award.name(),true);
            restored.apply();
        },requireProfile);
    }
    private void selectImported(String slot)throws IOException{
        if(!prefs.edit().putString("save",slot).putBoolean("savePromptSeen",true).commit())
            throw new IOException("Could not select the restored career");
    }
    private void configureBackupFolder(Uri tree){
        if(engine.importing || active())return;
        engine.importing=true;engine.note="Checking save backup folder";
        File current=saves();
        backups.configure(tree,()->{
            try{
                if(!prefs.getBoolean("savePromptSeen",false) && prefs.getString("save","").isEmpty() &&
                        ProfileSaves.list(current.toPath()).isEmpty()){
                    java.util.List<SaveExports.Entry> files=SaveExports.candidates(getContentResolver(),tree);
                    SaveExports.Entry restored=SaveExports.restoreNewest(files,uri->importCareer(uri,true),this::selectImported);
                    if(restored!=null){
                        engine.note="Restored "+restored.name;
                        backups.rememberRestore(saves(),restored);return;
                    }
                    engine.note=files.isEmpty()?"Save backup folder ready":"No usable backup found. Choose a save ZIP or start fresh.";
                }else{
                    backups.snapshot(current);
                    engine.note="Save backup folder ready";
                }
            }finally{engine.importing=false;}
        },error->{engine.note="Save folder unavailable \u00b7 "+error;engine.importing=false;});
    }
    private void importDocument(int request,Uri uri){
        if(engine.importing||active())return;
        Context app=getApplicationContext();File files=base;
        engine.importing=true;engine.note=request==DISC?"Opening Xbox ISO":"Opening save archive";
        engine.buildStarted=request==DISC?SystemClock.elapsedRealtime():0;
        if(request==DISC)engine.progress.begin(engine.buildStarted,engine.note);
        new Thread(()->{
            DiscImport attempt=new DiscImport(CornerActivity::note);
            try {
                if(request==DISC){
                    try(android.database.Cursor meta=app.getContentResolver().query(uri,
                            new String[]{android.provider.OpenableColumns.DISPLAY_NAME,android.provider.OpenableColumns.SIZE},null,null,null)){
                        if(meta!=null && meta.moveToFirst()){
                            int name=meta.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                            int size=meta.getColumnIndex(android.provider.OpenableColumns.SIZE);
                            if(name>=0)attempt.filenameHint(meta.getString(name));
                            if(size>=0 && !meta.isNull(size))attempt.bytes=Math.max(-1,meta.getLong(size));
                        }
                    }catch(RuntimeException ignored){/* Some providers supply only a readable descriptor. */}
                    AssetFileDescriptor descriptor=app.getContentResolver().openAssetFileDescriptor(uri,"r");
                    if(descriptor==null)throw new FileNotFoundException();
                    GameLibrary.Status status=attempt;
                    GameLibrary.Prepare prepare=discBuild==null?null:(xbe,progress)->discBuild.prepare(xbe.toFile(),progress);
                    try(AssetFileDescriptor fd=descriptor;
                        android.os.ParcelFileDescriptor.AutoCloseInputStream raw=new android.os.ParcelFileDescriptor.AutoCloseInputStream(
                            android.os.ParcelFileDescriptor.dup(fd.getFileDescriptor()))){
                        java.nio.channels.FileChannel channel=raw.getChannel();
                        long size=-1,offset=fd.getStartOffset();
                        try{
                            long available=channel.size()-offset;
                            if(available>0 && channel.read(java.nio.ByteBuffer.allocate(1),offset)==1)
                                size=fd.getDeclaredLength()<0?available:fd.getDeclaredLength();
                        }catch(IOException ignored){/* A pipe-backed provider supplies a stream below. */}
                        String result;
                        if(size>0){attempt.bytes=size;result=GameLibrary.importDisc(channel,offset,size,files.toPath(),status,prepare);}
                        else try(InputStream in=fd.createInputStream()){
                            result=GameLibrary.importDisc(in,fd.getLength(),files.toPath(),status,prepare);
                        }
                        engine.note=result+"  \u00b7  Disc to ready "+DiscBuild.duration(SystemClock.elapsedRealtime()-engine.buildStarted);
                        engine.progress.finish(true,result,SystemClock.elapsedRealtime());
                    }
                }else{
                    selectImported(importCareer(uri,false));
                    backups.snapshot(saves());
                    engine.note="Imported save selected";
                }
            }catch(Exception e){
                if(request==DISC){
                    DiscImport.Failure failure=attempt.explain(e);
                    engine.note=failure.getMessage();
                    engine.progress.finish(false,failure.getMessage(),SystemClock.elapsedRealtime());
                    crashReports.recordImport(attempt,failure);
                    return;
                }
                String reason=e.getMessage();
                if(e instanceof java.util.zip.ZipException)reason="The ZIP could not be opened. Choose the original export file.";
                if(reason==null || reason.trim().isEmpty())reason=e.getClass().getSimpleName();
                engine.note="Import failed \u2014 "+reason;
                final String details=reason;
                if(request==SAVE)main.post(()->{
                    if(isFinishing() || isDestroyed() || !resumed)return;
                    new GameDialog(this).error().focus(AlertDialog.BUTTON_POSITIVE).setTitle(tr("Save import failed"))
                        .setMessage(details).setPositiveButton(tr("OK"),null).show();
                });
            }
            finally{if(request==DISC){refreshDiscRepair();engine.progress.finish(false,engine.note,SystemClock.elapsedRealtime());}engine.buildStarted=0;engine.importing=false;}
        },"fight-night-import").start();
    }
    private boolean active(){CornerSession s=engine.session;return s!=null&&s.active();}
    enum LaunchAction { GAME, EXISTING_GAME, PREPARING, BUSY, RUNTIME_UNAVAILABLE, IMPORT_REQUIRED,
                        DISC_INVALID, SAVE_CHOICE, SAVE_UNAVAILABLE, VIDEO_UNAVAILABLE }
    final CornerSession currentGame(){return engine.session;}
    final LiveFrame currentFrame(){return screen==null?null:screen.latestFrame();}
    final View lowerContent(){return lowerPanel;}
    final FightMenu launcherMenu(){return menu;}
    final String setupStatus(){return engine.note;}
    final boolean preparingImport(){return engine.importing;}
    final boolean needsGamePreparation(){return discBuild!=null && discBuild.needsPreparation();}
    final LaunchAction launch(){return launch(false);}
    private LaunchAction launch(boolean recoverGraphics){
        if(updates.installing())return LaunchAction.BUSY;
        if(active()){showGame();return LaunchAction.EXISTING_GAME;}
        if(engine.session!=null && !engine.session.finishedBackup)return LaunchAction.BUSY;
        File disc=game(),xbe=new File(disc,"default.xbe"),save=saves();
        if(engine.importing)return LaunchAction.BUSY;
        if(!startupIssue.isEmpty()){
            engine.note=startupIssue;
            crashReports.record("launcher",startupExit,"unknown","LAUNCHER",0,0,"none",null,0);
            return LaunchAction.RUNTIME_UNAVAILABLE;
        }
        if(!xbe.isFile()){engine.note="Choose your original Xbox ISO, ZIP or 7z to install Fight Night.";return LaunchAction.IMPORT_REQUIRED;}
        try{DiscImage.checkInstalledMenu(disc.toPath());}
        catch(IOException e){
            DiscImport attempt=new DiscImport(CornerActivity::note);
            attempt.stage("verify");
            DiscImport.Failure issue=attempt.explain(e);
            if(issue.reason==DiscImport.Reason.MENU_ASSET)engine.discNeedsRepair=true;
            engine.note=issue.getMessage();
            new Thread(()->{
                attempt.facts=DiscFacts.installed(base.toPath());
                crashReports.recordImport(attempt,issue);
            },"report-installed-disc").start();
            return LaunchAction.DISC_INVALID;
        }
        if(needsGamePreparation()){
            engine.importing=true;
            engine.note="Opening the installed disc";engine.buildStarted=SystemClock.elapsedRealtime();
            engine.progress.begin(engine.buildStarted,engine.note);
            new Thread(()->{
                try{engine.note=discBuild.prepare(xbe,CornerActivity::note);engine.progress.finish(true,engine.note,SystemClock.elapsedRealtime());}
                catch(Exception e){
                    DiscImport attempt=new DiscImport(CornerActivity::note);
                    attempt.stage("prepare");attempt.facts=DiscFacts.installed(base.toPath());
                    DiscImport.Failure issue=attempt.explain(e);
                    engine.note=issue.getMessage();engine.progress.finish(false,issue.getMessage(),SystemClock.elapsedRealtime());crashReports.recordImport(attempt,issue);
                }
                finally{engine.progress.finish(false,engine.note,SystemClock.elapsedRealtime());engine.buildStarted=0;engine.importing=false;}
            },"prepare-xbox-disc").start();
            return LaunchAction.PREPARING;
        }
        if(!prefs.getBoolean("savePromptSeen",false)){
            boolean installed;
            try{getPackageManager().getPackageInfo("com.rfandango.haku_x",0);installed=true;}
            catch(android.content.pm.PackageManager.NameNotFoundException e){installed=false;}
            String text=installed?"hakuX is installed. In hakuX, open Xbox hard disk and export your Fight Night saves. Choose the resulting ZIP here."
                    :"Choose an Xbox save ZIP or a hakuX backup to bring your boxer and career into the game.";
            AlertDialog dialog=new GameDialog(this).setTitle(tr("Bring your career?"))
                .setMessage(text+" Imported saves open in a separate slot.")
                .setPositiveButton(tr("Choose save ZIP"),(d,w)->choose(SAVE))
                .setNeutralButton(tr("Find in folder"),(d,w)->findExport())
                .setNegativeButton(save.isDirectory()?"Use current save":"Start fresh",(d,w)->{
                    prefs.edit().putBoolean("savePromptSeen",true).apply();launch();
                }).create();
            dialog.show();
            return LaunchAction.SAVE_CHOICE;
        }
        if(!save.isDirectory()&&!save.mkdirs()){engine.note="Cannot open the save folder";return LaunchAction.SAVE_UNAVAILABLE;}
        try {
            File folder=new File(getCacheDir(),"video");
            Files.createDirectories(folder.toPath());
            File frame=File.createTempFile("session-",".rgba",folder);
            File previous=engine.frame;
            engine.frame=frame;
            if(previous!=null)Files.deleteIfExists(previous.toPath());
            String[] command=discBuild==null
                    ? new String[]{host.getAbsolutePath(),xbe.getAbsolutePath(),disc.getAbsolutePath(),save.getAbsolutePath(),"--corner"}
                    : new String[]{host.getAbsolutePath(),discBuild.playableModule().getAbsolutePath(),xbe.getAbsolutePath(),disc.getAbsolutePath(),save.getAbsolutePath(),"--corner"};
            CornerSession next=new CornerSession(base,command);
            if(discBuild!=null)next.sealedModule=discBuild.sealedModule();
            next.installMenuFrom(disc);
            next.musicAssets=getAssets();
            next.musicOptions(prefs.getBoolean("fightMusic",false),prefs.getBoolean("expandedMusic",false));
            // The loading controls guide and the corner-select icon show the drawn device closest to this one.
            android.content.res.AssetManager assets=getAssets();
            next.thorGuide=(name,length)->{
                byte[] bytes=new byte[length];
                try(java.io.DataInputStream in=new java.io.DataInputStream(assets.open(name))){in.readFully(bytes);}
                return bytes;
            };
            next.playerDevice=DeviceMatch.detect(this);
            CrashReports reports=crashReports;
            final int fpsLimit=DisplayCadence.target(menu.pacing.index());
            next.onCrash((exit,pc,event,round,pixels,soft,state)->reports.record("game",exit,pc,event,round,pixels,soft?"software":"vulkan",state,fpsLimit));
            SharedPreferences medals=getSharedPreferences("achievements",MODE_PRIVATE);
            next.achievements=new Achievements(key->medals.getBoolean(key,false),key->{medals.edit().putBoolean(key,true).apply();backups.snapshot(save);});
            SharedPreferences ledger=getSharedPreferences("fight-record",MODE_PRIVATE);
            next.record=new FightRecord(new FightRecord.Store(){
                public long get(String key){return ledger.getLong(key,0);}
                public void put(String key,long value){ledger.edit().putLong(key,value).apply();}
            });
            next.setFrameFile(frame);
            String kit=discBuild==null?"embedded":discBuild.playableModule().getParentFile().getName();
            next.journalLaunch(base,kit,recoverGraphics);
            int quality=menu.qualityValue(),height=FightMenu.HEIGHTS[menu.resolution.getSelectedItemPosition()];
            if(height==0){
                android.graphics.Rect bounds=getWindowManager().getCurrentWindowMetrics().getBounds();
                height=Math.max(480,Math.min(1080,Math.min(bounds.height(),bounds.width()*3/4)))/6*6;
            }
            next.superviseGraphics(recoverGraphics || menu.renderer.getSelectedItemPosition()==2);
            next.requestSharedFrames(menu.renderer.getSelectedItemPosition()==3);
            next.setPlainDepth(prefs.getBoolean("plainDepth",false));
            GpuDriver driver=menu.customDriver()?GpuDriver.installed(base):null;
            if(driver!=null)next.useDriver(driver,new File(getApplicationInfo().nativeLibraryDir));
            next.requestPipelinedFrames(prefs.getBoolean("pipelinedFrames",false));
            next.setWidescreen(menu.aspect.index()==0);
            next.setLanguage(Lang.xbox(Lang.game(prefs,DiscRegion.pal(xbe))));
            next.setVideo(height,quality,menu.renderer.getSelectedItemPosition()==1);
            engine.session=next;engine.note="Starting original Xbox";backups.start(save);
            checkin.playingSoon();
            new Thread(()->{try{next.run();}finally{
                backups.finish(save);
                next.finishedBackup=true;
                main.post(()->{if(!isDestroyed() && engine.session==next)refresh();});
            }},"fight-night-host").start();
            showGame();
            return LaunchAction.GAME;
        }catch(IOException e){engine.note="Cannot prepare video \u00b7 "+e.getMessage();return LaunchAction.VIDEO_UNAVAILABLE;}
    }
    private void bindRumble(){
        int generation=++hapticGeneration;
        if(rumble==null)return;
        rumble.stop();
        CornerSession s=engine.session;
        if(s==null)return;
        int strength=menu.rumble.getSelectedItemPosition();
        if(!acceptsPad() || strength<=0){s.motors(null);return;}
        s.motors(new CornerSession.Motors(){
            public void changed(int a,int b,int ms){main.post(()->{
                if(generation==hapticGeneration && s==engine.session)rumble.apply(a,b,ms,strength);
            });}
            public void callout(){main.post(()->{
                if(generation==hapticGeneration && s==engine.session)rumble.callout(strength);
            });}
            public void count(int value){main.post(()->{
                if(generation==hapticGeneration && s==engine.session)rumble.count(value,strength);
            });}
        });
    }
    private void showGame(){
        if(engine.frame==null||engine.session==null||viewingGame)return;
        removeLocal();menu.setVisibility(View.GONE);viewingCard=false;viewingGame=true;sendPad();bindRumble();
        screen=new GameScreen(this,engine.frame,menu.qualityValue(),prefs.getInt("aspect",0)==0,engine.session.presentationHeight(),DisplayCadence.target(menu.pacing.index()),menu.vsync.isChecked(),engine.session,failed->{
            if(failed!=screen || isDestroyed())return;
            if(engine.session!=null)engine.session.stop();
            setup();
            engine.note="The display driver could not draw the game screen. Try Low graphics quality in Fight Setup, then launch again.";
            crashReports.record("launcher",-5,"unknown","LAUNCHER",0,0,"none",null,0);
            refresh();
        });
        updateLower();
        screen.setKeepScreenOn(awake);
        screen.setOnTouchListener((view,event)->{
            if(primaryTreatment.active() && event.getActionMasked()==MotionEvent.ACTION_MOVE && !primaryTreatmentReady()){
                primaryTreatment.release();return true;
            }
            return primaryTreatment.onTouch(view,event);
        });
        body.addView(screen);
        if(prefs.getBoolean("showFpsCounter",false)){
            fpsCounter=new TopFpsCounter(this,screen,engine.session,menu.fonts().stencil);
            FrameLayout.LayoutParams position=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
            int inset=Math.round(5*getResources().getDisplayMetrics().density);
            position.setMargins(inset,inset,0,0);
            body.addView(fpsCounter,position);
            fpsCounter.running(awake);
        }
        achievementDisplay=new AchievementDisplay(this,body,menu.fonts(),menu::mainMenuArt,engine.session,game(),prefs.getInt("aspect",0)==0,this::enterPlaylist,this::neutralPad);
        achievementDisplay.frames(this::currentFrame);
        CornerSession owner=currentGame();
        owner.onFrontChanged(()->main.post(()->{
            if(!viewingGame || screen==null || owner!=engine.session)return;
            if(achievementDisplay!=null)achievementDisplay.playlistChanged();
            if(ringside!=null)ringside.frontChanged();
        }));
        owner.onMenuSelection(stem->main.post(()->{
            if(owner!=engine.session || screen==null || !viewingGame || !awake || owner.cabinetOpen)return;
            if(owner.browsingTrax || owner.frontPage==CornerSession.FRONT_TRAX){owner.previewTrack(stem);return;}
            if(owner.atRoot())return;
            LiveFrame frame=currentFrame();
            MenuContext.Page page=frame==null?null:soundMenus.identify(frame);
            if(page!=null && "EA Trax".equals(page.title))owner.previewTrack(stem);
        }));
        owner.onSong(()->main.post(()->{
            if(owner!=currentGame() || !viewingGame)return;
            if(achievementDisplay!=null && awake)achievementDisplay.refresh(lowerPanel);
            syncTraxOverlay();
        }));
        engine.session.onCabinet(()->main.post(this::refresh));
        back.setVisibility(View.GONE);immersive();syncPower();
    }
    private void syncTraxOverlay(){
        CornerSession owner=currentGame();
        boolean gameVisible=screen!=null && viewingGame && awake && owner!=null && owner.active();
        boolean routed=gameVisible && (lowerPanel!=null || owner.continuousMusic());
        if(owner!=null)owner.setTrax(routed);
        FrameLayout host=routed?(lowerPanel!=null?lowerPanel:body):null;
        if(traxOverlay!=null && traxOverlay.getParent()!=host){
            traxOverlay.detach();traxOverlay=null;
        }
        if(host==null)return;
        if(traxOverlay==null)traxOverlay=new TraxOverlay(host,menu.fonts(),host==body);
        traxOverlay.show(owner.introMovie()==0 && !owner.fightCueVisible()
                && (achievementDisplay==null || !achievementDisplay.showingAward())?owner.song():null,menu.traxArt(),
                lowerPanel!=null && ringside!=null?ringside.traxInset():0);
    }
    private void closeAchievements(){
        if(engine.session!=null){engine.session.onSong(null);engine.session.onMenuSelection(null);engine.session.onFrontChanged(null);}
        if(traxOverlay!=null){traxOverlay.detach();traxOverlay=null;}
        if(achievementDisplay!=null){achievementDisplay.close();achievementDisplay=null;}
    }
    /** The last game that ended without a crash and has already been turned into a report (the link then hides). */
    private CornerSession.Problem reportedProblem;
    private void reportProblem(){
        CornerSession current=engine.session;
        CornerSession.Problem last=current==null || active()?null:current.problem();
        if(last==null || last==reportedProblem)return;
        String[] labels={tr("Sound"),tr("Graphics"),tr("Controls"),tr("Speed or stutter"),tr("Something else")};
        new GameDialog(this).setTitle(tr("What went wrong in the last game?")).setItems(labels,(dialog,which)->
                askProblemNote(last,CornerSession.PROBLEMS[which])).show();
    }
    /** Optional: the player's own words about the problem (Alpha 84.5). Skipping sends the report without one;
     *  either way the usual consent dialog follows, showing the note before anything is sent. */
    private void askProblemNote(CornerSession.Problem last,String kind){
        float d=getResources().getDisplayMetrics().density;
        android.widget.EditText note=new android.widget.EditText(this);
        note.setHint(tr("What happened? For example: the punches and crowd went quiet in round 3."));
        note.setMinLines(2);note.setMaxLines(4);note.setGravity(android.view.Gravity.TOP|android.view.Gravity.START);
        note.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                |android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(CrashReports.NOTE_CHARS)});
        note.setTextColor(0xFFF1E7D4);note.setHintTextColor(0xFF9C9182);note.setTextSize(16);
        android.widget.FrameLayout box=new android.widget.FrameLayout(this);
        int side=Math.round(20*d);box.setPadding(side,Math.round(4*d),side,0);box.addView(note);
        new GameDialog(this).focus(AlertDialog.BUTTON_POSITIVE)
                .setTitle(tr("Tell us what happened (optional)"))
                .setMessage(tr("A few words help find the problem. Please don't include your name, e-mail or other personal details."))
                .setView(box)
                .setNegativeButton(tr("Skip note"),(dialog,which)->finishProblem(last,kind,""))
                .setPositiveButton(tr("Continue"),(dialog,which)->finishProblem(last,kind,note.getText().toString()))
                .show();
    }
    private void finishProblem(CornerSession.Problem last,String kind,String note){
        reportedProblem=last;
        crashReports.recordProblem(kind,note,last,DisplayCadence.target(menu.pacing.index()));
        refresh();
    }
    private void showCard(){
        if(viewingGame||presentation!=null)return;
        if(local==null){local=card(this);body.addView(local);}
        viewingCard=true;menu.setVisibility(View.GONE);back.setVisibility(View.VISIBLE);lastJson="";refresh();
    }
    private void removeLocal(){if(local!=null){body.removeView(local);local.destroy();local=null;}}
    private void setup(){
        closeAchievements();neutralPad();
        if(fpsCounter!=null){fpsCounter.running(false);body.removeView(fpsCounter);fpsCounter=null;}
        if(screen!=null){screen.onPause();body.removeView(screen);screen=null;}
        updateLower();
        removeLocal();viewingGame=false;bindRumble();viewingCard=false;back.setVisibility(View.GONE);menu.setVisibility(View.VISIBLE);syncPower();
    }
    @Override public void onBackPressed(){
        if(viewingCard || viewingGame){
            if(achievementDisplay!=null)achievementDisplay.rememberOpenPage();
            setup();
        }else super.onBackPressed();
    }
    private static void fullscreen(Window window){
        if(window==null)return;
        View decor=window.peekDecorView();
        if(decor==null || !decor.isAttachedToWindow())return;
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        WindowManager.LayoutParams attrs=window.getAttributes();
        attrs.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        window.setAttributes(attrs);window.setDecorFitsSystemWindows(false);
        WindowInsetsController bars=decor.getWindowInsetsController();
        if(bars!=null){
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        }
    }
    private void immersive(){fullscreen(getWindow());if(presentation!=null)fullscreen(presentation.getWindow());}
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus){
            immersive();
            if(foreground){
                if(getSystemService(PowerManager.class).isInteractive())screenOff=false;
                syncPower();
            }
        }
        else if(viewingGame)neutralPad();
        bindRumble();
    }
    @Override public void onInputDeviceAdded(int id){
        if(viewingGame && foreground)syncPower();
        if(!viewingGame)refresh();
    }
    @Override public void onInputDeviceChanged(int id){forgetDevice(id);}
    @Override public void onInputDeviceRemoved(int id){forgetDevice(id);if(!viewingGame)refresh();}
    /** True when the device reports a real B button, so its Back key is a separate system key (e.g. the Thor). */
    static boolean hasButtonB(InputDevice device){
        if(device==null)return false;
        boolean[] keys=device.hasKeys(KeyEvent.KEYCODE_BUTTON_B);
        return keys.length>0 && keys[0];
    }
    /** Phones have no built-in pad; handhelds report theirs as a gamepad or joystick (same rule as FightPad). */
    static boolean controllerConnected(){
        for(int id:InputDevice.getDeviceIds()){
            InputDevice device=InputDevice.getDevice(id);
            if(device==null || device.isVirtual())continue;
            int sources=device.getSources();
            if((sources & InputDevice.SOURCE_GAMEPAD)==InputDevice.SOURCE_GAMEPAD ||
                    (sources & InputDevice.SOURCE_JOYSTICK)==InputDevice.SOURCE_JOYSTICK)return true;
        }
        return false;
    }
    private void forgetDevice(int id){
        if(pad.remove(id))sendPad();
        rumble.forget(id);
    }
    private boolean acceptsPad(){
        if(!awake && foreground && resumed && viewingGame)syncPower();
        return awake && viewingGame && engine.session!=null && !engine.session.cabinetOpen && !engine.session.waitingForPlaylist();
    }
    private boolean pauseMenu(){
        if(screen==null || engine.session==null || !engine.session.inLiveBout())return false;
        LiveFrame frame=currentFrame();
        return frame!=null && frame.pauseRow()>=0 && screen.current(frame);
    }
    private boolean enterPlaylist(){
        return viewingGame && awake && engine.session.requestPlaylist();
    }
    private void sendPad(){
        if(viewingGame && engine.session!=null)engine.session.controller(pad.report(touchKey,treating,treatX,treatY));
    }
    private boolean press(CornerControls.Key key){
        if(!acceptsPad()||!active()||touchKey!=null)return false;
        touchKey=key==CornerControls.Key.B && pauseMenu()?CornerControls.Key.START:key;
        sendPad();
        boolean rootDirection=engine.session.atRoot() && key.index==0 && key.mask<=8;
        boolean inMenu=engine.session.atRoot() || engine.session.browsingTrax ||
                (ringside!=null && ringside.showingMenu()) || (!engine.session.inLiveBout() && engine.session.career.page!=null);
        main.postDelayed(release,rootDirection?64:inMenu?80:215);return true;
    }
    private boolean primaryTreatmentReady(){
        if(lowerPanel!=null || !acceptsPad() || !active() || !engine.session.inLiveBout())return false;
        LiveFrame frame=currentFrame();
        return frame!=null && frame.scene(true)==LiveFrame.Scene.TREATMENT && screen.current(frame);
    }
    boolean treatmentStick(boolean down,int x,int y){
        if(down && (!acceptsPad()||!active()))return false;
        if(!down&&!treating)return false;
        treating=down;treatX=x;treatY=y;sendPad();
        return true;
    }
    private void releaseTouch(){
        primaryTreatment.release();
        main.removeCallbacks(release);touchKey=null;treating=false;
        if(ringside!=null)ringside.releaseInput();
        sendPad();
    }
    private void neutralPad(){backKeys.clear();pad.clear();releaseTouch();}
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int code=event.getKeyCode();
        boolean controller=event.isFromSource(InputDevice.SOURCE_GAMEPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK);
        // Android Back opens Fight Setup (Resume bout / End session) as an overlay. Only a pad with no B button of its
        // own, whose B therefore arrives as Back, keeps it as the game's B. The Thor's dedicated back key opens the launcher.
        if(viewingGame && code==KeyEvent.KEYCODE_BACK && controller && !hasButtonB(event.getDevice())){
            code=KeyEvent.KEYCODE_BUTTON_B;
            event=new KeyEvent(event.getDownTime(),event.getEventTime(),event.getAction(),code,event.getRepeatCount(),
                    event.getMetaState(),event.getDeviceId(),event.getScanCode(),event.getFlags(),event.getSource());
        }
        // A release always reaches the pad, whatever handles the event below and even while presses are not
        // accepted (wake re-check, music cabinet, playlist wait, Fight Setup overlay). Otherwise the last
        // "held" state was replayed with the next unrelated input, e.g. guard staying up after letting go.
        if(event.getAction()==KeyEvent.ACTION_UP && pad.release(event.getDeviceId(),event.getSource(),code))sendRelease();
        if(code==KeyEvent.KEYCODE_BACK && (viewingGame || viewingCard)){
            if(event.getAction()==KeyEvent.ACTION_UP && !event.isCanceled())onBackPressed();
            return true;
        }
        if(viewingGame && achievementDisplay!=null && achievementDisplay.handlePageKey(event))return true;
        if(viewingGame && engine.session!=null && engine.session.waitingForPlaylist() && (controller || event.isFromSource(InputDevice.SOURCE_DPAD)))return true;
        if(code==KeyEvent.KEYCODE_BUTTON_B){
            long button=((long)event.getDeviceId()<<32)|code;
            if(event.getAction()==KeyEvent.ACTION_UP && backKeys.remove(button)){
                return true;
            }
            if(event.getAction()==KeyEvent.ACTION_DOWN && acceptsPad()){
                if(event.getRepeatCount()>0 && backKeys.contains(button))return true;
                if(event.getRepeatCount()==0){
                    backKeys.remove(button);
                    if(pauseMenu() && press(CornerControls.Key.START)){
                        backKeys.add(button);return true;
                    }
                }
            }
        }
        if(acceptsPad() && (event.getAction()==KeyEvent.ACTION_DOWN||event.getAction()==KeyEvent.ACTION_UP)
                && pad.key(event,event.getAction()==KeyEvent.ACTION_DOWN)){
            if(event.getDeviceId()>=0)rumble.use(event.getDeviceId());
            sendPad();return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        if(viewingGame && achievementDisplay!=null && achievementDisplay.handleMotion(event)){releaseMotion(event);return true;}
        if(viewingGame && engine.session!=null && engine.session.waitingForPlaylist() && FightPad.directionalMotion(event)){releaseMotion(event);return true;}
        if(acceptsPad()&&pad.motion(event)){
            if(event.getDeviceId()>=0)rumble.use(event.getDeviceId());
            sendPad();return true;
        }
        releaseMotion(event);
        return super.dispatchGenericMotionEvent(event);
    }
    /** Motion the game does not take may still let go of a held trigger or stick. */
    private void releaseMotion(MotionEvent event){if(pad.releaseMotion(event))sendRelease();}
    /** Releases are always safe to deliver, including while the game is behind Fight Setup. */
    private void sendRelease(){
        if(engine.session!=null)engine.session.controller(pad.report(touchKey,treating,treatX,treatY));
    }
    private WebView card(Context context){
        WebView view=new WebView(context);WebSettings settings=view.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);settings.setBlockNetworkLoads(true);view.setBackgroundColor(FightMenu.INK);
        view.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}
            @Override public void onPageFinished(WebView v,String url){lastJson="";refresh();}
        });
        String scoreHtml=html;
        File stencil=DiscFonts.stencilFile(game());
        if(stencil!=null)try{
            String data=android.util.Base64.encodeToString(Files.readAllBytes(stencil.toPath()),android.util.Base64.NO_WRAP);
            scoreHtml=html.replace("/* imported-stencil */","@font-face{font-family:RingStencil;src:url(data:font/ttf;base64,"
                    +data+") format('truetype');font-weight:100 900}");
        }catch(IOException ignored){}
        view.loadDataWithBaseURL("https://corner.invalid/",scoreHtml,"text/html","UTF-8",null);return view;
    }
    private void closeLower(){
        if(achievementDisplay!=null && lowerPanel!=null)achievementDisplay.detach(lowerPanel);
        lowerPanel=null;
        if(ringside!=null){releaseTouch();ringside.activate(false);}ringside=null;
        if(presentation!=null){presentation.dismiss();presentation=null;}
    }
    private void updateLower(){
        if(ringside==null)return;
        ringside.follow(screen,engine.session);
        ringside.activate(awake);
    }
    private void layout(){
        if(!foreground)return;
        int current=presentation==null?-1:presentation.getDisplay().getDisplayId();
        Display target=prefs.getInt("displayRoute",0)==1?null:CornerDisplayRoute.choose(getDisplay(),displays,current,-1);
        if(target!=null&&presentation!=null&&presentation.isShowing()&&target.getDisplayId()==presentation.getDisplay().getDisplayId())return;
        closeLower();
        if(target!=null)try{
            Presentation next=new Presentation(this,target){
                @Override public boolean dispatchKeyEvent(KeyEvent event){
                    if(viewingGame && (event.getKeyCode()==KeyEvent.KEYCODE_BACK || event.isFromSource(InputDevice.SOURCE_GAMEPAD)
                            || event.isFromSource(InputDevice.SOURCE_DPAD) || event.isFromSource(InputDevice.SOURCE_JOYSTICK))){
                        if(CornerActivity.this.dispatchKeyEvent(event))return true;
                    }
                    return super.dispatchKeyEvent(event);
                }
                @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
                    if(viewingGame && FightPad.directionalMotion(event)
                            && CornerActivity.this.dispatchGenericMotionEvent(event))return true;
                    return super.dispatchGenericMotionEvent(event);
                }
            };
            Context ctx=next.getContext();
            FrameLayout panel=new FrameLayout(ctx);
            panel.setBackgroundColor(RingsideView.INK);
            RingsideView companion=new RingsideView(ctx,this::press,this::treatmentStick);
            companion.useFonts(menu.fonts());
            panel.addView(companion,new FrameLayout.LayoutParams(-1,-1));
            Window window=next.getWindow();
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
            next.setContentView(panel);
            next.show();
            primaryTreatment.release();
            presentation=next;lowerPanel=panel;ringside=companion;
            next.setOnDismissListener(dialog->{
                if(presentation==next){closeLower();lastJson="";refresh();}
            });
            updateLower();window.setLayout(-1,-1);panel.post(()->fullscreen(window));
            if(viewingCard)setup();
        }catch(WindowManager.InvalidDisplayException | WindowManager.BadTokenException e){closeLower();}
        lastJson="";refresh();
    }
    private void syncMusic(){
        syncTraxOverlay();
        float volume=.12f;
        boolean wanted=awake && !viewingGame && !viewingCard && prefs.getBoolean("music",true);
        if(!wanted){
            if(music!=null && music.isPlaying())music.pause();
            return;
        }
        if(music!=null){if(!music.isPlaying())music.start();return;}
        try(AssetFileDescriptor fd=getAssets().openFd("ring-focus-loop.ogg")){
            music=new MediaPlayer();music.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            music.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());music.setLooping(true);
            music.setVolume(volume,volume);music.prepare();
            android.media.VolumeShaper fade=music.createVolumeShaper(new android.media.VolumeShaper.Configuration.Builder()
                    .setDuration(1200).setCurve(new float[]{0,1},new float[]{0,1}).build());
            fade.apply(android.media.VolumeShaper.Operation.PLAY);music.start();
        }catch(Exception e){android.util.Log.w("FightNight","Launcher music could not start",e);if(music!=null)music.release();music=null;}
    }
    /** What the app is doing, kept for a report if Android kills it (see Breadcrumb). */
    private Breadcrumb breadcrumb;
    private void leaveBreadcrumb(){
        if(breadcrumb==null)return;
        BuildProgress.Snapshot job=engine.progress.snapshot();
        CornerSession s=engine.session;
        String now;int stage=-1;
        if(job.state==BuildProgress.State.RUNNING){now=job.stage>=0?Breadcrumb.PREPARE:Breadcrumb.IMPORT;stage=job.stage;}
        else if(s!=null && s.active())now=s.inLiveBout()?Breadcrumb.BOUT:Breadcrumb.GAME;
        else now=Breadcrumb.SETUP;
        breadcrumb.observe(now,stage,!Breadcrumb.SETUP.equals(now));
    }
    private void refresh(){
        leaveBreadcrumb();
        if(!foreground)return;
        if(back!=null && back.getTypeface()!=customFace())back.setTypeface(customFace());
        if(fpsCounter!=null && fpsCounter.getTypeface()!=customFace())fpsCounter.setTypeface(customFace());
        syncMusic();
        if(viewingGame && screen!=null && local==null && active()){
            if(primaryTreatment.active() && !primaryTreatmentReady())primaryTreatment.release();
            // Both displays are native. Building the WebView status and probing the
            // installed disc on the UI thread here delays controller dispatch.
            if(awake){
                boolean surfaceReady=screen.getHolder().getSurface().isValid();
                engine.session.observeStartup(screen.guestSequence(),screen.drawnSequence(),surfaceReady);
            }
            if(awake && achievementDisplay!=null)achievementDisplay.refresh(lowerPanel);
            if(ringside!=null){
                ringside.useFonts(menu.fonts());ringside.setCornerArt(menu.cornerArt());
                ringside.setRootArt(menu.rootArt());ringside.setTrainingArt(menu.trainingArt());ringside.setCareerArt(menu.careerArt());
            }
            return;
        }
        CornerSession session=engine.session;boolean ready=new File(game(),"default.xbe").isFile(),live=active();
        Map<String,Object> data=session==null?new CornerSession(base).snapshot():session.snapshot();
        String info=engine.note;
        if(info.isEmpty())info=engine.discNeedsRepair?"Select your original Xbox disc again to repair the menu files."
                :ready?(controllerConnected()?"Xbox disc ready":"Xbox disc ready · Controller required: connect one to play")
                :"Install your original Xbox disc";
        if(live)info="Xbox session \u00b7 "+data.get("phase");
        if(session!=null&&!live&&!engine.importing&&"Closed".equals(data.get("link"))&&engine.note.startsWith("Starting"))
            // Thor, 2026-11-29: End session read "Session ended · Session ended"; show the reason only when it adds something.
            info=!session.driverNotice().isEmpty()?session.driverNotice():
                    "Session ended".equals(String.valueOf(data.get("reason")))?"Session ended":"Session ended \u00b7 "+data.get("reason");
        if(!startupIssue.isEmpty() && !engine.importing)info=startupIssue;
        if(!viewingGame){
            CornerSession.Problem lastGame=session==null || live?null:session.problem();
            menu.problemAvailable=lastGame!=null && lastGame!=reportedProblem;
            menu.showBuildProgress(info,engine.importing?engine.buildStarted:0);
            menu.setKeepScreenOn(engine.importing && engine.buildStarted!=0);
            menu.showState(info,ready,engine.importing || updates.installing(),live,host.canExecute() || !startupIssue.isEmpty(),!prefs.getString("save","").isEmpty(),presentation!=null,
                    needsGamePreparation(),!startupIssue.isEmpty(),engine.discNeedsRepair);
            menu.backupStatus.setText(backups.status);
            menu.europeanDisc(ready && DiscRegion.pal(new File(game(),"default.xbe")),ready);
            updates.refresh(menu.updates);
        }
        if(ready)menu.loadDiscPoster(game());
        if(ready && ringside!=null)ringside.useFonts(menu.fonts());
        if(ringside!=null){ringside.setCornerArt(menu.cornerArt());ringside.setRootArt(menu.rootArt());ringside.setTrainingArt(menu.trainingArt());ringside.setCareerArt(menu.careerArt());}
        if(viewingGame&&screen!=null){
            if(awake && live && achievementDisplay!=null)achievementDisplay.refresh(lowerPanel);
            data.put("output",screen.output());
            if(!live && "Closed".equals(data.get("link")) && session.finishedBackup && awake){
                setup();
                // A driver reset: from now on the depth-only passes use the full shader. Kept, as the reset would come back.
                boolean simpler=session.deviceLost() && !prefs.getBoolean("plainDepth",false);
                if(simpler)prefs.edit().putBoolean("plainDepth",true).apply();
                if(session.moduleRejected){
                    engine.note="Prepared game integrity check failed. Tap Prepare game to rebuild it from your installed disc.";
                }else if(session.customDriverFailed()){
                    // Back to the device driver before anything else is tried, so this can't repeat.
                    selectDriver(GpuDriver.DEVICE);
                    engine.note=CornerSession.DRIVER_FAILED;
                    if(launch(false)==LaunchAction.GAME)engine.session.replacesFailedDriver=true;
                }else if(session.retryGraphics()){
                    engine.note="Retrying Vulkan with general shaders";
                    launch(true);
                }else if(session.compatStartupFailed()){
                    // Vulkan 1.1 compatibility path (experimental): fall back to Software rather than retrying it.
                    menu.renderer.setSelection(VulkanSupport.RENDERER_SOFTWARE);
                    prefs.edit().putInt("renderer",VulkanSupport.RENDERER_SOFTWARE).apply();
                    engine.note="The Vulkan renderer couldn't start with this device's older graphics driver. Switched to Software (480p): tap Enter the ring to play.";
                }else if(session.startupTimedOut()){
                    engine.note="The selected renderer did not produce an advancing picture. Open Advanced graphics to choose another renderer.";
                }else if(session.unsupportedGraphics()){
                    // The renderer's own probe found no Vulkan 1.3 device: switch to Software so the next tap just plays.
                    menu.renderer.setSelection(VulkanSupport.RENDERER_SOFTWARE);
                    prefs.edit().putInt("renderer",VulkanSupport.RENDERER_SOFTWARE).apply();
                    engine.note="This device's graphics driver can't run the Vulkan renderer (it needs Vulkan 1.3). Switched to Software (480p): tap Enter the ring to play.";
                }else if(session.vulkanNeverStarted()){
                    menu.renderer.setSelection(VulkanSupport.RENDERER_SOFTWARE);
                    prefs.edit().putInt("renderer",VulkanSupport.RENDERER_SOFTWARE).apply();
                    engine.note="Vulkan didn't start on this device. Switched to Software (480p): tap Enter the ring to play. To try Vulkan again, restart the device and choose it in Advanced graphics.";
                }else if(simpler){
                    engine.note="The graphics driver reset and the game stopped. Your saves are safe. The next start draws in a simpler way: tap Enter the ring to play.";
                }else if(session.customDriverLost()){
                    engine.note="The custom GPU driver reset and the game stopped. Your saves are safe. If it repeats, choose the device driver in Advanced graphics.";
                }else if(session.deviceLost()){
                    engine.note="The graphics driver reset and the game stopped. Your saves are safe. Start the game again; if it repeats, choose another renderer in Advanced graphics.";
                }else if(session.customDriverRefused()){
                    engine.note=CornerSession.DRIVER_REFUSED;
                }
                return;
            }
        }else if(viewingCard)back.setText("Return to fight setup");
        if(!live && resumed && awake && !viewingGame && !viewingCard && !engine.importing && !updates.installing()){
            crashReports.refresh(()->choose(DISC),this::launch);
            // A fresh player can choose a disc and watch preparation without a modal over it.
            // Honor any restore that was already requested before offering a new folder.
            if(!crashReports.showing() && (backups.selectionPending() || (ready && !needsGamePreparation())))
                offerBackupFolder();
            // One invitation to the Discord, for a player whose game is set up. The review ask waits for another time.
            boolean invite=!discordQueued && DiscordNotice.due(discord.shown(),ready && !needsGamePreparation(),prefs.getBoolean("savePromptSeen",false));
            if(invite && !crashReports.showing()){
                discordQueued=true;reviewedAfter=session;
                main.postDelayed(()->{
                    if(hasWindowFocus() && !viewingGame && !viewingCard && !active() && !engine.importing && !updates.installing()
                            && !crashReports.showing() && !isFinishing() && !isDestroyed())discord.show(this);
                    else discordQueued=false;   // something else is up: try again later
                },1500);
            }
            // After a game: maybe ask for a Recompa review, once per ended session and never over another dialog.
            else if(session!=null && session!=reviewedAfter && !crashReports.showing()){
                reviewedAfter=session;
                main.postDelayed(()->{
                    if(hasWindowFocus() && !viewingGame && !active() && !crashReports.showing() && !isFinishing() && !isDestroyed())
                        review.maybeShow(this);
                },1500);
            }
        }
        if(local==null)return;
        String json=new JSONObject(data).toString();
        if(!json.equals(lastJson)){lastJson=json;WebView v=local;if(v!=null)v.evaluateJavascript("window.cornerUpdate && window.cornerUpdate("+json+")",null);}
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            long now=android.os.SystemClock.uptimeMillis();
            // Play time for the Recompa review ask: only while a game is on screen and the device is awake.
            if(awake && viewingGame && active() && review!=null)review.played(now-lastTickAt);
            lastTickAt=now;
            if(awake){refresh();main.postDelayed(this,750);}
        }
    };
    private ReviewPrompt review;
    private DiscordNotice discord;
    private boolean discordQueued;
    private long lastTickAt;
    /** The ended session the review ask was last considered after, so it is checked once per game. */
    private CornerSession reviewedAfter;
    private void syncPower(){
        Display display=getDisplay();
        int state=display==null?Display.STATE_UNKNOWN:display.getState();
        boolean visible=state==Display.STATE_ON || state==Display.STATE_UNKNOWN || state==Display.STATE_VR;
        boolean next=foreground && resumed && !screenOff && !hingeClosed && visible
                && getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
        boolean changed=next!=awake;
        awake=next;
        main.removeCallbacks(recheckUnlock);
        // Android can return focus before the display and keyguard finish waking.
        if(!next && foreground && resumed && !screenOff && !hingeClosed)
            main.postDelayed(recheckUnlock,350);
        if(changed){neutralPad();if(rumble!=null)rumble.use(-1);}
        if(next && updates!=null && !viewingCard && !viewingGame && !active() && !engine.importing)updates.check(false);
        if(engine.session!=null)engine.session.setSleeping(!next || !viewingGame);
        if(changed){
            main.removeCallbacks(tick);
            if(fpsCounter!=null)fpsCounter.running(next);
            if(screen!=null){
                screen.setKeepScreenOn(next);
                if(next)screen.onResume();else screen.onPause();
            }
            if(ringside!=null)ringside.activate(next);
            bindRumble();
            if(next)main.post(tick);
        }
        syncMusic();
    }
    private final Runnable recheckUnlock=this::syncPower;
    @Override protected void onStart(){
        super.onStart();foreground=true;screenOff=false;hingeClosed=false;
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(powerEvents,filter);
        Sensor angle=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE);
        if(angle!=null)sensors.registerListener(hinge,angle,SensorManager.SENSOR_DELAY_NORMAL,main);
        inputs.registerInputDeviceListener(this,main);displays.registerDisplayListener(this,main);
        layout();syncPower();
        checkin.start();
    }
    @Override protected void onResume(){super.onResume();resumed=true;syncPower();}
    @Override protected void onPause(){resumed=false;syncPower();super.onPause();}
    @Override protected void onStop(){
        foreground=false;syncPower();unregisterReceiver(powerEvents);checkin.stop();review.flush();
        if(sensors!=null)sensors.unregisterListener(hinge);
        inputs.unregisterInputDeviceListener(this);displays.unregisterDisplayListener(this);closeLower();super.onStop();
    }
    @Override protected void onDestroy(){if(music!=null){music.release();music=null;}closeAchievements();removeLocal();super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putBoolean("game",viewingGame);}
    @Override public void onDisplayAdded(int id){layout();}
    @Override public void onDisplayRemoved(int id){layout();}
    @Override public void onDisplayChanged(int id){syncPower();layout();}
}
