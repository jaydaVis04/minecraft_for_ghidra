// Add or remove grass-and-stone headers across Ghidra's primary work panels.
// @category Overworld
// @menupath Window.Toggle Minecraft Workspace Skin

import ghidra.app.script.GhidraScript;

public class ToggleMinecraftWorkspaceSkin extends GhidraScript {
    @Override public void run() throws Exception {
        if (state.getTool() == null) {
            printerr("Open a graphical CodeBrowser tool first.");
            return;
        }
        // The Listing script owns the shared frame painter and cross-script restoration state.
        String[] args = getScriptArgs();
        boolean ensure = args != null && args.length > 0 && "--ensure".equals(args[0]);
        runScript("ToggleMinecraftListingSkin.java",
            new String[]{ensure ? "--workspace-ensure" : "--workspace"}, state);
    }
}
