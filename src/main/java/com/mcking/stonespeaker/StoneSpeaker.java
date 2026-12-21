package com.mcking.stonespeaker;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.mcking.stonespeaker.client.ClientHooks;
import com.mcking.stonespeaker.client.ClientPlayback;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(StoneSpeaker.MODID)
public final class StoneSpeaker {
    public static final String MODID = "explainationstone";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    /** 没有插入 U 盘时，讲解石默认播放的曲目（内置音乐复制到 config 目录）。 */
    public static final String DEFAULT_TRACK = "music.ogg";

    public static final String[] PLAY_MODES = {"list", "single", "shuffle"};
    public static final String[] ACTION_MODES = {"open_gui", "toggle_switch", "toggle_play", "next", "disabled"};
    public static final String[] REDSTONE_MODES = {"toggle_switch", "toggle_play", "next", "disabled"};

    // 讲解石
    public static final DeferredBlock<SpeakerBlock> STONE_SPEAKER = BLOCKS.register(
            "explainationstone",
            () -> new SpeakerBlock(BlockBehaviour.Properties.of()
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion())
    );

    public static final DeferredItem<BlockItem> STONE_SPEAKER_ITEM =
            ITEMS.register("explainationstone",
                    () -> new BlockItem(STONE_SPEAKER.get(), new Item.Properties()));

    // 颂美铃：壁挂式音箱，功能和讲解石一样
    public static final DeferredBlock<SpeakerBlock> SONGMEI_BELL = BLOCKS.register(
            "songmeibell",
            () -> new SpeakerBlock(BlockBehaviour.Properties.of()
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion(),
                    SpeakerBlock.SONGMEI_SHAPE_NORTH, SpeakerBlock.SONGMEI_SHAPE_EAST,
                    SpeakerBlock.SONGMEI_SHAPE_SOUTH, SpeakerBlock.SONGMEI_SHAPE_WEST)
    );

    public static final DeferredItem<BlockItem> SONGMEI_BELL_ITEM =
            ITEMS.register("songmeibell",
                    () -> new SongmeiBellItem(new Item.Properties()));

    // 贴墙版颂美铃（由颂美铃物品点墙放置）
    public static final DeferredBlock<WallSpeakerBlock> SONGMEI_BELL_WALL = BLOCKS.register(
            "songmeibell_wall",
            () -> new WallSpeakerBlock(BlockBehaviour.Properties.of()
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion(),
                    SpeakerBlock.SONGMEI_WALL_SHAPE_NORTH, SpeakerBlock.SONGMEI_WALL_SHAPE_EAST,
                    SpeakerBlock.SONGMEI_WALL_SHAPE_SOUTH, SpeakerBlock.SONGMEI_WALL_SHAPE_WEST)
    );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpeakerBlockEntity>> SPEAKER_BE =
            BLOCK_ENTITIES.register("explainationstone",
                    () -> BlockEntityType.Builder.of(SpeakerBlockEntity::new,
                            STONE_SPEAKER.get(), SONGMEI_BELL.get(), SONGMEI_BELL_WALL.get())
                            .build(null));

    // U 盘
    public static final DeferredItem<UsbDriveItem> USB_DRIVE = ITEMS.register(
            "usb",
            () -> new UsbDriveItem(new Item.Properties().stacksTo(1)));

    // 原石铠：防御 2/5/4/1，耐久倍率 12，用圆石修复
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> RAW_STONE_MATERIAL =
            ARMOR_MATERIALS.register("raw_stone", () -> new ArmorMaterial(
                    Map.of(
                            ArmorItem.Type.HELMET, 2,
                            ArmorItem.Type.CHESTPLATE, 5,
                            ArmorItem.Type.LEGGINGS, 4,
                            ArmorItem.Type.BOOTS, 1),
                    12,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    () -> Ingredient.of(Items.COBBLESTONE),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(MODID, "raw_stone"))),
                    0.0F,
                    0.0F
            ));

    public static final DeferredItem<ArmorItem> RAW_STONE_HELMET = ITEMS.register(
            "raw_stone_helmet",
            () -> new ArmorItem(RAW_STONE_MATERIAL, ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(12))));

    public static final DeferredItem<ArmorItem> RAW_STONE_CHESTPLATE = ITEMS.register(
            "raw_stone_chestplate",
            () -> new ArmorItem(RAW_STONE_MATERIAL, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(12))));

    public static final DeferredItem<ArmorItem> RAW_STONE_LEGGINGS = ITEMS.register(
            "raw_stone_leggings",
            () -> new ArmorItem(RAW_STONE_MATERIAL, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(12))));

    public static final DeferredItem<ArmorItem> RAW_STONE_BOOTS = ITEMS.register(
            "raw_stone_boots",
            () -> new ArmorItem(RAW_STONE_MATERIAL, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(12))));

    public StoneSpeaker(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        ARMOR_MATERIALS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        ModComponents.DATA_COMPONENTS.register(modEventBus);
        modEventBus.addListener(this::addCreative);
        modEventBus.addListener(this::registerPayloads);
        NeoForge.EVENT_BUS.addListener(StoneSpeaker::onPlayerTick);
    }

    /** 兜底：玩家已经持有铁锭时（例如从旧版本更新上来）也会解锁颂美铃配方。 */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(Items.IRON_INGOT)) {
                CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(),
                        new ItemStack(Items.IRON_INGOT));
                return;
            }
        }
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(RAW_STONE_HELMET.get());
            event.accept(RAW_STONE_CHESTPLATE.get());
            event.accept(RAW_STONE_LEGGINGS.get());
            event.accept(RAW_STONE_BOOTS.get());
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(STONE_SPEAKER_ITEM.get());
            event.accept(SONGMEI_BELL_ITEM.get());
            event.accept(USB_DRIVE.get());
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SetPlaylistPayload.TYPE, SetPlaylistPayload.STREAM_CODEC,
                StoneSpeaker::onSetPlaylist);
        registrar.playToServer(SpeakerGuiActionPayload.TYPE, SpeakerGuiActionPayload.STREAM_CODEC,
                StoneSpeaker::onGuiAction);
        registrar.playToClient(PlaylistSyncPayload.TYPE, PlaylistSyncPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> ClientPlayback.sync(payload.pos(), payload.tracks(), payload.playMode(),
                                payload.range(), payload.particles())));
        registrar.playToClient(PlaylistCommandPayload.TYPE, PlaylistCommandPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> ClientPlayback.command(payload.pos(), payload.command())));
        registrar.playToClient(SpeakerGuiStatePayload.TYPE, SpeakerGuiStatePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> ClientHooks.onSpeakerState(payload)));
    }

    /** 客户端保存 U 盘歌单。 */
    private static void onSetPlaylist(SetPlaylistPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            List<String> tracks = parseList(payload.tracks());
            String name = payload.name() == null ? "" : payload.name().trim();
            if (name.length() > 32) {
                name = name.substring(0, 32);
            }
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.getItem() instanceof UsbDriveItem) {
                    ModComponents.setPlaylist(stack, tracks);
                    UsbDriveItem.applyNumber(stack, name);
                    break;
                }
            }
        });
    }

    private static List<String> parseList(String raw) {
        List<String> out = new ArrayList<>();
        if (raw != null) {
            for (String part : raw.split("\n")) {
                if (!part.isBlank()) {
                    out.add(part.trim());
                }
            }
        }
        return out;
    }

    private static String validate(String value, String[] allowed, String fallback) {
        for (String s : allowed) {
            if (s.equals(value)) {
                return value;
            }
        }
        return fallback;
    }

    /** 方块 GUI 操作处理。 */
    private static void onGuiAction(SpeakerGuiActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            BlockPos pos = payload.pos();
            if (!(player.level().getBlockEntity(pos) instanceof SpeakerBlockEntity speaker)) {
                return;
            }
            switch (payload.action()) {
                case "request" -> {
                    if (SpeakerBlock.canConfigure(speaker, player)) {
                        SpeakerBlock.sendGuiState(player, pos, speaker, false);
                    }
                }
                case "request_open" -> {
                    if (SpeakerBlock.canConfigure(speaker, player)) {
                        SpeakerBlock.sendGuiState(player, pos, speaker, true);
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.explainationstone.locked"), true);
                    }
                }
                case "right_click" -> {
                    if ("open_gui".equals(speaker.getActionMode())) {
                        if (SpeakerBlock.canConfigure(speaker, player)) {
                            SpeakerBlock.sendGuiState(player, pos, speaker, true);
                        } else {
                            player.displayClientMessage(
                                    Component.translatable("message.explainationstone.locked"), true);
                        }
                    } else {
                        SpeakerBlock.executeMode(player.level(), pos, speaker, speaker.getActionMode());
                    }
                }
                case "apply" -> {
                    if (!SpeakerBlock.canConfigure(speaker, player)) {
                        return;
                    }
                    String[] parts = payload.value().split("\n", -1);
                    if (parts.length >= 7) {
                        String name = parts[0].trim();
                        if (name.length() > 32) {
                            name = name.substring(0, 32);
                        }
                        String playMode = validate(parts[1], PLAY_MODES, "list");
                        String actionMode = validate(parts[2], ACTION_MODES, "open_gui");
                        String redstoneMode = validate(parts[3], REDSTONE_MODES, "toggle_switch");
                        int range = 16;
                        try {
                            range = Integer.parseInt(parts[4].trim());
                        } catch (Exception ignored) {
                        }
                        range = Math.max(4, Math.min(64, range));
                        boolean locked = Boolean.parseBoolean(parts[5]);
                        boolean particles = Boolean.parseBoolean(parts[6]);
                        speaker.applyGuiSettings(name, playMode, actionMode, redstoneMode, range,
                                locked, particles);
                        if (parts.length >= 8 && speaker.hasUsb()) {
                            String usbName = parts[7].trim();
                            if (usbName.length() > 32) {
                                usbName = usbName.substring(0, 32);
                            }
                            speaker.setUsbName(usbName);
                            UsbDriveItem.renameMatching(player, speaker.getTracks(), usbName);
                        }
                        SpeakerBlock.syncState(player.level(), pos, speaker);
                        SpeakerBlock.broadcastGuiState(player.level(), pos, speaker);
                    }
                }
                case "eject" -> {
                    if (!SpeakerBlock.canConfigure(speaker, player)) {
                        return;
                    }
                    if (!speaker.hasUsb()) {
                        SpeakerBlock.sendGuiState(player, pos, speaker, false);
                        return;
                    }
                    speaker.clearUsb();
                    speaker.setPlaying(false);
                    SpeakerBlock.sendCommand(player.level(), pos, PlaylistCommandPayload.STOP);
                    SpeakerBlock.syncState(player.level(), pos, speaker);
                    SpeakerBlock.broadcastGuiState(player.level(), pos, speaker);
                }
                case "playlist" -> {
                    if (!SpeakerBlock.canConfigure(speaker, player)) {
                        return;
                    }
                    speaker.setTracks(parseList(payload.value()));
                    SpeakerBlock.syncState(player.level(), pos, speaker);
                    SpeakerBlock.broadcastGuiState(player.level(), pos, speaker);
                }
                case "transport" -> {
                    if (!speaker.hasUsb() || !speaker.hasTracks()) {
                        SpeakerBlock.sendGuiState(player, pos, speaker, false);
                        return;
                    }
                    SpeakerBlock.syncState(player.level(), pos, speaker);
                    switch (payload.value()) {
                        case "prev" -> {
                            SpeakerBlock.sendCommand(player.level(), pos, PlaylistCommandPayload.PREV);
                            speaker.setPlaying(true);
                            speaker.setPaused(false);
                        }
                        case "next" -> {
                            SpeakerBlock.sendCommand(player.level(), pos, PlaylistCommandPayload.NEXT);
                            speaker.setPlaying(true);
                            speaker.setPaused(false);
                        }
                        default -> {
                            if (!speaker.isPlaying()) {
                                SpeakerBlock.sendCommand(player.level(), pos, PlaylistCommandPayload.PLAY);
                                speaker.setPlaying(true);
                                speaker.setPaused(false);
                            } else {
                                SpeakerBlock.sendCommand(player.level(), pos, PlaylistCommandPayload.TOGGLE_PAUSE);
                                speaker.setPaused(!speaker.isPaused());
                            }
                        }
                    }
                    SpeakerBlock.sendGuiState(player, pos, speaker, false);
                }
                default -> {
                }
            }
        });
    }

    /** 模型实际占用的体积，按朝向旋转。 */
    public static class SpeakerBlock extends Block implements EntityBlock {
        public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

        private static final VoxelShape SHAPE_NORTH = Shapes.box(
                3.0 / 16.0, 0.0, 4.0 / 16.0,
                13.0 / 16.0, 12.0 / 16.0, 13.0 / 16.0);
        private static final VoxelShape SHAPE_EAST = Shapes.box(
                3.0 / 16.0, 0.0, 3.0 / 16.0,
                12.0 / 16.0, 12.0 / 16.0, 13.0 / 16.0);
        private static final VoxelShape SHAPE_SOUTH = Shapes.box(
                3.0 / 16.0, 0.0, 3.0 / 16.0,
                13.0 / 16.0, 12.0 / 16.0, 12.0 / 16.0);
        private static final VoxelShape SHAPE_WEST = Shapes.box(
                4.0 / 16.0, 0.0, 3.0 / 16.0,
                13.0 / 16.0, 12.0 / 16.0, 13.0 / 16.0);

        public static final VoxelShape SONGMEI_SHAPE_NORTH = Shapes.box(
                2.9 / 16.0, 0.0, 3.468 / 16.0,
                13.1 / 16.0, 12.55 / 16.0, 11.12 / 16.0);
        public static final VoxelShape SONGMEI_SHAPE_EAST = Shapes.box(
                4.88 / 16.0, 0.0, 2.9 / 16.0,
                12.532 / 16.0, 12.55 / 16.0, 13.1 / 16.0);
        public static final VoxelShape SONGMEI_SHAPE_SOUTH = Shapes.box(
                2.9 / 16.0, 0.0, 4.88 / 16.0,
                13.1 / 16.0, 12.55 / 16.0, 12.532 / 16.0);
        public static final VoxelShape SONGMEI_SHAPE_WEST = Shapes.box(
                3.468 / 16.0, 0.0, 2.9 / 16.0,
                11.12 / 16.0, 12.55 / 16.0, 13.1 / 16.0);

        public static final VoxelShape SONGMEI_WALL_SHAPE_NORTH = Shapes.box(
                2.9 / 16.0, 0.0, 8.64 / 16.0,
                13.1 / 16.0, 12.55 / 16.0, 16.0 / 16.0);
        public static final VoxelShape SONGMEI_WALL_SHAPE_EAST = Shapes.box(
                0.0, 0.0, 2.9 / 16.0,
                7.36 / 16.0, 12.55 / 16.0, 13.1 / 16.0);
        public static final VoxelShape SONGMEI_WALL_SHAPE_SOUTH = Shapes.box(
                2.9 / 16.0, 0.0, 0.0,
                13.1 / 16.0, 12.55 / 16.0, 7.36 / 16.0);
        public static final VoxelShape SONGMEI_WALL_SHAPE_WEST = Shapes.box(
                8.64 / 16.0, 0.0, 2.9 / 16.0,
                16.0 / 16.0, 12.55 / 16.0, 13.1 / 16.0);

        private final VoxelShape shapeNorth;
        private final VoxelShape shapeEast;
        private final VoxelShape shapeSouth;
        private final VoxelShape shapeWest;

        public SpeakerBlock(Properties properties) {
            this(properties, SHAPE_NORTH, SHAPE_EAST, SHAPE_SOUTH, SHAPE_WEST);
        }

        public SpeakerBlock(Properties properties, VoxelShape north, VoxelShape east,
                            VoxelShape south, VoxelShape west) {
            super(properties);
            this.shapeNorth = north;
            this.shapeEast = east;
            this.shapeSouth = south;
            this.shapeWest = west;
            this.registerDefaultState(this.stateDefinition.any()
                    .setValue(FACING, Direction.NORTH)
                    .setValue(POWERED, Boolean.FALSE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, POWERED);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return this.defaultBlockState()
                    .setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return switch (state.getValue(FACING)) {
                case EAST -> this.shapeEast;
                case SOUTH -> this.shapeSouth;
                case WEST -> this.shapeWest;
                default -> this.shapeNorth;
            };
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new SpeakerBlockEntity(pos, state);
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            if (!level.isClientSide && placer instanceof Player player
                    && level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker) {
                speaker.setOwner(player.getUUID().toString());
                speaker.setOwnerName(player.getName().getString());
                if (level instanceof ServerLevel serverLevel) {
                    int number = SpeakerNumberData.get(serverLevel).claimNumber();
                    speaker.setAutoNumber(number);
                    speaker.setCustomName(String.valueOf(number));
                }
            }
        }

        /** 锁定后只有放置者可以打开配置界面、插拔/修改 U 盘。 */
        public static boolean canConfigure(SpeakerBlockEntity speaker, Player player) {
            return !speaker.isLocked() || speaker.getOwner().isEmpty()
                    || speaker.getOwner().equals(player.getUUID().toString());
        }

        /** 拿 U 盘右键：把 U 盘插入方块（消耗物品，保存歌单并显示在界面的 USB 栏）。 */
        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                  Player player, InteractionHand hand, BlockHitResult hitResult) {
            if (stack.getItem() instanceof UsbDriveItem) {
                if (!level.isClientSide && level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker) {
                    if (!SpeakerBlock.canConfigure(speaker, player)) {
                        return ItemInteractionResult.sidedSuccess(false);
                    }
                    List<String> tracks = ModComponents.getPlaylist(stack);
                    String usbNumber = stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                            ? UsbDriveItem.numberFromComponent(
                                    stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME))
                            : "";
                    speaker.setUsb(tracks, usbNumber);
                    speaker.setPlaying(false);
                    SpeakerBlock.sendCommand(level, pos, PlaylistCommandPayload.STOP);
                    SpeakerBlock.syncState(level, pos, speaker);
                    SpeakerBlock.broadcastGuiState(level, pos, speaker);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
        }

        /** 空手右键：默认打开方块界面；设置为其他右键模式时执行对应动作（潜行始终打开界面）。 */
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                  Player player, BlockHitResult hitResult) {
            if (level.isClientSide) {
                ClientHooks.handleSpeakerRightClick(pos, player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        /** 红石：按红石模式执行；只在上升沿触发一次。 */
        @Override
        protected void neighborChanged(BlockState state, Level level, BlockPos pos,
                                       Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
            if (level.isClientSide) {
                return;
            }
            boolean powered = level.hasNeighborSignal(pos);
            if (powered == state.getValue(POWERED)) {
                return;
            }
            level.setBlock(pos, state.setValue(POWERED, powered), 3);
            if (!powered) {
                return;
            }
            if (!(level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker)) {
                return;
            }
            SpeakerBlock.executeMode(level, pos, speaker, speaker.getRedstoneMode());
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos,
                                BlockState newState, boolean movedByPiston) {
            if (!level.isClientSide && !state.is(newState.getBlock())) {
                if (level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker
                        && speaker.getAutoNumber() > 0 && level instanceof ServerLevel serverLevel) {
                    SpeakerNumberData.get(serverLevel).release(speaker.getAutoNumber());
                }
                SpeakerBlock.broadcastStop(level, pos);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }

        /** 按模式执行一次动作（右键 / 红石共用）。 */
        public static void executeMode(Level level, BlockPos pos, SpeakerBlockEntity speaker, String mode) {
            // 没有插入 U 盘或 U 盘中没有任何歌曲时，不响应右键/红石播放
            if (!speaker.hasUsb() || !speaker.hasTracks()) {
                return;
            }
            syncState(level, pos, speaker);
            switch (mode) {
                case "disabled" -> {
                }
                case "next" -> {
                    sendCommand(level, pos, PlaylistCommandPayload.NEXT);
                    speaker.setPlaying(true);
                    speaker.setPaused(false);
                }
                case "toggle_play" -> {
                    if (!speaker.isPlaying()) {
                        sendCommand(level, pos, PlaylistCommandPayload.PLAY);
                        speaker.setPlaying(true);
                        speaker.setPaused(false);
                    } else {
                        sendCommand(level, pos, PlaylistCommandPayload.TOGGLE_PAUSE);
                        speaker.setPaused(!speaker.isPaused());
                    }
                }
                default -> {
                    if (speaker.isPlaying()) {
                        sendCommand(level, pos, PlaylistCommandPayload.STOP);
                        speaker.setPlaying(false);
                    } else {
                        sendCommand(level, pos, PlaylistCommandPayload.PLAY);
                        speaker.setPlaying(true);
                    }
                }
            }
        }

        public static void syncState(Level level, BlockPos pos, SpeakerBlockEntity speaker) {
            List<String> tracks = speaker.hasUsb() && speaker.hasTracks() ? speaker.getTracks() : List.of();
            PlaylistSyncPayload payload = new PlaylistSyncPayload(pos.immutable(),
                    String.join("\n", tracks), speaker.getPlayMode(), speaker.getRange(),
                    speaker.hasParticles());
            sendNear(level, pos, payload);
        }

        public static void sendGuiState(ServerPlayer player, BlockPos pos, SpeakerBlockEntity speaker, boolean open) {
            PacketDistributor.sendToPlayer(player, buildGuiState(pos, speaker, open));
        }

        private static SpeakerGuiStatePayload buildGuiState(BlockPos pos, SpeakerBlockEntity speaker, boolean open) {
            String titleKey = speaker.getBlockState().getBlock().getDescriptionId();
            return new SpeakerGuiStatePayload(pos.immutable(), titleKey,
                    speaker.getCustomName(), String.join("\n", speaker.getTracks()), speaker.getPlayMode(),
                    speaker.getActionMode(), speaker.getRedstoneMode(), speaker.getRange(),
                    speaker.isLocked(), speaker.hasParticles(), speaker.hasUsb(), speaker.getUsbName(),
                    speaker.getOwnerName(), open);
        }

        public static void broadcastGuiState(Level level, BlockPos pos, SpeakerBlockEntity speaker) {
            if (!(level instanceof ServerLevel serverLevel)) {
                return;
            }
            SpeakerGuiStatePayload payload = buildGuiState(pos, speaker, false);
            for (ServerPlayer player : serverLevel.players()) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }

        public static void sendCommand(Level level, BlockPos pos, int command) {
            sendNear(level, pos, new PlaylistCommandPayload(pos.immutable(), command));
        }

        public static void sendNear(Level level, BlockPos pos, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
            if (!(level instanceof ServerLevel serverLevel)) {
                return;
            }
            // 不按距离筛选：Sable 物理结构上的方块坐标是局部坐标，衰减交给客户端声音引擎。
            for (ServerPlayer player : serverLevel.players()) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }

        public static void broadcastStop(Level level, BlockPos pos) {
            sendNear(level, pos, new PlaylistCommandPayload(pos.immutable(), PlaylistCommandPayload.STOP));
        }
    }

    /** 贴墙版颂美铃：只能放在墙面上，墙面消失时掉落物品。 */
    public static final class WallSpeakerBlock extends SpeakerBlock {
        public WallSpeakerBlock(Properties properties, VoxelShape north, VoxelShape east,
                                VoxelShape south, VoxelShape west) {
            super(properties, north, east, south, west);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            if (!face.getAxis().isHorizontal()) {
                return null;
            }
            BlockState state = this.defaultBlockState().setValue(FACING, face);
            return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            Direction facing = state.getValue(FACING);
            BlockPos support = pos.relative(facing.getOpposite());
            BlockState supportState = level.getBlockState(support);
            return supportState.isFaceSturdy(level, support, facing)
                    || supportState.isFaceSturdy(level, support, facing.getOpposite())
                    || supportState.isSolidRender(level, support);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                         LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            if (direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)) {
                if (level instanceof Level realLevel && !realLevel.isClientSide) {
                    Block.popResource(realLevel, pos, new ItemStack(SONGMEI_BELL_ITEM.get()));
                }
                return Blocks.AIR.defaultBlockState();
            }
            return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        }
    }
}
