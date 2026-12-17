package com.example.twitchmod;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import java.util.*;

public final class Game {
    public static final int START = 0, QUIT = 5, BUY = 10, BUY_ITEM = 20;
    private static final int TOTAL = 30, RAID_FROM = 14, RAID_TO = 21;
    private static final String[] NAMES = {"kotik_228", "CreeperFan", "Masha_live", "xX_Steve_Xx",
            "borsch", "PixelDed", "Lisa4ka", "NoName777", "redstone_pro", "Pelmen"};
    private static final Random RANDOM = new Random();
    private static final Map<UUID, Shift> SHIFTS = new HashMap<>();

    private static class Shift {
        List<Messages> deck = new ArrayList<>(Messages.ALL);
        List<Messages> reports = new ArrayList<>(Reports.ALL);
        Messages current;
        boolean report;
        int reportIndex, untilReport = 3 + RANDOM.nextInt(4);
        String hint = "";
        int index, ticks, maxTicks, score, combo, correct;
        int trust = 70, viewers = 100;
        String name;
    }

    public static void clear(UUID id) { SHIFTS.remove(id); }
    public static void clearAll() { SHIFTS.clear(); }

    private static final int XP_PER_LEVEL = 150;

    private static int level(int xp) {
        return 1 + xp / XP_PER_LEVEL;
    }

    /** Выдаёт все ещё не полученные награды. Возвращает название последней или null. */
    private static String reward(ServerPlayerEntity player) {
        Progress progress = Progress.of(player.server);
        Progress.Entry e = progress.get(player.getUuid());
        String last = null;
        while (e.claimed < Math.min(level(e.xp), Loot.MAX_LEVEL)) {
            e.claimed++;
            player.getInventory().offerOrDrop(Loot.reward(player, e.claimed));
            last = Loot.rewardName(e.claimed);
            progress.markDirty();
        }
        return last;
    }

    public static void open(ServerPlayerEntity player) {
        reward(player);
        NbtCompound n = base(player, "Нажми «Начать смену»");
        n.putBoolean("open", true);
        send(player, n);
    }

    public static void handle(ServerPlayerEntity player, int action, int seq) {
        Shift s = SHIFTS.get(player.getUuid());
        if (action == START && s == null) {
            s = new Shift();
            Collections.shuffle(s.deck, RANDOM);
            Collections.shuffle(s.reports, RANDOM);
            SHIFTS.put(player.getUuid(), s);
            next(player, s);
            update(player, s, "Смена началась!");
        } else if (action >= 1 && action <= 4 && s != null && seq == s.index) {
            judge(player, s, action);
        } else if (action == QUIT) {
            SHIFTS.remove(player.getUuid());
        } else if (action >= BUY_ITEM && s == null) {
            buyItem(player, action - BUY_ITEM);
        } else if (action >= BUY && s == null) {
            buy(player, action - BUY);
        }
    }

    public static void tick(ServerPlayerEntity player) {
        Shift s = SHIFTS.get(player.getUuid());
        if (s == null) return;
        if (--s.ticks <= 0) judge(player, s, 0);
        else if (s.ticks % 10 == 0) update(player, s, null);
    }

    private static boolean raid(Shift s) {
        return s.index >= RAID_FROM && s.index <= RAID_TO;
    }

    private static void next(ServerPlayerEntity player, Shift s) {
        s.index++;
        Progress.Entry e = Progress.of(player.server).get(player.getUuid());
        String user = NAMES[RANDOM.nextInt(NAMES.length)];
        s.report = --s.untilReport <= 0;
        if (s.report) {
            s.untilReport = 4 + RANDOM.nextInt(4);
            s.current = s.reports.get(s.reportIndex++ % s.reports.size());
            String from = NAMES[RANDOM.nextInt(NAMES.length)];
            while (from.equals(user)) from = NAMES[RANDOM.nextInt(NAMES.length)];
            s.name = "РЕПОРТ: " + from + " на " + user;
            sound(player, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP);
        } else {
            s.current = s.deck.get(s.index - 1);
            s.name = user;
        }
        s.hint = RANDOM.nextInt(100) < e.automod * 15
                ? "AutoMod советует: " + verdictName(s.current.verdict(), s.report) : "";
        int seconds = (s.report ? 18 : raid(s) ? 7 : 11) + e.coffee;
        s.ticks = s.maxTicks = seconds * 20;
    }

    private static void judge(ServerPlayerEntity player, Shift s, int action) {
        Messages m = s.current;
        String feedback;
        if (action == m.verdict()) {
            s.correct++;
            s.combo++;
            int gain = 100 + Math.min(s.combo, 10) * 10 + s.ticks / 10;
            if (s.report) gain *= 2;
            s.score += gain;
            s.trust = Math.min(100, s.trust + 3);
            s.viewers += 5 + s.combo;
            feedback = "§aВерно! +" + gain + " (" + m.reason() + ")";
            sound(player, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP);
        } else {
            Progress progress = Progress.of(player.server);
            Progress.Entry e = progress.get(player.getUuid());
            boolean shield = e.shields > 0;
            if (shield) {
                e.shields--;
                progress.markDirty();
            }
            s.combo = 0;
            boolean tooHarsh = action > m.verdict();
            if (!shield) s.trust -= tooHarsh ? 12 : 9;
            s.viewers = Math.max(1, s.viewers - (tooHarsh ? 15 : 10));
            String head = action == 0 ? "Не успел!" : tooHarsh ? "Слишком строго!" : "Слишком мягко!";
            feedback = "§c" + head + " Надо: " + verdictName(m.verdict(), s.report) + " (" + m.reason() + ")"
                    + (shield ? " Щит спас доверие!" : "");
            sound(player, SoundEvents.ENTITY_VILLAGER_NO);
        }

        if (s.trust <= 0) finish(player, s, true, feedback);
        else if (s.index >= TOTAL) finish(player, s, false, feedback);
        else {
            next(player, s);
            update(player, s, feedback);
        }
    }

    private static void finish(ServerPlayerEntity player, Shift s, boolean fired, String last) {
        SHIFTS.remove(player.getUuid());
        Progress progress = Progress.of(player.server);
        Progress.Entry e = progress.get(player.getUuid());
        int pay = fired ? 0 : s.score / 400 + (s.trust >= 90 ? 3 : 0) + e.bonus * 3;
        int before = level(e.xp);
        e.xp += s.correct * 10;
        e.best = Math.max(e.best, s.score);
        progress.markDirty();
        if (pay > 0) player.getInventory().offerOrDrop(new ItemStack(Items.EMERALD, pay));

        String title = fired ? "§cСтример снял с тебя меч модератора!" : "§6Смена окончена!";
        NbtCompound n = base(player, title);
        n.putString("feedback", last);
        n.putString("summary", "Верно: " + s.correct + "/" + s.index + "  Очки: " + s.score
                + "  Изумруды: " + pay);
        String got = reward(player);
        if (got != null) n.putString("feedback", "§dНаграда за уровень: " + got + "!");
        else if (level(e.xp) > before) n.putString("feedback", "§bНовый уровень: " + level(e.xp) + "!");
        send(player, n);
    }

    /** 0 кофе, 1 AutoMod, 2 щит, 3 прибавка */
    private static void buy(ServerPlayerEntity player, int item) {
        if (item < 0 || item > 3) return;
        Progress progress = Progress.of(player.server);
        Progress.Entry e = progress.get(player.getUuid());
        int level = switch (item) {
            case 0 -> e.coffee;
            case 1 -> e.automod;
            case 2 -> e.shields;
            default -> e.bonus;
        };
        int[] max = {5, 3, 5, 3};
        if (level >= max[item]) {
            send(player, base(player, "Уже максимум"));
            return;
        }
        int cost = switch (item) {
            case 0 -> (level + 1) * 4;
            case 1 -> (level + 1) * 8;
            case 2 -> 5;
            default -> (level + 1) * 12;
        };
        if (!pay(player, cost)) return;
        switch (item) {
            case 0 -> e.coffee++;
            case 1 -> e.automod++;
            case 2 -> e.shields++;
            default -> e.bonus++;
        }
        progress.markDirty();
        send(player, base(player, "§aКуплено!"));
    }

    private static boolean pay(ServerPlayerEntity player, int cost) {
        if (player.getInventory().count(Items.EMERALD) < cost) {
            send(player, base(player, "§cНужно изумрудов: " + cost));
            return false;
        }
        int left = cost;
        for (int i = 0; i < player.getInventory().size() && left > 0; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (stack.isOf(Items.EMERALD)) {
                int take = Math.min(left, stack.getCount());
                stack.decrement(take);
                left -= take;
            }
        }
        return true;
    }

    private static void buyItem(ServerPlayerEntity player, int item) {
        if (item < 0 || item > 5 || !pay(player, Loot.price(item))) return;
        player.getInventory().offerOrDrop(Loot.goods(item));
        send(player, base(player, "§aКуплено!"));
    }

    private static NbtCompound base(ServerPlayerEntity player, String title) {
        Progress.Entry e = Progress.of(player.server).get(player.getUuid());
        int level = level(e.xp);
        String rank = level >= 100 ? "Властелин чата" : level >= 75 ? "Титан модерации"
                : level >= 50 ? "Хранитель платформы" : level >= 30 ? "Бог модерации" : level >= 20 ? "Админ"
                : level >= 10 ? "Легенда чата" : level >= 7 ? "Главный модер"
                : level >= 4 ? "Модератор" : "Стажёр";
        NbtCompound n = new NbtCompound();
        n.putString("title", title);
        n.putString("profile", "Ур. " + level + " " + rank + " | XP " + e.xp % XP_PER_LEVEL
                + "/" + XP_PER_LEVEL + " | Рекорд " + e.best);
        n.putString("next", e.claimed >= Loot.MAX_LEVEL ? "Все награды получены!"
                : "Ур. " + (e.claimed + 1) + ": " + Loot.rewardName(e.claimed + 1));
        n.putInt("coffee", e.coffee);
        n.putInt("automod", e.automod);
        n.putInt("shields", e.shields);
        n.putInt("bonus", e.bonus);
        n.putInt("emeralds", player.getInventory().count(Items.EMERALD));
        return n;
    }

    private static void update(ServerPlayerEntity player, Shift s, String feedback) {
        Messages m = s.current;
        NbtCompound n = base(player, raid(s) ? "§dРЕЙД! Чат ускорился" : "Стрим в эфире");
        n.putBoolean("running", true);
        n.putBoolean("report", s.report);
        n.putString("hint", s.hint);
        n.putInt("seq", s.index);
        n.putString("name", s.name);
        n.putString("text", m.text());
        n.putFloat("time", (float) s.ticks / s.maxTicks);
        n.putString("stats", "Доверие " + s.trust + "%  Зрители " + s.viewers
                + "  Очки " + s.score + "  x" + s.combo);
        n.putString("count", s.index + "/" + TOTAL);
        if (feedback != null) n.putString("feedback", feedback);
        send(player, n);
    }

    private static String verdictName(int v, boolean report) {
        return switch (v) {
            case 1 -> report ? "отклонить" : "пропустить";
            case 2 -> "удалить";
            case 3 -> "таймаут";
            default -> "бан";
        };
    }

    private static void sound(ServerPlayerEntity p, net.minecraft.sound.SoundEvent sound) {
        p.playSoundToPlayer(sound, SoundCategory.PLAYERS, 0.6f, 1f);
    }

    private static void send(ServerPlayerEntity player, NbtCompound n) {
        ServerPlayNetworking.send(player, new Payloads.State(n));
    }
}
