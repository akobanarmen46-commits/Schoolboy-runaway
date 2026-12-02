package ru.schoolboyrunaway.content;

import java.util.List;
import ru.schoolboyrunaway.world.Role;
import ru.schoolboyrunaway.world.RunawayData;

public final class DefaultContent {
    private DefaultContent() {
    }

    public static void seed(RunawayData data) {
        seedDecisions(data);
        seedAmbient(data);
    }

    public static void seedDecisions(RunawayData data) {
        data.decisions.clear();
        add(data, Role.FATHER, "toilet", "Сходить в туалет", "туалет", "father_toilet",
                "Что-то мне приспичило в туалет.", "Сейчас отойду ненадолго.", "Пожалуй, загляну в уборную.",
                "Надо бы проверить, всё ли там в порядке.", "Вернусь через минуту, схожу в туалет.");
        add(data, Role.FATHER, "bedroom", "Зайти в спальню", "спальня", "father_bedroom",
                "Пойду посмотрю, не оставил ли я там очки.", "В спальне кое-что надо проверить.", "На минутку загляну в комнату.",
                "Кажется, я забыл там телефон.", "Схожу-ка проверю спальню.");
        add(data, Role.FATHER, "check_child", "Проверить ребёнка", "детская", "father_check_child",
                "Что-то тихо. Пойду проверю, чем занят ребёнок.", "Надо заглянуть в детскую.", "Посмотрю, всё ли спокойно.",
                "Пойду проверю уроки.", "Что-то мне подсказывает, надо проведать ребёнка.");
        add(data, Role.FATHER, "outside", "Выйти во двор", "улица", "father_outside",
                "Проверю, закрыты ли ворота.", "Пойду гляну, что там на улице.", "Надо на минуту выйти во двор.",
                "Проверю, не оставил ли я инструменты снаружи.", "Выйду подышать и сразу вернусь.");
        add(data, Role.FATHER, "kitchen", "Зайти на кухню", "кухня", "father_kitchen",
                "Пойду возьму что-нибудь попить.", "На кухне, кажется, чайник закипел.", "Загляну за перекусом.",
                "Проверю, не остался ли свет на кухне.", "Схожу на кухню, очень хочется воды.");

        add(data, Role.MOTHER, "toilet", "Сходить в туалет", "туалет", "mother_toilet",
                "Что-то мне приспичило в туалет.", "На минутку отойду в уборную.", "Пожалуй, схожу в туалет.",
                "Надо проверить, есть ли там полотенца.", "Сейчас вернусь, только загляну в уборную.");
        add(data, Role.MOTHER, "bedroom", "Зайти в спальню", "спальня", "mother_bedroom",
                "Пойду возьму в спальне тёплую кофту.", "Кажется, я забыла телефон в комнате.", "Надо навести порядок в спальне.",
                "Загляну за вещами и сразу вернусь.", "Что-то я оставила в спальне, проверю.");
        add(data, Role.MOTHER, "check_child", "Проверить ребёнка", "детская", "mother_check_child",
                "Пойду проверю, как там ребёнок.", "Надо узнать, закончены ли уроки.", "Что-то тихо в детской.",
                "Проверю, всё ли в порядке.", "Зайду на минутку проведать ребёнка.");
        add(data, Role.MOTHER, "outside", "Ответить у ворот", "улица", "mother_outside",
                "Кажется, кто-то звонит. Пойду к воротам.", "Сейчас проверю, кто пришёл.", "Надо ответить на звонок у двери.",
                "Пойду посмотрю, что случилось на улице.", "Кто-то у ворот — надо открыть.");
        add(data, Role.MOTHER, "kitchen", "Зайти на кухню", "кухня", "mother_kitchen",
                "Проверю, не убежало ли молоко.", "Пойду поставлю чайник.", "На кухне ещё много дел.",
                "Схожу выключу плиту.", "Пора посмотреть, что там готовится.");

        add(data, Role.GRANDFATHER, "toilet", "Сходить в туалет", "туалет", "grandpa_toilet",
                "Что-то мне приспичило в туалет.", "Схожу в уборную и сразу обратно.", "Надо на минутку отойти.",
                "Пожалуй, загляну в туалет.", "Сейчас вернусь, схожу в уборную.");
        add(data, Role.GRANDFATHER, "bedroom", "Зайти в спальню", "спальня", "grandpa_bedroom",
                "Пойду проверю свои очки.", "Кажется, я оставил газету в комнате.", "Загляну в спальню ненадолго.",
                "Надо взять там свитер.", "Проверю, не забыл ли я лекарства.");
        add(data, Role.GRANDFATHER, "check_child", "Проверить ребёнка", "детская", "grandpa_check_child",
                "Пойду посмотрю, чем занят внук.", "Пора проверить, всё ли спокойно.", "Загляну в детскую.",
                "Уроки уже сделаны? Сейчас проверю.", "Что-то тихо, проведаю ребёнка.");
        add(data, Role.GRANDFATHER, "outside", "Выйти во двор", "улица", "grandpa_outside",
                "Проверю ворота, не скрипят ли.", "Пойду гляну на сад.", "Выйду на крыльцо подышать.",
                "Посмотрю, всё ли на месте во дворе.", "Кажется, кто-то у ворот.");
        add(data, Role.GRANDFATHER, "kitchen", "Зайти на кухню", "кухня", "grandpa_kitchen",
                "Пойду поставлю чайник.", "Проверю, есть ли печенье.", "На кухне, кажется, кто-то оставил свет.",
                "Схожу за кружкой чая.", "Что-то захотелось перекусить.");
    }

    public static void seedAmbient(RunawayData data) {
        data.ambientLines.clear();
        data.ambientLines.addAll(List.of(
                new RunawayData.AmbientLine(Role.FATHER, 12, 30, "Ну бей, бей!"),
                new RunawayData.AmbientLine(Role.FATHER, 15, 35, "Вот это момент!"),
                new RunawayData.AmbientLine(Role.FATHER, 18, 40, "Да как же так, мимо!"),
                new RunawayData.AmbientLine(Role.MOTHER, 15, 36, "Надо бы прибраться после ужина."),
                new RunawayData.AmbientLine(Role.MOTHER, 18, 42, "Кто-нибудь видел мои ключи?"),
                new RunawayData.AmbientLine(Role.MOTHER, 14, 32, "Чайник скоро будет готов."),
                new RunawayData.AmbientLine(Role.GRANDFATHER, 16, 38, "Эх, раньше деревья были выше."),
                new RunawayData.AmbientLine(Role.GRANDFATHER, 20, 45, "Где же мои очки?")
        ));
    }

    private static void add(
            RunawayData data,
            Role actor,
            String id,
            String label,
            String destination,
            String route,
            String... phrases
    ) {
        RunawayData.Decision decision = new RunawayData.Decision(id, actor, label, destination, route);
        decision.dialogues.addAll(List.of(phrases));
        data.decisions.put(actor.id() + "_" + id, decision);
    }
}
