package net.harshwinter.entity;

import net.harshwinter.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Сани. Легко скользят по снегу и льду, по голой земле едва двигаются.
 * <ul>
 * <li>Shift + ПКМ сундуком — поставить сундук (до 2, по 27 ячеек). Shift + ПКМ — открыть груз.</li>
 * <li>Shift + ПКМ меховым одеялом — меховое сиденье (+8 °C тому, кто едет).</li>
 * <li>Упряжка: надень на своего волка упряжь, возьми его на поводок и нажми ПКМ по саням — волк будет привязан.
 *     Привязанные волки стоят перед санями (видна верёвка) и тянут их: по снегу быстро, по земле медленно.
 *     Отвязать — Shift + ПКМ по волку.</li>
 * </ul>
 */
public class Sled extends Boat {
    private static final EntityDataAccessor<Integer> DOGS = SynchedEntityData.defineId(Sled.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHESTS = SynchedEntityData.defineId(Sled.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FUR_SEAT = SynchedEntityData.defineId(Sled.class, EntityDataSerializers.BOOLEAN);
    public static final int MAX_DOGS = 6;
    public static final int MAX_CHESTS = 1;

    private final SimpleContainer cargo = new SimpleContainer(27);
    /** Вещи, которые не влезли при загрузке старых саней (раньше было 2 сундука). */
    private final java.util.List<ItemStack> overflow = new java.util.ArrayList<>();

    public Sled(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DOGS, 0);
        builder.define(CHESTS, 0);
        builder.define(FUR_SEAT, false);
    }

    public int dogs() {
        return entityData.get(DOGS);
    }

    public int chests() {
        return entityData.get(CHESTS);
    }

    public boolean hasFurSeat() {
        return entityData.get(FUR_SEAT);
    }

    public SimpleContainer cargo() {
        return cargo;
    }

    @Override
    public Item getDropItem() {
        return ModItems.SLED.get();
    }

    // ---------------------------------------------------------------- взаимодействие

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Level level = level();

        // Волки на поводке у игрока → привязать к саням
        List<Wolf> leashed = level.getEntitiesOfClass(Wolf.class, getBoundingBox().inflate(10.0),
                w -> w.getLeashHolder() == player);
        if (!leashed.isEmpty() && !player.isSecondaryUseActive()) {
            if (!level.isClientSide) {
                int attached = 0;
                for (Wolf w : leashed) {
                    if (!DogHarness.isHarnessed(w)) {
                        player.displayClientMessage(Component.translatable("message.harshwinter.need_harness")
                                .withStyle(ChatFormatting.YELLOW), true);
                        continue;
                    }
                    if (team().size() >= MAX_DOGS) break;
                    w.setLeashedTo(this, true);
                    attached++;
                }
                if (attached > 0) {
                    level.playSound(null, blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.harshwinter.team_attached", team().size())
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (player.isSecondaryUseActive()) {
            if (stack.is(Items.CHEST) && chests() < MAX_CHESTS) {
                if (getPassengers().size() >= 2) {
                    // сундук ставится на место второго седока
                    if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.harshwinter.sled_full")
                            .withStyle(ChatFormatting.YELLOW), true);
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
                if (!level.isClientSide) {
                    entityData.set(CHESTS, chests() + 1);
                    if (!player.hasInfiniteMaterials()) stack.shrink(1);
                    level.playSound(null, blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (stack.is(ModItems.FUR_BLANKET.get()) && !hasFurSeat()) {
                if (!level.isClientSide) {
                    entityData.set(FUR_SEAT, true);
                    if (!player.hasInfiniteMaterials()) stack.shrink(1);
                    level.playSound(null, blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.NEUTRAL, 1.0F, 1.0F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (chests() > 0) {
                if (!level.isClientSide) openCargo(player);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return super.interact(player, hand);
    }

    public void openCargo(Player player) {
        int rows = chests() * 3;
        // показываем только ту часть груза, на которую есть сундуки
        SimpleContainer view = cargo;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, view),
                Component.translatable("container.harshwinter.sled")));
    }

    /** Первые N ячеек груза как отдельный контейнер (для одного сундука). */
    private static class SliceContainer extends SimpleContainer {
        private final SimpleContainer parent;

        SliceContainer(SimpleContainer parent, int size) {
            super(size);
            this.parent = parent;
        }

        @Override
        public ItemStack getItem(int i) {
            return parent.getItem(i);
        }

        @Override
        public void setItem(int i, ItemStack stack) {
            parent.setItem(i, stack);
        }

        @Override
        public ItemStack removeItem(int i, int count) {
            return parent.removeItem(i, count);
        }

        @Override
        public ItemStack removeItemNoUpdate(int i) {
            return parent.removeItemNoUpdate(i);
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < getContainerSize(); i++) if (!getItem(i).isEmpty()) return false;
            return true;
        }
    }

    /** С сундуком — один седок, без сундука — двое. */
    @Override
    protected int getMaxPassengers() {
        return chests() > 0 ? 1 : 2;
    }

    /** Сани заезжают на блок высотой до 1, а не упираются в него. */
    @Override
    public float maxUpStep() {
        return 1.0F;
    }

    // ---------------------------------------------------------------- физика

    private static boolean slippery(BlockState s) {
        return s.is(Blocks.SNOW) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)
                || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE) || s.is(Blocks.FROSTED_ICE);
    }

    private boolean onSnowOrIce() {
        BlockPos below = BlockPos.containing(getX(), getY() - 0.1, getZ());
        return slippery(level().getBlockState(below)) || slippery(level().getBlockState(blockPosition()));
    }

    /** Трение о землю: по снегу скользит, по земле тяжело тянуть. */
    @Override
    public float getGroundFriction() {
        if (onSnowOrIce()) {
            BlockState s = level().getBlockState(BlockPos.containing(getX(), getY() - 0.1, getZ()));
            return s.is(Blocks.BLUE_ICE) || s.is(Blocks.PACKED_ICE) ? 0.95F : 0.9F;
        }
        return dogs() > 0 ? 0.6F : 0.35F;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (onGround) resetFallDistance(); // сани не ломаются от падения, в отличие от лодки
    }

    @Override
    public void tick() {
        super.tick();
        if (!overflow.isEmpty() && !level().isClientSide) {
            for (ItemStack st : overflow) spawnAtLocation(st);
            overflow.clear();
        }
        Player rider = getControllingPassenger() instanceof Player p ? p : null;

        if (!level().isClientSide) {
            // Своих волков в упряжи, которые рядом, сани запрягают сами, когда ты садишься
            if (rider != null && tickCount % 20 == 0) hitchNearby(rider);
            List<Wolf> team = team();
            if (tickCount % 10 == 0) entityData.set(DOGS, Math.min(MAX_DOGS, team.size()));
            placeTeam(team);
        }

        // Тягу от собак считает тот, кто управляет (клиент игрока)
        if (rider != null && isControlledByLocalInstance() && dogs() > 0 && rider.zza > 0) {
            boolean snow = onSnowOrIce();
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            Vec3 v = getDeltaMovement().add(forward.scale((snow ? 0.018 : 0.006) * dogs()));
            double max = snow ? 0.45 + 0.08 * dogs() : 0.12 + 0.02 * dogs();
            double h = Math.sqrt(v.x * v.x + v.z * v.z);
            if (h > max) v = new Vec3(v.x / h * max, v.y, v.z / h * max);
            setDeltaMovement(v);
        }
    }

    /** Запрячь всех своих волков в упряжи поблизости (до 6). @return сколько запряжено сейчас. */
    public int hitchNearby(Player owner) {
        int now = team().size();
        int added = 0;
        for (Wolf w : level().getEntitiesOfClass(Wolf.class, getBoundingBox().inflate(16.0),
                w -> w.isTame() && w.isOwnedBy(owner) && DogHarness.isHarnessed(w) && !w.isBaby()
                        && w.getLeashHolder() != this)) {
            if (now + added >= MAX_DOGS) break;
            if (w.getLeashHolder() != null && w.getLeashHolder() != owner) continue; // привязан к забору и т.п.
            w.setOrderedToSit(false);
            w.setLeashedTo(this, true);
            added++;
        }
        if (added > 0 && !level().isClientSide) {
            level().playSound(null, blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.NEUTRAL, 1.0F, 1.0F);
            owner.displayClientMessage(Component.translatable("message.harshwinter.team_attached", now + added)
                    .withStyle(ChatFormatting.GOLD), true);
        }
        return now + added;
    }

    /** Волки, привязанные поводком к этим саням. */
    public List<Wolf> team() {
        return level().getEntitiesOfClass(Wolf.class, getBoundingBox().inflate(12.0),
                w -> w.getLeashHolder() == this);
    }

    /** Собаки стоят и бегут парами перед санями, даже когда в санях никого нет. */
    private void placeTeam(List<Wolf> team) {
        if (team.isEmpty()) return;
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 right = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        for (int i = 0; i < Math.min(team.size(), MAX_DOGS); i++) {
            Wolf w = team.get(i);
            double dist = 2.4 + (i / 2) * 1.3;
            double side = (i % 2 == 0 ? -0.55 : 0.55);
            Vec3 target = position().add(forward.scale(dist)).add(right.scale(side));
            if (w.isOrderedToSit()) w.setOrderedToSit(false);
            w.getNavigation().stop();
            double y = safeY(w, target.x, target.z);
            if (w.position().distanceToSqr(target.x, y, target.z) > 0.04) {
                w.moveTo(target.x, y, target.z, getYRot(), 0.0F);
            }
            w.setYRot(getYRot());
            w.setYHeadRot(getYRot());
            w.setYBodyRot(getYRot());
            w.setDeltaMovement(getDeltaMovement());
        }
    }

    /**
     * Высота, на которой волк в этой точке стоит на земле и не застревает в блоках
     * (ищем рядом с высотой саней: на ступеньку выше/ниже).
     */
    private double safeY(Wolf w, double x, double z) {
        double base = Math.floor(getY());
        double[] order = {0, 1, -1, 2, -2, 3, -3};
        for (double dy : order) {
            double y = base + dy;
            var box = w.getType().getDimensions().makeBoundingBox(x, y, z);
            if (!level().noCollision(w, box)) continue;
            var below = box.move(0, -0.2, 0);
            if (!level().noCollision(w, below)) return y; // стоит на чём-то
        }
        return getY();
    }

    // ---------------------------------------------------------------- сохранение и поломка

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Chests", chests());
        tag.putBoolean("FurSeat", hasFurSeat());
        NonNullList<ItemStack> items = NonNullList.withSize(cargo.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < cargo.getContainerSize(); i++) items.set(i, cargo.getItem(i));
        ContainerHelper.saveAllItems(tag, items, registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(CHESTS, tag.getInt("Chests"));
        entityData.set(FUR_SEAT, tag.getBoolean("FurSeat"));
        NonNullList<ItemStack> items = NonNullList.withSize(cargo.getContainerSize(), ItemStack.EMPTY);
        NonNullList<ItemStack> loaded = NonNullList.withSize(54, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, loaded, registryAccess());
        for (int i = 0; i < loaded.size(); i++) {
            if (i < cargo.getContainerSize()) cargo.setItem(i, loaded.get(i));
            else if (!loaded.get(i).isEmpty()) overflow.add(loaded.get(i));
        }
        if (tag.getInt("Chests") > MAX_CHESTS) {
            entityData.set(CHESTS, MAX_CHESTS);
            overflow.add(new ItemStack(Items.CHEST, tag.getInt("Chests") - MAX_CHESTS));
        }
    }

    @Override
    public void destroy(DamageSource source) {
        super.destroy(source);
        if (!level().isClientSide) {
            Containers.dropContents(level(), this, cargo);
            if (chests() > 0) spawnAtLocation(new ItemStack(Items.CHEST, chests()));
            if (hasFurSeat()) spawnAtLocation(new ItemStack(ModItems.FUR_BLANKET.get()));
        }
    }
}
