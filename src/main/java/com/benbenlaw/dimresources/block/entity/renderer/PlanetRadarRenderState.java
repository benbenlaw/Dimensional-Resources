package com.benbenlaw.dimresources.block.entity.renderer;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class PlanetRadarRenderState extends BlockEntityRenderState {
    public Identifier homeTexture;
    public float time;
    public final List<Orbit> orbits = new ArrayList<>();

    public record Orbit(Identifier texture, int color, float size, Vector3f position, List<Vector3f> path) {
    }
}
