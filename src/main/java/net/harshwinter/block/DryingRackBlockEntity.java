package net.harshwinter.block;

import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.registry.ModBlockEntities;
import net.harshwinter.temperature.HeatSources;
import net.harshwinter.temperature.Seasons;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class DryingRackBlockEntity extends BlockEntity {
    /** Время сушки в обычных условиях — 4 минуты (в «единицах», 2 за тик). */
    public static final int DRY_TIME = 20 * 60 * 4 * 2;

    private int progress;
    /** Скорость сушки в единицах за тик, пересчитывается раз в секунду. */
    private int speed = 2;

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRYING_RACK.get(), pos, state);
    }

    private net.minecraft.world.item.ItemStack held = net.minecraft.world.item.ItemStack.EMPTY;

    public void reset(net.minecraft.world.item.ItemStack original) {
        progress = 0;
        held = original;
        setChanged();
    }

    /** Исходный предмет (для мяса — какое именно мясо повесили). */
    public net.minecraft.world.item.ItemStack held() {
        net.minecraft.world.item.ItemStack h = held.isEmpty()
                ? new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BEEF) : held.copy();
        held = net.minecraft.world.item.ItemStack.EMPTY;
        return h;
    }

    /** Что снять с сушилки: сырое — как повесили, высохшее — результат по исходной шкуре. */
    public net.minecraft.world.item.ItemStack output(DryingRackBlock.Content c) {
        net.minecraft.world.item.ItemStack h = held.copy();
        held = net.minecraft.world.item.ItemStack.EMPTY;
        setChanged();
        if (c.isRaw()) return h.isEmpty() ? c.stack() : h;
        net.minecraft.world.item.ItemStack d = net.harshwinter.item.Pelts.dried(h);
        return d.isEmpty() ? c.stack() : d;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DryingRackBlockEntity be) {
        DryingRackBlock.Content c = state.getValue(DryingRackBlock.CONTENT);
        if (!c.isRaw()) return;
        if (level.getGameTime() % 20 == 0) be.speed = be.computeSpeed(level, pos);
        be.progress += be.speed;
        if (be.progress >= DRY_TIME) {
            level.setBlock(pos, state.setValue(DryingRackBlock.CONTENT, c.dried()), Block.UPDATE_ALL);
            be.progress = 0;
        }
        if (level.getGameTime() % 100 == 0) be.setChanged();
    }

    /** 0 — не сохнет, 1 — медленно, 2 — нормально, 4 — у огня. */
    private int computeSpeed(Level level, BlockPos pos) {
        boolean exposed = level.canSeeSky(pos.above());
        if (exposed && (level.isRainingAt(pos.above()) || BlizzardManager.intensity(level) > 0.0F)) return 0;
        float heat = HeatSources.heatAround(level, Vec3.atCenterOf(pos));
        if (heat > 5.0F) return 4;
        if (exposed && Seasons.season(level) == Seasons.Season.WINTER) return 1;
        return 2;
    }

    public Component progressMessage() {
        int pct = Math.min(99, progress * 100 / DRY_TIME);
        String key = speed == 0 ? "message.harshwinter.rack_wet"
                : speed >= 4 ? "message.harshwinter.rack_fast" : "message.harshwinter.rack_progress";
        return Component.translatable(key, pct).withStyle(speed == 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Progress", progress);
        if (!held.isEmpty()) tag.put("Held", held.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        progress = tag.getInt("Progress");
        held = tag.contains("Held") ? net.minecraft.world.item.ItemStack.parseOptional(registries, tag.getCompound("Held"))
                : net.minecraft.world.item.ItemStack.EMPTY;
    }
}
