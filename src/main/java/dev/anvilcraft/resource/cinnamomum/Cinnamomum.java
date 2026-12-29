package dev.anvilcraft.resource.cinnamomum;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.lib.v2.util.DistExecutor;
import dev.anvilcraft.resource.cinnamomum.client.CinnamomumClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(Cinnamomum.MOD_ID)
public class Cinnamomum {
    public static final String MOD_ID = "cinnamomum";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Cinnamomum() {
        DistExecutor.run(Dist.CLIENT, () -> CinnamomumClient::init);
    }
}
