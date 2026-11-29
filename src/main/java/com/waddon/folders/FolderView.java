package com.waddon.folders;

import org.mtr.mod.screen.DashboardList;
import org.mtr.mod.screen.DashboardListItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Remembers which rows the dashboard list is currently showing, so that other parts of the mod
 * can tell whether the row under the mouse is a folder.
 */
public final class FolderView {

	private static DashboardList dashboardList;
	private static List<DashboardListItem> shownItems = new ArrayList<>();

	private FolderView() {
	}

	public static void set(DashboardList list, List<DashboardListItem> items) {
		dashboardList = list;
		shownItems = items;
	}

	/**
	 * @return true if the given list is the dashboard list and the mouse is over a folder row in it
	 */
	public static boolean isHoveringFolder(DashboardList list) {
		if (list != dashboardList) {
			return false;
		}
		final int index = list.getHoverItemIndex();
		return index >= 0 && index < shownItems.size() && shownItems.get(index) instanceof FolderListItem;
	}
}
