package com.benbenlaw.dimresources.util;

import com.benbenlaw.dimresources.loader.SkyObjectData;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class SkyObjectMath {

    public static Vec3 direction(SkyObjectData sky, float gameTime) {
        float angleZ = (sky.rotationZ() + (sky.speedZ() * gameTime)) % 360.0f;
        float radZ = (float) Math.toRadians(angleZ);

        if (sky.speedX() == 0.0f) {

            float orbitRadius = sky.rotationZ() == 0.0f ? 1.0f : Math.abs(sky.rotationZ() / 10.0f);

            Vector3f pos = new Vector3f(
                    (float) Math.cos(radZ) * orbitRadius,
                    0.0f,
                    (float) Math.sin(radZ) * orbitRadius
            );

            float heightOffset = sky.rotationX() <= 0.0f ? 2.0f : sky.rotationX() / 20.0f;
            pos.y += heightOffset;
            return new Vec3(pos.x, pos.y, pos.z).normalize();
        }

        else {
            Vector3f pos = new Vector3f(
                    (float) Math.cos(radZ),
                    (float) Math.sin(radZ),
                    0.0f
            );

            //A fixed circle around the viewer: rotation_x is the compass heading and tilt is how far it leans.
            //Only a planet with no speed_z of its own is carried round by speed_x
            float heading = sky.speedZ() == 0.0f
                    ? (sky.rotationX() + (sky.speedX() * gameTime)) % 360.0f
                    : sky.rotationX();

            Matrix4f orbitPlane = new Matrix4f()
                    .rotationY((float) Math.toRadians(heading))
                    .rotateX((float) Math.toRadians(sky.tilt()));
            pos.mulDirection(orbitPlane);

            return new Vec3(pos.x, pos.y, pos.z).normalize();
        }
    }
}