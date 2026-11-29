package com.waddon.mixin;

import com.waddon.blockEntities.BlockEntityMultiDirectionNode;
import com.waddon.blocks.BlockMultiDirectionNode;
import com.waddon.mtr.AngleExtra;
import com.waddon.util.NodeConnector;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import org.mtr.core.data.Position;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.TwoPositionsBase;
import org.mtr.mapping.holder.CompoundTag;
import org.mtr.mapping.holder.ItemUsageContext;
import org.mtr.mapping.holder.ServerPlayerEntity;
import org.mtr.mod.Init;
import org.mtr.mod.block.BlockNode;
import org.mtr.mod.data.RailType;
import org.mtr.mod.item.ItemNodeModifierSelectableBlockBase;
import org.mtr.mod.item.ItemRailModifier;
import org.mtr.mod.item.ItemSignalModifier;
import org.mtr.mod.packet.PacketDeleteData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

/**
 * 让 MTR 轨道连接器（Rail Connector）识别并自动连接"万向节点"。
 * <p>
 * 覆盖点：
 * <ul>
 *   <li>{@code clickCondition} — 允许以万向节点作为连接起点/终点</li>
 *   <li>{@code onStartClick} — 万向节点作为起点时记录 transportMode（避免 BlockNode cast）</li>
 *   <li>{@code onEndClick} — 涉及时万向节点时按手持物品分发：</li>
 *   <li>　　轨道连接器（含限速/单向/站台/侧线/折返）→ 按连接器类型建轨</li>
 *   <li>　　轨道删除器 → 删除两端轨道</li>
 *   <li>　　信号连接器 / 桥梁隧道创建器 → 反射调用原版 {@code onConnect} 复用原版逻辑</li>
 * </ul>
 */
@Mixin(value = org.mtr.mod.item.ItemNodeModifierBase.class, remap = false)
public abstract class ItemNodeModifierBaseMixin {

    /** 是否为连接器（false 时原版走删除轨道逻辑，如 RAIL_REMOVER）。
     * 注意：不能声明为 final，也不能带初始值——final+初始值会被 javac 常量折叠导致恒为 false，
     * final 无初始值则 javac 报"未在构造器中初始化"。非 final 无初始值即可正确 shadow。 */
    @Shadow(remap = false)
    protected boolean isConnector;

    /** 原版 {@code onConnect(World, ItemStack, TransportMode, BlockState, BlockState, BlockPos, BlockPos, Angle, Angle, ServerPlayerEntity)}。 */
    private static final Method ON_CONNECT_METHOD = findOnConnectMethod();

    /**
     * 允许连接器以万向节点作为起点/终点。
     */
    @Inject(method = "clickCondition", at = @At("HEAD"), remap = false, cancellable = true)
    private void fangsu$clickCondition(ItemUsageContext context, CallbackInfoReturnable<Boolean> cir) {
        final World level = context.getWorld().data;
        if (level != null && isMultiDirectionNode(level, context.getBlockPos().data)) {
            cir.setReturnValue(true);
        }
    }

    /**
     * 万向节点作为起点时记录 transportMode（避开 BlockNode cast）。
     */
    @Inject(method = "onStartClick", at = @At("HEAD"), remap = false, cancellable = true)
    private void fangsu$onStartClick(ItemUsageContext context, CompoundTag compoundTag, CallbackInfo ci) {
        final World level = context.getWorld().data;
        if (level != null && isMultiDirectionNode(level, context.getBlockPos().data)) {
            compoundTag.putString("transport_mode", TransportMode.TRAIN.toString());
            ci.cancel();
        }
    }

    /**
     * 涉及万向节点时接管 onEndClick，按手持物品分发。
     */
    @Inject(method = "onEndClick", at = @At("HEAD"), remap = false, cancellable = true)
    private void fangsu$onEndClick(ItemUsageContext context, org.mtr.mapping.holder.BlockPos posEnd, CompoundTag compoundTag, CallbackInfo ci) {
        final World level = context.getWorld().data;
        if (level == null || level.isClient) return;
        // 原版要求服务端玩家参与连接
        final org.mtr.mapping.holder.PlayerEntity player = context.getPlayer();
        if (!ServerPlayerEntity.isInstance(player)) return;
        final ServerPlayerEntity serverPlayerEntity = ServerPlayerEntity.cast(player);

        final BlockPos posStart = context.getBlockPos().data;
        final BlockPos endPos = posEnd.data;
        if (posStart.equals(endPos)) return;

        final boolean startIsNode = isMultiDirectionNode(level, posStart);
        final boolean endIsNode = isMultiDirectionNode(level, endPos);
        if (!startIsNode && !endIsNode) {
            return; // 原版逻辑
        }

        final net.minecraft.item.Item item = context.getStack().data.getItem();
        final org.mtr.mapping.holder.ServerWorld serverWorld = new org.mtr.mapping.holder.ServerWorld((net.minecraft.server.world.ServerWorld) level);

        // ---- 轨道连接器 / 删除器 ----
        if (item instanceof ItemRailModifier) {
            if (this.isConnector) {
                handleRailConnect(level, serverWorld, posStart, endPos, item, (net.minecraft.server.network.ServerPlayerEntity) player.data);
            } else {
                // 轨道删除器：删除两端间轨道（connected 重置由 BlockNodeMixin.resetRailNode 处理）
                final Position p1 = Init.blockPosToPosition(new org.mtr.mapping.holder.BlockPos(posStart));
                final Position p2 = Init.blockPosToPosition(new org.mtr.mapping.holder.BlockPos(endPos));
                PacketDeleteData.sendDirectlyToServerRailId(serverWorld, TwoPositionsBase.getHexId(p1, p2));
                com.waddon.WAddon.LOGGER.info("[NodeConnector] rail removed {}->{}", posStart, endPos);
            }
            ci.cancel();
            return;
        }

        // ---- 信号连接器 / 桥梁隧道创建器：复用原版 onConnect（信号修改 / getRail + RailActionModule）----
        // 不改变节点的连接/绑定状态（信号、桥梁只作用于既有轨道）
        if (item instanceof ItemSignalModifier || item instanceof ItemNodeModifierSelectableBlockBase) {
            invokeOriginalOnConnect(item, context, serverPlayerEntity, level.getBlockState(posStart), level.getBlockState(endPos), posStart, endPos);
            ci.cancel();
        }
    }

    /**
     * 轨道连接器建轨：计算并绑定角度后，按连接器类型（限速/单向/站台/侧线/折返）建轨。
     * <p>
     * 端点角度语义：万向节点已绑定、或普通节点（blockstate 角度即其绑定方向，与原版节点一致）
     * 都视为"固定"；未绑定的万向节点端按最大半径圆弧切向自适应。固定角度组合在 RailMath
     * 几何不成立（退化）时，按优先级降级：普通节点端 → 最大半径圆弧切向 → 直线，
     * 保证绝大多数场景能建出轨道而不是静默失败。
     * <p>
     * <b>直线连接模式</b>（两端方向均未绑定）还附带自动纵坡：把两端俯仰角写成
     * {@code atan(高差 / 水平距离)}，使几何内核的竖向剖面从 MTR 原生的 S 形二次曲线
     * 变成恒定坡率的直线坡（两端切线都等于弦向坡率时三次 Hermite 退化为直线）。
     */
    private void handleRailConnect(World level, org.mtr.mapping.holder.ServerWorld serverWorld, BlockPos posStart, BlockPos endPos, net.minecraft.item.Item item, net.minecraft.server.network.ServerPlayerEntity serverPlayer) {
        final boolean startIsNode = isMultiDirectionNode(level, posStart);
        final boolean endIsNode = isMultiDirectionNode(level, endPos);
        final boolean startBonded = isBonded(level, posStart);
        final boolean endBonded = isBonded(level, endPos);
        final double startAngle = nodeAngle(level, posStart);
        final double endAngle = nodeAngle(level, endPos);
        com.waddon.WAddon.LOGGER.info("[NodeConnector] angles start={} (bonded={}) end={} (bonded={})", startAngle, startBonded, endAngle, endBonded);

        final boolean startFixed = startBonded;
        final boolean endFixed = endBonded;

        // 节点平移（P2）：锚点 = 方块坐标 + 节点偏移。角度必须按锚点算，
        // 否则偏移 0.25 格时算出的"直线方向"与实际画出来的轨道对不上（整数方块坐标丢掉了亚格偏移）。
        final double[] startOffset = NodeConnector.readNodeOffset(level, posStart);
        final double[] endOffset = NodeConnector.readNodeOffset(level, endPos);

        // 按优先级尝试的候选角度组合（退化时依次降级）
        final java.util.List<double[]> candidates = new java.util.ArrayList<>();
        final double straight = NodeConnector.straightAngle(posStart, startOffset, endPos, endOffset);
        if (!startFixed && !endFixed) {
            // 两端均未绑定 → 直线
            candidates.add(new double[]{straight, straight});
        } else if (!startFixed) {
            // 起点未绑定，终点固定 → 起点取最大半径圆弧切向（平滑衔接），失败退化为直线
            candidates.add(new double[]{NodeConnector.maxRadiusTangentAngle(endPos, endOffset, endAngle, posStart, startOffset), endAngle});
            candidates.add(new double[]{straight, straight});
        } else if (!endFixed) {
            // 终点未绑定，起点固定 → 终点取最大半径圆弧切向（平滑衔接），失败退化为直线
            candidates.add(new double[]{startAngle, NodeConnector.maxRadiusTangentAngle(posStart, startOffset, startAngle, endPos, endOffset)});
            candidates.add(new double[]{straight, straight});
        } else {
            // 两端均已绑定 → 使用既有角度。几何不成立且有一端是普通节点（无绑定意图）时，
            // 降级为该端取最大半径圆弧切向，再退化为直线；两端均为万向节点时不降级
            // （绑定角度是用户明确意图，冲突时提示"无效方向"而非静默改变语义）。
            candidates.add(new double[]{startAngle, endAngle});
            if (!startIsNode) {
                candidates.add(new double[]{NodeConnector.maxRadiusTangentAngle(endPos, endOffset, endAngle, posStart, startOffset), endAngle});
            } else if (!endIsNode) {
                candidates.add(new double[]{startAngle, NodeConnector.maxRadiusTangentAngle(posStart, startOffset, startAngle, endPos, endOffset)});
            }
            if (!startIsNode || !endIsNode) {
                candidates.add(new double[]{straight, straight});
            }
        }
        // 直线连接模式 = 两端方向均未绑定（两端都必须是万向节点：普通节点的 isBonded 恒为 true）。
        // 该模式下的竖向剖面由两端俯仰角决定：MTR 原生是 S 形二次曲线，
        // 把两端俯仰角设成同一条弦的坡角后，几何内核的三次 Hermite 退化为直线坡。
        final boolean straightMode = !startFixed && !endFixed;
        final double straightPitch = straightMode
                ? NodeConnector.straightPitchDegrees(level, posStart, endPos)
                : 0.0D;
        com.waddon.WAddon.LOGGER.info("[NodeConnector] final angles start={} end={} straightPitch={}", candidates.get(0)[0], candidates.get(0)[1], straightPitch);

        // 直线模式必须在建轨<b>之前</b>把方向与俯仰落库：createAndSendRail 读节点里的方向
        // 做俯仰投影、读俯仰写进姿态；晚一步写入，新轨道拿到的仍是旧方向 / 旧俯仰，
        // 纵坡就不是直线坡，要等下一次节点重建才纠正。
        // 建轨失败时按下面的快照回滚，保持「失败不改变节点绑定状态」的既有不变式。
        final double startPitchBefore = straightMode ? NodeConnector.getNodePitchDegrees(level, posStart) : 0.0D;
        final double endPitchBefore = straightMode ? NodeConnector.getNodePitchDegrees(level, endPos) : 0.0D;
        if (straightMode) {
            bindNode(level, posStart, straight);
            bindNode(level, endPos, straight);
            NodeConnector.setNodePitchDegrees(level, posStart, straightPitch);
            NodeConnector.setNodePitchDegrees(level, endPos, straightPitch);
        }

        final ItemRailModifierAccessorMixin accessor = (ItemRailModifierAccessorMixin) item;
        final RailType railType = accessor.getRailType();
        final boolean isOneWay = accessor.isOneWay();

        for (final double[] cand : candidates) {
            if (NodeConnector.createAndSendRail(serverWorld, posStart, cand[0], endPos, cand[1], railType, isOneWay, serverPlayer.getUuid())) {
                // 非直线模式仍是「建轨成功后才绑定」；直线模式已在建轨前绑定（见上）
                if (!straightMode) {
                    if (startIsNode && !startBonded) bindNode(level, posStart, cand[0]);
                    if (endIsNode && !endBonded) bindNode(level, endPos, cand[1]);
                }
                markConnected(level, posStart);
                markConnected(level, endPos);
                return;
            }
        }

        // 全部候选角度都建不出轨道：回滚直线模式在建轨前写入的方向 / 俯仰
        if (straightMode) {
            NodeConnector.setNodePitchDegrees(level, posStart, startPitchBefore);
            NodeConnector.setNodePitchDegrees(level, endPos, endPitchBefore);
            unbindNode(level, posStart, startAngle);
            unbindNode(level, endPos, endAngle);
        }

        // 全部角度组合均不成立（如两端万向节点绑定方向与连线冲突）：与原版一致提示"无效方向"
        final net.minecraft.text.Text invalidMsg =
                org.mtr.mod.generated.lang.TranslationProvider.GUI_MTR_INVALID_ORIENTATION.getMutableText().data;
        //#if MC_VERSION >= 11900
        serverPlayer.sendMessage(invalidMsg);
        //#else
        //$$ serverPlayer.displayClientMessage(invalidMsg, false);
        //#endif
        com.waddon.WAddon.LOGGER.info("[NodeConnector] rail creation failed (invalid orientation) {}->{}", posStart, endPos);
    }

    /**
     * 反射调用原版 {@code onConnect}，使信号连接器 / 桥梁隧道创建器按原版流程工作。
     * 角度用精确值（AngleExtra），不影响原版逻辑（信号/桥梁仅消费两端位置）。
     */
    private static void invokeOriginalOnConnect(
            net.minecraft.item.Item item,
            ItemUsageContext context,
            ServerPlayerEntity player,
            net.minecraft.block.BlockState stateStart,
            net.minecraft.block.BlockState stateEnd,
            BlockPos posStart, BlockPos posEnd
    ) {
        if (ON_CONNECT_METHOD == null) return;
        try {
            final double startAngle = NodeConnector.getDirectionDegrees(context.getWorld().data, posStart);
            final double endAngle = NodeConnector.getDirectionDegrees(context.getWorld().data, posEnd);
            ON_CONNECT_METHOD.setAccessible(true);
            ON_CONNECT_METHOD.invoke(item,
                    context.getWorld(),
                    context.getStack(),
                    TransportMode.TRAIN,
                    new org.mtr.mapping.holder.BlockState(stateStart),
                    new org.mtr.mapping.holder.BlockState(stateEnd),
                    new org.mtr.mapping.holder.BlockPos(posStart),
                    new org.mtr.mapping.holder.BlockPos(posEnd),
                    AngleExtra.fromDegrees(startAngle),
                    AngleExtra.fromDegrees(endAngle),
                    player
            );
            com.waddon.WAddon.LOGGER.info("[NodeConnector] onConnect invoked for {} {}->{}", item, posStart, posEnd);
        } catch (ReflectiveOperationException e) {
            com.waddon.WAddon.LOGGER.error("[NodeConnector] failed to invoke onConnect for {} {}->{}", item, posStart, posEnd, e);
        }
    }

    private static Method findOnConnectMethod() {
        try {
            return org.mtr.mod.item.ItemNodeModifierBase.class.getDeclaredMethod(
                    "onConnect",
                    org.mtr.mapping.holder.World.class,
                    org.mtr.mapping.holder.ItemStack.class,
                    TransportMode.class,
                    org.mtr.mapping.holder.BlockState.class,
                    org.mtr.mapping.holder.BlockState.class,
                    org.mtr.mapping.holder.BlockPos.class,
                    org.mtr.mapping.holder.BlockPos.class,
                    org.mtr.core.tool.Angle.class,
                    org.mtr.core.tool.Angle.class,
                    ServerPlayerEntity.class
            );
        } catch (NoSuchMethodException e) {
            com.waddon.WAddon.LOGGER.error("[NodeConnector] onConnect method not found", e);
            return null;
        }
    }

    private static boolean isMultiDirectionNode(World level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof BlockMultiDirectionNode;
    }

    private static boolean isBonded(World level, BlockPos pos) {
        final BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof BlockEntityMultiDirectionNode node) {
            return node.isDirectionBonded();
        }
        // 普通节点恒 true：blockstate 角度即其绑定方向（与原版节点语义一致），
        // 连接时视为已绑定、保留角度；几何不成立时由 handleRailConnect 降级（普通端→切向→直线）
        return true;
    }

    private static double nodeAngle(World level, BlockPos pos) {
        final BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof BlockEntityMultiDirectionNode node) {
            return node.getDirectionDegrees();
        }
        return BlockNode.getAngle(new org.mtr.mapping.holder.BlockState(level.getBlockState(pos)));
    }

    private static void bindNode(World level, BlockPos pos, double angle) {
        final BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof BlockEntityMultiDirectionNode node) {
            node.setDirectionBonded(angle);
        }
    }

    /**
     * 把万向节点还原成「未绑定方向」状态（直线模式建轨失败时的回滚）：
     * 保留原有方向值、只把绑定标志清回 false。
     */
    private static void unbindNode(World level, BlockPos pos, double direction) {
        final BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof BlockEntityMultiDirectionNode node) {
            node.setDirectionUnbound(direction);
            node.setRotationBonded(false);
        }
    }

    /**
     * 标记节点已连接。
     * 万向节点写 BE NBT，普通 MTR 节点写 blockstate IS_CONNECTED=true。
     */
    private static void markConnected(World level, BlockPos pos) {
        final BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof BlockEntityMultiDirectionNode node) {
            node.setConnected(true);
        } else {
            // 普通 MTR 节点：设置 blockstate IS_CONNECTED=true
            final net.minecraft.block.BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BlockNode) {
                level.setBlockState(pos, state.with(BlockNode.IS_CONNECTED.data, true), Block.NOTIFY_ALL);
            }
        }
    }
}
