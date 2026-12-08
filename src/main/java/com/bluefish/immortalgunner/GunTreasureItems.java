package com.bluefish.immortalgunner;

import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 独立namespace收藏品物品；世界拥有态仍写入永生TreasureSavedData的ID集合。 */
public final class GunTreasureItems {
    public static final int FIRST_ID=21001, LAST_ID=21012;
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ImmortalGunnerMod.MOD_ID);
    private static final Map<Integer, RegistryObject<GunTreasureItem>> BY_ID = new LinkedHashMap<>();
    public static final RegistryObject<GunTreasureItem> CALIBRATED_SIGHT = register("gun_treasure_21001_calibrated_sight",21001,ImmortalRarity.UNCOMMON);
    public static final RegistryObject<GunTreasureItem> CANVAS_QUICKDRAW = register("gun_treasure_21002_canvas_quickdraw",21002,ImmortalRarity.UNCOMMON);
    public static final RegistryObject<GunTreasureItem> POLISHED_SPRING = register("gun_treasure_21003_polished_spring",21003,ImmortalRarity.UNCOMMON);
    public static final RegistryObject<GunTreasureItem> RIFLING_GAUGE = register("gun_treasure_21004_rifling_gauge",21004,ImmortalRarity.UNCOMMON);
    public static final RegistryObject<GunTreasureItem> LUBRICANT = register("gun_treasure_21005_lubricant",21005,ImmortalRarity.UNCOMMON);
    public static final RegistryObject<GunTreasureItem> TRIGGER_SHIM = register("gun_treasure_21006_trigger_shim",21006,ImmortalRarity.UNCOMMON);
    public static final RegistryObject<GunTreasureItem> RANGER_RELOAD_KIT = register("gun_treasure_21007_ranger_reload_kit",21007,ImmortalRarity.RARE);
    public static final RegistryObject<GunTreasureItem> PRECISION_STRIKER = register("gun_treasure_21008_precision_striker",21008,ImmortalRarity.DIVINE);
    public static final RegistryObject<GunTreasureItem> LIGHT_RECOIL_ASSEMBLY = register("gun_treasure_21009_light_recoil_assembly",21009,ImmortalRarity.LEGENDARY);
    public static final RegistryObject<GunTreasureItem> HUNTER_BALLISTICS = register("gun_treasure_21010_hunter_ballistics",21010,ImmortalRarity.EPIC);
    public static final RegistryObject<GunTreasureItem> TACTICAL_CYCLE_CORE = register("gun_treasure_21011_tactical_cycle_core",21011,ImmortalRarity.EPIC);
    public static final RegistryObject<GunTreasureItem> STARTRACK_FIRE_CONTROL = register("gun_treasure_21012_startrack_fire_control",21012,ImmortalRarity.MYTHIC);
    private GunTreasureItems() {}
    private static RegistryObject<GunTreasureItem> register(String name,int id,ImmortalRarity rarity){
        RegistryObject<GunTreasureItem> item=ITEMS.register(name,()->new GunTreasureItem(id,rarity));BY_ID.put(id,item);return item;
    }
    public static void register(IEventBus bus){ITEMS.register(bus);}
    public static GunTreasureItem byId(int id){RegistryObject<GunTreasureItem> item=BY_ID.get(id);return item==null?null:item.get();}
    public static List<GunTreasureItem> all(){List<GunTreasureItem> out=new ArrayList<>();BY_ID.values().forEach(r->out.add(r.get()));return List.copyOf(out);}
}
