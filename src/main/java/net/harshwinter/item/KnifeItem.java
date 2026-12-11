package net.harshwinter.item;

import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;

/**
 * Нож для разделки. Убитые им животные дают сырые шкуры (и шкуры с мехом),
 * из которых на сушилке получаются кожа и мех. Как оружие — слабый.
 */
public class KnifeItem extends SwordItem {
    public KnifeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }
}
