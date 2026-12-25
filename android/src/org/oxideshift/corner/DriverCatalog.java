package org.oxideshift.corner;

import java.io.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Community GPU drivers the player can download from Fight Setup. Each comes from its author's own GitHub release and
 *  is used only when its size and SHA-256 are the ones listed here; the app hosts and ships none of them.
 *  Open-source Mesa Turnip builds only; Qualcomm's own
 *  driver packages are proprietary. Before a release run tools/check_driver_catalog.py: authors replace or remove files. */
final class DriverCatalog {
    static final class Entry {
        /** note and chips: a Lang key, and Adreno numbers as "600-709,725-899". */
        final String name,author,url,sha256,chips,note;
        final long bytes;
        /** Oldest Android version (API level) the driver's own ZIP asks for; 30 is the oldest the app runs on. */
        final int minApi;
        Entry(String name,String repo,String tag,String file,long bytes,String sha256,String chips,String note,int minApi){
            this.name=name;author=repo.substring(0,repo.indexOf('/'));
            url="https://github.com/"+repo+"/releases/download/"+tag+"/"+file;
            this.bytes=bytes;this.sha256=sha256;this.chips=chips;this.note=note;this.minApi=minApi;
        }
        /** What Fight Setup calls the driver once it is installed: its name and who made it. */
        String title(){return name+" \u00b7 "+author;}
        boolean fits(int adreno){
            for(String range:chips.split(",")){
                int dash=range.indexOf('-');
                if(adreno>=Integer.parseInt(range.substring(0,dash)) && adreno<=Integer.parseInt(range.substring(dash+1)))return true;
            }
            return false;
        }
        /** "Adreno 600\u2013709, 725\u2013899", or one number when it is made for one chip. */
        String chipText(){
            StringBuilder text=new StringBuilder("Adreno ");
            for(String range:chips.split(",")){
                String[] ends=range.split("-");
                if(text.length()>7)text.append(", ");
                text.append(ends[0]);
                if(!ends[0].equals(ends[1]))text.append('\u2013').append(ends[1]);
            }
            return text.toString();
        }
    }
    private static Entry row(String name,String repo,String tag,String file,long bytes,String sha256,String chips,String note){
        return new Entry(name,repo,tag,file,bytes,sha256,chips,note,30);
    }
    /** In the order shown: what we have seen work first, then recent builds, then older ones. */
    static final List<Entry> ALL=Collections.unmodifiableList(Arrays.asList(
        row("Turnip v26.0.0 R5","K11MCH1/AdrenoToolsDrivers","v26.0.0-rc05","Turnip_v26.0.0_R5.zip",
                3436013,"808ea83b458a70ef7f46bba25fd39423a1a09554e9d0d6e93aacc8645efa11d8","600-799","Tested by us on the AYN Thor"),
        row("Turnip Gen8 V39 patched","StevenMXZ/Adreno-Tools-Drivers","v39","Turnip_Gen8_V39_Patched.zip",
                2705084,"bd457b30f195cf93a334b5302c221b1b5cb59c79c485935decf95d560a38c8a2","800-899","Worked on the Odin 3 in our Emergence Native app"),
        row("Turnip v27.0.0 R4","StevenMXZ/Adreno-Tools-Drivers","v27-r4","Turnip_v27.0.0-R4.zip",
                2588336,"d4405b137f5938ee5de11f70a718bd81786d1607420e205d62ad35d63ea4aed6","600-799","Recent build"),
        row("Turnip v27.0.0 R4 patched","StevenMXZ/Adreno-Tools-Drivers","v27.0.0-R4-patch","Turnip_v27.0.0-R4-patch.zip",
                2589838,"59e779c26558590b649e29322015ec073714589eecc4be0424b285d814011c32","725-730","Experimental fixes for Adreno 725 and 730"),
        row("Turnip v27.0.0 R4 One UI","StevenMXZ/Adreno-Tools-Drivers","v27-r4","Turnip_v27.0.0-R4-Oneui.zip",
                2588479,"d76551863ced6e311bbaa906ba1213a09573b3f33b608f09f9de97fed1c6de51","740-740","For Samsung One UI on Snapdragon 8 Gen 2; fixes screen glitches"),
        row("Turnip Gen8 V41","StevenMXZ/Adreno-Tools-Drivers","v27-r4","Turnip_Gen8_V41.zip",
                2589370,"7de273e2f306beaa3134d64e922f15ddd0a4a841a062e81b1d8a4877b4ae6906","800-899","Recent build"),
        row("Turnip Gen8 V41 patched","StevenMXZ/Adreno-Tools-Drivers","v27-r4","Turnip_Gen8_V41_patched.zip",
                2621108,"aa9a0bef9138a30a81b0036ee661e8878e463e14cf5aa8db72bc066ea35e55e2","800-899","Recent build with extra patches"),
        row("Turnip Gen8 V39","StevenMXZ/Adreno-Tools-Drivers","v39","Turnip_Gen8_V39.zip",
                2668050,"572e415c11b636ea2a4c4968c60a9b24e459302549c8ea38e814dbd07e40654d","800-899","Without the extra patches; try it if V39 patched misbehaves"),
        row("Turnip Gen8 V38 patched","StevenMXZ/Adreno-Tools-Drivers","v27.0.0-R1","Turnip_Gen8_V38_Patched.zip",
                2805553,"2bbb279a3da7680503a54a51a3051c7a4302c8fb2a089f8b183b4b5d6ba9ac17","800-899","Widely used older build"),
        row("Turnip v27.0.0 R4 Unified","StevenMXZ/Adreno-Tools-Drivers","v27-r4","Turnip_v27.0.0-R4-Unified.zip",
                2621110,"ca48c45e297cd8d946d07eadb06758d861d710fd58747b379357849f7218fb4e","600-899","Recent build"),
        row("Turnip v27.0.0 R3","StevenMXZ/Adreno-Tools-Drivers","v40","Turnip_v27.0.0-R3.zip",
                2591380,"3a3da776b614550fe8822363bfe7bacca8bc22a5e743d221c196333a54a07add","600-899","Recent build"),
        row("Turnip v27.0.0 R2","StevenMXZ/Adreno-Tools-Drivers","v39","Turnip_v27.0.0-R2.zip",
                2663719,"8d30be022582d0c03b1918c019540491d00439e14e9e5e1359fe0bb19004f781","600-799","Widely used older build"),
        row("Turnip T31v2","MrPurple666/purple-turnip","vturnip_mrpurple_T31v2-toasted.adpkg","turnip_mrpurple_T31v2-toasted.adpkg.zip",
                3493266,"f49f0b19e69220e7bd799094cc44c60cdea7451330c9c0ed43fb802095bfd610","600-899","Recent build"),
        row("Turnip T30","MrPurple666/purple-turnip","vturnip_mrpurple_T30-toasted.adpkg","turnip_mrpurple_T30-toasted.adpkg.zip",
                3713730,"f65b2d3353fd4aa7190bb5426b94468e99ffea7a58a830bc0c4651db89353227","600-709,725-899","Widely used older build"),
        row("Turnip T28","MrPurple666/purple-turnip","vturnip_mrpurple_T28-toasted.adpkg","turnip_mrpurple_T28-toasted.adpkg.zip",
                3425845,"5f1b34dfd7e2b60d6f094d0068bb8af8b9f7706006768941133e02dd148138ef","600-799","Widely used older build"),
        row("Turnip EOL 24.3.4","MrPurple666/purple-turnip","vturnip_mrpurple-EOL-24.3.4.adpkg","turnip_mrpurple-EOL-24.3.4.adpkg.zip",
                2095320,"75851eecca564946ed23e20a321a1f3ab1112697d7e0ea045e585990ded9c293","600-799","Much older build, for when newer ones fail"),
        row("Turnip v26.0.0 R8","K11MCH1/AdrenoToolsDrivers","v26.0.0-rc08","Turnip_v26.0.0_R8.zip",
                3478359,"e634db0f929e2205e95511c769071817d0390180ec72c8e690bc76375e813715","600-799","Widely used older build"),
        row("Turnip v26.0.0 R8 Gmem","K11MCH1/AdrenoToolsDrivers","v26.0.0-rc08","Turnip_v26.0.0_R8_Gmem.zip",
                3478156,"b60bffe2844a271cd293011de307fe06d28549bd5b93d03749b7c9f39af4114b","600-799","Always draws in tiles; also suits Adreno 710 and 720"),
        row("Turnip v26.0.0 R8 Sysmem","K11MCH1/AdrenoToolsDrivers","v26.0.0-rc08","Turnip_v26.0.0_R8_Sysmem.zip",
                3478168,"a440085d55c3108325133bb07538696791d78a184d1c3f1adac0fa85167ea3d6","600-709,725-799","Never draws in tiles; try it if the picture has blocks"),
        row("Turnip v25.3.0 R11","K11MCH1/AdrenoToolsDrivers","v25.3.0-rc.11","Turnip_v25.3.0_R11.zip",
                3365701,"0452bdd5e966ca94b58ba7c489db3648df6715d862e38cfa939ec62625293b40","600-709,725-799","Widely used older build"),
        row("Turnip v25.3.0 R6","K11MCH1/AdrenoToolsDrivers","v25.3.0-rc.06","Turnip_v25.3.0_R6.zip",
                2547010,"698e7aa7e20e0bba3d15ebc875167e02864816df7217918ef40ae79cf38e0b24","600-799","Older build that its author suggests for Adreno 710 and 720"),
        row("Mainline Turnip V32","whitebelyash/AdrenoToolsDrivers","tu_v32","mainline-turnip-V32.zip",
                2640415,"a40b086926916e3960c832fce3014c26ec946b956c46681a726d927e2700ad10","600-899","Recent build"),
        row("Stable Turnip V2","whitebelyash/AdrenoToolsDrivers","stu_v2","stable-turnip-V2.zip",
                2658864,"426846964f9b9c3f182b9298a805e85c1f062a590f622cf4ddc9b0b5934a581e","600-899","Built from the stable Mesa branch"),
        row("Turnip A8xx V29","whitebelyash/AdrenoToolsDrivers","tu_v29","a8xx-turnip-gen8-V29.zip",
                2661564,"d0b70db415f58d4ff94b9ded883c3c5ffb90fa3e8f653b9582c7ea6dec262efc","800-899","Widely used older build"),
        row("Banners Turnip","The412Banner/Banners-Turnip","v27.0.0-20261219-r6","Turnip-v27.0.0-20261219-r6.zip",
                2642218,"0e9356e5eba49165a2d7730963dd7a740cda6d43055314c510009b9dccf71008","600-799","Automatic Mesa build, not tested by its author"),
        row("Banners Turnip A8xx","The412Banner/Banners-Turnip","v27.0.0-20261219-r6","Turnip-v27.0.0-20261219-r6-A8xx.zip",
                2699927,"eb0d33ec4294b038471bba63940c43bea814860aa9a87471cf4af259032b37a6","800-899","Automatic Mesa build, not tested by its author"),
        row("Banners Turnip 710 / 720","The412Banner/Banners-Turnip","v27.0.0-20261219-r6","Turnip-v27.0.0-20261219-r6-710-720-Test.zip",
                2642241,"0f5605d3dba429ee6d5200c4a101438646b77f46b2a41573f8d84f98c9479902","710-722","Experimental build for Adreno 710, 720 and 722"),
        row("Banners Turnip One UI","The412Banner/Banners-Turnip","v27.0.0-20261219-r6","Turnip-v27.0.0-20261219-r6-8G2-OneUI.zip",
                2642349,"9615c9ec2a43e65460ad3661cdac52591ccf9ffd282c1262dfe754b19d586bfa","740-740","For Samsung One UI on Snapdragon 8 Gen 2; fixes screen glitches"),
        row("Banners Turnip AIO","The412Banner/Banners-Turnip","v27.0.0-20261219-r6","Turnip-v27.0.0-20261219-r6-Banners-AIO.zip",
                2713922,"f58a7fbee4f1edf86af748ddb179cc8fa11539e8cb8de2a40cd13a518d9c2888","600-899","Automatic Mesa build, not tested by its author"),
        new Entry("Mesa Turnip 26.3.1","v3kt0r-87/Mesa-Turnip-Builder","04_dec_2026-gcc","Turnip-26.3.1-gcc-EMULATOR.zip",
                2643042,"f39474df5fde333108694638b3dece32184ddde47162256272b5f0215bb47cfd","600-799","Built from the stable Mesa branch",34),
        row("Turnip Oct 2025","Weab-chan/freedreno_turnip-CI","25.3.0-devel_bbdd688","turnip_Oct-11-2025_bbdd688.zip",
                3372882,"2c49537d049fdfc9efa09f8f242c72596d4e1d059212a0c60681c3248674dcd6","600-799","Widely used older build"),
        row("Turnip Oct 2025 One UI","Weab-chan/freedreno_turnip-CI","25.3.0-devel_bbdd688","turnip_Oct-12-2025_bbdd688_8g2_ui_glitch.zip",
                3372119,"ac8adeceae00c035d96bc4ab65724be569b81b3fbfbbb0c7bec73eb76b1ef1ba","740-740","For Samsung One UI on Snapdragon 8 Gen 2; fixes screen glitches")));

    /** The drivers this Android version can use that are made for this chip, or the others; with no chip number (0) every driver counts as "other". */
    static List<Entry> list(int adreno,int androidApi,boolean fitting){
        List<Entry> out=new ArrayList<>();
        for(Entry e:ALL)if(e.minApi<=androidApi && (adreno>0 && e.fits(adreno))==fitting)out.add(e);
        return out;
    }
    /** The number in a GPU's own name ("Adreno (TM) 740"), or 0. */
    static int adreno(String gpu){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)Adreno[^0-9]*([0-9]{3})(?![0-9])").matcher(gpu==null?"":gpu);
        return m.find()?Integer.parseInt(m.group(1)):0;
    }

    interface Source { InputStream open(Entry entry)throws IOException; }
    /** Download, check and install one driver. Whatever goes wrong, the installed driver stays as it was. */
    static GpuDriver download(Entry entry,Source source,File base,int androidApi,IntConsumer progress)throws IOException{
        File zip=new File(base,"gpu-driver.zip");
        try{
            java.security.MessageDigest digest=DiscFacts.digest();
            long received=0;int last=-1;
            try(InputStream in=source.open(entry);OutputStream out=new FileOutputStream(zip)){
                byte[] block=new byte[64<<10];
                for(int n;(n=in.read(block))>0;){
                    received+=n;
                    if(received>entry.bytes)break;
                    out.write(block,0,n);digest.update(block,0,n);
                    int percent=(int)(received*100/entry.bytes);
                    if(percent!=last)progress.accept(last=percent);
                }
            }
            if(received<entry.bytes)throw new EOFException("Download stopped early");
            if(received!=entry.bytes || !entry.sha256.equals(DiscFacts.hex(digest.digest())))
                throw new GpuDriver.Rejected("That file isn't the driver we checked, so it wasn't used. Try another driver.");
            try(InputStream in=new FileInputStream(zip)){return GpuDriver.install(in,base,androidApi,entry.title());}
        }finally{zip.delete();}
    }
}
