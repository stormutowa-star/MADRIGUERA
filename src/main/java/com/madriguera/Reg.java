package com.madriguera;

import com.madriguera.block.EstufaBlock;
import com.madriguera.block.FaroLampBlock;
import com.madriguera.block.FaroLampEntity;
import com.madriguera.block.FachadaBlock;
import com.madriguera.block.FogataBlock;
import com.madriguera.block.RadioBlock;
import com.madriguera.block.RoundDoorBlock;
import com.madriguera.block.SeatBlock;
import com.madriguera.block.ShapedBlock;
import com.madriguera.entity.AnselmoEntity;
import com.madriguera.entity.BigotesEntity;
import com.madriguera.entity.KiBlastEntity;
import com.madriguera.item.KiItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Rarity;
import com.madriguera.entity.IkerEntity;
import com.madriguera.entity.MuchachaEntity;
import com.madriguera.entity.NutriaEntity;
import com.madriguera.entity.SeatEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.RegisterEvent;

@EventBusSubscriber(modid = MadrigueraMod.MODID, bus = Bus.MOD)
public final class Reg {
    public static Block ESTUFA, TUBO, SILLON, TABURETE, MESA, PUERTA, FACHADA, RADIO, FOGATA, LAMPARA, FARO_LAMP;
    public static BlockEntityType<FaroLampEntity> FARO_BE;
    public static Item SOPA;
    /** Capitulo final: el ki en la mano y las tres esferas de Nacar (de una, dos y tres estrellas). */
    public static Item KI;
    /** La bufanda roja de Ruma: se pone en el pecho y se ve en el cuello (ScarfLayer). */
    public static Item BUFANDA;
    public static final Item[] ESFERAS = new Item[3];
    public static Item[] BLOCK_ITEMS;
    public static EntityType<NutriaEntity> NUTRIA;
    public static EntityType<SeatEntity> SEAT;
    public static EntityType<MuchachaEntity> MUCHACHA;
    public static EntityType<IkerEntity> IKER;
    public static EntityType<AnselmoEntity> ANSELMO;
    public static EntityType<BigotesEntity> BIGOTES;
    public static EntityType<KiBlastEntity> KI_BALL;

    public static final SoundEvent VIENTO = sound("tormenta_viento");
    public static final SoundEvent LLUVIA = sound("tormenta_lluvia");
    public static final SoundEvent TRUENO = sound("tormenta_trueno");
    public static final SoundEvent CRUJIDO = sound("crujido");
    public static final SoundEvent TIERRA = sound("tierra_cae");
    public static final SoundEvent PASO = sound("paso");
    public static final SoundEvent GOLPE = sound("golpe_puerta");
    public static final SoundEvent ARANAZO = sound("aranazo");
    public static final SoundEvent IMITACION = sound("imitacion");
    public static final SoundEvent PRESAGIO = sound("presagio");
    public static final SoundEvent RADIO_SND = sound("radio");
    // el ki de DragonMineZ (ficheros originales de su GitHub; ver tools/dmz/LEEME.md)
    public static final SoundEvent KI_AURA = sound("dmz.aura_start");
    public static final SoundEvent KI_LOOP = sound("dmz.ki_charge_loop");
    public static final SoundEvent KI_TRANSFORM = sound("dmz.transform_on");
    public static final SoundEvent KI_KAME_CHARGE = sound("dmz.ki_kame_charge");
    public static final SoundEvent KI_KAME_FIRE = sound("dmz.ki_kame_fire");
    public static final SoundEvent KI_IMPACT = sound("dmz.ki_explosion_impact");
    public static final SoundEvent KI_SPARKS = sound("dmz.ki_sparks");
    public static final SoundEvent KI_BLAST = sound("dmz.kiblast_shoot");
    public static final SoundEvent KI_KNOCK = sound("dmz.knockback");
    static final SoundEvent[] ALL_SOUNDS = {VIENTO, LLUVIA, TRUENO, CRUJIDO, TIERRA, PASO, GOLPE, ARANAZO, IMITACION, PRESAGIO, RADIO_SND,
        KI_AURA, KI_LOOP, KI_TRANSFORM, KI_KAME_CHARGE, KI_KAME_FIRE, KI_IMPACT, KI_SPARKS, KI_BLAST, KI_KNOCK};

    private Reg() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MadrigueraMod.MODID, path);
    }

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(id(name));
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent e) {
        e.register(Registries.BLOCK, h -> {
            ESTUFA = new EstufaBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3.5F).sound(SoundType.METAL).noOcclusion()
                .lightLevel(s -> s.getValue(EstufaBlock.LIT) ? 14 : 0));
            TUBO = new ShapedBlock(Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0F).sound(SoundType.METAL).noOcclusion(),
                Block.box(5.5, 0, 5.5, 10.5, 16, 10.5));
            SILLON = new SeatBlock(Properties.of().mapColor(MapColor.COLOR_RED).strength(1.0F).sound(SoundType.WOOL).noOcclusion(), 0.47,
                Block.box(1, 0, 1, 15, 15, 15));
            TABURETE = new SeatBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion(), 0.56,
                Block.box(4, 0, 4, 12, 9, 12));
            MESA = new ShapedBlock(Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion(),
                Block.box(1, 0, 1, 15, 16, 15));
            PUERTA = new RoundDoorBlock(Properties.of().mapColor(MapColor.PODZOL).strength(3.0F).sound(SoundType.WOOD).noOcclusion()
                .pushReaction(PushReaction.BLOCK));
            h.register(id("puerta_redonda"), PUERTA);
            FACHADA = new FachadaBlock(Properties.of().mapColor(MapColor.DIRT).strength(-1.0F, 3600000.0F).noOcclusion().noLootTable()
                .pushReaction(PushReaction.BLOCK));
            h.register(id("puerta_fachada"), FACHADA);
            h.register(id("estufa"), ESTUFA);
            h.register(id("tubo_estufa"), TUBO);
            h.register(id("sillon"), SILLON);
            h.register(id("taburete"), TABURETE);
            h.register(id("mesa"), MESA);
            RADIO = new RadioBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion());
            h.register(id("radio"), RADIO);
            // luz de punto, no de habitacion: 12 en el fuego y 9 en las lamparas; el resplandor lo pone el modelo
            FOGATA = new FogataBlock(Properties.of().mapColor(MapColor.FIRE).strength(2.0F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> 12));
            h.register(id("fogata"), FOGATA);
            LAMPARA = new ShapedBlock(Properties.of().mapColor(MapColor.GOLD).strength(0.5F).sound(SoundType.LANTERN).noOcclusion().lightLevel(s -> 9),
                Block.box(5, 0, 5, 11, 12, 11));
            h.register(id("lampara"), LAMPARA);
            FARO_LAMP = new FaroLampBlock(Properties.of().mapColor(MapColor.GOLD).strength(3.0F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                .lightLevel(s -> s.getValue(FaroLampBlock.LIT) ? 15 : 0));
            h.register(id("faro_lampara"), FARO_LAMP);
        });
        e.register(Registries.BLOCK_ENTITY_TYPE, h -> {
            FARO_BE = BlockEntityType.Builder.of(FaroLampEntity::new, FARO_LAMP).build(null);
            h.register(id("faro_lampara"), FARO_BE);
        });
        e.register(Registries.ITEM, h -> {
            String[] names = {"estufa", "tubo_estufa", "sillon", "taburete", "mesa", "radio", "fogata", "lampara"};
            Block[] blocks = {ESTUFA, TUBO, SILLON, TABURETE, MESA, RADIO, FOGATA, LAMPARA};
            BLOCK_ITEMS = new Item[blocks.length];
            for (int i = 0; i < blocks.length; i++) {
                BLOCK_ITEMS[i] = new BlockItem(blocks[i], new Item.Properties());
                h.register(id(names[i]), BLOCK_ITEMS[i]);
            }
            SOPA = new Item(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
                .nutrition(8).saturationModifier(0.8F).usingConvertsTo(Items.BOWL)
                .effect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0), 1.0F).build()));
            h.register(id("sopa_almejas"), SOPA);
            KI = new KiItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
            h.register(id("ki"), KI);
            BUFANDA = new com.madriguera.item.ScarfItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
            h.register(id("bufanda"), BUFANDA);
            for (int i = 0; i < ESFERAS.length; i++) {
                // no arden, no se queman en lava y brillan: no se pueden perder
                ESFERAS[i] = new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()
                    .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true));
                h.register(id("esfera_" + (i + 1)), ESFERAS[i]);
            }
        });
        e.register(Registries.ENTITY_TYPE, h -> {
            NUTRIA = EntityType.Builder.of(NutriaEntity::new, MobCategory.CREATURE).sized(0.6F, 0.9F).eyeHeight(0.75F)
                .clientTrackingRange(10).build("nutria");
            SEAT = EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.1F, 0.1F)
                .clientTrackingRange(8).build("asiento");
            h.register(id("nutria"), NUTRIA);
            h.register(id("asiento"), SEAT);
            // 1,55 de alto: cabe agachada por la puerta redonda (el modelo mide 1,8)
            MUCHACHA = EntityType.Builder.of(MuchachaEntity::new, MobCategory.CREATURE).sized(0.6F, 1.55F).eyeHeight(1.45F)
                .clientTrackingRange(10).build("muchacha");
            h.register(id("muchacha"), MUCHACHA);
            IKER = EntityType.Builder.of(IkerEntity::new, MobCategory.CREATURE).sized(0.6F, 1.8F).eyeHeight(1.62F)
                .clientTrackingRange(10).build("iker");
            h.register(id("iker"), IKER);
            ANSELMO = EntityType.Builder.of(AnselmoEntity::new, MobCategory.CREATURE).sized(0.6F, 1.75F).eyeHeight(1.55F)
                .clientTrackingRange(10).build("anselmo");
            h.register(id("anselmo"), ANSELMO);
            // seguimiento de cerca y cada tick: el combate es rapido y lo mueve el servidor
            BIGOTES = EntityType.Builder.of(BigotesEntity::new, MobCategory.MONSTER).sized(0.6F, 0.9F).fireImmune()
                .clientTrackingRange(16).updateInterval(1).build("bigotes");
            h.register(id("bigotes"), BIGOTES);
            KI_BALL = EntityType.Builder.<KiBlastEntity>of(KiBlastEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                .clientTrackingRange(16).updateInterval(1).build("rafaga_ki");
            h.register(id("rafaga_ki"), KI_BALL);
        });
        e.register(Registries.SOUND_EVENT, h -> {
            for (SoundEvent s : ALL_SOUNDS) {
                h.register(s.getLocation(), s);
            }
        });
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent e) {
        e.put(NUTRIA, NutriaEntity.createAttributes().build());
        e.put(MUCHACHA, MuchachaEntity.createAttributes().build());
        e.put(IKER, IkerEntity.createAttributes().build());
        e.put(ANSELMO, AnselmoEntity.createAttributes().build());
        e.put(BIGOTES, BigotesEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void onTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            for (Item i : BLOCK_ITEMS) {
                e.accept(i);
            }
        } else if (e.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            e.accept(SOPA);
        }
    }
}
