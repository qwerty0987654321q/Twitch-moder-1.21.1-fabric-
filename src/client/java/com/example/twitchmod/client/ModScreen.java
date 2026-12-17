package com.example.twitchmod.client;

import com.example.twitchmod.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ModScreen extends Screen {
    private static final int W = 310, H = 226;
    private NbtCompound data;
    private String feedback = "";
    private final List<ButtonWidget> verdicts = new ArrayList<>();
    private ButtonWidget start, shop, store, back;
    private final List<ButtonWidget> items = new ArrayList<>();
    private final List<ButtonWidget> goods = new ArrayList<>();
    /** 0 главная, 1 улучшения, 2 предметы */
    private int view;

    public ModScreen(NbtCompound data) {
        super(Text.literal("Панель модератора"));
        this.data = data;
    }

    public void accept(NbtCompound next) {
        data = next;
        if (next.contains("feedback")) feedback = next.getString("feedback");
        refresh();
    }

    @Override
    protected void init() {
        verdicts.clear();
        goods.clear();
        items.clear();
        int x = (width - W) / 2, y = (height - H) / 2;
        String[] labels = {"1 Пропуск", "2 Удалить", "3 Таймаут", "4 Бан"};
        for (int i = 0; i < 4; i++) {
            int action = i + 1;
            verdicts.add(addDrawableChild(ButtonWidget.builder(Text.literal(labels[i]), b -> act(action))
                    .dimensions(x + 6 + i * 75, y + 174, 73, 20).build()));
        }
        start = addDrawableChild(ButtonWidget.builder(Text.literal("Начать смену"), b -> {
            feedback = "";
            act(0);
        }).dimensions(x + 6, y + 200, 98, 20).build());
        shop = addDrawableChild(ButtonWidget.builder(Text.literal("Улучшения"), b -> {
            view = 1;
            refresh();
        }).dimensions(x + 106, y + 200, 98, 20).build());
        store = addDrawableChild(ButtonWidget.builder(Text.literal("Предметы"), b -> {
            view = 2;
            refresh();
        }).dimensions(x + 206, y + 200, 98, 20).build());
        String[] wares = {"Энергетик стримера: 6", "Хайп-ракеты x16: 4", "Жемчуг Края x4: 8",
                "Бейдж (бирка): 5", "Торт на донаты: 3", "Глаз за чатом: 10"};
        for (int i = 0; i < wares.length; i++) {
            int item = i;
            items.add(addDrawableChild(ButtonWidget.builder(Text.literal(wares[i] + " изумр."), b -> act(20 + item))
                    .dimensions(x + 12, y + 50 + i * 20, W - 24, 19).build()));
        }
        for (int i = 0; i < 4; i++) {
            int item = i;
            goods.add(addDrawableChild(ButtonWidget.builder(Text.empty(), b -> act(10 + item))
                    .dimensions(x + 12, y + 50 + i * 23, W - 24, 20).build()));
        }
        back = addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), b -> {
            view = 0;
            refresh();
        }).dimensions(x + 82, y + 200, 147, 20).build());
        refresh();
    }

    private void refresh() {
        if (start == null) return;
        boolean running = data.getBoolean("running");
        if (running) view = 0;
        verdicts.forEach(b -> b.visible = running);
        verdicts.get(0).setMessage(Text.literal(data.getBoolean("report") ? "1 Отклонить" : "1 Пропуск"));
        start.visible = shop.visible = store.visible = !running && view == 0;
        back.visible = view != 0;
        goods.forEach(b -> b.visible = view == 1);
        items.forEach(b -> b.visible = view == 2);
        good(0, "Кофе: +1 сек.", "coffee", 5, (data.getInt("coffee") + 1) * 4);
        good(1, "AutoMod: шанс подсказки +15%", "automod", 3, (data.getInt("automod") + 1) * 8);
        good(2, "Щит: прощает 1 ошибку", "shields", 5, 5);
        good(3, "Прибавка: +3 за смену", "bonus", 3, (data.getInt("bonus") + 1) * 12);
    }

    private void good(int i, String name, String key, int max, int cost) {
        int have = data.getInt(key);
        goods.get(i).setMessage(Text.literal(name + " [" + have + "/" + max + "] "
                + (have >= max ? "макс." : cost + " изумр.")));
        goods.get(i).active = have < max;
    }

    private void act(int action) {
        ClientPlayNetworking.send(new Payloads.Action(action, data.getInt("seq")));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (data.getBoolean("running") && key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4) {
            act(key - GLFW.GLFW_KEY_1 + 1);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        int x = (width - W) / 2, y = (height - H) / 2;
        ctx.fill(x, y, x + W, y + H, 0xF0181820);
        ctx.fill(x, y, x + W, y + 18, 0xFF9146FF);
        if (view == 0) ctx.fill(x + 6, y + 50, x + W - 6, y + 134,
                data.getBoolean("report") && data.getBoolean("running") ? 0xFF4A1F26 : 0xFF26262C);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int x = (width - W) / 2, y = (height - H) / 2, cx = x + W / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, data.getString("title"), cx, y + 5, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, data.getString("profile"), cx, y + 24, 0xBFA8FF);

        if (view != 0) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Изумруды: " + data.getInt("emeralds"), cx, y + 37, 0x55FF55);
        } else if (data.getBoolean("running")) {
            wrapped(ctx, data.getString("hint"), x + 12, y + 138, 0xFFD700);
            ctx.drawCenteredTextWithShadow(textRenderer, data.getString("stats"), cx, y + 37, 0xFFFFFF);
            ctx.drawTextWithShadow(textRenderer, data.getString("name") + ":", x + 12, y + 58, 0x55FFFF);
            ctx.drawTextWithShadow(textRenderer, data.getString("count"), x + W - 42, y + 58, 0x888888);
            wrapped(ctx, data.getString("text"), x + 12, y + 74, 0xFFFFFF);
            int bar = (int) ((W - 24) * data.getFloat("time"));
            ctx.fill(x + 12, y + 126, x + 12 + bar, y + 130, 0xFF00E676);
        } else {
            wrapped(ctx, "Правила: капс, флуд, реклама, спойлеры, политика, личные данные: УДАЛИТЬ. "
                    + "Оскорбления и подстрекательство: ТАЙМАУТ. "
                    + "Скам, боты, угрозы, деанон, обход бана: БАН.", x + 12, y + 58, 0xDDDDDD);
            ctx.drawCenteredTextWithShadow(textRenderer, data.getString("next"), cx, y + 118, 0xFF88FF);
            ctx.drawCenteredTextWithShadow(textRenderer, data.getString("summary"), cx, y + 140, 0xFFD700);
        }
        wrapped(ctx, feedback, x + 12, view != 0 ? y + 176 : y + 152, 0xFFFFFF);
    }

    private void wrapped(DrawContext ctx, String text, int x, int y, int color) {
        for (OrderedText line : textRenderer.wrapLines(Text.literal(text), W - 24)) {
            ctx.drawTextWithShadow(textRenderer, line, x, y, color);
            y += 10;
        }
    }

    @Override
    public void removed() {
        if (ClientPlayNetworking.canSend(Payloads.Action.ID)) act(5);
    }

    @Override
    public boolean shouldPause() { return false; }
}
