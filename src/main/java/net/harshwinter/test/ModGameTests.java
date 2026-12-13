package net.harshwinter.test;

import net.harshwinter.HarshWinter;
import net.harshwinter.block.*;
import net.harshwinter.entity.DogHarness;
import net.harshwinter.entity.Sled;
import net.harshwinter.fire.FireManager;
import net.harshwinter.registry.*;
import net.harshwinter.survival.Spoilage;
import net.harshwinter.temperature.Chimney;
import net.harshwinter.temperature.Room;
import net.harshwinter.temperature.TemperatureLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Автотесты мода. Запускаются на настоящем сервере Minecraft: ./gradlew runGameTestServer
 * (на GitHub — после каждой сборки).
 */
@GameTestHolder(HarshWinter.MODID)
@PrefixGameTestTemplate(false)
public final class ModGameTests {
    private static final String T = "empty";

    /** Комната из досок 5×4×5 внутри (стены от x1..7, y1..6, z1..7). Возвращает точку внутри. */
    private static BlockPos buildRoom(GameTestHelper h, Block wall) {
        for (int x = 1; x <= 7; x++)
            for (int y = 1; y <= 6; y++)
                for (int z = 1; z <= 7; z++) {
                    boolean edge = x == 1 || x == 7 || y == 1 || y == 6 || z == 1 || z == 7;
                    h.setBlock(new BlockPos(x, y, z), edge ? wall : Blocks.AIR);
                }
        return new BlockPos(4, 2, 4);
    }

    @GameTest(template = T)
    public static void roomIsEnclosed(GameTestHelper h) {
        BlockPos in = buildRoom(h, Blocks.OAK_PLANKS);
        Room.Result r = Room.analyze(h.getLevel(), h.absolutePos(in));
        h.assertTrue(r.enclosed(), "Комната должна быть замкнутой");
        h.assertTrue(r.volume() == 5 * 4 * 5, "Объём должен быть 100, а не " + r.volume());
        h.assertTrue(r.material() == net.harshwinter.temperature.Shelter.Material.WOOD, "Стены должны быть деревом");
        h.succeed();
    }

    @GameTest(template = T)
    public static void campfireWithoutChimneySmokes(GameTestHelper h) {
        BlockPos in = buildRoom(h, Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        Room.Result r = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3)));
        h.assertTrue(r.enclosed(), "Комната должна быть замкнутой");
        h.assertTrue(r.heating() > 5.0F, "Костёр должен греть комнату, отопление: " + r.heating());
        h.assertTrue(r.smoke() == 1, "Костёр без дымохода должен дымить");
        h.succeed();
    }

    @GameTest(template = T)
    public static void openTrapdoorLetsHeatOut(GameTestHelper h) {
        buildRoom(h, Blocks.OAK_PLANKS);
        BlockPos hole = new BlockPos(4, 2, 1);
        h.setBlock(hole, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, false));
        h.assertTrue(Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4))).enclosed(), "Закрытый люк — комната замкнута");
        h.setBlock(hole, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true));
        Room.Result r = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 4)));
        h.assertTrue(!r.enclosed() && r.openDoor(), "Открытый люк должен выпускать тепло");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void heaterNeedsChimney(GameTestHelper h) {
        BlockPos heater = new BlockPos(8, 1, 8);
        h.setBlock(heater, ModBlocks.HEATER.get());
        h.runAfterDelay(20, () -> {
            BlockState s = h.getBlockState(heater);
            h.assertTrue(!Chimney.isVented(h.getLevel(), h.absolutePos(heater), s), "Без трубы печь не должна считаться с дымоходом");
            for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(8, y, 8), ModBlocks.CHIMNEY.get());
            h.runAfterDelay(20, () -> {
                h.assertTrue(Chimney.isVented(h.getLevel(), h.absolutePos(heater), h.getBlockState(heater)),
                        "С трубой до неба печь должна быть с дымоходом");
                h.succeed();
            });
        });
    }

    @GameTest(template = T)
    public static void heaterIgnitesOnlyWithFuel(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, ModBlocks.HEATER.get());
        HeaterBlockEntity be = h.getBlockEntity(p);
        h.assertTrue(!FireManager.ignite(h.getLevel(), h.absolutePos(p), h.getBlockState(p), null), "Пустая печь не разжигается");
        be.addFuel(300);
        h.assertTrue(FireManager.ignite(h.getLevel(), h.absolutePos(p), h.getBlockState(p), null), "Печь с топливом разжигается");
        h.assertTrue(h.getBlockState(p).getValue(HeaterBlock.LIT), "Печь должна гореть");
        h.succeed();
    }

    @GameTest(template = T)
    public static void campfireGoesOutWithoutFuel(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        BlockPos abs = h.absolutePos(p);
        FireManager.trackNewCampfire(h.getLevel(), abs);
        FireManager.addCampfireFuel(h.getLevel(), abs, 10);
        FireManager.tick(h.getLevel());
        h.assertTrue(!h.getBlockState(p).getValue(CampfireBlock.LIT), "Костёр без дров должен погаснуть");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 700)
    public static void cookingPotMakesSoup(GameTestHelper h) {
        BlockPos fire = new BlockPos(3, 1, 3);
        BlockPos pot = fire.above();
        h.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        h.setBlock(pot, ModBlocks.COOKING_POT.get().defaultBlockState()
                .setValue(CookingPotBlock.CONTENT, CookingPotBlock.Content.COOKING));
        CookingPotBlockEntity be = h.getBlockEntity(pot);
        be.addIngredient(new ItemStack(Items.CARROT));
        be.addIngredient(new ItemStack(Items.POTATO));
        be.addIngredient(new ItemStack(Items.BEETROOT));
        h.succeedWhen(() -> {
            h.assertTrue(h.getBlockState(pot).getValue(CookingPotBlock.CONTENT) == CookingPotBlock.Content.SOUP, "Суп ещё не готов");
            CookingPotBlockEntity b = h.getBlockEntity(pot);
            h.assertTrue(b.servings() == 3, "Должно быть 3 порции, а не " + b.servings());
            ItemStack serving = b.takeServing();
            h.assertTrue(serving.is(ModItems.VEGETABLE_SOUP.get()), "Из овощей должна быть похлёбка, а не " + serving);
        });
    }

    @GameTest(template = T)
    public static void potRecipes(GameTestHelper h) {
        h.assertTrue(CookingPotBlockEntity.resultFor(List.of(new ItemStack(Items.COD), new ItemStack(Items.POTATO)))
                == ModItems.FISH_SOUP.get(), "Рыба → уха");
        h.assertTrue(CookingPotBlockEntity.resultFor(List.of(new ItemStack(Items.BEEF), new ItemStack(Items.CARROT)))
                == ModItems.MEAT_STEW.get(), "Мясо → рагу");
        h.assertTrue(CookingPotBlockEntity.resultFor(List.of(new ItemStack(Items.WHEAT), new ItemStack(Items.WHEAT)))
                == ModItems.PORRIDGE.get(), "Пшеница → каша");
        h.succeed();
    }

    @GameTest(template = T)
    public static void dryingRackMakesLeather(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, ModBlocks.DRYING_RACK.get().defaultBlockState()
                .setValue(DryingRackBlock.CONTENT, DryingRackBlock.Content.RAW_HIDE));
        DryingRackBlockEntity be = h.getBlockEntity(p);
        be.reset(new ItemStack(ModItems.RAW_HIDE.get()));
        for (int i = 0; i < DryingRackBlockEntity.DRY_TIME; i++) {
            BlockState s = h.getBlockState(p);
            if (s.getValue(DryingRackBlock.CONTENT) != DryingRackBlock.Content.RAW_HIDE) break;
            DryingRackBlockEntity.serverTick(h.getLevel(), h.absolutePos(p), s, be);
        }
        h.assertTrue(h.getBlockState(p).getValue(DryingRackBlock.CONTENT) == DryingRackBlock.Content.LEATHER,
                "Сырая шкура должна высохнуть в кожу");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 200)
    public static void woodpileFeedsHeater(GameTestHelper h) {
        BlockPos heater = new BlockPos(2, 1, 2);
        BlockPos pile = new BlockPos(3, 1, 2);
        h.setBlock(heater, ModBlocks.HEATER.get());
        h.setBlock(pile, ModBlocks.WOODPILE.get());
        WoodpileBlockEntity w = h.getBlockEntity(pile);
        w.add(10);
        h.succeedWhen(() -> {
            HeaterBlockEntity be = h.getBlockEntity(heater);
            h.assertTrue(be.fuel() > 0, "Дровник должен подкинуть поленья в печь");
        });
    }

    @GameTest(template = T)
    public static void coolerCoolsRoom(GameTestHelper h) {
        buildRoom(h, Blocks.OAK_PLANKS);
        BlockPos c = new BlockPos(4, 2, 4);
        h.setBlock(c, ModBlocks.COOLER.get().defaultBlockState().setValue(CoolerBlock.LIT, true));
        Room.Result r = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3)));
        h.assertTrue(r.enclosed(), "Комната должна быть замкнутой");
        h.assertTrue(r.heating() < -5.0F, "Охладитель должен охлаждать комнату, а не " + r.heating());
        h.succeed();
    }

    @GameTest(template = T)
    public static void foodSpoilsInChest(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, Blocks.CHEST);
        ChestBlockEntity chest = h.getBlockEntity(p);
        ItemStack beef = new ItemStack(Items.BEEF, 5);
        beef.set(ModDataComponents.EXPIRY.get(), h.getLevel().getGameTime() - 10);
        chest.setItem(0, beef);
        Spoilage.processContainer(h.getLevel(), h.absolutePos(p), chest);
        h.assertTrue(chest.getItem(0).is(Items.ROTTEN_FLESH) && chest.getItem(0).getCount() == 5,
                "Просроченное мясо должно стать гнилой плотью");
        h.assertTrue(Spoilage.shelfLife(new ItemStack(ModItems.JERKY.get())) < 0, "Вяленое мясо не портится");
        h.succeed();
    }

    @GameTest(template = T)
    public static void armorLiningRecipe(GameTestHelper h) {
        List<ItemStack> grid = new ArrayList<>();
        grid.add(new ItemStack(Items.IRON_HELMET));
        grid.add(new ItemStack(ModItems.FUR.get()));
        grid.add(new ItemStack(ModItems.FUR.get()));
        for (int i = 0; i < 6; i++) grid.add(ItemStack.EMPTY);
        CraftingInput in = CraftingInput.of(3, 3, grid);
        var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, h.getLevel());
        h.assertTrue(recipe.isPresent(), "Рецепт утепления должен находиться");
        ItemStack out = recipe.get().value().assemble(in, h.getLevel().registryAccess());
        h.assertTrue(out.is(Items.IRON_HELMET) && Integer.valueOf(2).equals(out.get(ModDataComponents.LINING.get())),
                "Шлем должен получить меховую подкладку");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void sledCargoAndDogTeam(GameTestHelper h) {
        Sled sled = h.spawn(ModEntities.SLED.get(), new BlockPos(5, 1, 5));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST, 2));
        sled.interact(player, InteractionHand.MAIN_HAND);
        sled.interact(player, InteractionHand.MAIN_HAND);
        h.assertTrue(sled.chests() == 1, "На санях должен быть 1 сундук, а не " + sled.chests());

        Wolf wolf = h.spawn(EntityType.WOLF, new BlockPos(8, 1, 8));
        wolf.setTame(true, false);
        DogHarness.setHarnessed(wolf, true);
        wolf.setLeashedTo(sled, true);
        h.runAfterDelay(20, () -> {
            h.assertTrue(sled.team().size() == 1, "Волк должен быть в упряжке");
            h.assertTrue(wolf.getLeashHolder() == sled, "Волк должен быть привязан к саням");
            h.assertTrue(wolf.distanceTo(sled) < 4.0F, "Волк должен стоять перед санями, расстояние " + wolf.distanceTo(sled));
            h.succeed();
        });
    }

    @GameTest(template = T)
    public static void animalsSpawn(GameTestHelper h) {
        h.spawn(ModEntities.DEER.get(), new BlockPos(3, 1, 3));
        h.spawn(ModEntities.BOAR.get(), new BlockPos(6, 1, 6));
        h.spawn(ModEntities.BEAR.get(), new BlockPos(10, 1, 10));
        h.succeed();
    }

    @GameTest(template = T)
    public static void seasonalAmplitude(GameTestHelper h) {
        var biomes = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        float desert = TemperatureLogic.seasonalAmplitude(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.DESERT));
        float snowy = TemperatureLogic.seasonalAmplitude(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.SNOWY_PLAINS));
        float plains = TemperatureLogic.seasonalAmplitude(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS));
        h.assertTrue(desert > plains && plains > snowy, "Жаркие биомы должны иметь больший разброс между летом и зимой");
        h.assertTrue(TemperatureLogic.isDry(biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.DESERT)), "Пустыня — сухая");
        h.succeed();
    }

    // ================================================================ обновление 5

    @GameTest(template = T)
    public static void sledHitchesHarnessedWolves(GameTestHelper h) {
        Sled sled = h.spawn(ModEntities.SLED.get(), new BlockPos(5, 1, 5));
        net.minecraft.server.level.ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 1, 7.5)));
        Wolf a = h.spawn(EntityType.WOLF, new BlockPos(8, 1, 8));
        a.tame(player);
        DogHarness.setHarnessed(a, true);
        Wolf b = h.spawn(EntityType.WOLF, new BlockPos(2, 1, 8));
        b.tame(player);
        DogHarness.setHarnessed(b, true);
        b.setLeashedTo(player, true);
        Wolf noHarness = h.spawn(EntityType.WOLF, new BlockPos(3, 1, 3));
        noHarness.tame(player);
        // путь 1: волк на поводке у игрока + ПКМ по саням
        sled.interact(player, InteractionHand.MAIN_HAND);
        h.assertTrue(b.getLeashHolder() == sled, "Волк с поводка должен перейти на сани");
        // путь 2: сани сами запрягают своих волков в упряжи
        int team = sled.hitchNearby(player);
        h.assertTrue(team == 2, "В упряжке должно быть 2 волка, а не " + team);
        h.assertTrue(noHarness.getLeashHolder() != sled, "Волк без упряжи не запрягается");
        h.runAfterDelay(10, () -> {
            h.assertTrue(a.distanceTo(sled) < 4.0F && b.distanceTo(sled) < 4.0F, "Собаки должны стоять перед санями");
            h.succeed();
        });
    }

    @GameTest(template = T)
    public static void drinkingRestoresThirst(GameTestHelper h) {
        net.minecraft.server.level.ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.setData(ModAttachments.THIRST, 5.0F);
        ItemStack water = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,
                net.minecraft.world.item.alchemy.Potions.WATER);
        net.neoforged.neoforge.event.EventHooks.onItemUseFinish(p, water.copy(), 0, new ItemStack(Items.GLASS_BOTTLE));
        h.assertTrue(p.getData(ModAttachments.THIRST) >= 9.9F, "Бутылка воды должна дать +5, жажда: " + p.getData(ModAttachments.THIRST));
        net.neoforged.neoforge.event.EventHooks.onItemUseFinish(p, new ItemStack(ModItems.BOILED_WATER.get()), 0, ItemStack.EMPTY);
        h.assertTrue(p.getData(ModAttachments.THIRST) >= 17.9F, "Кипячёная вода должна дать +8");
        h.succeed();
    }

    @GameTest(template = T)
    public static void drinkFromPuddle(GameTestHelper h) {
        BlockPos w = new BlockPos(3, 1, 3);
        h.setBlock(w.below(), Blocks.STONE);
        h.setBlock(w, Blocks.WATER);
        net.minecraft.server.level.ServerPlayer p = h.makeMockServerPlayerInLevel();
        net.minecraft.world.phys.Vec3 at = h.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 2.0, 3.5));
        p.moveTo(at.x, at.y, at.z, 0.0F, 90.0F);
        p.setData(ModAttachments.THIRST, 4.0F);
        h.assertTrue(net.harshwinter.survival.Thirst.drinkFromWorld(p), "Должен попить из лужи");
        h.assertTrue(p.getData(ModAttachments.THIRST) >= 6.9F, "Лужа должна дать +3");
        h.succeed();
    }

    @GameTest(template = T)
    public static void clothingWarmthByAnimal(GameTestHelper h) {
        List<ItemStack> grid = new ArrayList<>();
        ItemStack wolf = new ItemStack(ModItems.WOLF_FUR.get());
        ItemStack s = new ItemStack(Items.STRING);
        // тулуп: F.F / FSF / FFF
        grid.add(wolf.copy()); grid.add(ItemStack.EMPTY); grid.add(wolf.copy());
        grid.add(wolf.copy()); grid.add(s.copy()); grid.add(wolf.copy());
        grid.add(wolf.copy()); grid.add(wolf.copy()); grid.add(wolf.copy());
        CraftingInput in = CraftingInput.of(3, 3, grid);
        var r = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, h.getLevel());
        h.assertTrue(r.isPresent(), "Рецепт тулупа должен находиться");
        ItemStack jacket = r.get().value().assemble(in, h.getLevel().registryAccess());
        h.assertTrue(jacket.is(ModItems.FUR_JACKET.get()), "Должен получиться тулуп, а не " + jacket);
        h.assertTrue("wolf".equals(jacket.get(ModDataComponents.CLOTH_MATERIAL.get())), "Тулуп должен быть волчьим");

        ItemStack rabbit = new ItemStack(ModItems.FUR_JACKET.get());
        rabbit.set(ModDataComponents.CLOTH_MATERIAL.get(), "rabbit");
        ItemStack polar = new ItemStack(ModItems.FUR_JACKET.get());
        polar.set(ModDataComponents.CLOTH_MATERIAL.get(), "polar");
        float wr = net.harshwinter.survival.Clothing.warmth(rabbit), ww = net.harshwinter.survival.Clothing.warmth(jacket),
                wp = net.harshwinter.survival.Clothing.warmth(polar);
        h.assertTrue(wr < ww && ww < wp, "Тепло должно расти: кролик " + wr + " < волк " + ww + " < белый медведь " + wp);

        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        float before = net.harshwinter.temperature.ArmorWarmth.total(p);
        net.harshwinter.survival.Clothing.equip(p, polar);
        float after = net.harshwinter.temperature.ArmorWarmth.total(p);
        h.assertTrue(after - before >= wp - 0.01F, "Одежда под бронёй должна добавлять тепло вместе с бронёй");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void thrownSpearHits(GameTestHelper h) {
        var pig = h.spawn(EntityType.PIG, new BlockPos(7, 1, 4));
        pig.setNoAi(true);
        Player owner = h.makeMockPlayer(GameType.SURVIVAL);
        net.harshwinter.weapon.ThrownSpear spear = new net.harshwinter.weapon.ThrownSpear(h.getLevel(), owner,
                new ItemStack(ModItems.FLINT_SPEAR.get()), 7.0F);
        net.minecraft.world.phys.Vec3 from = h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.6, 4.5));
        spear.setPos(from.x, from.y, from.z);
        spear.shoot(1.0, 0.0, 0.0, 2.0F, 0.0F);
        h.getLevel().addFreshEntity(spear);
        h.succeedWhen(() -> h.assertTrue(pig.getHealth() < pig.getMaxHealth(), "Копьё должно ранить свинью"));
    }

    @GameTest(template = T)
    public static void unsupportedBuildingsCollapse(GameTestHelper h) {
        var level = h.getLevel();
        for (int x = 1; x <= 12; x++) for (int z = 1; z <= 6; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        // земляной столб с козырьком: земля держится только столбом
        BlockPos[] dirt = {new BlockPos(3, 2, 3), new BlockPos(3, 3, 3), new BlockPos(4, 3, 3)};
        for (BlockPos p : dirt) {
            h.setBlock(p, Blocks.DIRT);
            net.harshwinter.disaster.Structure.track(level, h.absolutePos(p));
        }
        int fell = net.harshwinter.disaster.Structure.check(level, h.absolutePos(new BlockPos(5, 3, 3)));
        h.assertTrue(fell == 1, "Земляной козырёк без опоры должен упасть сразу, упало " + fell);
        // деревянная балка на столбе держится (пролёт 6)
        h.setBlock(new BlockPos(8, 2, 3), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(8, 3, 3), Blocks.OAK_PLANKS);
        net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(8, 2, 3)));
        net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(8, 3, 3)));
        for (int x = 9; x <= 12; x++) {
            h.setBlock(new BlockPos(x, 3, 3), Blocks.OAK_PLANKS);
            net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(x, 3, 3)));
        }
        h.assertTrue(net.harshwinter.disaster.Structure.check(level, h.absolutePos(new BlockPos(9, 4, 3))) == 0,
                "Деревянная балка 4 блока на столбе должна держаться");
        // сносим низ столба — всё падает
        h.setBlock(new BlockPos(8, 2, 3), Blocks.AIR);
        net.harshwinter.disaster.Structure.untrack(level, h.absolutePos(new BlockPos(8, 2, 3)));
        int fell2 = net.harshwinter.disaster.Structure.check(level, h.absolutePos(new BlockPos(8, 2, 3)));
        h.assertTrue(fell2 == 5, "Без столба балка должна рухнуть целиком (5 блоков), упало " + fell2);
        h.succeed();
    }

    @GameTest(template = T)
    public static void rackDriesBearPelt(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, ModBlocks.DRYING_RACK.get().defaultBlockState()
                .setValue(DryingRackBlock.CONTENT, DryingRackBlock.Content.FUR));
        DryingRackBlockEntity be = h.getBlockEntity(p);
        be.reset(new ItemStack(ModItems.RAW_BEAR_PELT.get()));
        ItemStack out = be.output(DryingRackBlock.Content.FUR);
        h.assertTrue(out.is(ModItems.BEAR_FUR.get()), "Из медвежьей шкуры должен получиться медвежий мех, а не " + out);
        h.succeed();
    }

    // ================================================================ обновление 6

    @GameTest(template = T)
    public static void sledChestOrTwoRiders(GameTestHelper h) {
        Sled sled = h.spawn(ModEntities.SLED.get(), new BlockPos(5, 1, 5));
        h.assertTrue(sled.maxUpStep() >= 1.0F, "Сани должны заезжать на блок");
        Player a = h.makeMockPlayer(GameType.SURVIVAL);
        a.setShiftKeyDown(true);
        a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST, 2));
        sled.interact(a, InteractionHand.MAIN_HAND);
        sled.interact(a, InteractionHand.MAIN_HAND);
        h.assertTrue(sled.chests() == 1, "На санях может быть только 1 сундук, а не " + sled.chests());
        h.assertTrue(sled.cargo().getContainerSize() == 27, "Груз — 27 ячеек");
        var pig1 = h.spawn(EntityType.PIG, new BlockPos(5, 1, 5));
        var pig2 = h.spawn(EntityType.PIG, new BlockPos(5, 1, 5));
        pig1.startRiding(sled);
        pig2.startRiding(sled);
        h.assertTrue(sled.getPassengers().size() == 1, "С сундуком в санях помещается только один");
        Sled empty = h.spawn(ModEntities.SLED.get(), new BlockPos(10, 1, 10));
        var pig3 = h.spawn(EntityType.PIG, new BlockPos(10, 1, 10));
        var pig4 = h.spawn(EntityType.PIG, new BlockPos(10, 1, 10));
        pig3.startRiding(empty);
        pig4.startRiding(empty);
        h.assertTrue(empty.getPassengers().size() == 2, "Без сундука в санях помещаются двое");
        h.succeed();
    }

    @GameTest(template = T, timeoutTicks = 100)
    public static void dogsDoNotSuffocateInBlocks(GameTestHelper h) {
        for (int x = 0; x <= 12; x++) for (int z = 0; z <= 12; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        // перед санями — уступ высотой в блок
        for (int x = 0; x <= 12; x++) for (int z = 7; z <= 12; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        Sled sled = h.spawn(ModEntities.SLED.get(), new BlockPos(5, 1, 4));
        sled.setYRot(0.0F); // смотрит на +Z, прямо на уступ
        Wolf w1 = h.spawn(EntityType.WOLF, new BlockPos(2, 1, 2));
        Wolf w2 = h.spawn(EntityType.WOLF, new BlockPos(8, 1, 2));
        for (Wolf w : new Wolf[]{w1, w2}) {
            w.setTame(true, false);
            DogHarness.setHarnessed(w, true);
            w.setLeashedTo(sled, true);
        }
        h.runAfterDelay(20, () -> {
            h.assertTrue(!w1.isInWall() && !w2.isInWall(), "Собаки не должны застревать в блоках");
            h.assertTrue(w1.getLeashHolder() == sled && w2.getLeashHolder() == sled, "Собаки должны остаться в упряжке");
            h.succeed();
        });
    }

    @GameTest(template = T, timeoutTicks = 200)
    public static void fallenBlocksKeepPhysics(GameTestHelper h) {
        var level = h.getLevel();
        for (int x = 1; x <= 12; x++) for (int z = 1; z <= 6; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        // доска прилегает сбоку к природному камню — держится; земля сбоку — падает
        h.setBlock(new BlockPos(2, 4, 2), Blocks.STONE);
        h.setBlock(new BlockPos(3, 4, 2), Blocks.OAK_PLANKS);
        net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(3, 4, 2)));
        h.assertTrue(net.harshwinter.disaster.Structure.checkAt(level, h.absolutePos(new BlockPos(3, 4, 2))) == 0,
                "Доска, прибитая к скале, должна держаться");
        h.setBlock(new BlockPos(2, 4, 4), Blocks.STONE);
        h.setBlock(new BlockPos(3, 4, 4), Blocks.DIRT);
        net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(3, 4, 4)));
        h.assertTrue(net.harshwinter.disaster.Structure.checkAt(level, h.absolutePos(new BlockPos(3, 4, 4))) == 1,
                "Земля, прилепленная сбоку, должна упасть");
        // упавшая земля приземлилась — она снова часть постройки
        BlockPos landed = new BlockPos(3, 2, 4);
        h.succeedWhen(() -> {
            h.assertTrue(h.getBlockState(landed).is(Blocks.DIRT), "Земля должна долететь до пола");
            h.assertTrue(net.harshwinter.disaster.Structure.isTracked(level, h.absolutePos(landed)),
                    "Приземлившийся блок должен снова участвовать в физике");
        });
    }

    // ================================================================ обновление 7

    @GameTest(template = T)
    public static void summerIsCoolButWarmerThanWinter(GameTestHelper h) {
        var biomes = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var plains = biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
        float summer = TemperatureLogic.climate(plains, net.harshwinter.temperature.Seasons.Season.SUMMER.temperature, 64);
        float spring = TemperatureLogic.climate(plains, net.harshwinter.temperature.Seasons.Season.SPRING.temperature, 64);
        float autumn = TemperatureLogic.climate(plains, net.harshwinter.temperature.Seasons.Season.AUTUMN.temperature, 64);
        float winter = TemperatureLogic.climate(plains, net.harshwinter.temperature.Seasons.Season.WINTER.temperature, 64);
        h.assertTrue(summer > spring && spring > autumn && autumn > winter, "Лето теплее весны, весна теплее осени, осень теплее зимы");
        h.assertTrue(summer >= 5.0F && summer <= 16.0F, "Лето на равнинах должно быть прохладным (5..16), а не " + summer);
        h.assertTrue(winter <= -12.0F, "Зима должна быть суровой, а не " + winter);
        h.succeed();
    }

    @GameTest(template = T)
    public static void minesAreCool(GameTestHelper h) {
        var level = h.getLevel();
        // столб камня над точкой — как шахта; доски — как крыша дома
        for (int y = 3; y <= 11; y++) h.setBlock(new BlockPos(2, y, 2), Blocks.STONE);
        for (int y = 3; y <= 11; y++) h.setBlock(new BlockPos(6, y, 6), Blocks.OAK_PLANKS);
        int mine = TemperatureLogic.naturalCover(level, h.absolutePos(new BlockPos(2, 2, 2)));
        int house = TemperatureLogic.naturalCover(level, h.absolutePos(new BlockPos(6, 2, 6)));
        h.assertTrue(mine >= 9 && TemperatureLogic.undergroundFactor(mine) > 0.8F, "Под толщей камня — шахта, а покрытие " + mine);
        h.assertTrue(house == 0, "Крыша из досок — не подземелье");
        h.assertTrue(TemperatureLogic.caveTemperature(30) <= 8.0F && TemperatureLogic.caveTemperature(-30) <= 8.0F,
                "В шахте прохладно");
        h.succeed();
    }

    private static void box(GameTestHelper h, int ox, Block wall) {
        for (int x = 0; x <= 6; x++)
            for (int y = 1; y <= 5; y++)
                for (int z = 1; z <= 7; z++) {
                    boolean edge = x == 0 || x == 6 || y == 1 || y == 5 || z == 1 || z == 7;
                    h.setBlock(new BlockPos(ox + x, y, z), edge ? wall : Blocks.AIR);
                }
        h.setBlock(new BlockPos(ox + 3, 2, 4), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
    }

    @GameTest(template = T)
    public static void brickHouseHoldsHeatBetterThanWood(GameTestHelper h) {
        box(h, 0, Blocks.OAK_PLANKS);
        box(h, 8, Blocks.BRICKS);
        Room.Result wood = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 3)));
        Room.Result brick = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(10, 2, 3)));
        h.assertTrue(wood.enclosed() && brick.enclosed(), "Обе комнаты должны быть замкнутыми");
        h.assertTrue(brick.heating() > wood.heating(), "Кирпичный дом должен быть теплее деревянного: "
                + brick.heating() + " против " + wood.heating());
        h.assertTrue(brick.coolDown() > wood.coolDown() * 2, "Кирпич должен держать тепло дольше дерева");
        float w = net.harshwinter.temperature.RoomThermal.approach(0, wood.heating(), 20, wood) / wood.heating();
        float b = net.harshwinter.temperature.RoomThermal.approach(0, brick.heating(), 20, brick) / brick.heating();
        h.assertTrue(w > b, "Дерево прогревается быстрее кирпича");
        h.succeed();
    }

    @GameTest(template = T)
    public static void doorFreezesAndThaws(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(new BlockPos(3, 0, 3), Blocks.STONE);
        h.setBlock(new BlockPos(3, 1, 3), Blocks.OAK_DOOR.defaultBlockState());
        h.setBlock(new BlockPos(3, 2, 3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        BlockPos door = h.absolutePos(new BlockPos(3, 1, 3));
        h.assertTrue(!net.harshwinter.survival.Icing.isFrozen(level, door), "Новая дверь не примёрзла");
        h.assertTrue(net.harshwinter.survival.Icing.freezeDoor(level, door), "Дверь должна примёрзнуть");
        h.assertTrue(net.harshwinter.survival.Icing.isFrozen(level, door), "Наледь держит дверь");
        h.assertTrue(net.harshwinter.survival.Icing.isFrozen(level, door.above()), "Верхняя половина тоже примёрзла");
        net.harshwinter.survival.Icing.thawAround(level, door, 2);
        h.assertTrue(!net.harshwinter.survival.Icing.isFrozen(level, door), "Факел растапливает лёд");
        h.succeed();
    }

    @GameTest(template = T)
    public static void windowsFrostOver(GameTestHelper h) {
        var level = h.getLevel();
        for (int x = 2; x <= 4; x++) h.setBlock(new BlockPos(x, 1, 3), Blocks.GLASS_PANE);
        h.setBlock(new BlockPos(6, 1, 3), Blocks.GLASS);
        BlockPos mid = h.absolutePos(new BlockPos(3, 1, 3));
        net.harshwinter.survival.Icing.frostGlass(level, mid);
        net.harshwinter.survival.Icing.frostGlass(level, h.absolutePos(new BlockPos(6, 1, 3)));
        BlockState frosted = level.getBlockState(mid);
        h.assertTrue(frosted.is(ModBlocks.FROSTED_GLASS_PANE.get()), "Окно должно заиндеветь");
        h.assertTrue(frosted.getValue(net.minecraft.world.level.block.IronBarsBlock.EAST)
                && frosted.getValue(net.minecraft.world.level.block.IronBarsBlock.WEST), "Заиндевевшая панель остаётся соединённой");
        h.assertBlockPresent(ModBlocks.FROSTED_GLASS.get(), new BlockPos(6, 1, 3));
        net.harshwinter.survival.Icing.thawGlass(level, mid);
        h.assertTrue(level.getBlockState(mid).is(Blocks.GLASS_PANE)
                && level.getBlockState(mid).getValue(net.minecraft.world.level.block.IronBarsBlock.EAST), "Оттаявшее окно — снова стекло");
        h.succeed();
    }

    // ================================================================ обновление 8

    @GameTest(template = T)
    public static void draftsAndFeltLining(GameTestHelper h) {
        buildRoom(h, Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        var level = h.getLevel();
        BlockPos in = h.absolutePos(new BlockPos(3, 2, 3));
        Room.Result tight = Room.analyze(level, in);
        h.assertTrue(tight.enclosed() && tight.drafts() == 0, "Сплошные стены — без сквозняков");
        h.setBlock(new BlockPos(1, 3, 4), Blocks.OAK_SLAB);
        Room.Result leaky = Room.analyze(level, in);
        h.assertTrue(leaky.enclosed() && leaky.drafts() == 1, "Плита в стене — щель, а щелей " + leaky.drafts());
        h.assertTrue(leaky.heating() < tight.heating(), "Сквозняк уносит тепло");
        h.setBlock(new BlockPos(2, 3, 4), ModBlocks.FELT_LINING.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(net.minecraft.core.Direction.WEST), true));
        Room.Result lined = Room.analyze(level, in);
        h.assertTrue(lined.drafts() == 0, "Утеплитель закрывает щель");
        h.assertTrue(lined.insulation() > leaky.insulation(), "Утеплитель повышает теплоизоляцию");
        h.succeed();
    }

    @GameTest(template = T)
    public static void stoveUnderFloorWarmsRoom(GameTestHelper h) {
        buildRoom(h, Blocks.STONE_BRICKS);
        h.setBlock(new BlockPos(4, 0, 4), ModBlocks.HEATER.get().defaultBlockState().setValue(HeaterBlock.LIT, true));
        Room.Result r = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3)));
        h.assertTrue(r.enclosed() && r.warmFloor(), "Печь под полом — тёплый пол");
        h.assertTrue(r.power() >= HeaterBlock.HEATER_POWER * 0.5F, "Тепло от печи снизу идёт в комнату, мощность " + r.power());
        h.succeed();
    }

    @GameTest(template = T)
    public static void snowCrushesWeakRoof(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(new BlockPos(3, 4, 3), Blocks.OAK_PLANKS);
        net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(3, 4, 3)));
        h.setBlock(new BlockPos(3, 5, 3), Blocks.SNOW_BLOCK);
        h.setBlock(new BlockPos(3, 6, 3), Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 4));
        h.setBlock(new BlockPos(8, 4, 8), Blocks.STONE_BRICKS);
        net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(8, 4, 8)));
        h.setBlock(new BlockPos(8, 5, 8), Blocks.SNOW_BLOCK);
        h.setBlock(new BlockPos(8, 6, 8), Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 4));
        h.assertTrue(!net.harshwinter.survival.Roofs.check(level, h.absolutePos(new BlockPos(8, 6, 8))), "Каменная крыша держит снег");
        h.assertTrue(net.harshwinter.survival.Roofs.check(level, h.absolutePos(new BlockPos(3, 6, 3))), "Дощатая крыша под 12 слоями снега проваливается");
        h.assertTrue(!h.getBlockState(new BlockPos(3, 4, 3)).is(Blocks.OAK_PLANKS), "Доска должна упасть");
        h.succeed();
    }

    @GameTest(template = T)
    public static void heavyStoneCrushesGlass(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(new BlockPos(3, 0, 3), Blocks.STONE);
        h.setBlock(new BlockPos(3, 1, 3), Blocks.GLASS);
        h.setBlock(new BlockPos(3, 2, 3), Blocks.STONE_BRICKS);
        h.setBlock(new BlockPos(3, 3, 3), Blocks.STONE_BRICKS);
        for (int y = 1; y <= 3; y++) net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(3, y, 3)));
        int n = net.harshwinter.disaster.Structure.crush(level, h.absolutePos(new BlockPos(3, 3, 3)));
        h.assertTrue(n > 0 && !h.getBlockState(new BlockPos(3, 1, 3)).is(Blocks.GLASS), "Два каменных блока раздавливают стекло");
        // доски держат тот же вес
        h.setBlock(new BlockPos(8, 0, 8), Blocks.STONE);
        h.setBlock(new BlockPos(8, 1, 8), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(8, 2, 8), Blocks.STONE_BRICKS);
        h.setBlock(new BlockPos(8, 3, 8), Blocks.STONE_BRICKS);
        for (int y = 1; y <= 3; y++) net.harshwinter.disaster.Structure.track(level, h.absolutePos(new BlockPos(8, y, 8)));
        h.assertTrue(net.harshwinter.disaster.Structure.crush(level, h.absolutePos(new BlockPos(8, 3, 8))) == 0, "Доски выдерживают");
        h.succeed();
    }

    @GameTest(template = T)
    public static void choppedTreeFalls(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(new BlockPos(8, 0, 8), Blocks.DIRT);
        for (int y = 1; y <= 5; y++) h.setBlock(new BlockPos(8, y, 8), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(8, 1, 8), Blocks.AIR);
        int fell = net.harshwinter.disaster.Structure.fellTree(level, h.absolutePos(new BlockPos(8, 1, 8)));
        h.assertTrue(fell == 4, "Срубленное дерево падает целиком, упало " + fell);
        h.succeed();
    }

    @GameTest(template = T)
    public static void icicleHangsAndBreaks(GameTestHelper h) {
        h.setBlock(new BlockPos(3, 5, 3), Blocks.OAK_PLANKS);
        h.setBlock(new BlockPos(3, 4, 3), ModBlocks.ICICLE.get());
        h.assertTrue(h.getBlockState(new BlockPos(3, 4, 3)).canSurvive(h.getLevel(), h.absolutePos(new BlockPos(3, 4, 3))),
                "Сосулька держится под доской");
        h.setBlock(new BlockPos(3, 5, 3), Blocks.AIR);
        h.assertBlockNotPresent(ModBlocks.ICICLE.get(), new BlockPos(3, 4, 3));
        h.succeed();
    }

    @GameTest(template = T)
    public static void groundFreezesAndCellarKeepsCold(GameTestHelper h) {
        var level = h.getLevel();
        h.setBlock(new BlockPos(5, 1, 5), Blocks.DIRT);
        BlockPos dirt = h.absolutePos(new BlockPos(5, 1, 5));
        h.assertTrue(net.harshwinter.survival.FrozenGround.isFrozen(level, dirt, Blocks.DIRT.defaultBlockState(), -10.0F), "В мороз земля промерзает");
        h.assertTrue(!net.harshwinter.survival.FrozenGround.isFrozen(level, dirt, Blocks.DIRT.defaultBlockState(), 5.0F), "В тепле не промерзает");
        h.assertTrue(!net.harshwinter.survival.FrozenGround.isFrozen(level, dirt, Blocks.STONE.defaultBlockState(), -10.0F), "Камень — не земля");
        // подвал-ледник: толща земли сверху и лёд рядом
        for (int y = 3; y <= 11; y++) h.setBlock(new BlockPos(10, y, 10), Blocks.STONE);
        h.setBlock(new BlockPos(11, 2, 10), Blocks.PACKED_ICE);
        float t = net.harshwinter.survival.Spoilage.storageTemperature(level, h.absolutePos(new BlockPos(10, 2, 10)));
        h.assertTrue(t < 0.0F, "В подвале со льдом еда не портится, а там " + t);
        h.succeed();
    }

    // ================================================================ обновление 9

    @GameTest(template = T)
    public static void windChillsAndWallsShelter(GameTestHelper h) {
        var level = h.getLevel();
        net.minecraft.world.phys.Vec3 east = new net.minecraft.world.phys.Vec3(1, 0, 0);
        h.setBlock(new BlockPos(3, 2, 5), Blocks.STONE);
        h.assertTrue(net.harshwinter.temperature.Wind.isSheltered(level, h.absolutePos(new BlockPos(6, 2, 5)), east),
                "За стеной с наветренной стороны — затишье");
        h.assertTrue(!net.harshwinter.temperature.Wind.isSheltered(level, h.absolutePos(new BlockPos(6, 2, 11)), east),
                "В чистом поле — продувает");
        float open = net.harshwinter.temperature.Wind.chill(1.0F, false);
        float behind = net.harshwinter.temperature.Wind.chill(1.0F, true);
        h.assertTrue(open < behind && behind < 0.0F, "Ветер холодит, за укрытием — слабее");
        h.assertTrue(net.harshwinter.temperature.Wind.fromOctant((float) (Math.PI / 2)) == 0,
                "Ветер, дующий на юг, — северный");
        h.succeed();
    }

    @GameTest(template = T)
    public static void iglooFromSnowBricks(GameTestHelper h) {
        buildRoom(h, ModBlocks.SNOW_BRICKS.get());
        Room.Result r = Room.analyze(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3)));
        h.assertTrue(r.enclosed() && r.material() == net.harshwinter.temperature.Shelter.Material.SNOW, "Иглу — снежная комната");
        h.assertTrue(net.harshwinter.disaster.Structure.span(ModBlocks.SNOW_BRICKS.get().defaultBlockState()) == 3,
                "Снежные кирпичи держатся куполом");
        h.assertTrue(SnowBricksBlock.melts(5.0F) && !SnowBricksBlock.melts(-5.0F), "Тает только в тепле");
        h.succeed();
    }

    @GameTest(template = T)
    public static void snowSlidesOffRoof(GameTestHelper h) {
        var level = h.getLevel();
        var stairs = Blocks.OAK_STAIRS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.NORTH);
        h.setBlock(new BlockPos(5, 3, 5), stairs);
        h.setBlock(new BlockPos(5, 2, 6), stairs);
        for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(5, y, 7), Blocks.AIR);
        h.setBlock(new BlockPos(5, 4, 5), Blocks.SNOW.defaultBlockState()
                .setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 5));
        BlockPos target = net.harshwinter.survival.Roofs.slideTarget(level, h.absolutePos(new BlockPos(5, 4, 5)));
        h.assertTrue(target != null && target.equals(h.absolutePos(new BlockPos(5, 3, 7))),
                "Снег должен скатиться к краю ската, а не в " + target);
        h.assertTrue(net.harshwinter.survival.Roofs.slide(level, h.absolutePos(new BlockPos(5, 4, 5))) != null, "Снег сошёл");
        h.assertBlockNotPresent(Blocks.SNOW, new BlockPos(5, 4, 5));
        h.succeed();
    }

    private ModGameTests() {}
}
