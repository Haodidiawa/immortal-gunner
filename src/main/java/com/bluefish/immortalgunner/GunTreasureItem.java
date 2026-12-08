package com.bluefish.immortalgunner;
import com.tearhpi.immortal.client.tooltip.ImmortalRarity;
import com.tearhpi.immortal.item.custom.TreasureItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import java.util.List;
import java.util.Set;

/** 无全局属性效应，枪械结算读取收藏品ID。 */
public final class GunTreasureItem extends TreasureItem {
 public GunTreasureItem(int id,ImmortalRarity rarity){super(new Item.Properties(),id,rarity,null,null,false,false,true);}
 public List<Component> gunLore(){
  GunTreasureStats.Bonus b=GunTreasureStats.fromIds(Set.of(getTreasureId()));
  java.util.ArrayList<Component> lines=new java.util.ArrayList<>();
  if(b.headshot()>0)lines.add(Component.m_237113_(String.format(java.util.Locale.ROOT,"枪械爆头倍率 +%.2f",b.headshot())));
  if(b.reload()>0)lines.add(Component.m_237113_(String.format(java.util.Locale.ROOT,"枪械换弹速度 +%.0f%%",b.reload()*100)));
  if(b.capacity()>0)lines.add(Component.m_237113_(String.format(java.util.Locale.ROOT,"枪械弹匣容量 +%.0f%%（配件后容量，向下取整）",b.capacity()*100)));
  if(b.damage()>0)lines.add(Component.m_237113_(String.format(java.util.Locale.ROOT,"枪械伤害 +%.0f%%",b.damage()*100)));
  if(b.bolt()>0)lines.add(Component.m_237113_(String.format(java.util.Locale.ROOT,"枪械拉栓速度 +%.0f%%",b.bolt()*100)));
  if(b.rpm()>0)lines.add(Component.m_237113_(String.format(java.util.Locale.ROOT,"枪械射速 +%.0f%%",b.rpm()*100)));
  lines.add(Component.m_237113_("通用枪械收藏品；无职业限制，同类内部加算，重复获得不叠加。"));
  return lines;
 }
 @Override public void m_7373_(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
  super.m_7373_(stack,level,lines,flag);lines.addAll(gunLore());
 }
}
