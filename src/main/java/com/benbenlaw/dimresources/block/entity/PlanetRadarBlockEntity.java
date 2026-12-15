package com.benbenlaw.dimresources.block.entity;

import com.benbenlaw.dimresources.block.DRBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

//Holds no data, it only exists so the hologram has a renderer
public class PlanetRadarBlockEntity extends BlockEntity {

    public PlanetRadarBlockEntity(BlockPos pos, BlockState state) {
        super(DRBlockEntities.PLANET_RADAR_BLOCK_ENTITY.get(), pos, state);
    }
}
