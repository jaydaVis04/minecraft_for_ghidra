import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import generic.theme.GThemeValueMap;

public class EnchantingSkinCheck {
    static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    static Color color(GThemeValueMap map, String name) { return map.getResolvedColor("color.overworld." + name); }

    public static void check(Path root, Font font, GThemeValueMap colors) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                JPanel panel = new JPanel(new BorderLayout());
                JButton run = new JButton("Run");
                AtomicInteger clicks = new AtomicInteger(); run.addActionListener(e -> clicks.incrementAndGet());
                panel.add(run);
                Border original = BorderFactory.createEmptyBorder(1, 2, 3, 4); panel.setBorder(original);
                ToggleEnchantingScriptManager.installSkin(panel, root, colors);
                Border installed = panel.getBorder();
                ToggleEnchantingScriptManager.installSkin(panel, root, colors);
                require(panel.getBorder() == installed, "Repeated install stacked frames");
                require(panel.getComponentCount() == 1 && run.getParent() == panel, "Existing control was replaced");
                run.doClick(0); require(clicks.get() == 1, "Existing action no longer works");
                Insets insets = panel.getInsets();
                for (int width : new int[] { 180, 460, 1000 }) {
                    for (double scale : new double[] { 1, 1.5, 2 }) {
                        BufferedImage image = new BufferedImage((int)(width * scale), (int)(320 * scale), BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = image.createGraphics(); g.setColor(Color.MAGENTA);
                        g.fillRect(0, 0, image.getWidth(), image.getHeight()); g.scale(scale, scale);
                        installed.paintBorder(panel, g, 0, 0, width, 320); g.dispose();
                        for (int y = (int)Math.ceil(insets.top * scale); y < (int)((320 - insets.bottom) * scale); y++)
                            for (int x = (int)Math.ceil(insets.left * scale); x < (int)((width - insets.right) * scale); x++)
                                require(image.getRGB(x, y) == Color.MAGENTA.getRGB(), "Frame painted over script controls");
                    }
                }
                ToggleEnchantingScriptManager.removeSkin(panel);
                require(panel.getBorder() == original, "Original border not restored");
                require(!ToggleEnchantingScriptManager.removeSkin(panel), "Second removal was not a no-op");
                ToggleEnchantingScriptManager.installSkin(panel, root, colors);
                Border foreign = BorderFactory.createEmptyBorder(4, 4, 4, 4); panel.setBorder(foreign);
                ToggleEnchantingScriptManager.removeSkin(panel);
                require(panel.getBorder() == foreign, "Foreign border overwritten");
                render(root, font, colors);
            } catch (Exception error) { throw new RuntimeException(error); }
        });
        System.out.println("PASS: enchanting frame toggle/restore, existing control action preserved, no paint over controls at 3 sizes and scales");
    }

    static void render(Path root, Font font, GThemeValueMap colors) throws Exception {
        JPanel manager = new JPanel(new BorderLayout());
        manager.add(new JPanel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D)graphics.create();
                g.setColor(color(colors, "canvas")); g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(color(colors, "panel")); g.fillRect(0, 0, 180, getHeight());
                g.setFont(font.deriveFont(14f)); g.setColor(color(colors, "purple"));
                g.drawString("Categories", 18, 30); g.setColor(color(colors, "text"));
                g.drawString("Overworld", 18, 70); g.drawString("Examples", 18, 100); g.drawString("Analysis", 18, 130);
                g.setColor(color(colors, "raised")); g.fillRect(196, 14, getWidth() - 212, 32);
                g.setColor(color(colors, "muted")); g.drawString("Filter: Overworld", 208, 36);
                g.setFont(font.deriveFont(12f));
                String[] scripts = { "ToggleEnchantingScriptManager.java", "ToggleRedstoneGraphSkin.java", "ToggleMinecraftListingSkin.java", "OpenOverworldWelcome.java", "OpenOverworldWorkbench.java" };
                for (int i = 0; i < scripts.length; i++) {
                    if (i == 0) { g.setColor(color(colors, "selection")); g.fillRect(196, 65 + i * 34, getWidth() - 212, 32); }
                    g.setColor(color(colors, "text")); g.drawString(scripts[i], 208, 86 + i * 34);
                    g.setColor(color(colors, "cyan")); g.drawString("Java", getWidth() - 80, 86 + i * 34);
                }
                g.setColor(color(colors, "raised")); g.fillRect(196, 265, getWidth() - 212, 92);
                g.setColor(color(colors, "purple")); g.drawString("DESCRIPTION", 210, 289);
                g.setColor(color(colors, "muted")); g.drawString("Toggle the enchanting-table frame.", 210, 317);
                g.drawString("Run again to restore Script Manager.", 210, 339); g.dispose();
            }
        });
        ToggleEnchantingScriptManager.installSkin(manager, root, colors);
        manager.setSize(1000, 504); manager.doLayout();
        BufferedImage image = new BufferedImage(1048, 590, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics(); g.setColor(color(colors, "canvas")); g.fillRect(0, 0, 1048, 590);
        g.setFont(font.deriveFont(14f)); g.setColor(color(colors, "text")); g.drawString("ENCHANTING TABLE / SCRIPT MANAGER", 24, 28);
        Graphics2D area = (Graphics2D)g.create(24, 46, 1000, 504); manager.printAll(area); area.dispose();
        g.setFont(font.deriveFont(11f)); g.setColor(color(colors, "muted"));
        g.drawString("Actual frame painter with illustrative contents. Not a live Ghidra screenshot.", 24, 575);
        g.dispose(); ImageIO.write(image, "png", root.resolve("previews/enchanting-script-manager-preview.png").toFile());
    }
}
