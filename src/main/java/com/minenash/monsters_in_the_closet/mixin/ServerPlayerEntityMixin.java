package com.minenash.monsters_in_the_closet.mixin;


import com.mojang.datafixers.util.Either;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.attribute.BedRule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;


@Environment(EnvType.SERVER)
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerEntityMixin extends Entity {
    public ServerPlayerEntityMixin(EntityType<?> type, Level world) {
        super(type, world);
    }
    
    // AbstractBedBlock delegates the safety check to ServerPlayer on 26.4.
    @Inject(method = "startSleepInBed", at = @At("RETURN"))
    public void highlightMobs(AbstractBedBlock bed, BlockState state, BedRule rule, BlockPos pos, CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> info) {
        Optional<Player.BedSleepingProblem> reason = info.getReturnValue().left();
        ServerPlayer player = (ServerPlayer) (Object) this;

        if (player.level() != null && reason.isPresent() && reason.get() == Player.BedSleepingProblem.NOT_SAFE) {
            
            Vec3 vec3d = Vec3.atBottomCenterOf(pos);
            List<Monster> list = player.level().getEntitiesOfClass(
                    Monster.class,
                    new AABB(vec3d.x() - 8.0D, vec3d.y() - 5.0D, vec3d.z() - 8.0D, vec3d.x() + 8.0D, vec3d.y() + 5.0D,
                            vec3d.z() + 8.0D),
                    (hostileEntity) -> hostileEntity.isPreventingPlayerRest(player.level(), player)
            );
            
            for (Monster entity : list)
                entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
            
        }
    }
}
