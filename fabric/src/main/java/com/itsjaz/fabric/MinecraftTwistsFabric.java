package com.itsjaz.fabric;

import net.fabricmc.api.ModInitializer;

public final class MinecraftTwistsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        MinecraftTwistsWorld.register();
    }
}
