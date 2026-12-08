package com.bluefish.immortalgunner.mixin;

import com.bluefish.immortalgunner.GunTreasureItems;
import com.tearhpi.immortal.item.custom.TreasureItem;
import com.tearhpi.immortal.treasure.ModTreasureItems;
import net.minecraftforge.registries.RegistryObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 无修改永生冻结Registry：仅组合公开收藏品查询目录，保存ID空间21001-21012。 */
@Mixin(value = ModTreasureItems.class, remap = false)
public abstract class GunTreasureCatalogMixin {
    @Inject(method="all()Ljava/util/List;",at=@At("RETURN"),cancellable=true,remap=false)
    private static void immortalgunner$all(CallbackInfoReturnable<List<TreasureItem>> cir){
        ArrayList<TreasureItem> merged=new ArrayList<>(cir.getReturnValue());
        merged.addAll(GunTreasureItems.all());
        merged.sort(Comparator.comparingInt(TreasureItem::getTreasureId));
        cir.setReturnValue(List.copyOf(merged));
    }
    @Inject(method="byId(I)Lcom/tearhpi/immortal/item/custom/TreasureItem;",at=@At("HEAD"),cancellable=true,remap=false)
    private static void immortalgunner$byId(int id,CallbackInfoReturnable<TreasureItem> cir){
        if(id>=GunTreasureItems.FIRST_ID&&id<=GunTreasureItems.LAST_ID)cir.setReturnValue(GunTreasureItems.byId(id));
    }
    @Inject(method="registrationEntries()Ljava/util/List;",at=@At("RETURN"),cancellable=true,remap=false)
    private static void immortalgunner$entries(CallbackInfoReturnable<List<RegistryObject<TreasureItem>>> cir){
        ArrayList<RegistryObject<TreasureItem>> merged=new ArrayList<>(cir.getReturnValue());
        for (com.bluefish.immortalgunner.GunTreasureItem item : GunTreasureItems.all()) {
            merged.add(RegistryObject.create(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item), net.minecraftforge.registries.ForgeRegistries.ITEMS));
        }
        cir.setReturnValue(List.copyOf(merged));
    }
}
