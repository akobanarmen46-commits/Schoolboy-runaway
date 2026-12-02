package ru.schoolboyrunaway.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.schoolboyrunaway.network.EditorActionPacket;
import ru.schoolboyrunaway.network.NetworkHandler;

public final class RunawayScreen extends Screen {
    private Page page = Page.HOME;
    private final List<EditBox> settingFields = new ArrayList<>();
    private final List<String> settingKeys = new ArrayList<>();

    private enum Page {
        HOME, ROLES, CHOICES, DIALOGUES, AMBIENT, INTERACTION, ROUTES
    }

    public RunawayScreen() {
        super(Component.literal("Schoolboy Runaway"));
    }

    @Override
    protected void init() {
        clearWidgets();
        settingFields.clear();
        settingKeys.clear();
        switch (page) {
            case HOME -> initHome();
            case ROLES -> initRoles();
            case CHOICES -> initChoices();
            case DIALOGUES -> initDialogues();
            case AMBIENT -> initAmbient();
            case INTERACTION -> initInteraction();
            case ROUTES -> initRoutes();
        }
    }

    private void initHome() {
        int x = width / 2 - 100;
        int y = height / 2 - 42;
        addRenderableWidget(Button.builder(Component.literal("Пуск / стоп"), ignored -> send("game", ""))
                .bounds(x, y - 28, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), ignored -> onClose())
                .bounds(x + 102, y - 28, 98, 20).build());
        addRenderableWidget(button(x, y, "Роли игроков", () -> open(Page.ROLES)));
        addRenderableWidget(button(x, y + 27, "Выборы родителей", () -> open(Page.CHOICES)));
        addRenderableWidget(button(x, y + 54, "Диалоги действий", () -> open(Page.DIALOGUES)));
        addRenderableWidget(button(x, y + 81, "Случайные реплики", () -> open(Page.AMBIENT)));
        addRenderableWidget(button(x, y + 108, "Слух, зрение, жизни", () -> open(Page.INTERACTION)));
        addRenderableWidget(button(x, y + 135, "Маршруты и звонок", () -> open(Page.ROUTES)));
    }

    private void initRoles() {
        int center = width / 2;
        addBackButton();
        addRenderableWidget(button(center - 155, 75, "Сменить роль игрока", () -> {
            String name = getField(0);
            if (!name.isBlank()) send("cycle_role", name.trim());
        }));
        addField(center - 155, 48, 310, 20, "Ник игрока", "player_name");
        addRenderableWidget(button(center - 155, 108, "Выдать палочку редактора", () -> {
            if (!getField(0).isBlank()) send("give", getField(0).trim() + "|editor");
        }));
        addRenderableWidget(button(center + 5, 108, "Выдать палочку маршрута", () -> {
            if (!getField(0).isBlank()) send("give", getField(0).trim() + "|route");
        }));
        addRenderableWidget(button(center - 155, 135, "Сохранить домашнюю точку", () -> {
            if (!getField(0).isBlank()) send("sethome", getField(0).trim());
        }));
        addField(center - 155, 163, 68, 20, "3", "lives");
        addRenderableWidget(button(center - 79, 163, "Установить жизни", () -> {
            if (!getField(0).isBlank()) send("set_lives", getField(0).trim() + "|" + getField(1));
        }));
        addHelp(198,
                "Нажимайте «Сменить роль», чтобы пройти по кругу: без роли → отец → мать → дедушка → ребёнок.",
                "Чтобы исключить роль, переключите игрока обратно на «нет роли».",
                "Домашнюю точку задайте, стоя у кровати, кухни или дивана; игрок должен быть онлайн.");
    }

    private void initChoices() {
        int center = width / 2;
        addBackButton();
        addField(center - 150, 50, 300, 20, "Роль: father / mother / grandfather", "role");
        addField(center - 150, 76, 300, 20, "Ключ, например: father_tea", "id");
        addField(center - 150, 102, 300, 20, "Название выбора", "label");
        addField(center - 150, 128, 300, 20, "Место назначения", "destination");
        addField(center - 150, 154, 300, 20, "Ключ маршрута", "route");
        addRenderableWidget(button(center - 100, 183, "Добавить выбор", () -> {
            String payload = String.join("|", getField(0), getField(1), getField(2), getField(3), getField(4));
            send("add_choice", payload);
        }));
        addHelp(220,
                "Выбор будет появляться у родителя в случайном порядке по общему интервалу.",
                "Привяжите к нему маршрут с таким же ключом через вкладку «Маршруты».",
                "Готовые варианты: туалет, спальня, детская, улица и кухня — для отца, матери и дедушки.");
    }

    private void initDialogues() {
        int center = width / 2;
        addBackButton();
        addField(center - 150, 52, 300, 20, "Роль: father / mother / grandfather", "role");
        addField(center - 150, 80, 300, 20, "Ключ выбора, например: toilet", "choice_id");
        addField(center - 150, 108, 300, 20, "Текст реплики", "dialogue");
        addRenderableWidget(button(center - 100, 138, "Добавить диалог", () -> {
            send("add_dialog", String.join("|", getField(0), getField(1), getField(2)));
        }));
        addHelp(193,
                "Новые фразы добавляются к случайно выбранным базовым диалогам для указанного действия.",
                "Пример: father | toilet | Что-то мне приспичило в туалет.");
    }

    private void initAmbient() {
        int center = width / 2;
        addBackButton();
        addField(center - 150, 48, 300, 20, "Роль: father / mother / grandfather", "role");
        addField(center - 150, 74, 145, 20, "От секунд", "min");
        addField(center + 5, 74, 145, 20, "До секунд", "max");
        addField(center - 150, 100, 300, 20, "Случайная реплика", "line");
        addRenderableWidget(button(center - 100, 130, "Добавить реплику", () -> {
            send("add_ambient", String.join("|", getField(0), getField(1), getField(2), getField(3)));
        }));
        addHelp(185,
                "Пауза выбирается заново после каждой реплики. Для отца по умолчанию есть «Ну бей, бей!» и другие фразы.",
                "Секунды задаются целыми числами; интервал до должен быть не меньше интервала от.");
    }

    private void initInteraction() {
        int center = width / 2;
        addBackButton();
        String[][] values = {
                {"decision_min", "30", "Мин. интервал выбора"},
                {"decision_max", "45", "Макс. интервал выбора"},
                {"hearing", "3", "Слух, блоки"},
                {"sight", "12", "Дальность взгляда"},
                {"chase", "45", "Погоня, секунд"},
                {"lives", "3", "Жизни ребёнка"},
                {"return_delay", "10", "Пауза перед возвратом"},
                {"ambient_min", "12", "Мин. пауза реплик"},
                {"ambient_max", "30", "Макс. пауза реплик"},
                {"highlight", "5", "Подсветка, секунд"}
        };
        int row = 0;
        for (String[] value : values) {
            int column = row % 2;
            int y = 48 + (row / 2) * 39;
            int x = center - 218 + column * 225;
            addField(x, y, 80, 20, value[1], value[0]);
            settingFields.add((EditBox) children().get(children().size() - 1));
            settingKeys.add(value[0]);
            addString(Component.literal(value[2]), x + 88, y + 5, 0xFFE9E4D6);
            row++;
        }
        addRenderableWidget(button(center - 100, 255, "Сохранить параметры", () -> {
            for (int i = 0; i < settingFields.size(); i++) {
                send("set_setting", settingKeys.get(i) + "|" + settingFields.get(i).getValue());
            }
        }));
        addHelp(300,
                "Родитель слышит ребёнка без шифта в указанном радиусе, только если они находятся на одном этаже.",
                "Погоня начинается при прямом наведении на ребёнка: стены блокируют обзор.",
                "Личная жизнь каждого ребёнка уменьшается после удара родителя пустой рукой.");
    }

    private void initRoutes() {
        int center = width / 2;
        addBackButton();
        addField(center - 150, 52, 300, 20, "Ключ маршрута: father_toilet", "route_key");
        addRenderableWidget(button(center - 100, 82, "Выбрать маршрут", () -> {
            String route = getField(0).trim();
            if (!route.isBlank()) send("select_route", route);
        }));
        addHelp(125,
                "1. Выберите ключ маршрута и нажмите кнопку.",
                "2. Палочкой маршрута щёлкайте по блокам-точкам от дома к месту назначения.",
                "3. Возврат проходит по этим же точкам в обратном порядке.",
                "4. Shift + клик по блоку звонка связывает звонок с выбранным маршрутом.",
                "Задайте домашние точки игроков командой /runaway sethome после назначения ролей.");
    }

    private void addBackButton() {
        addRenderableWidget(button(14, 14, "← Меню", () -> open(Page.HOME)));
    }

    private void addField(int x, int y, int width, int height, String hint, String name) {
        EditBox field = new EditBox(font, x, y, width, height, Component.literal(name));
        field.setHint(Component.literal(hint));
        addRenderableWidget(field);
    }

    private void addHelp(int y, String... lines) {
        for (int i = 0; i < lines.length; i++) {
            addString(Component.literal(lines[i]), width / 2 - 220, y + i * 15, 0xFFC9C3B5);
        }
    }

    private void addString(Component text, int x, int y, int color) {
        // Drawn in render() to keep the page's helper text crisp at every window size.
        staticLabels.add(new Label(text, x, y, color));
    }

    private final List<Label> staticLabels = new ArrayList<>();

    private record Label(Component text, int x, int y, int color) {
    }

    private Button button(int x, int y, String label, Runnable action) {
        return Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(x, y, 200, 20)
                .build();
    }

    private void open(Page next) {
        page = next;
        staticLabels.clear();
        rebuildWidgets();
    }

    private String getField(int index) {
        int found = 0;
        for (var child : children()) {
            if (child instanceof EditBox editBox) {
                if (found++ == index) return editBox.getValue();
            }
        }
        return "";
    }

    private void send(String action, String payload) {
        NetworkHandler.CHANNEL.sendToServer(new EditorActionPacket(action, payload));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int panelWidth = Math.min(500, width - 24);
        int panelLeft = (width - panelWidth) / 2;
        int panelTop = 25;
        int panelBottom = Math.min(height - 24, 390);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelBottom, 0xEE171B23);
        graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFE5B65A);
        graphics.drawString(font, "SCHOOLBOY RUNAWAY  /  " + pageTitle(), panelLeft + 18, panelTop + 13, 0xFFFFE6B5);
        for (Label label : staticLabels) {
            graphics.drawString(font, label.text(), label.x(), label.y(), label.color(), false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private String pageTitle() {
        return switch (page) {
            case HOME -> "ПАНЕЛЬ РЕЖИССЁРА";
            case ROLES -> "РОЛИ ИГРОКОВ";
            case CHOICES -> "ВЫБОРЫ РОДИТЕЛЕЙ";
            case DIALOGUES -> "ДИАЛОГИ ДЕЙСТВИЙ";
            case AMBIENT -> "СЛУЧАЙНЫЕ РЕПЛИКИ";
            case INTERACTION -> "ВЗАИМОДЕЙСТВИЕ";
            case ROUTES -> "МАРШРУТЫ";
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
