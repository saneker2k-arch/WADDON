package com.waddon.mixin;

import com.waddon.folders.EditFolderScreen;
import com.waddon.folders.FolderListItem;
import com.waddon.folders.FolderPickerScreen;
import com.waddon.folders.FolderStore;
import com.waddon.folders.FolderView;
import com.waddon.folders.IndentedListItem;
import org.mtr.core.data.AreaBase;
import org.mtr.core.data.Route;
import org.mtr.core.data.TransportMode;
import org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.mtr.mapping.holder.ClickableWidget;
import org.mtr.mapping.holder.MinecraftClient;
import org.mtr.mapping.holder.Screen;
import org.mtr.mapping.mapper.ButtonWidgetExtension;
import org.mtr.mapping.mapper.ScreenExtension;
import org.mtr.mapping.mapper.TextHelper;
import org.mtr.mod.client.IDrawing;
import org.mtr.mod.client.MinecraftClientData;
import org.mtr.mod.data.IGui;
import org.mtr.mod.screen.DashboardList;
import org.mtr.mod.screen.DashboardListItem;
import org.mtr.mod.screen.DashboardScreen;
import org.mtr.mod.screen.DeleteConfirmationScreen;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Adds user-made folders to the lists of stations, routes and depots in MTR's dashboard.
 * <ul>
 * <li>Folders are expandable: click a folder row (or its arrow) to open or close it. Folders can be inside folders.</li>
 * <li>The folder that was opened last is the active one: the "Folder" button creates new folders in it,
 * and stations, routes and depots you add are put straight into it. Closing it makes its parent folder (or the top level) active.</li>
 * <li>Folder rows only have the edit and delete buttons</li>
 * <li>Right-click a station, route, depot or folder: move it into another folder</li>
 * </ul>
 */
@Mixin(value = DashboardScreen.class, remap = false)
public abstract class DashboardScreenMixin extends ScreenExtension {

	@Shadow
	@Final
	private DashboardList dashboardList;
	@Shadow
	@Final
	private TransportMode transportMode;
	@Shadow
	@Final
	private ButtonWidgetExtension buttonTabStations;
	@Shadow
	@Final
	private ButtonWidgetExtension buttonTabRoutes;
	@Shadow
	@Final
	private ButtonWidgetExtension buttonAddStation;
	@Shadow
	@Final
	private ButtonWidgetExtension buttonAddRoute;
	@Shadow
	@Final
	private ButtonWidgetExtension buttonAddDepot;
	@Shadow
	private AreaBase<?, ?> editingArea;
	@Shadow
	private Route editingRoute;

	@Unique
	private ButtonWidgetExtension mtrvf$buttonNewFolder;
	@Unique
	private List<DashboardListItem> mtrvf$shownItems = new ArrayList<>();

	protected DashboardScreenMixin() {
		super();
	}

	@Inject(method = "init2", at = @At("RETURN"))
	private void mtrvf$init(CallbackInfo ci) {
		final int bottomRowY = height - IGui.SQUARE_SIZE;
		final int folderButtonWidth = IGui.PANEL_WIDTH / 3;
		mtrvf$buttonNewFolder = new ButtonWidgetExtension(0, 0, 0, IGui.SQUARE_SIZE, TextHelper.translatable("gui.w_addon.new_folder"), button -> mtrvf$newFolder());
		IDrawing.setPositionAndWidth(mtrvf$buttonNewFolder, IGui.PANEL_WIDTH - folderButtonWidth, bottomRowY, folderButtonWidth);
		// Make room for the new button by making MTR's add buttons a bit narrower
		IDrawing.setPositionAndWidth(buttonAddStation, 0, bottomRowY, IGui.PANEL_WIDTH - folderButtonWidth);
		IDrawing.setPositionAndWidth(buttonAddRoute, 0, bottomRowY, IGui.PANEL_WIDTH - folderButtonWidth);
		IDrawing.setPositionAndWidth(buttonAddDepot, 0, bottomRowY, IGui.PANEL_WIDTH - folderButtonWidth);
		addChild(new ClickableWidget(mtrvf$buttonNewFolder));
	}

	@Inject(method = "tick2", at = @At("RETURN"))
	private void mtrvf$tick(CallbackInfo ci) {
		final boolean listMode = mtrvf$isListMode();
		if (mtrvf$buttonNewFolder != null) {
			mtrvf$buttonNewFolder.visible = listMode;
		}
		if (!listMode) {
			return;
		}

		try {
			final String tab = mtrvf$tabKey();
			final boolean isStations = !buttonTabStations.active;
			final boolean isRoutes = !buttonTabRoutes.active;

			// The same data MTR has just put into the list
			final ObjectArrayList<DashboardListItem> source = new ObjectArrayList<>();
			if (isStations) {
				source.addAll(MinecraftClientData.convertDataSet(MinecraftClientData.getDashboardInstance().stations));
			} else if (isRoutes) {
				source.addAll(MinecraftClientData.getFilteredDataSet(transportMode, MinecraftClientData.getDashboardInstance().routes));
			} else {
				source.addAll(MinecraftClientData.getFilteredDataSet(transportMode, MinecraftClientData.getDashboardInstance().depots));
			}
			final List<DashboardListItem> sortedSource = source.stream().sorted().collect(Collectors.toList());

			final ObjectArrayList<DashboardListItem> view = new ObjectArrayList<>();
			if (MinecraftClientData.DASHBOARD_SEARCH.isEmpty()) {
				// Sort the items into their folders
				final List<DashboardListItem> topLevelItems = new ArrayList<>();
				final Map<Long, List<DashboardListItem>> itemsByFolder = new HashMap<>();
				for (final DashboardListItem item : sortedSource) {
					final long folderId = FolderStore.getItemFolder(tab, item.id);
					if (folderId == 0) {
						topLevelItems.add(item);
					} else {
						itemsByFolder.computeIfAbsent(folderId, key -> new ArrayList<>()).add(item);
					}
				}
				mtrvf$addRows(tab, 0, 0, FolderStore.getCurrentFolder(tab), itemsByFolder, view);
				view.addAll(topLevelItems);
			} else {
				// While searching, show everything regardless of folders
				view.addAll(sortedSource);
			}

			mtrvf$shownItems = view;
			FolderView.set(dashboardList, view);
			dashboardList.setData(view, !isRoutes, true, true, false, false, true);
		} catch (Exception e) {
			LoggerFactory.getLogger("W-ADDON").error("Could not show the folders", e);
		}
	}

	@Override
	public boolean mouseClicked2(double mouseX, double mouseY, int button) {
		if (super.mouseClicked2(mouseX, mouseY, button)) {
			return true;
		}
		if (mtrvf$isListMode() && mouseX >= dashboardList.x && mouseX < dashboardList.x + dashboardList.width && mouseY >= dashboardList.y + IGui.SQUARE_SIZE + IGui.TEXT_FIELD_PADDING && mouseY < dashboardList.y + dashboardList.height) {
			final int index = dashboardList.getHoverItemIndex();
			if (index >= 0 && index < mtrvf$shownItems.size()) {
				final DashboardListItem item = mtrvf$shownItems.get(index);
				final String tab = mtrvf$tabKey();
				if (item instanceof FolderListItem) {
					final FolderListItem folderItem = (FolderListItem) item;
					if (button == 0) {
						mtrvf$toggleFolder(tab, folderItem.id);
						return true;
					} else if (button == 1) {
						MinecraftClient.getInstance().openScreen(new Screen(new FolderPickerScreen(tab, FolderStore.getFolder(tab, folderItem.id) == null ? "" : FolderStore.getFolder(tab, folderItem.id).name, folderItem.id, target -> FolderStore.moveFolder(tab, folderItem.id, target), this)));
						return true;
					}
				} else if (button == 1) {
					MinecraftClient.getInstance().openScreen(new Screen(new FolderPickerScreen(tab, item.getName(false).trim(), 0, target -> FolderStore.moveItem(tab, item.id, target), this)));
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * New stations, routes and depots go straight into the active folder.
	 */
	@Inject(method = "startEditingArea", at = @At("HEAD"))
	private void mtrvf$onStartEditingArea(AreaBase<?, ?> area, boolean isNew, CallbackInfo ci) {
		if (isNew && area != null) {
			mtrvf$putIntoActiveFolder(area.getId());
		}
	}

	@Inject(method = "startEditingRoute", at = @At("HEAD"))
	private void mtrvf$onStartEditingRoute(Route route, boolean isNew, CallbackInfo ci) {
		if (isNew && route != null) {
			mtrvf$putIntoActiveFolder(route.getId());
		}
	}

	@Inject(method = "onFind", at = @At("HEAD"), cancellable = true)
	private void mtrvf$onFind(DashboardListItem item, int index, CallbackInfo ci) {
		if (item instanceof FolderListItem) {
			ci.cancel();
		}
	}

	@Inject(method = "onDrawArea", at = @At("HEAD"), cancellable = true)
	private void mtrvf$onDrawArea(DashboardListItem item, int index, CallbackInfo ci) {
		if (item instanceof FolderListItem) {
			ci.cancel();
		}
	}

	@Inject(method = "onEdit", at = @At("HEAD"), cancellable = true)
	private void mtrvf$onEdit(DashboardListItem item, int index, CallbackInfo ci) {
		if (item instanceof FolderListItem) {
			ci.cancel();
			MinecraftClient.getInstance().openScreen(new Screen(new EditFolderScreen(mtrvf$tabKey(), 0, item.id, this)));
		}
	}

	@Inject(method = "onDelete", at = @At("HEAD"), cancellable = true)
	private void mtrvf$onDelete(DashboardListItem item, int index, CallbackInfo ci) {
		if (item instanceof FolderListItem) {
			ci.cancel();
			final String tab = mtrvf$tabKey();
			final FolderStore.Folder folder = FolderStore.getFolder(tab, item.id);
			MinecraftClient.getInstance().openScreen(new Screen(new DeleteConfirmationScreen(() -> FolderStore.deleteFolder(tab, item.id), folder == null ? "" : folder.name, this)));
		}
	}

	@Unique
	private void mtrvf$newFolder() {
		final String tab = mtrvf$tabKey();
		MinecraftClient.getInstance().openScreen(new Screen(new EditFolderScreen(tab, FolderStore.getCurrentFolder(tab), 0, this)));
	}

	@Unique
	private void mtrvf$putIntoActiveFolder(long itemId) {
		final String tab = mtrvf$tabKey();
		FolderStore.moveItem(tab, itemId, FolderStore.getCurrentFolder(tab));
	}

	/**
	 * Opens or closes a folder. The folder that was opened last becomes the active one.
	 * When a folder is closed, its parent folder (or the top level) becomes active if the active folder was inside it.
	 */
	@Unique
	private static void mtrvf$toggleFolder(String tab, long folderId) {
		if (FolderStore.isExpanded(tab, folderId)) {
			FolderStore.setExpanded(tab, folderId, false);
			if (FolderStore.isSelfOrDescendant(tab, FolderStore.getCurrentFolder(tab), folderId)) {
				FolderStore.setCurrentFolder(tab, FolderStore.getParent(tab, folderId));
			}
		} else {
			FolderStore.setExpanded(tab, folderId, true);
			FolderStore.setCurrentFolder(tab, folderId);
		}
	}

	/**
	 * Adds the subfolders of a folder (and, for opened ones, everything inside them) to the list, one below the other.
	 */
	@Unique
	private static void mtrvf$addRows(String tab, long parentId, int depth, long activeFolderId, Map<Long, List<DashboardListItem>> itemsByFolder, List<DashboardListItem> rows) {
		for (final FolderStore.Folder folder : FolderStore.getSubfolders(tab, parentId)) {
			final boolean expanded = FolderStore.isExpanded(tab, folder.id);
			final String name = "   ".repeat(depth) + (expanded ? "\u25BC " : "\u25B6 ") + folder.name + (folder.id == activeFolderId ? "  \u25C0" : "");
			rows.add(new FolderListItem(folder.id, name, folder.color, false));
			if (expanded) {
				mtrvf$addRows(tab, folder.id, depth + 1, activeFolderId, itemsByFolder, rows);
				for (final DashboardListItem item : itemsByFolder.getOrDefault(folder.id, new ArrayList<>())) {
					rows.add(new IndentedListItem(item, depth + 1));
				}
			}
		}
	}

	@Unique
	private boolean mtrvf$isListMode() {
		return editingArea == null && editingRoute == null;
	}

	/**
	 * Folders are kept separately for stations, and for routes and depots of each transport mode.
	 */
	@Unique
	private String mtrvf$tabKey() {
		if (!buttonTabStations.active) {
			return "stations";
		}
		return (!buttonTabRoutes.active ? "routes" : "depots") + ":" + transportMode.name();
	}
}
