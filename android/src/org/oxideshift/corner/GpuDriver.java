package org.oxideshift.corner;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/** One GPU driver the player adds from an AdrenoTools-style ZIP (meta.json and an ARM64 Vulkan library).
 *  The app ships no driver. native/fight_driver.c opens it in the game's own process. */
final class GpuDriver {
    /** Preference: 0 the device's driver, 1 the player's. */
    static final String KEY="gpuDriver";
    static final int DEVICE=0, CUSTOM=1;
    /** The Adreno kernel interface these drivers talk to; other GPUs have nothing to load them with. */
    private static final File KGSL=new File("/dev/kgsl-3d0");
    private static final long LIMIT=192L<<20;
    private static final int MAX_LIBRARIES=24;
    /** A problem with the chosen file, in words for the player (a Lang key). */
    static final class Rejected extends IOException { Rejected(String message){super(message);} }

    final File folder;
    final String library,title;
    GpuDriver(File folder,String library,String title){this.folder=folder;this.library=library;this.title=title;}

    static boolean supported(){return KGSL.exists();}
    private static File home(File base){return new File(base,"gpu-driver");}

    /** The installed driver, or null when there is none (or its files are gone). */
    static GpuDriver installed(File base){
        File folder=home(base);
        try{
            List<String> lines=Files.readAllLines(new File(folder,"driver.txt").toPath(),StandardCharsets.UTF_8);
            if(lines.size()<2 || !plainLibrary(lines.get(0)) || !new File(folder,lines.get(0)).isFile())return null;
            return new GpuDriver(folder,lines.get(0),lines.get(1));
        }catch(IOException | RuntimeException e){return null;}
    }

    /** Unpack and check a driver ZIP, then swap it in. A rejected file leaves the installed driver alone. */
    static GpuDriver install(InputStream source,File base,int androidApi)throws IOException{return install(source,base,androidApi,null);}
    /** known: the name to show instead of the one in the ZIP, for a driver from DriverCatalog. */
    static GpuDriver install(InputStream source,File base,int androidApi,String known)throws IOException{
        File next=new File(base,"gpu-driver.new");
        clear(next);
        Files.createDirectories(next.toPath());
        try{
            String meta=null;
            List<String> libraries=new ArrayList<>();
            long total=0;
            boolean any=false;
            try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(source))){
                ZipEntry entry;
                while((entry=zip.getNextEntry())!=null){
                    any=true;
                    if(entry.isDirectory())continue;
                    String name=entry.getName().substring(Math.max(entry.getName().lastIndexOf('/'),entry.getName().lastIndexOf('\\'))+1);
                    if(name.equals("meta.json") && meta==null){
                        ByteArrayOutputStream text=new ByteArrayOutputStream();
                        copy(zip,text,64<<10);
                        meta=new String(text.toByteArray(),StandardCharsets.UTF_8);
                    }else if(plainLibrary(name)){
                        if(libraries.contains(name) || libraries.size()==MAX_LIBRARIES)throw new Rejected("This ZIP doesn't look like a GPU driver.");
                        File target=new File(next,name);
                        try(OutputStream out=new FileOutputStream(target)){total+=copy(zip,out,LIMIT-total);}
                        if(!arm64Library(target))throw new Rejected("This driver isn't built for 64-bit ARM Android.");
                        libraries.add(name);
                    }
                }
            }catch(ZipException e){throw new Rejected("This ZIP is damaged. Download the driver again.");}
            if(!any)throw new Rejected("Choose the driver's ZIP file.");
            String library=field(meta,"libraryName");
            if(library==null || !libraries.contains(library)){
                library=null;
                for(String name:libraries)if(name.contains("vulkan")){
                    if(library!=null)throw new Rejected("This ZIP doesn't look like a GPU driver.");
                    library=name;
                }
            }
            if(library==null)throw new Rejected("This ZIP doesn't look like a GPU driver.");
            Matcher api=Pattern.compile("\"minApi\"\\s*:\\s*\"?(\\d{1,4})").matcher(meta==null?"":meta);
            if(api.find() && Integer.parseInt(api.group(1))>androidApi)throw new Rejected("This driver needs a newer Android version.");
            String title=known!=null?known:title(field(meta,"name"),field(meta,"driverVersion"),library);
            Files.write(new File(next,"driver.txt").toPath(),(library+"\n"+title+"\n").getBytes(StandardCharsets.UTF_8));
            File home=home(base);
            clear(home);
            Files.move(next.toPath(),home.toPath(),StandardCopyOption.ATOMIC_MOVE);
            return new GpuDriver(home,library,title);
        }finally{clear(next);}
    }
    static void remove(File base)throws IOException{clear(home(base));}

    private static void clear(File folder)throws IOException{
        File[] files=folder.listFiles();
        if(files!=null)for(File file:files)Files.deleteIfExists(file.toPath());
        Files.deleteIfExists(folder.toPath());
    }
    private static boolean plainLibrary(String name){return name.matches("[A-Za-z0-9_][A-Za-z0-9._+-]{0,90}\\.so");}
    private static long copy(InputStream in,OutputStream out,long limit)throws IOException{
        byte[] block=new byte[64<<10];
        long total=0;
        for(int n;(n=in.read(block))>0;){
            total+=n;
            if(total>limit)throw new Rejected("This ZIP is too large to be a GPU driver.");
            out.write(block,0,n);
        }
        return total;
    }
    /** ELF, 64-bit little-endian, shared object, AArch64. */
    private static boolean arm64Library(File file)throws IOException{
        byte[] h=new byte[20];
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(h);}
        catch(EOFException e){return false;}
        return h[0]==0x7f && h[1]=='E' && h[2]=='L' && h[3]=='F' && h[4]==2 && h[5]==1 && h[16]==3 && h[17]==0 && (h[18]&255)==183 && h[19]==0;
    }
    private static String field(String json,String key){
        if(json==null)return null;
        Matcher m=Pattern.compile("\""+key+"\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find()?m.group(1).replaceAll("\\\\(.)","$1"):null;
    }
    /** The driver's own name for the settings row: one printable line of at most 60 characters. */
    private static String title(String name,String version,String library){
        String text=name==null || name.trim().isEmpty()?library:name;
        if(version!=null && !version.trim().isEmpty() && !text.contains(version))text+=" ("+version+")";
        text=text.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").replaceAll("\\s+"," ").trim();
        return text.length()>60?text.substring(0,59).trim()+"\u2026":text;
    }
}
