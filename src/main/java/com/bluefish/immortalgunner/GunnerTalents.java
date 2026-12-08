package com.bluefish.immortalgunner;

import com.tearhpi.immortal.profession.Profession;
import com.tearhpi.immortal.profession.ProfessionService;
import com.tearhpi.immortal.profession.Talent;
import net.minecraft.server.level.ServerPlayer;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

/** 在两端以同样顺序追加专属天赋，原版选择界面和抽卡自动使用Talent.all。 */
public final class GunnerTalents {
    public static Talent PRECISION, DIFFUSION, COLLAPSE;
    private GunnerTalents() {}

    @SuppressWarnings("unchecked")
    public static synchronized void register() {
        if (PRECISION != null) return;
        GunnerProfessionInstaller.install();
        Profession gunner = Profession.valueOf("GUNNER");
        try {
            Field field = Talent.class.getDeclaredField("ALL");
            field.setAccessible(true);
            List<Talent> all = (List<Talent>) field.get(null);
            PRECISION = add(all, gunner, "gunner_precision", "精准回收", 6,
                    "枪械直击有效爆头命中后，向开枪时的同一把枪当前弹匣恢复1发，不超过改装后容量。擦伤不触发；切出该枪后不返弹。", Set.of("资源", "暴击"));
            DIFFUSION = add(all, gunner, "gunner_diffusion", "扩散弹头", 6,
                    "主动擦伤范围由4格扩大至6格，每个目标的擦伤倍率由50%提升至75%。普通射击不产生擦伤。", Set.of("技能", "伤害"));
            COLLAPSE = add(all, gunner, "gunner_collapse", "引力坍缩", 7,
                    "枪械直击击杀敌人后有20%概率，在死亡位置生成半径6格、持续2秒的黑洞。只聚怪不造成伤害；Boss、玩家及友方不受吸引。每人最多1个，新黑洞替换旧黑洞。", Set.of("控制"));
            System.out.println("[immortal-gunner] registered 3 exclusive talents");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot register gunner talents", e);
        }
    }
    private static Talent add(List<Talent> all, Profession p, String id, String title, int rarity, String desc, Set<String> tags) {
        Talent existing = Talent.byId(id);
        if (existing != null) return existing;
        Talent result = new Talent(id, title, p, rarity, true, false, 0, tags, desc);
        all.add(result);
        return result;
    }
    public static boolean has(ServerPlayer p, Talent talent) {
        return talent != null && GunnerProfessionInstaller.isGunner(ProfessionService.profession(p))
                && ProfessionService.has(p, talent);
    }
    public static double grazeRadius(ServerPlayer p) { return GunnerActive.GRAZE_RADIUS + (has(p, DIFFUSION) ? 2.0 : 0.0); }
    public static double grazeRate(ServerPlayer p) { return has(p, DIFFUSION) ? 0.75 : GunnerActive.GRAZE_RATE; }
}
