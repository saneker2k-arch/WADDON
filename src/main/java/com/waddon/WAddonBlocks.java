package com.waddon;

import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import com.waddon.blocks.BlockMultiDirectionNode;
import org.mtr.mapping.holder.Block;
import org.mtr.mapping.holder.Identifier;
import org.mtr.mapping.registry.BlockEntityTypeRegistryObject;
import org.mtr.mapping.registry.BlockRegistryObject;

public final class WAddonBlocks {

	public static final BlockRegistryObject MULTI_DIRECTION_NODE;
	public static final BlockEntityTypeRegistryObject<BlockEntityMultiDirectionNode> BLOCK_ENTITY_MULTI_DIRECTION_NODE;

	static {
		MULTI_DIRECTION_NODE = WAddon.REGISTRY.registerBlockWithBlockItem(new Identifier(WAddon.MOD_ID, "multi_direction_node"), () -> new Block(new BlockMultiDirectionNode()), WAddonTabs.MAIN);
		BLOCK_ENTITY_MULTI_DIRECTION_NODE = WAddon.REGISTRY.registerBlockEntityType(new Identifier(WAddon.MOD_ID, "multi_direction_node"), BlockEntityMultiDirectionNode::new, MULTI_DIRECTION_NODE::get);
	}

	public static void init() {
		WAddon.LOGGER.info("Registering W-ADDON blocks");
	}
}
