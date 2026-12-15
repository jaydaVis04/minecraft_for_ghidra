import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** A palette/font/asset proof. Deliberately not presented as a Ghidra screenshot. */
class Preview {
    static Path root;
    static Font mono;
    static Graphics2D g;
    static Properties theme = new Properties();
    static Color color(String role) { return Color.decode(theme.getProperty("color.overworld." + role)); }
    static void box(int x, int y, int w, int h, String c) { g.setColor(color(c)); g.fillRect(x,y,w,h); }
    static void text(String s, int x, int y, int size, String c) {
        g.setFont(mono.deriveFont((float)size)); g.setColor(color(c)); g.drawString(s,x,y);
    }
    static void icon(String name, int x, int y, int size) throws Exception {
        BufferedImage b = ImageIO.read(root.resolve("assets/icons/export/overworld-"+name+"-16.png").toFile());
        g.drawImage(b,x,y,size,size,null);
    }
    static void tokens(int x,int y,String... parts) {
        for(int i=0;i<parts.length;i+=2) {
            text(parts[i+1],x,y,16,parts[i]); x += g.getFontMetrics().stringWidth(parts[i+1]);
        }
    }
    static void header(int x,int y,int w,String name,String item) throws Exception {
        box(x,y,w,38,"raised"); icon(item,x+12,y+11,16); text(name,x+40,y+25,16,"text");
        box(x,y,w,2,"green");
    }
    public static void main(String[] args) throws Exception {
        root=Path.of(args.length>0?args[0]:".").toAbsolutePath();
        try(Reader r=Files.newBufferedReader(root.resolve("theme/OverworldWorkbench.theme"))) {theme.load(r);}
        mono=Font.createFont(Font.TRUETYPE_FONT,root.resolve("assets/fonts/Monocraft.ttf").toFile());
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(mono);
        BufferedImage b=new BufferedImage(1440,1000,BufferedImage.TYPE_INT_RGB);g=b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        box(0,0,1440,1000,"canvas"); box(0,0,1440,5,"green");
        icon("creeper",32,28,48);text("OVERWORLD WORKBENCH",104,57,30,"text");
        text("MONOCRAFT / STONE / GRASS / DIAMOND",105,84,14,"muted");
        text("ASSET + TYPOGRAPHY PREVIEW",1020,44,14,"green");
        text("Not a live Ghidra screenshot",1020,68,12,"muted");
        int left=32,top=116;
        box(left,top,664,426,"raised");box(left+1,top+1,662,424,"canvas");header(left,top,664,"Listing","grass");
        text("// entry point / Overworld sample",left+20,top+70,16,"muted");
        text("                             main",left+20,top+100,16,"cyan");
        String[][] rows={
          {"00401000","55      ","PUSH", "RBP"},
          {"00401001","48 89 E5","MOV", "RBP,RSP"},
          {"00401004","48 83 EC","SUB", "RSP,0x20"},
          {"00401008","BF 2A 00","MOV", "EDI,0x2a"},
          {"0040100d","E8 1E 00","CALL","craft_item"},
          {"00401012","85 C0   ","TEST","EAX,EAX"},
          {"00401014","74 09   ","JZ",  "LAB_0040101f"},
          {"00401016","B8 01 00","MOV", "EAX,0x1"},
          {"0040101b","C9      ","LEAVE",""},
          {"0040101c","C3      ","RET", ""}};
        box(left+12,top+210,640,26,"selection");
        for(int i=0;i<rows.length;i++) {
            int y=top+135+i*26;
            text(rows[i][0],left+20,y,16,"muted");text(rows[i][1],left+128,y,16,"muted");
            text(rows[i][2],left+242,y,16,"green");text(rows[i][3],left+320,y,16,i==4||i==6?"cyan":"gold");
        }
        int dx=716;box(dx,top,692,426,"raised");box(dx+1,top+1,690,424,"canvas");header(dx,top,692,"Decompiler","creeper");
        int xx=dx+24,yy=top+70;
        tokens(xx,yy,"purple","int ","cyan","craft_item","text","(","purple","int ","wood","count","text",") {");
        tokens(xx,yy+30,"muted","  // Turn raw materials into meaning.");
        tokens(xx,yy+66,"purple","  int ","text","inventory = ","gold","64","text",";");
        tokens(xx,yy+100,"green","  if ","text","(count > inventory) {");
        box(dx+16,yy+114,660,26,"match");
        tokens(xx,yy+134,"green","    return ","gold","0","text",";");
        tokens(xx,yy+168,"text","  }");
        tokens(xx,yy+202,"cyan","  save_item","text","(count);");
        tokens(xx,yy+236,"green","  return ","text","inventory - count;");
        tokens(xx,yy+270,"text","}");
        text("0 O 1 l I  /  {} []  != == <= >=",xx,top+397,14,"muted");
        box(32,562,1376,96,"raised");text("THE TOOL CHEST",52,591,14,"wood");
        String[] names={"creeper","grass","pickaxe","compass","chest","chest-open","book","search","ore","crafting","graph","save","slot"};
        for(int i=0;i<names.length;i++){icon(names[i],52+i*103,608,32);icon(names[i],91+i*103,619,16);}
        BufferedImage art=ImageIO.read(root.resolve("assets/backgrounds/overworld-dusk.png").toFile());
        // Standalone artwork thumbnail, outside the code sample surfaces.
        g.drawImage(art,32,680,696,956,0,0,art.getWidth(),art.getHeight(),null);
        box(716,680,692,276,"panel");text("THE OVERWORLD PALETTE",740,714,18,"text");
        String[] roles={"green","cyan","gold","red","purple","wood"};
        for(int i=0;i<roles.length;i++) {
            int x=740+(i%3)*216,y=742+(i/3)*88;
            box(x,y,32,32,roles[i]);text(roles[i].toUpperCase(),x+42,y+14,14,"text");
            text(theme.getProperty("color.overworld."+roles[i]),x+42,y+34,12,"muted");
        }
        text("SOLID CODE PANES / ART IN ITS OWN DOCK",740,937,12,"muted");
        text("Ghidra 12.2 IDs | Original pixel icons | Monocraft by Idrees Hassan",32,982,12,"muted");
        g.dispose();Files.createDirectories(root.resolve("previews"));ImageIO.write(b,"png",root.resolve("previews/theme-preview.png").toFile());
        // Check the actual bundled font in Java, without depending on host installation.
        Font f=mono.deriveFont(16f);FontMetrics fm=b.createGraphics().getFontMetrics(f);
        int width=fm.charWidth('0');for(char c:"iW0O1lI{}[]<>;".toCharArray())if(fm.charWidth(c)!=width)throw new AssertionError("Non-monospace glyph: "+c);
        if(f.canDisplayUpTo("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz{}[]()<>+-=*/&|?!_,;:.")!=-1)throw new AssertionError("Missing ASCII glyphs");
        System.out.println("Rendered previews/theme-preview.png; Java verified Monocraft ASCII coverage and equal glyph widths at 16px.");
    }
}
