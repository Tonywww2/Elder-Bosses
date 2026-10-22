import com.google.gson.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Offline runtime-asset compiler. Authoring PNGs remain untouched. */
public final class CompileVfxTextures {
    static final Path SOURCE=Path.of("src/main/resources");
    static final Path OUTPUT=Path.of("src/optimizedTextures");
    static String hash(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
    static byte[] rgba(BufferedImage image){
        int[] pixels=image.getRGB(0,0,image.getWidth(),image.getHeight(),null,0,image.getWidth());
        byte[] result=new byte[pixels.length*4];int offset=0;
        for(int pixel:pixels){result[offset++]=(byte)(pixel>>16);result[offset++]=(byte)(pixel>>8);result[offset++]=(byte)pixel;result[offset++]=(byte)(pixel>>>24);}
        return result;
    }
    static BufferedImage half(BufferedImage source){
        int width=source.getWidth(),height=source.getHeight();
        if(width%2!=0||height%2!=0)throw new IllegalArgumentException("VFX dimensions must divide by two");
        int[] input=source.getRGB(0,0,width,height,null,0,width),output=new int[width*height/4];
        for(int y=0;y<height;y+=2)for(int x=0;x<width;x+=2){
            int alpha=0,red=0,green=0,blue=0;
            for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++){
                int pixel=input[(y+dy)*width+x+dx],a=pixel>>>24;
                alpha+=a;red+=((pixel>>16)&255)*a;green+=((pixel>>8)&255)*a;blue+=(pixel&255)*a;
            }
            int a=(alpha+2)/4,r=alpha==0?0:(red+alpha/2)/alpha,g=alpha==0?0:(green+alpha/2)/alpha,b=alpha==0?0:(blue+alpha/2)/alpha;
            output[y/2*(width/2)+x/2]=a<<24|r<<16|g<<8|b;
        }
        var result=new BufferedImage(width/2,height/2,BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0,0,width/2,height/2,output,0,width/2);return result;
    }
    public static void main(String[] args)throws Exception{
        var gson=new GsonBuilder().setPrettyPrinting().create();
        String metadata="assets/elder_bosses/boss/promised_consort/source_sfx_textures.json";
        var document=JsonParser.parseString(Files.readString(SOURCE.resolve(metadata))).getAsJsonObject();
        var rows=new JsonArray();long before=0,after=0;
        for(var entry:document.getAsJsonArray("textures")){
            var row=entry.getAsJsonObject();int width=row.get("width").getAsInt(),height=row.get("height").getAsInt();
            if(Math.max(width,height)<2048)continue;
            String relative="assets/elder_bosses/"+row.get("resource").getAsString().split(":",2)[1];
            Path original=SOURCE.resolve(relative),output=OUTPUT.resolve(relative);
            var image=ImageIO.read(original.toFile());
            if(image.getWidth()!=width||image.getHeight()!=height)throw new IllegalStateException("Stale texture metadata");
            var scaled=half(image);Files.createDirectories(output.getParent());ImageIO.write(scaled,"PNG",output.toFile());
            var decoded=ImageIO.read(output.toFile());
            if(!Arrays.equals(rgba(scaled),rgba(decoded)))throw new AssertionError("PNG roundtrip changed pixels");
            var evidence=new JsonObject();evidence.addProperty("resource",relative);
            evidence.addProperty("source_sha256",hash(Files.readAllBytes(original)));
            evidence.addProperty("runtime_sha256",hash(Files.readAllBytes(output)));
            evidence.addProperty("source_width",width);evidence.addProperty("source_height",height);
            evidence.addProperty("runtime_width",scaled.getWidth());evidence.addProperty("runtime_height",scaled.getHeight());rows.add(evidence);
            row.addProperty("source_width",width);row.addProperty("source_height",height);
            row.addProperty("source_png_sha256",row.get("png_sha256").getAsString());
            row.addProperty("source_pixel_sha256",row.get("decoded_pixel_sha256").getAsString());
            row.addProperty("width",scaled.getWidth());row.addProperty("height",scaled.getHeight());
            row.addProperty("png_sha256",evidence.get("runtime_sha256").getAsString());
            row.addProperty("decoded_pixel_sha256",hash(rgba(decoded)));
            before+=(long)width*height*4;after+=(long)scaled.getWidth()*scaled.getHeight()*4;
        }
        document.addProperty("conversion","Original DDS RGBA pixels; large runtime VFX use 2x2 alpha-weighted area averaging; authoring PNGs unchanged");
        Files.createDirectories(OUTPUT.resolve(metadata).getParent());Files.writeString(OUTPUT.resolve(metadata),gson.toJson(document)+"\n");
        var report=new JsonObject();report.addProperty("algorithm","2x2 premultiplied-alpha box, aspect ratio and normalized UV unchanged");
        report.addProperty("source_rgba_bytes",before);report.addProperty("runtime_rgba_bytes",after);report.add("textures",rows);
        report.addProperty("metadata_source_sha256",hash(Files.readAllBytes(SOURCE.resolve(metadata))));
        report.addProperty("metadata_runtime_sha256",hash(Files.readAllBytes(OUTPUT.resolve(metadata))));
        Files.writeString(OUTPUT.resolve("manifest.json"),gson.toJson(report)+"\n");
        Files.writeString(Path.of("artifacts/memory-optimization-20261013/texture-downscale.json"),gson.toJson(report)+"\n");
        System.out.println("Compiled "+rows.size()+" runtime textures; RGBA bytes "+before+" -> "+after+"; authoring originals unchanged.");
    }
}
