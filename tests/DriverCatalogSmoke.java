package org.oxideshift.corner;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** The driver list is well formed and translated, and a download is used only when it is the listed file. */
public final class DriverCatalogSmoke {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static byte[] driver()throws IOException{
        byte[] elf=new byte[4096];
        elf[0]=0x7f;elf[1]='E';elf[2]='L';elf[3]='F';elf[4]=2;elf[5]=1;elf[16]=3;elf[18]=(byte)183;
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(bytes)){
            zip.putNextEntry(new ZipEntry("meta.json"));zip.write("{\"name\":\"In the ZIP\",\"libraryName\":\"vulkan.test.so\"}".getBytes("UTF-8"));zip.closeEntry();
            zip.putNextEntry(new ZipEntry("vulkan.test.so"));zip.write(elf);zip.closeEntry();
        }
        return bytes.toByteArray();
    }
    private static DriverCatalog.Entry entry(byte[] zip)throws Exception{
        return new DriverCatalog.Entry("Test","someone/drivers","v1","a.zip",zip.length,DiscFacts.hex(DiscFacts.digest().digest(zip)),"600-799","Recent build",30);
    }
    private static void fails(DriverCatalog.Entry e,byte[] served,File base,boolean rejected){
        try{DriverCatalog.download(e,x->new ByteArrayInputStream(served),base,33,n->{});}
        catch(IOException error){
            check(error instanceof GpuDriver.Rejected==rejected,"Reason "+error);
            check(!new File(base,"gpu-driver.zip").exists() && GpuDriver.installed(base).title.equals("Test \u00b7 someone"),"The installed driver stays");
            return;
        }
        throw new AssertionError("A wrong file was used");
    }
    public static void main(String[] args)throws Exception{
        Set<String> urls=new HashSet<>(),titles=new HashSet<>();
        for(DriverCatalog.Entry e:DriverCatalog.ALL){
            check(e.url.matches("https://github\\.com/[A-Za-z0-9_-]+/[A-Za-z0-9_-]+/releases/download/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+\\.zip"),e.url);
            check(e.sha256.matches("[0-9a-f]{64}") && e.bytes>1_000_000 && e.bytes<20_000_000,e.name);
            check(urls.add(e.url) && titles.add(e.title()) && e.title().length()<=60,"One row per driver: "+e.title());
            check(Lang.translated(e.note),"French note: "+e.note);
            check(!e.chipText().contains("-"),e.chipText());
            for(int chip=0;chip<1000;chip++)if(e.fits(chip))check(chip>=600 && chip<900,e.name+" "+chip);
        }
        // Every current Adreno family has a choice, and the list never loses a driver.
        for(int chip:new int[]{610,618,650,660,690,702,710,720,722,725,730,735,740,750,810,825,829,830,840}){
            check(DriverCatalog.list(chip,34,true).size()>=5,"Choices for "+chip);
            check(DriverCatalog.list(chip,34,true).size()+DriverCatalog.list(chip,34,false).size()==DriverCatalog.ALL.size(),"All listed for "+chip);
        }
        check(DriverCatalog.list(740,34,true).get(0).name.equals("Turnip v26.0.0 R5") && DriverCatalog.list(830,34,true).get(0).name.equals("Turnip Gen8 V39 patched"),"Known good first");
        check(DriverCatalog.list(0,34,true).isEmpty() && DriverCatalog.list(0,34,false).size()==DriverCatalog.ALL.size(),"Unknown chip shows them all");
        for(DriverCatalog.Entry e:DriverCatalog.ALL)for(int api=30;api<36;api++)
            check(DriverCatalog.list(740,api,e.fits(740)).contains(e)==(e.minApi<=api),"Only what this Android version can use: "+e.name);
        check(DriverCatalog.adreno("Adreno (TM) 740")==740 && DriverCatalog.adreno("Turnip Adreno (TM) 830")==830 && DriverCatalog.adreno("Mali-G715")==0
                && DriverCatalog.adreno(null)==0 && DriverCatalog.adreno("Adreno X1-85")==0,"Chip number");

        File base=Files.createTempDirectory("driver-catalog").toFile();
        try{
            byte[] zip=driver();DriverCatalog.Entry e=entry(zip);
            int[] last={0};
            GpuDriver got=DriverCatalog.download(e,x->new ByteArrayInputStream(zip),base,33,n->last[0]=n);
            check(got.title.equals("Test \u00b7 someone") && got.library.equals("vulkan.test.so") && last[0]==100,"Installed under its listed name");
            byte[] changed=zip.clone();changed[changed.length-30]^=1;
            fails(e,changed,base,true);
            fails(e,Arrays.copyOf(zip,zip.length+5),base,true);
            fails(e,Arrays.copyOf(zip,zip.length-5),base,false);
        }finally{GpuDriver.remove(base);Files.deleteIfExists(base.toPath());}
        System.out.println("Driver list: "+DriverCatalog.ALL.size()+" drivers; altered, padded and cut-off downloads refused.");
    }
}
