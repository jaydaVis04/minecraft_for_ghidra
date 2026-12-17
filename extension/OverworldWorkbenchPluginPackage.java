import ghidra.framework.plugintool.util.PluginPackage;
import resources.ResourceManager;

/** Registers the package used in saved Project Window and CodeBrowser configurations. */
public class OverworldWorkbenchPluginPackage extends PluginPackage {
    public OverworldWorkbenchPluginPackage() {
        super("OverworldWorkbench", ResourceManager.loadImage("images/greenDragon24.png"),
            "Minecraft scenery and workspace skins");
    }
}
