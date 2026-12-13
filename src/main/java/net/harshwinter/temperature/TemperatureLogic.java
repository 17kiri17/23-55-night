package net.harshwinter.temperature;

import net.harshwinter.Config;
import net.harshwinter.blizzard.BlizzardManager;
import net.harshwinter.blizzard.Severity;
import net.harshwinter.item.HotWaterBottleItem;
import net.harshwinter.network.TemperaturePayload;
import net.harshwinter.registry.ModAttachments;
import net.harshwinter.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Вся математика температуры.
 *
 * <pre>
 * Улица      = биом + сезон + высота + ночь/солнце + осадки + буря
 * Помещение  = улица (смягчённая изоляцией стен) + отопление (мощность печей / объём комнаты)
 * Ощущается  = среда + одежда + тепло огня рядом + горячие напитки + грелка − мокрая одежда
 * Тело       остывает, если «ощущается» ниже комфортной, и восстанавливается до 36.6 в тепле.
 * </pre>
 */
public final class TemperatureLogic {
    public static final float NORMAL_BODY_TEMP = 36.6F;
    public static final float MIN_BODY_TEMP = 27.0F;
    public static final float MAX_BODY_TEMP = 41.0F;
    /** Насколько выше комфортной начинается жара (12 + 16 = 28 °C). */
    public static final float HOT_MARGIN = 16.0F;
    public static final float HOT = 37.5F;
    public static final float HEATSTROKE = 38.5F;
    public static final float CRITICAL_HEAT = 39.5F;

    /** Пороги переохлаждения. */
    public static final float CHILLED = 35.0F;   // озноб: только иней по краям экрана и сообщение
    public static final float COLD = 32.0F;      // замедление и усталость
    public static final float FREEZING = 30.5F;  // сильное замедление, слабость, урон

    public record Snapshot(float ambient, float feelsLike, float body, Shelter.Result shelter, Room.Result room,
                           float armor, float heat, float drinks, float bottle, float roomHeat) {
        /** Изоляция укрытия: в замкнутой комнате — по стенам, иначе по лучам. */
        public float insulation() {
            return room.enclosed() ? room.insulation() : shelter.quality();
        }

        public Shelter.Material material() {
            return room.enclosed() ? room.material() : shelter.material();
        }
    }

    // ---------------------------------------------------------------- среда

    /** Температура улицы в точке (биом, сезон, высота), без погоды и укрытия. */
    public static float baseTemperature(Level level, BlockPos pos) {
        float offset = Config.TEMPERATURE_OFFSET.get().floatValue();
        if (level.dimensionType().ultraWarm()) return 38.0F + offset; // Незер
        if (level.dimension() == Level.END) return -18.0F + offset;
        Biome biome = level.getBiome(pos).value();
        return climate(biome, Seasons.temperatureOffset(level), pos.getY()) + offset;
    }

    /**
     * Климат без погоды: биом + сезон + высота.
     * Ванильная «температура» биома: заснеженные ≈ 0, равнины 0.8, пустыня 2.0.
     * Равнины: весна ≈ +3, лето ≈ +10, осень ≈ −1, зима ≈ −18 (днём на солнце на 3° теплее, ночью на 10° холоднее).
     */
    public static float climate(Biome biome, float seasonOffset, int y) {
        float t = Mth.clamp(biome.getBaseTemperature() * 10.0F - 5.0F, -12.0F, 14.0F);
        // Чем жарче биом летом, тем сильнее разброс между летом и зимой (резко-континентальный климат)
        t += seasonOffset * seasonalAmplitude(biome);
        if (y > 80) t -= (y - 80) / 12.0F;
        return t;
    }

    /** Температура в пещерах и шахтах: круглый год прохладно (под землёй не бывает ни жары, ни мороза). */
    public static final float CAVE_TEMP = 4.0F;
    public static final float DEEP_CAVE_TEMP = 7.0F;

    /** Насколько точка «под землёй»: 0 — 2 блока породы над головой и меньше, 1 — 10 и больше. */
    public static float undergroundFactor(int naturalBlocksAbove) {
        return Mth.clamp((naturalBlocksAbove - 2) / 8.0F, 0.0F, 1.0F);
    }

    /** Сколько блоков природной породы (камень, земля, песок, руда) над головой — крыша дома не считается. */
    public static int naturalCover(Level level, BlockPos head) {
        int n = 0;
        BlockPos.MutableBlockPos p = head.mutable();
        for (int i = 0; i < 24; i++) {
            p.move(net.minecraft.core.Direction.UP);
            if (isNaturalGround(level.getBlockState(p))) n++;
        }
        return n;
    }

    public static boolean isNaturalGround(net.minecraft.world.level.block.state.BlockState s) {
        return s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || s.is(net.minecraft.tags.BlockTags.DIRT)
                || s.is(net.minecraft.tags.BlockTags.SAND) || s.is(net.minecraft.tags.BlockTags.TERRACOTTA)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || s.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                || s.is(net.minecraft.world.level.block.Blocks.CLAY);
    }

    public static float caveTemperature(int y) {
        return y < 0 ? DEEP_CAVE_TEMP : CAVE_TEMP;
    }

    /** 0.5 (мягкий климат: снега, океан) … 1.6 (пустыня: жаркое лето и лютая зима). */
    public static float seasonalAmplitude(Biome biome) {
        return Mth.clamp(0.5F + biome.getBaseTemperature() * 0.55F, 0.5F, 1.6F);
    }

    /** Сухой биом (пустыня, бесплодные земли): днём палит солнце, ночью очень холодно. */
    public static boolean isDry(Biome biome) {
        return biome.getModifiedClimateSettings().downfall() < 0.15F;
    }

    /**
     * Температура воздуха в точке с учётом погоды и укрытия.
     * @param insulation 0..1 — насколько укрытие защищает (0 — открытая местность)
     */
    public static float ambient(Level level, BlockPos head, float insulation) {
        float t = baseTemperature(level, head);
        if (level.dimensionType().ultraWarm() || level.dimension() == Level.END) return t;

        Biome biome = level.getBiome(head).value();
        boolean exposed = level.canSeeSky(head);
        float exposure = 0.0F; // всё, что зависит от неба и ветра

        boolean dry = isDry(biome);
        if (!level.isDay()) {
            // ночью холоднее, особенно под открытым небом; в пустыне ночью мороз
            exposure -= (exposed ? 10.0F : 3.0F) * (dry ? 1.8F : 1.0F);
        } else if (exposed && !level.isRaining()) {
            t += dry ? 6.0F : 3.0F; // солнце пригревает, в пустыне — сильнее
        }
        if (exposed && level.isRaining()) {
            exposure -= biome.coldEnoughToSnow(head) ? 3.0F : 4.0F;
        }

        // ветер выдувает тепло на открытом месте; за стеной, холмом или деревьями — тише
        if (exposed) {
            float wind = Wind.strength(level);
            if (wind > 0.05F) exposure += Wind.chill(wind, Wind.isSheltered(level, head, Wind.blow(level)));
        }

        float blizzard = BlizzardManager.intensity(level);
        if (blizzard > 0.0F && biome.getBaseTemperature() < 1.0F) {
            Severity s = BlizzardManager.severity(level);
            exposure -= (exposed ? s.outdoorCold : s.indoorCold) * blizzard;
        }

        t += exposure * (1.0F - insulation);
        // Стены сами по себе не греют: укрытие лишь чуть теплее улицы (нет ветра). Греет только печь.
        t += 4.0F * insulation;

        // Под землёй круглый год прохладно: летом там холоднее, чем снаружи, зимой — теплее.
        if (!exposed) {
            float under = undergroundFactor(naturalCover(level, head));
            if (under > 0.0F) t = Mth.lerp(under, t, caveTemperature(head.getY()));
        }
        return t;
    }

    // ---------------------------------------------------------------- игрок

    public static Snapshot compute(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        BlockPos head = feet.above();

        Shelter.Result shelter = Shelter.evaluate(level, player);
        Room.Result room = Room.analyze(level, feet);
        float insulation = room.enclosed() ? room.insulation() : shelter.quality() * 0.8F;

        float ambient = ambient(level, head, insulation);
        float armor = ArmorWarmth.total(player);

        // Тепло: отопление комнаты или огонь рядом (что больше) + немного от второго
        float roomHeat = RoomThermal.current(level, room); // тепло копится в стенах постепенно
        float nearHeat = HeatSources.heatAround(level, player) * (1.0F + 0.5F * insulation);
        float heat = Math.max(roomHeat, nearHeat) + 0.25F * Math.min(roomHeat, nearHeat)
                + HeatSources.heldItemHeat(player);

        float drinks = 0.0F;
        MobEffectInstance warmth = player.getEffect(ModEffects.WARMTH);
        if (warmth != null) drinks = ModEffects.WARMTH_PER_LEVEL * (warmth.getAmplifier() + 1);

        float bottle = findHotBottle(player).isEmpty() ? 0.0F : HotWaterBottleItem.WARMTH;

        float wet = 0.0F;
        if (player.isInWater()) wet = -10.0F;
        else if (player.isInWaterOrRain()) wet = -2.0F;

        float feels = ambient + armor + heat + drinks + bottle + wet;
        if (player.hasEffect(ModEffects.COMMON_COLD)) feels -= 2.0F; // при простуде знобит
        if (room.enclosed() && room.warmFloor() && player.onGround()) feels += 2.0F; // тёплый пол греет ноги
        if (player.getVehicle() instanceof net.harshwinter.entity.Sled sled && sled.hasFurSeat()) feels += 8.0F;
        float body = player.getData(ModAttachments.BODY_TEMP);
        net.harshwinter.survival.Icing.rememberRoom(player, room.enclosed() ? ambient + roomHeat : Float.NaN);
        return new Snapshot(ambient, feels, body, shelter, room, armor, heat, drinks, bottle, roomHeat);
    }

    /** Раз в секунду: пересчитать, обновить тело, наложить эффекты, отправить данные клиенту. */
    public static void update(ServerPlayer player) {
        Snapshot s = compute(player);
        float body = s.body();
        float prev = body;

        if (player.isCreative() || player.isSpectator()) {
            body = NORMAL_BODY_TEMP;
        } else {
            float comfort = Config.COMFORT_TEMPERATURE.get().floatValue();
            float hot = comfort + HOT_MARGIN;
            if (s.feelsLike() > hot) {
                // жара: тело перегревается (тёплая одежда в жару только мешает)
                body += Math.min((s.feelsLike() - hot) * 0.004F, 0.2F);
            } else if (body > NORMAL_BODY_TEMP) {
                body = Math.max(NORMAL_BODY_TEMP, body - 0.1F - (hot - s.feelsLike()) * 0.005F);
            }
            if (s.feelsLike() < comfort) {
                float rate = (comfort - s.feelsLike()) * 0.002F * Config.COLD_SPEED.get().floatValue();
                body -= Math.min(rate, 0.25F);
            } else if (body < NORMAL_BODY_TEMP) {
                float rate = 0.05F + (s.feelsLike() - comfort) * 0.01F;
                float sick = player.hasEffect(ModEffects.COMMON_COLD) ? 0.6F : 1.0F;
                body += Math.min(rate, 0.6F) * Config.WARM_SPEED.get().floatValue() * sick;
                body = Math.min(body, NORMAL_BODY_TEMP);
            }
            body = Mth.clamp(body, MIN_BODY_TEMP, MAX_BODY_TEMP);
            tickHotBottle(player);
            applyEffects(player, body, prev);
        }

        player.setData(ModAttachments.BODY_TEMP, body);
        net.harshwinter.survival.FrozenGround.remember(player, s.ambient());
        Room.Result room = s.room();

        // --- жажда, болезни, обморожение, порча еды в инвентаре
        net.harshwinter.survival.Thirst.tick(player, s.feelsLike());
        net.harshwinter.survival.Health.tick(player, body, s.feelsLike(), room.enclosed() && s.roomHeat() >= 10.0F);
        if (player.tickCount % 400 == 0) net.harshwinter.survival.Spoilage.tickPlayer(player, s.ambient(), 400);

        // --- дым от огня без дымохода
        byte issue = 0;
        if (room.enclosed() && room.smoke() > 0) {
            issue = 1;
            int t = SMOKE.merge(player.getUUID(), 1, Integer::sum);
            if (t > 15 && !player.isCreative()) {
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140, 0, true, false, true));
                if (t > 45 && t % 5 == 0) player.hurt(player.damageSources().inWall(), 1.0F);
                if (t == 16) message(player, "message.harshwinter.smoke", ChatFormatting.DARK_GRAY);
            }
        } else {
            SMOKE.remove(player.getUUID());
            if (!room.enclosed() && room.openDoor()) issue = 2;
        }
        net.harshwinter.network.ModNetwork.send(player, new net.harshwinter.network.StatusPayload(
                player.getData(ModAttachments.THIRST), player.getData(ModAttachments.FROSTBITE), issue));
        net.harshwinter.network.ModNetwork.send(player, new TemperaturePayload(
                body, s.ambient(), s.feelsLike(), s.insulation(), (byte) s.material().ordinal(), s.armor(),
                room.enclosed(), s.roomHeat(), room.heating(), room.volume(), room.isGreenhouse(),
                Seasons.daysPerSeason(), Config.SEASONS.get()));
    }

    private static final java.util.Map<java.util.UUID, Integer> SMOKE = new java.util.HashMap<>();

    private static void applyEffects(ServerPlayer player, float body, float prev) {
        // --- перегрев
        if (body > HEATSTROKE) {
            add(player, MobEffects.MOVEMENT_SLOWDOWN, 0);
            add(player, MobEffects.WEAKNESS, 0);
            if (player.tickCount % 200 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, true, false, true));
            }
            if (body > CRITICAL_HEAT && Config.FREEZE_DAMAGE.get() && player.tickCount % 40 < 20) {
                player.hurt(player.damageSources().hotFloor(), 1.0F);
            }
        }
        if (prev <= HOT && body > HOT) message(player, "message.harshwinter.hot", ChatFormatting.GOLD);
        else if (prev <= HEATSTROKE && body > HEATSTROKE) message(player, "message.harshwinter.heatstroke", ChatFormatting.RED);

        if (body < COLD) {
            add(player, MobEffects.MOVEMENT_SLOWDOWN, body < FREEZING ? 1 : 0);
            add(player, MobEffects.DIG_SLOWDOWN, body < FREEZING ? 1 : 0);
        }
        if (body < FREEZING) {
            add(player, MobEffects.WEAKNESS, 0);
            if (Config.FREEZE_DAMAGE.get() && player.tickCount % 40 < 20) {
                float dmg = body < 29.0F ? 2.0F : 1.0F;
                player.hurt(player.damageSources().freeze(), dmg);
            }
        }

        // Сообщения при пересечении порогов (только когда становится хуже)
        if (prev >= CHILLED && body < CHILLED) {
            message(player, "message.harshwinter.chilled", ChatFormatting.AQUA);
        } else if (prev >= COLD && body < COLD) {
            message(player, "message.harshwinter.cold", ChatFormatting.BLUE);
        } else if (prev >= FREEZING && body < FREEZING) {
            message(player, "message.harshwinter.freezing", ChatFormatting.DARK_AQUA);
        }
    }

    private static void add(ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, 50, amplifier, true, false, true));
    }

    private static void message(ServerPlayer player, String key, ChatFormatting color) {
        player.displayClientMessage(Component.translatable(key).withStyle(color), true);
    }

    // ---------------------------------------------------------------- грелка

    public static ItemStack findHotBottle(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (ItemStack stack : inv.offhand) {
            if (HotWaterBottleItem.isHot(stack)) return stack;
        }
        for (ItemStack stack : inv.items) {
            if (HotWaterBottleItem.isHot(stack)) return stack;
        }
        return ItemStack.EMPTY;
    }

    private static void tickHotBottle(ServerPlayer player) {
        ItemStack bottle = findHotBottle(player);
        if (!bottle.isEmpty()) {
            HotWaterBottleItem.setHeat(bottle, HotWaterBottleItem.getHeat(bottle) - 1);
        }
    }

    private TemperatureLogic() {}
}
