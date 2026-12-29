package org.oxideshift.corner;

import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

/** Import, reject, replace and remove the player's own GPU driver. */
public final class GpuDriverSmoke {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static byte[] elf(int machine){
        byte[] b=new byte[4096];
        b[0]=0x7f;b[1]='E';b[2]='L';b[3]='F';b[4]=2;b[5]=1;b[16]=3;b[18]=(byte)machine;return b;
    }
    private static InputStream zip(Object... parts)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(ZipOutputStream out=new ZipOutputStream(bytes)){
            for(int i=0;i<parts.length;i+=2){
                out.putNextEntry(new ZipEntry((String)parts[i]));
                out.write(parts[i+1] instanceof byte[]?(byte[])parts[i+1]:((String)parts[i+1]).getBytes("UTF-8"));
                out.closeEntry();
            }
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }
    private static void rejected(File base,InputStream in,String part)throws IOException{
        try{GpuDriver.install(in,base,33);}
        catch(GpuDriver.Rejected e){
            check(e.getMessage().contains(part),"Reason: "+e.getMessage());
            check(!Lang.tr(Lang.FR,e.getMessage()).equals(e.getMessage()),"French reason: "+e.getMessage());
            check(!new File(base,"gpu-driver.new").exists(),"Rejected files removed");
            return;
        }
        throw new AssertionError("Accepted: "+part);
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("gpu-driver").toFile(),base=new File(root,"app");base.mkdir();
        try{
            check(GpuDriver.installed(base)==null,"Nothing installed");
            String meta="{\"schemaVersion\":1,\"name\":\"Turnip \\\"Test\\\"\\u0007\",\"driverVersion\":\"Vulkan 1.4.335\",\"minApi\":28,\"libraryName\":\"vulkan.ad07xx.so\"}";
            GpuDriver first=GpuDriver.install(zip("meta.json",meta,"vulkan.ad07xx.so",elf(183),"libhelper.so",elf(183),"readme.txt","x"),base,33);
            check(first.library.equals("vulkan.ad07xx.so") && first.title.startsWith("Turnip \"Test\"") && first.title.contains("Vulkan 1.4.335"),"Title "+first.title);
            GpuDriver read=GpuDriver.installed(base);
            check(read!=null && read.library.equals(first.library) && read.title.equals(first.title),"Read back");
            check(new File(read.folder,"libhelper.so").isFile() && !new File(read.folder,"readme.txt").exists(),"Only libraries are kept");

            rejected(base,new ByteArrayInputStream(new byte[100]),"driver's ZIP");
            rejected(base,zip("meta.json",meta,"vulkan.ad07xx.so",elf(62)),"64-bit ARM");
            rejected(base,zip("meta.json",meta.replace("28","35"),"vulkan.ad07xx.so",elf(183)),"newer Android");
            rejected(base,zip("notes.txt","x"),"look like a GPU driver");
            rejected(base,zip("a/libvulkan_a.so",elf(183),"b/libvulkan_b.so",elf(183)),"look like a GPU driver");
            check(GpuDriver.installed(base).title.equals(first.title),"A rejected file keeps the old driver");

            // No meta.json, folders inside the ZIP and a hostile path: only the plain file name is used.
            GpuDriver second=GpuDriver.install(zip("../../x/libvulkan_freedreno.so",elf(183)),base,33);
            check(second.library.equals("libvulkan_freedreno.so") && second.title.equals("libvulkan_freedreno.so"),"Name from the library");
            check(second.folder.list().length==2 && !new File(base.getParentFile(),"x").exists(),"Old driver replaced inside its own folder");
            GpuDriver.remove(base);
            check(GpuDriver.installed(base)==null && !second.folder.exists(),"Removed");
        }finally{GpuDriver.remove(base);Files.deleteIfExists(base.toPath());Files.deleteIfExists(root.toPath());}
        System.out.println("Custom GPU driver import, five rejections, replacement and removal passed.");
    }
}
