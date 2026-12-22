package io.aeroengines;

import io.aeroengines.client.ClientSetup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

@Mod(AeroEngines.ID)
public class AeroEngines {
    public static final String ID = "aeroengines";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final Map<EngineType, DeferredBlock<EngineBlock>> ENGINES = new EnumMap<>(EngineType.class);

    static {
        for (EngineType type : EngineType.values()) {
            DeferredBlock<EngineBlock> block = BLOCKS.register(type.id + "_engine",
                    () -> new EngineBlock(metal(), type));
            ENGINES.put(type, block);
            ITEMS.registerSimpleBlockItem(block);
        }
    }

    public static final DeferredBlock<HoseConnectorBlock> CONNECTOR =
            BLOCKS.register("hose_connector", () -> new HoseConnectorBlock(metal()));
    public static final DeferredBlock<HoseHookBlock> HOOK =
            BLOCKS.register("hose_hook", () -> new HoseHookBlock(metal().noCollission()));
    public static final DeferredItem<BlockItem> CONNECTOR_ITEM = ITEMS.registerSimpleBlockItem(CONNECTOR);
    public static final DeferredItem<BlockItem> HOOK_ITEM = ITEMS.registerSimpleBlockItem(HOOK);
    public static final DeferredItem<FuelHoseItem> HOSE =
            ITEMS.register("fuel_hose", () -> new FuelHoseItem(new Item.Properties()));
    public static final DeferredItem<Item> PISTON = ITEMS.registerSimpleItem("engine_piston");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineBlockEntity>> ENGINE_BE =
            BLOCK_ENTITIES.register("engine", () -> BlockEntityType.Builder.of(EngineBlockEntity::new,
                    ENGINES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HoseConnectorBlockEntity>> CONNECTOR_BE =
            BLOCK_ENTITIES.register("hose_connector", () -> BlockEntityType.Builder.of(
                    HoseConnectorBlockEntity::new, CONNECTOR.get()).build(null));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + ID))
                .icon(() -> new ItemStack(ENGINES.get(EngineType.RADIAL).get()))
                .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                .build());
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2f, 6f).sound(SoundType.METAL)
                .noOcclusion().requiresCorrectToolForDrops();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    public AeroEngines(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK, ENGINE_BE.get(), (be, side) -> be.fluidHandler()));
        if (FMLEnvironment.dist.isClient()) ClientSetup.register(bus);
    }
}
