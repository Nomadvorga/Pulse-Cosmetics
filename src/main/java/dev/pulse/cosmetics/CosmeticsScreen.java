package dev.pulse.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class CosmeticsScreen extends Screen {
    private static final int PAGE_SIZE = 10;

    private final CosmeticCategory category;
    private final int page;

    public CosmeticsScreen(CosmeticCategory category, int page) {
        super(Text.literal("Pulse Cosmetics"));
        this.category = category;
        this.page = Math.max(0, page);
    }

    @Override
    protected void init() {
        int margin = 10;
        int gap = 4;
        int catCount = CosmeticCategory.values().length;
        int tabW = Math.max(42, (width - margin * 2 - gap * (catCount - 1)) / catCount);
        int x = margin;

        for (CosmeticCategory cat : CosmeticCategory.values()) {
            String label = cat == category ? "§e" + cat.title() : cat.title();
            addDrawableChild(ButtonWidget.builder(Text.literal(label), b ->
                    client.setScreen(new CosmeticsScreen(cat, 0))
            ).dimensions(x, 24, tabW, 20).build());
            x += tabW + gap;
        }

        List<CosmeticEntry> list = CosmeticCatalog.byCategory(category);
        int pageCount = Math.max(1, (list.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.min(page, pageCount - 1);
        int from = safePage * PAGE_SIZE;
        int to = Math.min(list.size(), from + PAGE_SIZE);

        int cardGap = 8;
        int cardW = Math.min(270, (width - 30 - cardGap) / 2);
        int startX = (width - (cardW * 2 + cardGap)) / 2;
        int startY = 66;

        for (int i = from; i < to; i++) {
            CosmeticEntry entry = list.get(i);
            int local = i - from;
            int col = local % 2;
            int row = local / 2;
            int bx = startX + col * (cardW + cardGap);
            int by = startY + row * 26;

            boolean selected = CosmeticSelection.isSelected(entry);
            String prefix = selected ? "§a✓ §f" : "";
            Text label = Text.literal(prefix + entry.name());

            addDrawableChild(ButtonWidget.builder(label, b -> {
                CosmeticSelection.toggle(entry);
                client.setScreen(new CosmeticsScreen(category, safePage));
            }).dimensions(bx, by, cardW, 20).build());
        }

        int bottomY = Math.min(height - 30, startY + 5 * 26 + 12);

        if (safePage > 0) {
            addDrawableChild(ButtonWidget.builder(Text.literal("← Назад"), b ->
                    client.setScreen(new CosmeticsScreen(category, safePage - 1))
            ).dimensions(startX, bottomY, 90, 20).build());
        }

        if (safePage + 1 < pageCount) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Дальше →"), b ->
                    client.setScreen(new CosmeticsScreen(category, safePage + 1))
            ).dimensions(startX + cardW * 2 + cardGap - 90, bottomY, 90, 20).build());
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Снять " + category.title()), b -> {
            CosmeticSelection.clear(category);
            client.setScreen(new CosmeticsScreen(category, safePage));
        }).dimensions(width / 2 - 65, bottomY, 130, 20).build());

        boolean showOther = CosmeticDisplaySettings.showOther(category);
        addDrawableChild(ButtonWidget.builder(Text.literal((showOther ? "§a✓ " : "§c✕ ")
                + "Чужие " + otherLabel(category) + ": " + (showOther ? "видны" : "скрыты")), b -> {
            CosmeticDisplaySettings.toggleOther(category);
            client.setScreen(new CosmeticsScreen(category, safePage));
        }).dimensions(width / 2 - 90, bottomY + 24, 180, 20).build());

        if (category == CosmeticCategory.GRAFFITI) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Очиститель граффити"), b -> {
                GraffitiManager.beginRemoval();
                close();
            }).dimensions(width / 2 - 80, bottomY + 48, 160, 20).build());
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), b -> close())
                .dimensions(width / 2 - 45, height - 25, 90, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Do not call Screen#renderBackground here. It starts Minecraft's blur
        // pass, and shader/modded clients can already have that pass active
        // while this menu is opened, causing "Can't blur more than once".
        // A plain translucent overlay is stable on every renderer.
        context.fill(0, 0, width, height, 0xB0000000);

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal("§6§lPulse Cosmetics §7— J"),
                width / 2, 8, 0xFFFFFF);

        int count = CosmeticCatalog.byCategory(category).size();
        int pageCount = Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.min(page, pageCount - 1);

        context.drawCenteredTextWithShadow(textRenderer,
                Text.literal(category.title() + " §7(" + count + ")   Страница " + (safePage + 1) + "/" + pageCount),
                width / 2, 50, 0xFFFFFF);

        super.render(context, mouseX, mouseY, delta);

        if (category == CosmeticCategory.GRAFFITI) {
            context.drawCenteredTextWithShadow(textRenderer,
                    Text.literal("§7Выберите граффити, наведите на блок и нажмите ПКМ. Для удаления используйте очиститель."),
                    width / 2, height - 40, 0xAAAAAA);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        MinecraftClient.getInstance().setScreen(null);
    }

    private static String otherLabel(CosmeticCategory category) {
        return switch (category) {
            case WINGS -> "крылья";
            case CAPE -> "плащи";
            case HAT -> "головы";
            case BODYWEAR -> "на теле";
            case PET -> "петы";
            case GRAFFITI -> "граффити";
        };
    }
}
