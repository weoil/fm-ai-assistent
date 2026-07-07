package com.github.fmaiassistent.web.ui;

import java.util.List;
import java.util.stream.Stream;

final class PlayerAttributeCatalog {
    static final String TECHNICAL = "Technical";
    static final String GOALKEEPING = "Goalkeeping";
    
    private static final List<AttributeCategory> CATEGORIES = List.of(
            new AttributeCategory(TECHNICAL, 10, List.of(
                    attr("crossing", "attr.crossing"),
                    attr("dribbling", "attr.dribbling"),
                    attr("finishing", "attr.finishing"),
                    attr("first_touch", "attr.firstTouch"),
                    attr("heading", "attr.heading"),
                    attr("long_shots", "attr.longShots"),
                    attr("marking", "attr.marking"),
                    attr("passing", "attr.passing"),
                    attr("tackling", "attr.tackling"),
                    attr("technique", "attr.technique"))),
            new AttributeCategory("Set Pieces", 20, List.of(
                    attr("corners", "attr.corners"),
                    attr("free_kicks", "attr.freeKicks"),
                    attr("long_throws", "attr.longThrows"),
                    attr("penalties", "attr.penalties"))),
            new AttributeCategory("Mental", 30, List.of(
                    attr("aggression", "attr.aggression"),
                    attr("anticipation", "attr.anticipation"),
                    attr("bravery", "attr.bravery"),
                    attr("composure", "attr.composure"),
                    attr("concentration", "attr.concentration"),
                    attr("decisions", "attr.decisions"),
                    attr("determination", "attr.determination"),
                    attr("flair", "attr.flair"),
                    attr("leadership", "attr.leadership"),
                    attr("off_the_ball", "attr.offTheBall"),
                    attr("positioning", "attr.positioning"),
                    attr("teamwork", "attr.teamwork"),
                    attr("vision", "attr.vision"),
                    attr("work_rate", "attr.workRate"))),
            new AttributeCategory("Physical", 40, List.of(
                    attr("acceleration", "attr.acceleration"),
                    attr("agility", "attr.agility"),
                    attr("balance", "attr.balance"),
                    attr("jumping_reach", "attr.jumpingReach"),
                    attr("natural_fitness", "attr.naturalFitness"),
                    attr("pace", "attr.pace"),
                    attr("stamina", "attr.stamina"),
                    attr("strength", "attr.strength"))),
            new AttributeCategory(GOALKEEPING, 50, List.of(
                    attr("aerial_ability", "attr.aerialAbility"),
                    attr("command_of_area", "attr.commandOfArea"),
                    attr("communication", "attr.communication"),
                    attr("eccentricity", "attr.eccentricity"),
                    attr("first_touch", "attr.firstTouch"),
                    attr("handling", "attr.handling"),
                    attr("kicking", "attr.kicking"),
                    attr("one_on_ones", "attr.oneOnOnes"),
                    attr("passing", "attr.passing"),
                    attr("reflexes", "attr.reflexes"),
                    attr("rushing_out", "attr.rushingOut"),
                    attr("tendency_to_punch", "attr.tendencyToPunch"),
                    attr("throwing", "attr.throwing"))),
            new AttributeCategory("Hidden Attributes", 60, List.of(
                    attr("adaptability", "attr.adaptability"),
                    attr("ambition", "attr.ambition"),
                    attr("consistency", "attr.consistency"),
                    attr("controversy", "attr.controversy"),
                    attr("dirtiness", "attr.dirtiness"),
                    attr("important_matches", "attr.importantMatches"),
                    attr("injury_proneness", "attr.injuryProneness"),
                    attr("loyalty", "attr.loyalty"),
                    attr("pressure", "attr.pressure"),
                    attr("professionalism", "attr.professionalism"),
                    attr("sportsmanship", "attr.sportsmanship"),
                    attr("temperament", "attr.temperament"),
                    attr("versatility", "attr.versatility"))));

    private PlayerAttributeCatalog() {
    }

    static List<AttributeCategory> categories(boolean showGoalkeeping) {
        if (showGoalkeeping) {
            return Stream.concat(
                            CATEGORIES.stream().filter(category -> GOALKEEPING.equals(category.name())),
                            CATEGORIES.stream().filter(category -> !GOALKEEPING.equals(category.name()) && !TECHNICAL.equals(category.name())))
                    .toList();
        }
        return CATEGORIES.stream()
                .filter(category -> !GOALKEEPING.equals(category.name()))
                .toList();
    }

    static List<AttributeCategory> categoriesWithGoalkeepingLast() {
        return Stream.concat(
                        CATEGORIES.stream().filter(category -> !GOALKEEPING.equals(category.name())),
                        CATEGORIES.stream().filter(category -> GOALKEEPING.equals(category.name())))
                .toList();
    }

    static List<AttributeCategory> filterCategories() {
        return List.of(
                CATEGORIES.get(0),
                CATEGORIES.get(1),
                CATEGORIES.get(2),
                CATEGORIES.get(3),
                CATEGORIES.get(4),
                CATEGORIES.get(5));
    }

    private static AttributeDefinition attr(String columnName, String displayName) {
        return new AttributeDefinition(columnName == null ? null : columnName.toUpperCase(), displayName);
    }

    record AttributeCategory(String name, int order, List<AttributeDefinition> attributes) {
    }

    record AttributeDefinition(String columnName, String displayName) {
    }
}
