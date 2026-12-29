package org.oxideshift.corner;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The project's own artwork for other launchers (Cocoon, Daijisho, ES-DE...): hero.png (background), logo.png and
 * icon.png in Pictures/FightNight3OGX. Saved once, on the first start of a version that has it, and again only when the
 * player asks under Save and sound. Needs no permission; nothing else in the folder is read or changed. The pictures are
 * drawn by tools/brand_art.py; none of it is game artwork. Same idea as Emergence Native's BrandKit.
 */
final class BrandArt {
    static final String FOLDER="FightNight3OGX";
    static final String TITLE="Artwork for other launchers";
    static final String SAVED="The background (hero.png), logo (logo.png) and icon (icon.png) are in Pictures / FightNight3OGX. "
            +"Pick them in your launcher, or open them from the gallery.";
    static final String FAILED="The pictures could not be saved. Check that the device has free space, then try again.";
    private static final String DONE="brandArtSaved";
    private static final String[] FILES={"hero.png","logo.png","icon.png"};

    static void firstStart(Context context){
        Context app=context.getApplicationContext();
        android.content.SharedPreferences store=app.getSharedPreferences("brand-art",Context.MODE_PRIVATE);
        if(store.getBoolean(DONE,false))return;
        new Thread(()->{if(save(app))store.edit().putBoolean(DONE,true).apply();},"Fight Night artwork").start();
    }
    /** The player's own request: saves what is missing and says where it is. */
    static void show(Activity activity){
        Context app=activity.getApplicationContext();
        new Thread(()->{
            boolean saved=save(app);
            activity.runOnUiThread(()->{
                if(activity.isFinishing() || activity.isDestroyed())return;
                new GameDialog(activity).setTitle(Lang.tr(activity,TITLE)).setMessage(Lang.tr(activity,saved?SAVED:FAILED))
                        .setPositiveButton(Lang.tr(activity,"OK"),null).show();
            });
        },"Fight Night artwork").start();
    }
    /** Writes each picture this install has not saved yet. True when all of them are in place. */
    private static synchronized boolean save(Context app){
        ContentResolver resolver=app.getContentResolver();
        Uri images=MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        String path=Environment.DIRECTORY_PICTURES+"/"+FOLDER+"/";
        try{
            for(String name:FILES){
                if(exists(resolver,images,path,name))continue;
                ContentValues values=new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME,name);
                values.put(MediaStore.MediaColumns.MIME_TYPE,"image/png");
                values.put(MediaStore.MediaColumns.RELATIVE_PATH,path);
                values.put(MediaStore.MediaColumns.IS_PENDING,1);
                Uri item=resolver.insert(images,values);
                if(item==null)return false;
                try(InputStream in=app.getAssets().open("brand/"+name);OutputStream out=resolver.openOutputStream(item)){
                    if(out==null)throw new IOException("No output");
                    byte[] buffer=new byte[65536];
                    for(int n;(n=in.read(buffer))>0;)out.write(buffer,0,n);
                }catch(IOException e){resolver.delete(item,null,null);throw e;}
                values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0);
                resolver.update(item,values,null,null);
            }
            return true;
        }catch(IOException|RuntimeException e){
            android.util.Log.i("FightNight","Launcher artwork was not saved",e);return false;
        }
    }
    /** Without a permission only this install's own pictures are visible; a file the player deleted is written again. */
    private static boolean exists(ContentResolver resolver,Uri images,String path,String name){
        try(Cursor found=resolver.query(images,new String[]{MediaStore.MediaColumns._ID},
                MediaStore.MediaColumns.DISPLAY_NAME+"=? AND "+MediaStore.MediaColumns.RELATIVE_PATH+"=?",new String[]{name,path},null)){
            while(found!=null && found.moveToNext()){
                try(InputStream in=resolver.openInputStream(ContentUris.withAppendedId(images,found.getLong(0)))){if(in!=null)return true;}
                catch(IOException gone){/* the row outlived the file */}
            }
            return false;
        }
    }
    private BrandArt(){}
}
