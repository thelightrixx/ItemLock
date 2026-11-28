package de.lightrixx.itemlock.paper.command;

import java.util.List;

/** Aus scripts/project.json erzeugt; mit sync-standard.py aktualisieren. */
public final class BefehlsKatalog {
    private BefehlsKatalog() { }
    public static final String WURZEL = "itemlock";
    public static final List<FamilienBefehle.Eintrag> EINTRAEGE = List.of(
            new FamilienBefehle.Eintrag("help", "help [Seite]", List.of("itemlock.help"), List.of(), false, 0, 1, List.of("help"), List.of("hilfe")),
            new FamilienBefehle.Eintrag("version", "version", List.of("itemlock.version"), List.of(), false, 0, 0, List.of("version"), List.of()),
            new FamilienBefehle.Eintrag("list", "list [Seite]", List.of("itemlock.view"), List.of(), false, 0, 1, List.of("list"), List.of("liste")),
            new FamilienBefehle.Eintrag("info", "info <Itemtyp|hand>", List.of("itemlock.view"), List.of(), false, 1, 1, List.of("info"), List.of()),
            new FamilienBefehle.Eintrag("menu", "menu [Suche]", List.of("itemlock.manage"), List.of(), true, 0, 9999, List.of("menu"), List.of("menue", "menü", "gui")),
            new FamilienBefehle.Eintrag("lock", "lock [Itemtyp|hand] [Dauer] [Grund]", List.of("itemlock.manage"), List.of(), false, 0, 9999, List.of("lock"), List.of("sperren")),
            new FamilienBefehle.Eintrag("unlock", "unlock [Itemtyp|hand]", List.of("itemlock.manage"), List.of(), false, 0, 1, List.of("unlock"), List.of("entsperren", "freigeben")),
            new FamilienBefehle.Eintrag("extend", "extend <Itemtyp|hand> <Dauer>", List.of("itemlock.manage"), List.of(), false, 2, 2, List.of("extend"), List.of("verlaengern", "verlängern")),
            new FamilienBefehle.Eintrag("preset", "preset <list|show|apply|release|confirm|cancel> [Vorlage] [Dauer]", List.of(), List.of("itemlock.view", "itemlock.manage"), false, 1, 3, List.of("preset"), List.of("vorlage", "vorlagen")),
            new FamilienBefehle.Eintrag("reload", "reload", List.of("itemlock.reload"), List.of(), false, 0, 0, List.of("reload"), List.of()),
            new FamilienBefehle.Eintrag("diagnostics", "diagnostics", List.of("itemlock.diagnostics"), List.of(), false, 0, 0, List.of("diagnostics"), List.of()),
            new FamilienBefehle.Eintrag("update", "update [status|check|apply confirm]", List.of("itemlock.update"), List.of(), false, 0, 2, List.of("update"), List.of()));
}
