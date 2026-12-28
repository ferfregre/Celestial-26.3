package dev.iney;

import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Native Fabric/Minecraft port of the standard Midle KillAura pipeline.
 * Keeps target acquisition, filtering, sorting, rotation, attack gates and
 * lifecycle state in one feature rather than a generic nearest-entity handler.
 */
final class KillMegaDuperFeature {
    private static LivingEntity target;
    private static Object targetLevel;
    private static long nextAttackAt;
    private static int lastAttackTick = -1;
    private static boolean wasEnabled;

    private KillMegaDuperFeature() { }

    static void tick(Minecraft client) {
        Module module = Module.find("killMEGADUPER");
        boolean enabled = module != null && module.enabled;
        if (!enabled) {
            reset();
            return;
        }
        if (!wasEnabled) {
            reset();
            wasEnabled = true;
        }
        if (client.player == null || client.level == null || client.gameMode == null) {
            target = null;
            targetLevel = null;
            return;
        }

        var player = client.player;
        if (!player.isAlive()) {
            if (bool(module, "Выключать после смерти", true)) module.enabled = false;
            reset();
            return;
        }
        if (player.isSpectator() || client.gui.screen() != null
                || Module.enabled("AttackAura") || Module.enabled("TriggerBot") || Module.enabled("KillAura")) {
            target = null;
            targetLevel = client.level;
            return;
        }

        float range = (float) number(module, "Дистанция атаки", 3.0);
        float searchRange = range + (float) number(module, "Дополнительный радиус поиска", 0.0);
        if (bool(module, "Удерживать цель", true) && valid(client, module, target, searchRange)) {
            // Keep the current target while it remains valid, matching Midle's retainTarget option.
        } else {
            target = chooseTarget(client, module, searchRange);
        }
        targetLevel = client.level;

        if (target == null || shouldPause(module, player)) return;
        float distance = player.distanceTo(target);
        if (distance > range) return;

        float[] rotations = rotationsTo(player.getEyePosition(), target.getBoundingBox().getCenter());
        String aimMode = mode(module, "Наведение", "Плавное");
        if ("Мгновенное".equals(aimMode)) {
            player.setYRot(rotations[0]);
            player.setXRot(rotations[1]);
        } else {
            float speed = (float) number(module, "Скорость наведения", 90.0);
            float yawDelta = Mth.wrapDegrees(rotations[0] - player.getYRot());
            float pitchDelta = rotations[1] - player.getXRot();
            float maxStep = Math.max(1.0F, speed / 20.0F);
            player.setYRot(player.getYRot() + Mth.clamp(yawDelta, -maxStep, maxStep));
            player.setXRot(Mth.clamp(player.getXRot() + Mth.clamp(pitchDelta, -maxStep, maxStep), -90.0F, 90.0F));
        }

        if (lastAttackTick == player.tickCount || !attackReady(module, player)) return;
        if (bool(module, "Проверка наведения", true)) {
            if (!(client.hitResult instanceof EntityHitResult hit) || hit.getEntity() != target) return;
        }
        if (!bool(module, "Через стены", false) && !player.hasLineOfSight(target)) return;

        long now = System.currentTimeMillis();
        if (now < nextAttackAt) return;
        if (player.isBlocking()) {
            if (!bool(module, "Отпускать щит перед ударом", true)) return;
            client.gameMode.releaseUsingItem(player);
            if (player.isUsingItem()) return;
        }

        boolean resetSprint = bool(module, "Сброс спринта", true) && player.isSprinting();
        if (resetSprint) player.setSprinting(false);
        client.gameMode.attack(player, target);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        if (resetSprint) player.setSprinting(true);
        lastAttackTick = player.tickCount;

        long delay = (long) number(module, "Задержка после перезарядки, мс", 0.0);
        if (bool(module, "Разброс задержки", false) && delay > 0) {
            delay = java.util.concurrent.ThreadLocalRandom.current().nextLong(Math.max(1, delay / 2), delay + 1);
        }
        nextAttackAt = now + delay;
    }

    private static LivingEntity chooseTarget(Minecraft client, Module module, double searchRange) {
        java.util.ArrayList<LivingEntity> candidates = new java.util.ArrayList<>();
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && valid(client, module, living, searchRange)) {
                candidates.add(living);
            }
        }
        Comparator<LivingEntity> comparator = switch (mode(module, "Приоритет цели", "Дистанция")) {
            case "Здоровье" -> Comparator.comparingDouble(e -> e.getHealth() + e.getAbsorptionAmount());
            case "Броня" -> Comparator.comparingInt(LivingEntity::getArmorValue);
            case "Элитры" -> Comparator.comparingInt(e -> e.isFallFlying() ? 0 : 1);
            case "Наводка" -> Comparator.comparingDouble(e -> aimAngle(client, e));
            default -> Comparator.comparingDouble(client.player::distanceTo);
        };
        return candidates.stream().min(comparator
                .thenComparingDouble(client.player::distanceTo)
                .thenComparingInt(Entity::getId)).orElse(null);
    }

    private static boolean valid(Minecraft client, Module module, LivingEntity entity, double searchRange) {
        if (entity == null || entity == client.player || entity.isRemoved() || !entity.isAlive()
                || entity.isSpectator() || entity.level() != client.level) return false;
        if (entity instanceof Player) {
            if (!bool(module, "Игроки", true)) return false;
            if (entity.getArmorValue() == 0 && !bool(module, "Голые", true)) return false;
            if (entity.isInvisible() && !bool(module, "Невидимые", true)) return false;
            if (!bool(module, "Тиммейты", false) && client.player.isAlliedTo(entity)) return false;
        } else if (entity instanceof Villager || entity instanceof WanderingTrader) {
            if (!bool(module, "Жители", false)) return false;
        } else if (entity instanceof Animal) {
            if (!bool(module, "Животные", false)) return false;
        } else if (entity instanceof Monster) {
            if (!bool(module, "Мобы", false)) return false;
        } else {
            return false;
        }
        double distance = client.player.distanceTo(entity);
        if (distance > searchRange) return false;
        if (!bool(module, "Через стены", false) && !client.player.hasLineOfSight(entity)) return false;
        return aimAngle(client, entity) <= number(module, "Угол поиска", 360.0) / 2.0;
    }

    private static double aimAngle(Minecraft client, LivingEntity entity) {
        float[] rotations = rotationsTo(client.player.getEyePosition(), entity.getBoundingBox().getCenter());
        return Math.hypot(Mth.wrapDegrees(rotations[0] - client.player.getYRot()), rotations[1] - client.player.getXRot());
    }

    private static float[] rotationsTo(Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
        return new float[] { Mth.wrapDegrees(yaw), Mth.clamp(pitch, -90.0F, 90.0F) };
    }

    private static boolean shouldPause(Module module, net.minecraft.world.entity.player.Player player) {
        if (bool(module, "Только с оружием", false)) {
            var item = player.getMainHandItem();
            if (!item.is(ItemTags.SWORDS) && !item.is(ItemTags.AXES)
                    && !item.is(Items.MACE) && !item.is(Items.TRIDENT)) return true;
        }
        return player.isUsingItem()
                && (!player.isBlocking() || !bool(module, "Отпускать щит перед ударом", true))
                && (bool(module, "Не бить при использовании предмета", true)
                    || player.getUseItem().is(Items.BOW) || player.getUseItem().is(Items.CROSSBOW));
    }

    private static boolean attackReady(Module module, net.minecraft.world.entity.player.Player player) {
        float cooldown = player.getAttackStrengthScale(0.5F);
        boolean criticalOnly = bool(module, "Только криты", false);
        if (!criticalOnly) return cooldown >= 0.95F;
        if (cooldown <= 0.9F) return false;
        boolean specialMovement = player.isInWater() || player.isInLava() || player.isPassenger()
                || player.getAbilities().flying || player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
        if (specialMovement) return !bool(module, "Умные криты", true);
        return !player.onGround() && player.fallDistance > 0.0F && !player.isSprinting();
    }

    private static boolean bool(Module module, String name, boolean fallback) {
        Module.Setting setting = setting(module, name);
        return setting == null ? fallback : setting.value >= 0.5;
    }

    private static double number(Module module, String name, double fallback) {
        Module.Setting setting = setting(module, name);
        return setting == null ? fallback : setting.value;
    }

    private static String mode(Module module, String name, String fallback) {
        Module.Setting setting = setting(module, name);
        if (setting == null || setting.modes.length == 0) return fallback;
        int index = Math.max(0, Math.min(setting.modes.length - 1, (int) setting.value));
        return setting.modes[index];
    }

    private static Module.Setting setting(Module module, String name) {
        return module.settings.stream().filter(s -> s.name.equals(name)).findFirst().orElse(null);
    }

    private static void reset() {
        target = null;
        targetLevel = null;
        nextAttackAt = 0L;
        lastAttackTick = -1;
        wasEnabled = false;
    }
}
