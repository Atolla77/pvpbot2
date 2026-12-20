package com.pvpbot;

import java.util.EnumSet;

import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Mercenary orders (/pvpbot follow | wander | stop). Runs only while the bot has no target; the combat goal has a
 * higher priority and takes over as soon as there is something to fight.
 */
public class BotOrderGoal extends Goal {
    private final BotEntity bot;
    private int repath;
    private int wanderPause;

    public BotOrderGoal(BotEntity bot) {
        this.bot = bot;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return bot.getOrder() != BotEntity.Order.IDLE;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        repath = 0;
        wanderPause = 0;
    }

    @Override
    public void stop() {
        bot.getNavigation().stop();
        bot.setSprinting(false);
    }

    @Override
    public void tick() {
        switch (bot.getOrder()) {
            case FOLLOW -> follow();
            case WANDER -> wander();
            case STOP -> hold();
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ follow

    private void follow() {
        Player commander = bot.getCommander();
        if (commander == null || commander.level() != bot.level()) {
            bot.getNavigation().stop();
            bot.setSprinting(false);
            return;
        }
        double dist = bot.distanceTo(commander);
        if (dist > 36.0D) {
            teleportNear(commander);
            return;
        }
        bot.getLookControl().setLookAt(commander, 30.0F, 30.0F);
        if (dist > 4.0D) {
            bot.setSprinting(dist > 9.0D);
            if (--repath <= 0) {
                repath = 8;
                bot.getNavigation().moveTo(commander, 1.0D);
            }
        } else {
            bot.setSprinting(false);
            if (dist < 2.5D) {
                bot.getNavigation().stop(); // keep a little personal space
            }
        }
    }

    private void teleportNear(Player commander) {
        bot.getNavigation().stop();
        for (int i = 0; i < 6; i++) {
            double x = commander.getX() + (bot.getRandom().nextDouble() - 0.5D) * 6.0D;
            double z = commander.getZ() + (bot.getRandom().nextDouble() - 0.5D) * 6.0D;
            bot.moveTo(x, commander.getY(), z, bot.getYRot(), 0.0F);
            if (bot.level().noCollision(bot)) {
                return;
            }
        }
        bot.moveTo(commander.getX(), commander.getY(), commander.getZ(), bot.getYRot(), 0.0F);
    }

    // ------------------------------------------------------------------ wander

    private void wander() {
        Vec3 anchor = bot.getAnchor();
        if (anchor == null) {
            anchor = bot.position();
        }
        bot.setSprinting(false);
        if (!bot.getNavigation().isDone()) {
            return; // still walking to the last spot
        }
        if (--wanderPause > 0) {
            return;
        }
        wanderPause = 40 + bot.getRandom().nextInt(80);
        double angle = bot.getRandom().nextDouble() * Math.PI * 2.0D;
        double radius = 2.0D + bot.getRandom().nextDouble() * 6.0D;
        bot.getNavigation().moveTo(anchor.x + Math.cos(angle) * radius, anchor.y,
                anchor.z + Math.sin(angle) * radius, 0.9D);
    }

    // ------------------------------------------------------------------ stop / hold the formation slot

    private void hold() {
        Vec3 slot = bot.getSlot();
        if (slot != null) {
            double dx = slot.x - bot.getX();
            double dz = slot.z - bot.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 1.0D) {
                bot.setSprinting(dist > 8.0D);
                if (--repath <= 0) {
                    repath = 8;
                    bot.getNavigation().moveTo(slot.x, slot.y, slot.z, 1.0D);
                }
                return;
            }
        }
        bot.getNavigation().stop();
        bot.setSprinting(false);
        Player commander = bot.getCommander();
        if (commander != null && commander.level() == bot.level()) {
            bot.getLookControl().setLookAt(commander, 30.0F, 30.0F);
            bot.lookAt(commander, 30.0F, 30.0F);
        }
    }
}
