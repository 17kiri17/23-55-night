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
        h.assertTrue(sled.chests() == 2, "На санях должно быть 2 сундука, а не " + sled.chests());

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

    private ModGameTests() {}
}
