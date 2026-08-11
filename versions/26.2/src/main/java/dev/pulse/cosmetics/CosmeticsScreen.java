package dev.pulse.cosmetics;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CosmeticsScreen extends Screen {
    private static final int PAGE_SIZE = 10;

    private final CosmeticCategory category;
    private final int page;

    public CosmeticsScreen(CosmeticCategory category, int page) {
        super(Component.literal("Pulse Cosmetics"));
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
            addRenderableWidget(Button.builder(Component.literal(label), b ->
                    minecraft.gui.setScreen(new CosmeticsScreen(cat, 0))
            ).bounds(x, 24, tabW, 20).build());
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
            Component label = Component.literal(prefix + entry.name());

            addRenderableWidget(Button.builder(label, b -> {
                CosmeticSelection.toggle(entry);
                minecraft.gui.setScreen(new CosmeticsScreen(category, safePage));
            }).bounds(bx, by, cardW, 20).build());
        }

        int bottomY = Math.min(height - 30, startY + 5 * 26 + 12);

        if (safePage > 0) {
            addRenderableWidget(Button.builder(Component.literal("← Назад"), b ->
                    minecraft.gui.setScreen(new CosmeticsScreen(category, safePage - 1))
            ).bounds(startX, bottomY, 90, 20).build());
        }

        if (safePage + 1 < pageCount) {
            addRenderableWidget(Button.builder(Component.literal("Дальше →"), b ->
                    minecraft.gui.setScreen(new CosmeticsScreen(category, safePage + 1))
            ).bounds(startX + cardW * 2 + cardGap - 90, bottomY, 90, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Снять " + category.title()), b -> {
            CosmeticSelection.clear(category);
            minecraft.gui.setScreen(new CosmeticsScreen(category, safePage));
        }).bounds(width / 2 - 65, bottomY, 130, 20).build());

        boolean showOther = CosmeticDisplaySettings.showOther(category);
        addRenderableWidget(Button.builder(Component.literal((showOther ? "§a✓ " : "§c✕ ")
                + "Чужие " + otherLabel(category) + ": " + (showOther ? "видны" : "скрыты")), b -> {
            CosmeticDisplaySettings.toggleOther(category);
            minecraft.gui.setScreen(new CosmeticsScreen(category, safePage));
        }).bounds(width / 2 - 90, bottomY + 24, 180, 20).build());

        if (category == CosmeticCategory.GRAFFITI) {
            addRenderableWidget(Button.builder(Component.literal("Очиститель граффити"), b -> {
                GraffitiManager.beginRemoval();
                onClose();
            }).bounds(width / 2 - 80, bottomY + 48, 160, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal("Готово"), b -> onClose())
                .bounds(width / 2 - 45, height - 25, 90, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        // Do not call Screen#renderBackground here. It starts Minecraft's blur
        // pass, and shader/modded clients can already have that pass active
        // while this menu is opened, causing "Can't blur more than once".
        // A plain translucent overlay is stable on every renderer.
        context.fill(0, 0, width, height, 0xB0000000);

        context.centeredText(font,
                Component.literal("§6§lPulse Cosmetics §7— J"),
                width / 2, 8, 0xFFFFFF);

        int count = CosmeticCatalog.byCategory(category).size();
        int pageCount = Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
        int safePage = Math.min(page, pageCount - 1);

        context.centeredText(font,
                Component.literal(category.title() + " §7(" + count + ")   Страница " + (safePage + 1) + "/" + pageCount),
                width / 2, 50, 0xFFFFFF);

        super.extractRenderState(context, mouseX, mouseY, delta);

        if (category == CosmeticCategory.GRAFFITI) {
            context.centeredText(font,
                    Component.literal("§7Выберите граффити, наведите на блок и нажмите ПКМ. Для удаления используйте очиститель."),
                    width / 2, height - 40, 0xAAAAAA);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(null);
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
