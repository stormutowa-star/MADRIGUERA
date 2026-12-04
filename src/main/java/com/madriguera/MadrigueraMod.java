package com.madriguera;

import com.madriguera.ecs.Ecs;
import com.madriguera.story.Net;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(MadrigueraMod.MODID)
public class MadrigueraMod {
    public static final String MODID = "madriguera";

    public MadrigueraMod(FMLJavaModLoadingContext ctx) {
        Ecs.selfCheck();
        com.madriguera.story.Script.selfCheck();
        com.madriguera.story.Duel.selfCheck();
        Net.init();
    }
}
