package com.dsh.folderstyle;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class ModuleEntry implements IXposedHookLoadPackage {
    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (!"com.android.launcher".equals(lp.packageName)
                && !"com.oppo.launcher".equals(lp.packageName)) {
            return;
        }
        XposedBridge.log("FolderStyle: loading in " + lp.packageName);
        try {
            FolderHooks.install(lp);
        } catch (Throwable t) {
            XposedBridge.log("FolderStyle: FolderHooks failed: " + t);
        }
        try {
            CardHooks.install(lp);
        } catch (Throwable t) {
            XposedBridge.log("FolderStyle: CardHooks failed: " + t);
        }
        try {
            DockHooks.install(lp);
        } catch (Throwable t) {
            XposedBridge.log("FolderStyle: DockHooks failed: " + t);
        }
    }
}
