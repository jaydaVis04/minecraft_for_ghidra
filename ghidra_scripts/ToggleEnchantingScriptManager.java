// Toggle an enchanting-table frame around Script Manager. Run again to remove.
// @category Overworld
// @menupath Window.Toggle Enchanting Script Manager

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import docking.ComponentProvider;
import generic.theme.GThemeValueMap;
import generic.theme.ThemeManager;
import ghidra.app.script.GhidraScript;

public class ToggleEnchantingScriptManager extends GhidraScript {
    private static final String KEY = "overworld.enchanting.restore";

    @Override public void run() throws Exception {
        if (state.getTool() == null) {
            printerr("Open Script Manager in CodeBrowser first.");
            return;
        }
        Path root = getSourceFile().getFile(false).toPath().getParent().getParent();
        Runnable change = () -> {
            ComponentProvider provider = state.getTool().getComponentProvider("Script Manager");
            if (provider == null) {
                printerr("Open Window > Script Manager first.");
                return;
            }
            JComponent panel = provider.getComponent();
            if (removeSkin(panel)) { println("Enchanting table skin removed."); return; }
            GThemeValueMap colors = ThemeManager.getInstance().getCurrentValues();
            if (colors.getColor("color.overworld.enchanting_obsidian") == null) {
                printerr("Import and select the updated OverworldWorkbench.theme.zip first.");
                return;
            }
            try {
                installSkin(panel, root, colors);
                println("Enchanting table skin enabled. Run this script again to remove it.");
            } catch (Exception error) {
                printerr("Keep assets beside ghidra_scripts: " + error.getMessage());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) change.run();
        else SwingUtilities.invokeAndWait(change);
    }

    public static void installSkin(JComponent panel, Path root, GThemeValueMap colors) throws Exception {
        if (panel.getClientProperty(KEY) != null) return;
        Border original = panel.getBorder();
        Font font = Font.createFont(Font.TRUETYPE_FONT, root.resolve("assets/fonts/Monocraft.ttf").toFile());
        BufferedImage icon = ImageIO.read(root.resolve("assets/icons/export/overworld-enchanting-16.png").toFile());
        if (icon == null) throw new IllegalArgumentException("Unreadable enchanting-table icon");
        Border frame = new CompoundBorder(new EnchantingBorder(font, icon, colors), original);
        panel.putClientProperty(KEY, new Border[] { original, frame });
        panel.setBorder(frame); panel.revalidate(); panel.repaint();
    }

    public static boolean removeSkin(JComponent panel) {
        Object saved = panel.getClientProperty(KEY);
        if (!(saved instanceof Border[] borders)) return false;
        if (panel.getBorder() == borders[1]) panel.setBorder(borders[0]);
        panel.putClientProperty(KEY, null);
        panel.revalidate(); panel.repaint();
        return true;
    }

    private static final class EnchantingBorder extends AbstractBorder {
        final Font font;
        final BufferedImage icon;
        final GThemeValueMap colors;
        EnchantingBorder(Font font, BufferedImage icon, GThemeValueMap colors) {
            this.font = font; this.icon = icon; this.colors = colors;
        }
        Color color(String name) { return colors.getResolvedColor("color.overworld." + name); }
        @Override public Insets getBorderInsets(Component c) { return new Insets(76, 12, 30, 12); }
        @Override public Insets getBorderInsets(Component c, Insets i) { i.set(76, 12, 30, 12); return i; }
        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int w, int h) {
            Graphics2D g = (Graphics2D)graphics.create(x, y, w, h);
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.setColor(color("enchanting_obsidian"));
                g.fillRect(0, 0, w, 76); g.fillRect(0, h - 30, w, 30);
                g.fillRect(0, 0, 12, h); g.fillRect(w - 12, 0, 12, h);
                g.setColor(color("enchanting_edge"));
                for (int row = 16; row < h - 30; row += 24) {
                    g.fillRect(2, row, 7, 14); g.fillRect(w - 9, row + 5, 7, 14);
                }
                g.setColor(color("purple"));
                g.fillRect(12, 3, Math.max(0, w - 24), 2);
                g.setColor(color("cyan"));
                for (int corner : new int[] { 2, w - 10 }) {
                    g.fillRect(corner, 2, 8, 8); g.fillRect(corner, h - 10, 8, 8);
                }
                g.drawImage(icon, 20, 17, 48, 48, null);
                Graphics2D text = (Graphics2D)g.create();
                try {
                    text.clipRect(82, 14, Math.max(0, w - 98), 54);
                    text.setFont(font.deriveFont(w >= 500 ? 20f : 16f));
                    text.setColor(color("text")); text.drawString("ENCHANTING TABLE", 82, 38);
                    text.setFont(font.deriveFont(12f)); text.setColor(color("purple"));
                    text.drawString("SCRIPT MANAGER", 82, 58);
                } finally { text.dispose(); }
                // Original geometric glyphs; ornamental, not controls or encoded commands.
                g.setColor(color("purple"));
                for (int i = 0; i < Math.min(9, Math.max(0, (w - 420) / 22)); i++) glyph(g, 400 + i * 22, 52, i);
                g.clipRect(14, h - 28, Math.max(0, w - 28), 26);
                g.setFont(font.deriveFont(11f)); g.setColor(color("muted"));
                g.drawString("Choose a script, then use Run.", 20, h - 11);
            } finally { g.dispose(); }
        }
        private void glyph(Graphics2D g, int x, int y, int kind) {
            g.fillRect(x, y, 2, 10); g.fillRect(x, y, 8, 2);
            g.fillRect(x + (kind % 2 == 0 ? 6 : 2), y + 4, 2, 6);
            g.fillRect(x + 2, y + (kind % 3 == 0 ? 8 : 4), 8, 2);
        }
    }
}
