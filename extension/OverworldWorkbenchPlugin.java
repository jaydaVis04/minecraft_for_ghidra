// Automatically applies the Overworld Workbench theme and companion skins.
import java.io.PrintWriter;
import java.nio.file.Path;
import java.awt.*;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.awt.image.BufferedImage;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.plaf.LayerUI;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import docking.ComponentProvider;
import generic.jar.ResourceFile;
import generic.theme.GTheme;
import generic.theme.ThemeManager;
import ghidra.app.script.GhidraScript;
import ghidra.app.script.GhidraScriptProvider;
import ghidra.app.script.GhidraScriptUtil;
import ghidra.app.script.GhidraState;
import ghidra.app.script.ScriptControls;
import ghidra.framework.main.ApplicationLevelPlugin;
import ghidra.framework.plugintool.Plugin;
import ghidra.framework.plugintool.PluginTool;
import ghidra.framework.plugintool.PluginInfo;
import ghidra.framework.plugintool.util.PluginStatus;
import ghidra.util.Msg;

/** Startup plugin installed per Ghidra user by linux/setup.sh. */
@PluginInfo(
    status = PluginStatus.RELEASED,
    packageName = "OverworldWorkbench",
    category = "Common",
    shortDescription = "Automatically applies the Overworld Workbench theme",
    description = "Selects the Overworld Workbench theme and applies its Minecraft panel skins at startup.")
public class OverworldWorkbenchPlugin extends Plugin implements ApplicationLevelPlugin {
    private static final String THEME_NAME = "Overworld Workbench";
    private static final String SCRIPTS_DIR = "ghidra_scripts";
    private final AtomicBoolean graphPending = new AtomicBoolean();
    private final AtomicBoolean scriptManagerPending = new AtomicBoolean();
    private long graphAttemptedId = Long.MIN_VALUE;
    private long scriptManagerAttemptedId = Long.MIN_VALUE;
    private Timer panelWatcher;
    private ProjectBackground projectBackground;

    public OverworldWorkbenchPlugin(PluginTool tool) {
        super(tool);
    }

    @Override
    protected void init() {
        // Let Ghidra finish restoring providers before applying borders and artwork.
        Timer startup = new Timer(1800, event -> apply());
        startup.setRepeats(false);
        startup.start();
    }

    private void apply() {
        try {
            ThemeManager themes = ThemeManager.getInstance();
            GTheme theme = themes.getTheme(THEME_NAME);
            if (theme != null && !THEME_NAME.equals(themes.getActiveTheme().getName())) {
                themes.setTheme(theme);
            }
        }
        catch (Exception e) {
            Msg.error(this, "Could not select the Overworld Workbench theme", e);
        }

        if (tool instanceof ghidra.framework.main.FrontEndTool) {
            try {
                projectBackground = new ProjectBackground(tool.getToolFrame(),
                    ImageIO.read(extensionRoot().resolve("assets/backgrounds/overworld-dusk.png").toFile()));
                projectBackground.install();
            }
            catch (Exception error) {
                Msg.error(this, "Could not install the Project Window Minecraft background", error);
            }
            return;
        }
        if (tool.getService(ghidra.app.services.CodeViewerService.class) == null) return;
        Thread skins = new Thread(() -> {
            runScript("ToggleMinecraftListingSkin.java", new String[] {"--workspace-ensure"});
            scanSpecialProviders();
        }, "Overworld panel startup");
        skins.setDaemon(true);
        skins.start();
        panelWatcher = new Timer(1200, event -> scanSpecialProviders());
        panelWatcher.start();
    }

    private void scanSpecialProviders() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::scanSpecialProviders);
            return;
        }
        ComponentProvider graph = tool.getComponentProvider("Function Graph");
        if (graph instanceof ghidra.app.plugin.core.functiongraph.FGProvider &&
            graph.getComponent().getClientProperty("overworld.redstone.graph.restore") == null &&
            graph.getInstanceID() != graphAttemptedId && graphPending.compareAndSet(false, true)) {
            graphAttemptedId = graph.getInstanceID();
            runSpecialSkin("ToggleRedstoneGraphSkin.java", graphPending);
        }
        ComponentProvider scripts = tool.getComponentProvider("Script Manager");
        if (scripts != null && scripts.getComponent().getClientProperty("overworld.enchanting.restore") == null &&
            scripts.getInstanceID() != scriptManagerAttemptedId && scriptManagerPending.compareAndSet(false, true)) {
            scriptManagerAttemptedId = scripts.getInstanceID();
            runSpecialSkin("ToggleEnchantingScriptManager.java", scriptManagerPending);
        }
    }

    private void runSpecialSkin(String scriptName, AtomicBoolean pending) {
        Thread worker = new Thread(() -> {
            try { runScript(scriptName, null); }
            finally { pending.set(false); }
        }, "Overworld " + scriptName);
        worker.setDaemon(true);
        worker.start();
    }

    @Override
    protected void dispose() {
        if (panelWatcher != null) panelWatcher.stop();
        if (projectBackground != null) projectBackground.restore();
        super.dispose();
    }

    private Path extensionRoot() throws Exception {
        return Path.of(getClass().getProtectionDomain().getCodeSource()
            .getLocation().toURI()).getParent().getParent();
    }

    /** Paint underneath the actual Project Window, keeping its controls and listeners. */
    static final class ProjectBackground extends LayerUI<JComponent> {
        private final JFrame frame;
        private final JComponent content;
        private final BufferedImage image;
        private final Map<JComponent, Boolean> opacity = new IdentityHashMap<>();
        private final java.util.Set<Container> containers =
            java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        private JLayer<JComponent> layer;
        private final ContainerAdapter additions = new ContainerAdapter() {
            @Override public void componentAdded(ContainerEvent event) {
                makeTransparent(event.getChild());
            }
        };

        ProjectBackground(JFrame frame, BufferedImage image) {
            this(frame, (JComponent) frame.getContentPane(), image);
        }

        ProjectBackground(JFrame frame, JComponent content, BufferedImage image) {
            this.frame = frame;
            this.content = content;
            this.image = java.util.Objects.requireNonNull(image, "Landscape image could not be decoded");
        }

        JLayer<JComponent> install() {
            layer = new JLayer<>(content, this);
            if (frame != null) frame.setContentPane(layer);
            makeTransparent(content);
            layer.revalidate();
            layer.repaint();
            return layer;
        }

        private void makeTransparent(Component component) {
            // Editors, buttons, selections, toolbars, and cell renderers keep their fills.
            if (component instanceof JComponent item &&
                (item instanceof JPanel || item instanceof JScrollPane || item instanceof JViewport ||
                 item instanceof JSplitPane || item instanceof JTabbedPane || item instanceof JTree ||
                 item instanceof JList<?> || item instanceof JTable)) {
                opacity.putIfAbsent(item, item.isOpaque());
                item.setOpaque(false);
            }
            if (component instanceof Container parent && containers.add(parent)) {
                parent.addContainerListener(additions);
                for (Component child : parent.getComponents()) makeTransparent(child);
            }
        }

        @Override public void paint(Graphics graphics, JComponent component) {
            Graphics2D g = (Graphics2D) graphics.create();
            int width = component.getWidth(), height = component.getHeight();
            double scale = Math.max((double) width / image.getWidth(), (double) height / image.getHeight());
            int drawWidth = (int) Math.ceil(image.getWidth() * scale);
            int drawHeight = (int) Math.ceil(image.getHeight() * scale);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(image, (width - drawWidth) / 2, (height - drawHeight) / 2, drawWidth, drawHeight, null);
            g.setColor(new Color(12, 20, 14, 110));
            g.fillRect(0, 0, width, height);
            g.dispose();
            super.paint(graphics, component);
        }

        void restore() {
            for (Container container : containers) container.removeContainerListener(additions);
            containers.clear();
            opacity.forEach((item, original) -> item.setOpaque(original));
            opacity.clear();
            if (frame != null && frame.getContentPane() == layer) {
                layer.setView(null);
                frame.setContentPane(content);
                frame.revalidate();
                frame.repaint();
            }
        }
    }

    private void runScript(String name, String[] args) {
        try {
            Path extensionRoot = extensionRoot();
            ResourceFile scriptFile = new ResourceFile(extensionRoot.resolve(SCRIPTS_DIR)
                .resolve(name).toFile());
            GhidraScriptProvider provider = GhidraScriptUtil.getProvider(scriptFile);
            GhidraScript script = provider.getScriptInstance(scriptFile, new PrintWriter(System.err, true));
            script.setSourceFile(scriptFile);
            if (args != null) script.setScriptArgs(args);
            script.execute(new GhidraState(tool, tool.getProject(), null, null, null, null), ScriptControls.NONE);
        }
        catch (Exception e) {
            Msg.error(this, "Could not run Overworld startup step " + name, e);
        }
    }
}
