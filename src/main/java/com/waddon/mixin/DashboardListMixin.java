package com.waddon.mixin;

import com.waddon.folders.FolderView;
import org.mtr.mapping.mapper.TexturedButtonWidgetExtension;
import org.mtr.mod.screen.DashboardList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Folder rows only need the "edit" and "delete" buttons, so the "find" and "draw area" buttons are hidden on them.
 */
@Mixin(value = DashboardList.class, remap = false)
public abstract class DashboardListMixin {

	@Shadow
	@Final
	private TexturedButtonWidgetExtension buttonFind;
	@Shadow
	@Final
	private TexturedButtonWidgetExtension buttonDrawArea;

	@Inject(method = "mouseMoved", at = @At("RETURN"))
	private void mtrvf$hideButtonsOnFolders(double mouseX, double mouseY, CallbackInfo ci) {
		if (FolderView.isHoveringFolder((DashboardList) (Object) this)) {
			buttonFind.visible = false;
			buttonDrawArea.visible = false;
		}
	}
}
