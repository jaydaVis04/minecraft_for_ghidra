// Opens a dockable Overworld artwork panel. Does not alter the open program.
// @category Overworld
// @menupath Window.Overworld Workbench

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import docking.ComponentProvider;
import generic.theme.GColor;
import ghidra.app.script.GhidraScript;
import ghidra.framework.plugintool.ComponentProviderAdapter;
import ghidra.framework.plugintool.PluginTool;

public class OpenOverworldWorkbench extends GhidraScript {
    private static final String KEY = "overworld.workbench.provider";

    @Override
    public void run() throws Exception {
        PluginTool tool = state.getTool();
        if (tool == null) {
            printerr("Open this script in Ghidra's graphical CodeBrowser.");
            return;
        }
        Path root = getSourceFile().getFile(false).toPath().getParent().getParent();
        Path artPath = root.resolve("assets/backgrounds/overworld-dusk.png");
        Path fontPath = root.resolve("assets/fonts/Monocraft.ttf");
        if (!Files.isRegularFile(artPath) || !Files.isRegularFile(fontPath)) {
            printerr("Keep ghidra_scripts and assets together in the extracted Overworld Workbench bundle.");
            return;
        }
        BufferedImage art = ImageIO.read(artPath.toFile());
        if (art == null) throw new IllegalArgumentException("Cannot read " + artPath);
        Font font = Font.createFont(Font.TRUETYPE_FONT, fontPath.toFile());
        // This registration is local to Ghidra's current JVM. It is not an OS font install.
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
        SwingUtilities.invokeAndWait(() -> {
            JRootPane pane = SwingUtilities.getRootPane(tool.getToolFrame());
            Object previous = pane.getClientProperty(KEY);
            if (previous instanceof ComponentProvider provider && provider.isInTool()) {
                provider.toFront();
                return;
            }
            Workbench provider = new Workbench(tool, pane, art, font);
            pane.putClientProperty(KEY, provider);
            provider.addToTool();
            provider.setVisible(true);
        });
    }

    private static final class Workbench extends ComponentProviderAdapter {
        private final JPanel panel = new JPanel(new BorderLayout());
        private final JRootPane root;

        Workbench(PluginTool tool, JRootPane root, BufferedImage art, Font font) {
            super(tool, "Overworld Workbench", "OverworldWorkbench");
            this.root = root;
            setTransient();
            setWindowGroup("OverworldWorkbench");
            panel.setPreferredSize(new Dimension(720, 480));
            panel.setBackground(new GColor("color.bg"));
            JPanel picture = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    int w = getWidth(), h = getHeight();
                    if (w == 0 || h == 0) return;
                    double scale = Math.max((double) w / art.getWidth(), (double) h / art.getHeight());
                    int dw = (int) Math.ceil(art.getWidth() * scale);
                    int dh = (int) Math.ceil(art.getHeight() * scale);
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                    g2.drawImage(art, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
                    g2.dispose();
                }
            };
            picture.setFocusable(false);
            picture.getAccessibleContext().setAccessibleName("Block hills and a creeper beside a cave at dusk");
            panel.add(picture, BorderLayout.CENTER);
            JPanel footer = new JPanel(new GridLayout(2, 1, 0, 6));
            footer.setBackground(new GColor("color.bg"));
            footer.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
            JLabel title = new JLabel("OVERWORLD WORKBENCH");
            title.setFont(font.deriveFont(22f));
            title.setForeground(new GColor("color.fg"));
            JLabel subtitle = new JLabel("Minecraft-inspired Ghidra theme");
            subtitle.setFont(font.deriveFont(14f));
            subtitle.setForeground(new GColor("color.fg.messages.hint"));
            footer.add(title); footer.add(subtitle);
            panel.add(footer, BorderLayout.SOUTH);
        }

        @Override public JComponent getComponent() { return panel; }

        @Override public void closeComponent() {
            root.putClientProperty(KEY, null);
            super.closeComponent();
        }
    }
}
