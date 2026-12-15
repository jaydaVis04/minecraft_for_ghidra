// Exercise the real skin painter without requiring a desktop session.
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import generic.theme.GThemeValueMap;

public class ListingSkinCheck {
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    public static void check(Path root, Font font, GThemeValueMap colors) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                JPanel listing = new JPanel(new BorderLayout());
                JPanel content = new JPanel();
                listing.add(content);
                Border original = BorderFactory.createEmptyBorder(1, 2, 3, 4);
                listing.setBorder(original);
                ToggleMinecraftListingSkin.installSkin(listing, root, font, colors);
                Border installed = listing.getBorder();
                Insets insets = listing.getInsets();
                require(insets.top > 1 && insets.left > 2 && insets.bottom > 3 && insets.right > 4,
                        "Skin must reserve space around existing border");
                require(listing.getComponent(0) == content && listing.getComponentCount() == 1,
                        "Skin changed Listing children");
                ToggleMinecraftListingSkin.installSkin(listing, root, font, colors);
                require(installed == listing.getBorder(), "Repeated install stacked borders");

                for (int width : new int[] { 80, 280, 760 }) {
                    for (double scale : new double[] { 1, 1.5, 2 }) {
                        int height = 240;
                        BufferedImage image = new BufferedImage((int)(width * scale), (int)(height * scale), BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = image.createGraphics();
                        g.setColor(Color.MAGENTA); g.fillRect(0, 0, image.getWidth(), image.getHeight());
                        g.scale(scale, scale);
                        installed.paintBorder(listing, g, 0, 0, width, height); g.dispose();
                        for (int y = (int)Math.ceil(insets.top * scale); y < (height - insets.bottom) * scale; y++)
                            for (int x = (int)Math.ceil(insets.left * scale); x < (width - insets.right) * scale; x++)
                                require(image.getRGB(x, y) == Color.MAGENTA.getRGB(), "Skin painted into code area");
                    }
                }
                require(ToggleMinecraftListingSkin.removeSkin(listing), "Skin removal failed");
                require(listing.getBorder() == original, "Original border not restored");
                require(!ToggleMinecraftListingSkin.removeSkin(listing), "Second removal should do nothing");
                ToggleMinecraftListingSkin.installSkin(listing, root, font, colors);
                Border other = BorderFactory.createEmptyBorder(7, 7, 7, 7);
                listing.setBorder(other);
                ToggleMinecraftListingSkin.removeSkin(listing);
                require(listing.getBorder() == other, "Removal overwrote someone else's border");
                listing.setBorder(null);
                ToggleMinecraftListingSkin.installSkin(listing, root, font, colors);
                ToggleMinecraftListingSkin.removeSkin(listing);
                require(listing.getBorder() == null, "Null original border not restored");
                renderPreview(root, font, colors);
            } catch (Exception error) { throw new RuntimeException(error); }
        });
        System.out.println("PASS: Listing skin compiled; actual border painter preserves code pixels at 3 widths and 1x/1.5x/2x; repeat install, restore, foreign-border preservation");
    }

    private static Color color(GThemeValueMap colors, String name) {
        return colors.getResolvedColor("color.overworld." + name);
    }

    private static void renderPreview(Path root, Font font, GThemeValueMap colors) throws Exception {
        JPanel listing = new JPanel(new BorderLayout());
        listing.setBackground(color(colors, "canvas"));
        listing.add(new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setColor(color(colors, "canvas")); g.fillRect(0, 0, getWidth(), getHeight());
                g.setFont(font.deriveFont(16f));
                String[][] rows = {
                    {"", "", "; craft_item(int blocks)", "wood"},
                    {"", "", "craft_item:", "cyan"},
                    {"00401000", "55", "PUSH     RBP", "green"},
                    {"00401001", "48 89 e5", "MOV      RBP,RSP", "green"},
                    {"00401004", "83 ff 03", "CMP      EDI,0x3", "green"},
                    {"00401007", "7c 07", "JL       insufficient_blocks", "green"},
                    {"00401009", "b8 01 00 00 00", "MOV      EAX,0x1", "green"},
                    {"0040100e", "5d", "POP      RBP", "green"},
                    {"0040100f", "c3", "RET", "green"},
                    {"", "", "insufficient_blocks:", "cyan"},
                    {"00401010", "31 c0", "XOR      EAX,EAX", "green"},
                    {"00401012", "5d", "POP      RBP", "green"},
                    {"00401013", "c3", "RET", "green"}
                };
                for (int i = 0; i < rows.length; i++) {
                    int y = 40 + i * 27;
                    if (i == 4) {
                        g.setColor(color(colors, "selection")); g.fillRect(0, y - 20, getWidth(), 27);
                    }
                    g.setColor(color(colors, "muted")); g.drawString(rows[i][0], 24, y);
                    g.drawString(rows[i][1], 200, y);
                    g.setColor(color(colors, rows[i][3])); g.drawString(rows[i][2], 430, y);
                }
                g.dispose();
            }
        });
        ToggleMinecraftListingSkin.installSkin(listing, root, font, colors);
        listing.setSize(1052, 488); listing.doLayout();
        BufferedImage image = new BufferedImage(1100, 586, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(color(colors, "canvas")); g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setFont(font.deriveFont(14f)); g.setColor(color(colors, "text"));
        g.drawString("MINECRAFT LISTING SKIN", 24, 29);
        Graphics2D body = (Graphics2D)g.create(24, 48, 1052, 488);
        listing.printAll(body); body.dispose();
        g.setFont(font.deriveFont(11f)); g.setColor(color(colors, "muted"));
        g.drawString("Actual skin painter with illustrative code. Not a live Ghidra screenshot.", 24, 565);
        g.dispose();
        ImageIO.write(image, "png", root.resolve("previews/listing-skin-preview.png").toFile());
    }
}
