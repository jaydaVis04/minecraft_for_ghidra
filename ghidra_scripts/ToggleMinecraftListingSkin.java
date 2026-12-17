// Toggle a Minecraft frame around the primary Listing. Run again to restore it.
// @category Overworld
// @menupath Window.Toggle Minecraft Listing Skin

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import generic.theme.GThemeValueMap;
import generic.theme.ThemeManager;
import ghidra.app.script.GhidraScript;
import ghidra.app.services.CodeViewerService;
import docking.ComponentProvider;

public class ToggleMinecraftListingSkin extends GhidraScript {
    private static final String KEY = "overworld.listing.skin";

    @Override
    public void run() throws Exception {
        if (state.getTool() == null) {
            printerr("Open this script in Ghidra's graphical CodeBrowser.");
            return;
        }
        String[] args = getScriptArgs();
        if (args != null && args.length > 0 && ("--workspace".equals(args[0]) || "--workspace-ensure".equals(args[0]))) {
            toggleWorkspace("--workspace-ensure".equals(args[0]));
            return;
        }
        CodeViewerService viewer = state.getTool().getService(CodeViewerService.class);
        if (viewer == null) {
            printerr("Open the Listing in CodeBrowser first.");
            return;
        }
        Path root = getSourceFile().getFile(false).toPath().getParent().getParent();
        Runnable change = () -> {
            JComponent listing = viewer.getListingPanel();
            if (listing == null) {
                printerr("No primary Listing panel is available.");
                return;
            }
            // Removal works even after changing themes or moving the asset folder.
            if (removeSkin(listing)) {
                println("Minecraft Listing skin removed.");
                return;
            }
            GThemeValueMap colors = ThemeManager.getInstance().getCurrentValues();
            if (colors.getColor("color.overworld.grass") == null) {
                printerr("Import and select Overworld Workbench in Edit > Theme first.");
                return;
            }
            try {
                Font font = Font.createFont(Font.TRUETYPE_FONT, root.resolve("assets/fonts/Monocraft.ttf").toFile());
                installSkin(listing, root, font, colors);
                println("Minecraft Listing skin enabled. Run this script again to remove it.");
            } catch (Exception error) {
                printerr("Cannot load Listing skin. Keep assets with ghidra_scripts: " + error.getMessage());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) change.run();
        else SwingUtilities.invokeAndWait(change);
    }

    /** Public for the headless render/lifecycle check. Call on Swing's event thread. */
    public static void installSkin(JComponent listing, Path root, Font font, GThemeValueMap colors) throws IOException {
        if (listing.getClientProperty(KEY) != null) return;
        Border original = listing.getBorder();
        Border frame = new CompoundBorder(new MinecraftFrame(root, font, colors), original);
        // Use JDK types so another Script Manager class loader can restore the state.
        listing.putClientProperty(KEY, new Border[] { original, frame });
        listing.setBorder(frame);
        listing.revalidate();
        listing.repaint();
    }

    /** Restore only the border we own; keep any border installed later by another component. */
    public static boolean removeSkin(JComponent listing) {
        Object saved = listing.getClientProperty(KEY);
        if (!(saved instanceof Border[] borders)) return false;
        if (listing.getBorder() == borders[1]) listing.setBorder(borders[0]);
        listing.putClientProperty(KEY, null);
        listing.revalidate();
        listing.repaint();
        return true;
    }

    private void toggleWorkspace(boolean forceEnable) throws Exception {
        Path root = getSourceFile().getFile(false).toPath().getParent().getParent();
        var tool = state.getTool();
        java.util.List<ghidra.framework.plugintool.PluginTool> tools =
            new java.util.ArrayList<>(java.util.Arrays.asList(tool.getToolServices().getRunningTools()));
        if (!tools.contains(tool)) tools.add(tool);
        boolean anyEnabled = tools.stream().map(t -> SwingUtilities.getRootPane(t.getToolFrame()))
            .filter(java.util.Objects::nonNull)
            .anyMatch(pane -> Boolean.TRUE.equals(pane.getClientProperty("overworld.workspace.enabled")));
        boolean remove = !forceEnable && anyEnabled;
        Runnable change = () -> {
            GThemeValueMap colors = ThemeManager.getInstance().getCurrentValues();
            if (colors.getColor("color.overworld.grass") == null) {
                printerr("Import and select Overworld Workbench in Edit > Theme first."); return;
            }
            int changed = 0;
            try {
                if (remove) {
                    for (var target : tools) {
                        CodeViewerService code = target.getService(CodeViewerService.class);
                        if (code != null && code.getListingPanel() != null &&
                                Boolean.TRUE.equals(code.getListingPanel().getClientProperty("overworld.workspace.owns.listing"))) {
                            changed += removeSkin(code.getListingPanel()) ? 1 : 0;
                            code.getListingPanel().putClientProperty("overworld.workspace.owns.listing", null);
                        }
                        for (String name : WORKSPACE_PROVIDERS) {
                            ComponentProvider provider = target.getComponentProvider(name);
                            if (provider != null) changed += removeWorkspace(provider.getComponent(), name);
                        }
                        JRootPane pane = SwingUtilities.getRootPane(target.getToolFrame());
                        if (pane != null) pane.putClientProperty("overworld.workspace.enabled", null);
                    }
                    println("Minecraft workspace frames removed from " + changed + " panels.");
                } else {
                    Font font = Font.createFont(Font.TRUETYPE_FONT, root.resolve("assets/fonts/Monocraft.ttf").toFile());
                    for (var target : tools) {
                        CodeViewerService code = target.getService(CodeViewerService.class);
                        if (code != null && code.getListingPanel() != null && code.getListingPanel().getClientProperty(KEY) == null) {
                            installSkin(code.getListingPanel(), root, font, colors);
                            code.getListingPanel().putClientProperty("overworld.workspace.owns.listing", Boolean.TRUE);
                            changed++;
                        }
                        for (String name : WORKSPACE_PROVIDERS) {
                            ComponentProvider provider = target.getComponentProvider(name);
                            if (provider != null) changed += installWorkspace(provider.getComponent(), root, font, colors, name);
                        }
                        JRootPane pane = SwingUtilities.getRootPane(target.getToolFrame());
                        if (pane != null) pane.putClientProperty("overworld.workspace.enabled", Boolean.TRUE);
                    }
                    println("Minecraft workspace frames enabled across " + tools.size() + " open Ghidra tools (" + changed + " panels).");
                }
            } catch (Exception error) {
                printerr("Cannot update workspace frames. Keep assets with ghidra_scripts: " + error.getMessage());
            }
        };
        if (SwingUtilities.isEventDispatchThread()) change.run();
        else SwingUtilities.invokeAndWait(change);
    }

    private static final String[] WORKSPACE_PROVIDERS = {
        "Decompiler", "Byte Viewer", "Console", "Program Trees", "Symbol Tree",
        "Data Type Manager", "Memory Map", "Defined Strings", "Equate Table", "Function Call Trees", "FrontEnd"
    };

    private static int installWorkspace(JComponent panel, Path root, Font font, GThemeValueMap colors, String title) throws IOException {
        if (panel == null || panel.getClientProperty("overworld.workspace." + title) != null) return 0;
        Border original = panel.getBorder();
        Border frame = new CompoundBorder(new MinecraftFrame(root, font, colors, title.toUpperCase()), original);
        panel.putClientProperty("overworld.workspace." + title, new Border[]{original, frame});
        panel.setBorder(frame); panel.revalidate(); panel.repaint(); return 1;
    }

    private static int removeWorkspace(JComponent panel, String title) {
        if (panel == null) return 0;
        Object saved = panel.getClientProperty("overworld.workspace." + title);
        if (!(saved instanceof Border[] borders)) return 0;
        if (panel.getBorder() == borders[1]) panel.setBorder(borders[0]);
        panel.putClientProperty("overworld.workspace." + title, null);
        panel.revalidate(); panel.repaint(); return 1;
    }

    private static final class MinecraftFrame extends AbstractBorder {
        private static final int TOP = 62, SIDE = 8, BOTTOM = 10;
        private final Color canvas, panel, raised, edge, text, muted, grass, wood;
        private final BufferedImage creeper, pickaxe;
        private final Font title, subtitle;

        private final String panelTitle;
        MinecraftFrame(Path root, Font font, GThemeValueMap colors) throws IOException {
            this(root, font, colors, "LISTING");
        }
        MinecraftFrame(Path root, Font font, GThemeValueMap colors, String panelTitle) throws IOException {
            this.panelTitle = panelTitle;
            canvas = color(colors, "canvas"); panel = color(colors, "panel");
            raised = color(colors, "raised"); edge = color(colors, "edge");
            text = color(colors, "text"); muted = color(colors, "muted");
            grass = color(colors, "grass"); wood = color(colors, "wood");
            creeper = load(root, "creeper"); pickaxe = load(root, "pickaxe");
            title = font.deriveFont(18f); subtitle = font.deriveFont(11f);
        }

        private static Color color(GThemeValueMap colors, String name) {
            Color color = colors.getResolvedColor("color.overworld." + name);
            if (color == null) throw new IllegalArgumentException("Missing palette color: " + name);
            return color;
        }

        private static BufferedImage load(Path root, String name) throws IOException {
            Path path = root.resolve("assets/icons/export/overworld-" + name + "-32.png");
            BufferedImage image = ImageIO.read(path.toFile());
            if (image == null) throw new IOException("Unreadable icon: " + path);
            return image;
        }

        @Override public Insets getBorderInsets(Component c) { return new Insets(TOP, SIDE, BOTTOM, SIDE); }
        @Override public Insets getBorderInsets(Component c, Insets insets) {
            insets.set(TOP, SIDE, BOTTOM, SIDE);
            return insets;
        }
        @Override public boolean isBorderOpaque() { return true; }

        @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
            if (width <= 0 || height <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create(x, y, width, height);
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                // Paint only the insets. Code, selections, markers and scrollbars remain native.
                g.setColor(panel);
                g.fillRect(0, 0, width, TOP);
                g.fillRect(0, TOP, SIDE, height - TOP);
                g.fillRect(width - SIDE, TOP, SIDE, height - TOP);
                g.fillRect(0, height - BOTTOM, width, BOTTOM);
                g.setColor(raised);
                for (int row = TOP; row < height - BOTTOM; row += 16) {
                    g.fillRect(2, row, 4, 12);
                    g.fillRect(width - 6, row + 4, 4, 12);
                }
                g.setColor(edge);
                g.drawLine(0, 0, 0, height - 1);
                g.drawLine(1, height - BOTTOM, width - 2, height - BOTTOM);
                g.setColor(canvas);
                g.fillRect(width - 2, 0, 2, height);
                g.fillRect(SIDE, TOP - 2, Math.max(0, width - SIDE * 2), 2);
                g.fillRect(0, height - 2, width, 2);

                // Original grass-over-dirt pixel pattern; no extracted Minecraft textures.
                g.setColor(wood.darker().darker()); g.fillRect(1, 2, width - 3, 10);
                g.setColor(grass.darker()); g.fillRect(1, 2, width - 3, 5);
                for (int block = 1; block < width - 2; block += 16) {
                    g.setColor(grass); g.fillRect(block, 2, Math.min(12, width - 2 - block), 2);
                    g.setColor(grass.darker()); g.fillRect(block + 3, 6, 4, 4);
                    g.setColor(wood.darker()); g.fillRect(block + 10, 9, 3, 2);
                }
                g.drawImage(creeper, 14, 20, null);
                // Clip text independently so it cannot collide with the right-hand emblem.
                Graphics2D labels = (Graphics2D) g.create();
                try {
                    labels.clipRect(56, 14, Math.max(0, width - 112), 44);
                    labels.setFont(title); labels.setColor(text); labels.drawString(panelTitle, 56, 34);
                    if (width >= 330) {
                        labels.setFont(subtitle); labels.setColor(muted);
                        labels.drawString("OVERWORLD WORKBENCH", 56, 51);
                    }
                } finally { labels.dispose(); }
                if (width >= 220) g.drawImage(pickaxe, width - 46, 20, null);
            } finally { g.dispose(); }
        }
    }
}
