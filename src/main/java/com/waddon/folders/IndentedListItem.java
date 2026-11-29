package com.waddon.folders;

import org.mtr.mod.screen.DashboardListItem;

/**
 * A station, route or depot row that is shown a bit to the right because it is inside an expanded folder.
 * It keeps the same data, so all of MTR's buttons on the row work as usual.
 */
public class IndentedListItem extends DashboardListItem {

	private final String indent;

	public IndentedListItem(DashboardListItem original, int depth) {
		super(original.data);
		indent = "   ".repeat(depth);
	}

	@Override
	public String getName(boolean formatted) {
		return indent + super.getName(formatted);
	}
}
