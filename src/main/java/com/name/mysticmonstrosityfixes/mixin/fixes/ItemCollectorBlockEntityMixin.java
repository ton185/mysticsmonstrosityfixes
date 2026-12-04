package com.name.mysticmonstrosityfixes.mixin.fixes;

import com.name.mysticmonstrosityfixes.itemcollectors.CollectorAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.lang.reflect.Method;
import java.util.List;
import java.util.function.Supplier;

/**
 * Exposes the collector's filter and output insertion to the join-level event handler. The handler
 * collects fresh item drops before they become item entities. The mod's normal tick scan stays
 * unchanged, so anything that was already in the world is still picked up on the next tick.
 */
@Mixin(targets = "com.supermartijn642.itemcollectors.CollectorBlockEntity", remap = false)
public abstract class ItemCollectorBlockEntityMixin implements CollectorAccess {
    @Shadow
    @Final
    private Supplier<Boolean> hasFilter;

    @Shadow
    @Final
    private List<ItemStack> filter;

    @Shadow
    private boolean filterWhitelist;

    @Shadow
    private boolean filterDurability;

    @Unique
    private IItemHandler mysticmonstrosityfixes$output;

    @Unique
    private long mysticmonstrosityfixes$outputTick = Long.MIN_VALUE;

    @Unique
    private static Method mysticmonstrosityfixes$outputMethod;

    @Override
    public boolean mysticmonstrosityfixes$matchesFilter(ItemStack stack) {
        if (!this.hasFilter.get()) {
            return true;
        }
        boolean matches = false;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack filterStack = this.filter.get(slot);
            if (!filterStack.isEmpty() && ItemStack.isSameItem(filterStack, stack)
                    && (!this.filterDurability || ItemStack.isSameItemSameComponents(filterStack, stack))) {
                matches = true;
                break;
            }
        }
        return matches == this.filterWhitelist;
    }

    @Override
    public ItemStack mysticmonstrosityfixes$collect(ItemStack stack) {
        if (stack.isEmpty() || !this.mysticmonstrosityfixes$matchesFilter(stack)) {
            return stack;
        }
        IItemHandler output = this.mysticmonstrosityfixes$getOutput();
        if (output == null || output.getSlots() <= 0) {
            return stack;
        }
        for (int slot = 0; slot < output.getSlots() && !stack.isEmpty(); slot++) {
            if (output.isItemValid(slot, stack)) {
                stack = output.insertItem(slot, stack, false);
            }
        }
        return stack;
    }

    @Unique
    private IItemHandler mysticmonstrosityfixes$getOutput() {
        net.minecraft.world.level.Level level = ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getLevel();
        long tick = level == null ? Long.MIN_VALUE : level.getGameTime();
        if (tick != this.mysticmonstrosityfixes$outputTick) {
            this.mysticmonstrosityfixes$output = this.mysticmonstrosityfixes$resolveOutput();
            this.mysticmonstrosityfixes$outputTick = tick;
        }
        return this.mysticmonstrosityfixes$output;
    }

    @Unique
    private IItemHandler mysticmonstrosityfixes$resolveOutput() {
        try {
            if (mysticmonstrosityfixes$outputMethod == null) {
                mysticmonstrosityfixes$outputMethod = this.getClass().getDeclaredMethod("getOutputItemHandler");
                mysticmonstrosityfixes$outputMethod.setAccessible(true);
            }
            Object handler = mysticmonstrosityfixes$outputMethod.invoke(this);
            return handler instanceof IItemHandler itemHandler ? itemHandler : null;
        } catch (ReflectiveOperationException exception) {
            return null;
        }
    }
}
