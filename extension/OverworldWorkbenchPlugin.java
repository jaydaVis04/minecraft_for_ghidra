// Automatically applies the Overworld Workbench theme and companion skins.
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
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

        // The Project Window has no Listing. CodeBrowser tools get the complete panel setup.
        if (tool.getService(ghidra.app.services.CodeViewerService.class) == null) {
            Thread welcome = new Thread(() -> runScript("OpenOverworldWelcome.java", null),
                "Overworld welcome startup");
            welcome.setDaemon(true);
            welcome.start();
            return;
        }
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
        super.dispose();
    }

    private void runScript(String name, String[] args) {
        try {
            Path extensionRoot = Path.of(getClass().getProtectionDomain().getCodeSource()
                .getLocation().toURI()).getParent().getParent();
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
