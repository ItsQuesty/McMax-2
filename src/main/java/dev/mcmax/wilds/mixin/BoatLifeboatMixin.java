package dev.mcmax.wilds.mixin;

import dev.mcmax.water.RiverNetwork;
import dev.mcmax.water.WatershedMod;
import dev.mcmax.wilds.ContinentalSource;
import dev.mcmax.wilds.nautical.SailingPhysics;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Rebalances vanilla Minecraft boats into coastal dinghies & emergency ship lifeboats:
 * - Rivers, lakes, and shallow coastal waters remain calm and completely safe.
 * - Deep open oceans during high winds and storms pitch, spray, warn the sailor, and can swamp
 *   vanilla boats, making custom block-built sailing vessels (Cutter..Galleon) essential for ocean crossings.
 */
@Mixin(BoatEntity.class)
public abstract class BoatLifeboatMixin {
    @Unique
    private int mcmax2$swampTicks = 0;

    @Inject(method = "tick", at = @At("TAIL"))
    private void mcmax2$openOceanLifeboatHazard(CallbackInfo ci) {
        BoatEntity self = (BoatEntity) (Object) this;
        if (self.getWorld().isClient || !(self.getWorld() instanceof ServerWorld sw)) return;
        // Evaluate every 4 ticks (5 Hz) — preserves exact capsize timing & wave rhythm at 1/4 CPU cost!
        if (((self.age + self.getId()) & 3) != 0) return;
        if (!self.isTouchingWater() && !self.isSubmergedInWater()) {
            mcmax2$swampTicks = Math.max(0, mcmax2$swampTicks - 8);
            return;
        }
        if (!(sw.getChunkManager().getChunkGenerator().getBiomeSource() instanceof ContinentalSource land)) return;
        int groundY = land.ground(self.getBlockX(), self.getBlockZ()).y();
        var forcing = WatershedMod.weather.at(sw, self.getBlockX(), self.getBlockZ());
        double wind = Math.hypot(forcing.windX(), forcing.windZ());
        double storm = Math.min(1.0, Math.max(0.0, (wind - 12.0) / 30.0) + forcing.runoff() * 0.4 + (forcing.tropical() ? 0.35 : 0.0));
        double hazard = SailingPhysics.lifeboatOceanHazard(groundY, RiverNetwork.SEA, wind, storm);

        if (hazard < 0.30) {
            mcmax2$swampTicks = Math.max(0, mcmax2$swampTicks - 4);
            return;
        }

        // Open ocean chop rocks & slows small vanilla lifeboats and sprays waves over the gunwale.
        long t = sw.getTime();
        double push = hazard * 0.032;
        double heave = Math.sin(t * 0.25) * hazard * 0.06;
        self.addVelocity(forcing.windX() * 0.002 * hazard, heave, forcing.windZ() * 0.002 * hazard);
        self.setVelocity(self.getVelocity().multiply(1.0 - push * 1.4, 1.0, 1.0 - push * 1.4));
        self.velocityModified = true;
        if (hazard > 0.45) {
            sw.spawnParticles(ParticleTypes.SPLASH, self.getX(), self.getY() + 0.45, self.getZ(), 4, 0.45, 0.15, 0.45, 0.08);
        }
        if (self.getFirstPassenger() instanceof PlayerEntity rider && (t % 80 < 4) && hazard > 0.42) {
            rider.sendMessage(Text.literal(
                hazard > 0.72
                    ? "Open-ocean storm is swamping this lifeboat! Head for shelter or sail a custom Ship's Helm vessel!"
                    : "Rough open-ocean swells — vanilla boats act as coastal lifeboats; build a sailing vessel for deep sea."
            ).formatted(hazard > 0.72 ? Formatting.RED : Formatting.GOLD), true);
        }
        // Only severe open-ocean gales/hurricanes actually swamp & capsize a tiny lifeboat.
        if (hazard > 0.74) {
            mcmax2$swampTicks += 4;
            if (mcmax2$swampTicks >= 110) {
                mcmax2$swampTicks = 0;
                sw.playSound(null, self.getBlockPos(), SoundEvents.ENTITY_GENERIC_SPLASH, SoundCategory.AMBIENT, 1.2f, 0.65f);
                sw.spawnParticles(ParticleTypes.SPLASH, self.getX(), self.getY() + 0.5, self.getZ(), 24, 0.8, 0.4, 0.8, 0.15);
                self.removeAllPassengers();
            }
        } else {
            mcmax2$swampTicks = Math.max(0, mcmax2$swampTicks - 4);
        }
    }
}
