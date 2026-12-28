package magic.whitescythe.client;

import magic.whitescythe.WhiteScytheCore;
import magic.whitescythe.item.ScytheTier;
import magic.whitescythe.item.WhiteScytheItem;
import software.bernie.geckolib.model.DefaultedItemGeoModel;

public class WhiteScytheModel extends DefaultedItemGeoModel<WhiteScytheItem> {
    public WhiteScytheModel(ScytheTier tier) {
        super(WhiteScytheCore.id(tier.modelName));
    }
}
